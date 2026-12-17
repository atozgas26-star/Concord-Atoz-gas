package com.example

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppOperatingMode
import com.example.data.local.ConcordDatabase
import com.example.data.local.OpeningStockEntity
import com.example.data.local.ProductEntity
import com.example.data.local.StockTransactionEntity
import com.example.data.local.UserAccountEntity
import com.example.data.local.VehicleEntity
import com.example.data.model.AuthSession
import com.example.data.model.ManualSalesActionResult
import com.example.data.model.OperationResult
import com.example.data.model.ProductCategory
import com.example.data.model.ReportType
import com.example.data.model.StockCalculator
import com.example.data.model.TransactionType
import com.example.data.model.UserRole
import com.example.data.repository.AdminManualSalesCoordinator
import com.example.data.repository.CustomerPendingAllocationInput
import com.example.data.repository.InventoryRepository
import com.example.data.repository.ManualClosingAndExceptionsCoordinator
import com.example.data.repository.ManualPurchaseAndTripCoordinator
import com.example.data.repository.ManualPurchaseInput
import com.example.data.repository.ManualTripInput
import com.example.data.repository.ManualTripLineInput
import com.example.data.repository.TestingDataResetCoordinator
import com.example.export.ManualReportTableBuilder
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.AdminSettingsScreen
import com.example.ui.screens.AdminTestingResetDialog
import com.example.ui.screens.StaffDashboardScreen
import com.example.ui.screens.StoreManagementScreen
import com.example.ui.theme.ConcordGasTheme
import kotlinx.coroutines.flow.first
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
class MasterUpgradeValidationTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: ConcordDatabase
    private lateinit var repository: InventoryRepository
    private lateinit var manualSales: AdminManualSalesCoordinator
    private lateinit var purchaseTrips: ManualPurchaseAndTripCoordinator
    private lateinit var closingExceptions: ManualClosingAndExceptionsCoordinator
    private lateinit var testingReset: TestingDataResetCoordinator

    private lateinit var adminUser: UserAccountEntity
    private lateinit var ownerUser: UserAccountEntity
    private lateinit var staff1: UserAccountEntity
    private lateinit var staff2: UserAccountEntity
    private lateinit var vehicle1: VehicleEntity
    private lateinit var vehicle2: VehicleEntity
    private lateinit var prodA: ProductEntity
    private lateinit var prodB: ProductEntity

    private val testDate = "2026-12-16"

    @Before
    fun setUp() = runBlocking {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, ConcordDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = InventoryRepository(db)
        repository.initializeDatabase()
        manualSales = AdminManualSalesCoordinator(db)
        purchaseTrips = ManualPurchaseAndTripCoordinator(db)
        closingExceptions = ManualClosingAndExceptionsCoordinator(db)
        testingReset = TestingDataResetCoordinator(db)

        val users = db.userDao().getAllUsersOnce()
        adminUser = users.first { it.role == UserRole.ADMIN }
        ownerUser = users.firstOrNull { it.role == UserRole.OWNER_VIEW } ?: run {
            val id = db.userDao().insert(
                UserAccountEntity(username = "owner_v", displayName = "Owner", role = UserRole.OWNER_VIEW, pin = "8888")
            )
            db.userDao().getUserById(id)!!
        }
        val staffs = users.filter { it.role == UserRole.STAFF && it.isActive }
        staff1 = staffs[0]
        staff2 = staffs[1]
        val allVehicles = db.vehicleDao().getAllVehiclesOnce()
        vehicle1 = allVehicles.first { it.staffUserId == staff1.id }
        vehicle2 = allVehicles.first { it.staffUserId == staff2.id }

        val activeProds = db.productDao().getAllProductsOnce().filter { it.isActive }
        prodA = activeProds[0]
        prodB = activeProds[1]
    }

    @After
    fun tearDown() {
        db.close()
    }

    private suspend fun manualStoreBalance(productId: Long): Pair<Int, Int> {
        val openings = db.openingStockDao().getOpeningsByModeOnce(StockCalculator.LEDGER_MODE_MANUAL)
        val txs = db.transactionDao().getTransactionsByModeOnce(StockCalculator.LEDGER_MODE_MANUAL)
        return StockCalculator.currentStoreBalance(productId, openings, txs)
    }

    private suspend fun qrStoreBalance(productId: Long): Pair<Int, Int> {
        val openings = db.openingStockDao().getOpeningsByModeOnce(StockCalculator.LEDGER_MODE_QR)
        val txs = db.transactionDao().getTransactionsByModeOnce(StockCalculator.LEDGER_MODE_QR)
        return StockCalculator.currentStoreBalance(productId, openings, txs)
    }

    private suspend fun manualVehicleBalance(vehicleId: Long, productId: Long): Pair<Int, Int> {
        val openings = db.openingStockDao().getOpeningsByModeOnce(StockCalculator.LEDGER_MODE_MANUAL)
        val txs = db.transactionDao().getTransactionsByModeOnce(StockCalculator.LEDGER_MODE_MANUAL)
        return StockCalculator.currentVehicleBalance(vehicleId, productId, openings, txs)
    }

    private fun authOf(user: UserAccountEntity, veh: VehicleEntity? = null) =
        AuthSession(user = user, assignedVehicle = veh)

    // -------------------------------------------------------------------------
    // 1. Operating Mode Persistence & Strict Manual vs QR Ledger Isolation
    // -------------------------------------------------------------------------
    @Test
    fun modeIsolation_manualPurchaseAndQrStockNeverLeakAcrossLedgers() = runBlocking {
        // Admin switches mode cleanly to QR and back to Manual
        val toQr = manualSales.setOperatingModeAtomic(
            actor = authOf(adminUser),
            newMode = AppOperatingMode.QR_OPERATIONS_READY,
            reason = "Enable QR"
        )
        assertTrue(toQr is ManualSalesActionResult.Success)
        assertEquals(AppOperatingMode.QR_OPERATIONS_READY, db.adminManualSalesDao().getOperatingModeOnce()?.parsedMode)

        // Seed QR Store Full = 12 for prodA
        db.openingStockDao().upsert(
            OpeningStockEntity(
                scope = StockCalculator.SCOPE_STORE,
                vehicleId = 0L,
                productId = prodA.id,
                openingFull = 12,
                openingEmpty = 4,
                operatingMode = StockCalculator.LEDGER_MODE_QR
            )
        )

        val toManual = manualSales.setOperatingModeAtomic(
            actor = authOf(adminUser),
            newMode = AppOperatingMode.TEMPORARY_MANUAL_OPERATIONS,
            reason = "Temporary manual operations"
        )
        assertTrue(toManual is ManualSalesActionResult.Success)
        assertEquals(AppOperatingMode.TEMPORARY_MANUAL_OPERATIONS, db.adminManualSalesDao().getOperatingModeOnce()?.parsedMode)

        // Staff & Owner blocked from switching Operating Mode
        assertTrue(
            manualSales.setOperatingModeAtomic(authOf(staff1, vehicle1), AppOperatingMode.QR_OPERATIONS_READY, "hack")
                is ManualSalesActionResult.PermissionDenied
        )
        assertTrue(
            manualSales.setOperatingModeAtomic(authOf(ownerUser), AppOperatingMode.QR_OPERATIONS_READY, "owner")
                is ManualSalesActionResult.PermissionDenied
        )

        // Record Manual Purchase (+10 FULL prodA)
        val pur = purchaseTrips.recordManualPurchase(
            actor = adminUser,
            input = ManualPurchaseInput(
                businessDate = testDate,
                supplierName = "Emirates Gas Refill Plant",
                invoiceNumber = "INV-1001",
                productId = prodA.id,
                conditionStatus = "FULL",
                quantity = 10,
                unitCostAed = 85.0
            )
        )
        assertTrue("Manual purchase should succeed: $pur", pur is OperationResult.Success)

        // Strict isolation check: Manual = 10F/0E; QR untouched at 12F/4E
        assertEquals(10 to 0, manualStoreBalance(prodA.id))
        assertEquals(12 to 4, qrStoreBalance(prodA.id))
    }

    // -------------------------------------------------------------------------
    // 2. Manual Purchase Edit / Delete Single-Reversal + Archived Product Block
    // -------------------------------------------------------------------------
    @Test
    fun manualPurchase_activeProductEnforcement_editAndSingleReversalGuard() = runBlocking {
        val p1 = purchaseTrips.recordManualPurchase(
            actor = adminUser,
            input = ManualPurchaseInput(
                businessDate = testDate,
                supplierName = "ADNOC Bulk Supply",
                invoiceNumber = "INV-201",
                productId = prodA.id,
                conditionStatus = "FULL",
                quantity = 15,
                unitCostAed = 90.0
            )
        )
        assertTrue(p1 is OperationResult.Success)
        val saved = db.manualOperationsDao().getActivePurchasesOnce().single()
        assertEquals(15 to 0, manualStoreBalance(prodA.id))

        // Update qty 15 -> 20
        val editRes = purchaseTrips.updateManualPurchase(
            actor = adminUser,
            purchaseId = saved.id,
            newSupplierName = "ADNOC Bulk Supply",
            newInvoiceNumber = "INV-201A",
            newProductId = prodA.id,
            newConditionStatus = "FULL",
            newQuantity = 20,
            newUnitCostAed = 90.0,
            newRemarks = "Qty corrected",
            reason = "Invoice verification"
        )
        assertTrue(editRes is OperationResult.Success)
        assertEquals(20 to 0, manualStoreBalance(prodA.id))

        // Delete once -> reversed to 0
        val del1 = purchaseTrips.deleteManualPurchase(adminUser, saved.id, "Duplicate test invoice")
        assertTrue(del1 is OperationResult.Success)
        assertEquals(0 to 0, manualStoreBalance(prodA.id))

        // Second delete MUST block (zero double reversal)
        val del2 = purchaseTrips.deleteManualPurchase(adminUser, saved.id, "Retry")
        assertTrue(del2 is OperationResult.ValidationError)
        assertEquals(0 to 0, manualStoreBalance(prodA.id))

        // Archived product blocked for new Manual Purchase
        db.productDao().update(prodB.copy(isActive = false))
        val archivedAttempt = purchaseTrips.recordManualPurchase(
            actor = adminUser,
            input = ManualPurchaseInput(
                businessDate = testDate,
                supplierName = "Supplier X",
                productId = prodB.id,
                quantity = 5
            )
        )
        assertTrue("Archived product must be rejected", archivedAttempt is OperationResult.ValidationError)
    }

    // -------------------------------------------------------------------------
    // 3. Unlimited Manual Trips/Day + Auto Opening Carry-Forward + Night Closing
    // -------------------------------------------------------------------------
    @Test
    fun manualTrips_unlimitedDailyShifts_openingCarryForward_andNightClosing() = runBlocking {
        // Seed Manual Store Full = 30 for prodA
        assertTrue(
            purchaseTrips.recordManualPurchase(
                adminUser,
                ManualPurchaseInput(businessDate = testDate, supplierName = "Main Plant", productId = prodA.id, conditionStatus = "FULL", quantity = 30)
            ) is OperationResult.Success
        )

        // Auto carry-forward snapshot + Admin override opening (2F / 1E)
        val initSnap = purchaseTrips.getOrAutoCarryForwardOpening(testDate, staff1.id, vehicle1.id)
        assertTrue(initSnap.isNotEmpty())
        val overrideRes = purchaseTrips.saveOpeningOverride(
            actor = adminUser,
            businessDate = testDate,
            staffId = staff1.id,
            vehicleId = vehicle1.id,
            productId = prodA.id,
            openingFull = 2,
            openingEmpty = 1,
            reason = "Morning yard verification"
        )
        assertTrue(overrideRes is OperationResult.Success)

        // Record 3 separate trips on SAME day (MORNING, AFTERNOON, EVENING) -> Day stays open
        val morning = purchaseTrips.createManualTrip(
            adminUser,
            ManualTripInput(businessDate = testDate, shiftLabel = "MORNING", staffId = staff1.id, vehicleId = vehicle1.id, lines = listOf(ManualTripLineInput(prodA.id, fullLoadedQty = 5)))
        )
        val afternoon = purchaseTrips.createManualTrip(
            adminUser,
            ManualTripInput(businessDate = testDate, shiftLabel = "AFTERNOON", staffId = staff1.id, vehicleId = vehicle1.id, lines = listOf(ManualTripLineInput(prodA.id, fullLoadedQty = 4)))
        )
        val evening = purchaseTrips.createManualTrip(
            adminUser,
            ManualTripInput(businessDate = testDate, shiftLabel = "EVENING", staffId = staff1.id, vehicleId = vehicle1.id, lines = listOf(ManualTripLineInput(prodA.id, fullLoadedQty = 3)))
        )
        assertTrue(morning is OperationResult.Success)
        assertTrue(afternoon is OperationResult.Success)
        assertTrue(evening is OperationResult.Success)

        // Expected vehicle balance: 2 (opening) + 5 + 4 + 3 = 14 Full, 1 Empty
        assertEquals(14 to 1, manualVehicleBalance(vehicle1.id, prodA.id))
        val expected = closingExceptions.computeExpectedClosing(testDate, staff1.id, vehicle1.id)!!
        assertEquals(14, expected.expectedFull)
        assertEquals(1, expected.expectedEmpty)

        // Variance without correction reason MUST be blocked
        val missingReason = closingExceptions.confirmNightFinalClosing(
            actor = adminUser,
            businessDate = testDate,
            staffId = staff1.id,
            vehicleId = vehicle1.id,
            physicalFull = 13,
            physicalEmpty = 1,
            correctionReason = ""
        )
        assertTrue(missingReason is OperationResult.ValidationError)

        // Variance with correction reason commits cleanly & locks duplicate closing
        val approved = closingExceptions.confirmNightFinalClosing(
            actor = adminUser,
            businessDate = testDate,
            staffId = staff1.id,
            vehicleId = vehicle1.id,
            physicalFull = 13,
            physicalEmpty = 1,
            approvalNotes = "Verified at night",
            correctionReason = "1 leaked cylinder moved to quarantine"
        )
        assertTrue(approved is OperationResult.Success)

        val duplicateClose = closingExceptions.confirmNightFinalClosing(
            actor = adminUser,
            businessDate = testDate,
            staffId = staff1.id,
            vehicleId = vehicle1.id,
            physicalFull = 13,
            physicalEmpty = 1,
            correctionReason = "Duplicate check"
        )
        assertTrue("Duplicate active Night Final Closing must be blocked", duplicateClose is OperationResult.ValidationError)

        // Next date automatically carries forward stock & closing link
        val nextDaySnap = purchaseTrips.getOrAutoCarryForwardOpening("2026-12-17", staff1.id, vehicle1.id)
        val prodASnap = nextDaySnap.first { it.productId == prodA.id }
        assertEquals(14, prodASnap.openingFull)
        assertNotNull(prodASnap.carriedFromClosingId)
    }

    // -------------------------------------------------------------------------
    // 4. Shortage Warning + Customer Pending + Strict FIFO + Extra Empty
    // -------------------------------------------------------------------------
    @Test
    fun emptyReturn_shortageWarning_pendingNeverInflatesStore_andStrictFifoClearance() = runBlocking {
        // Check shortage warning without confirmation
        val blockedShortage = closingExceptions.confirmEmptyReturnAndPendingWithFifo(
            actor = adminUser,
            businessDate = "2026-12-14",
            staffId = staff1.id,
            vehicleId = vehicle1.id,
            productId = prodA.id,
            expectedEmptyQty = 5,
            returnedEmptyQty = 2,
            shortageConfirmed = false
        )
        assertTrue(blockedShortage is OperationResult.ValidationError)

        // Day 1 (2026-12-14): Expected 5, Returned 2 -> Shortage 3 assigned to Customer Alpha (2) & Unresolved (1)
        val ret1 = closingExceptions.confirmEmptyReturnAndPendingWithFifo(
            actor = adminUser,
            businessDate = "2026-12-14",
            staffId = staff1.id,
            vehicleId = vehicle1.id,
            productId = prodA.id,
            expectedEmptyQty = 5,
            returnedEmptyQty = 2,
            allocations = listOf(
                CustomerPendingAllocationInput(customerName = "Customer Alpha", qty = 2, markUnresolved = false),
                CustomerPendingAllocationInput(customerName = "", qty = 1, markUnresolved = true)
            ),
            shortageConfirmed = true
        )
        assertTrue("Return 1 failed: $ret1", ret1 is OperationResult.Success)
        // Store Empty MUST only receive the 2 physical returned empties (NOT 5!)
        assertEquals(0 to 2, manualStoreBalance(prodA.id))

        // Day 2 (2026-12-15): Add newer Customer Beta pending (2)
        val ret2 = closingExceptions.confirmEmptyReturnAndPendingWithFifo(
            actor = adminUser,
            businessDate = "2026-12-15",
            staffId = staff1.id,
            vehicleId = vehicle1.id,
            productId = prodA.id,
            expectedEmptyQty = 2,
            returnedEmptyQty = 0,
            allocations = listOf(CustomerPendingAllocationInput("Customer Beta", 2, false)),
            shortageConfirmed = true
        )
        assertTrue(ret2 is OperationResult.Success)

        // Settle 4 empties on 2026-12-16 -> Strict FIFO clears Alpha (2), Unresolved (1), then 1 from Beta -> leaving Beta with 1
        val settle4 = closingExceptions.settlePendingEmptyFifo(
            actor = adminUser,
            businessDate = testDate,
            staffId = staff1.id,
            vehicleId = vehicle1.id,
            productId = prodA.id,
            returnedQty = 4,
            remarks = "FIFO settlement"
        )
        assertTrue(settle4 is OperationResult.Success)
        val pendingsAfter4 = db.manualOperationsDao().getAllPendingsOnce().sortedBy { it.id }
        assertEquals(0, pendingsAfter4[0].remainingQty) // Alpha cleared
        assertEquals(0, pendingsAfter4[1].remainingQty) // Unresolved cleared
        assertEquals(1, pendingsAfter4[2].remainingQty) // Beta partially cleared (2 -> 1)
        assertEquals(0 to 6, manualStoreBalance(prodA.id)) // 2 + 4

        // Settle 3 empties -> clears remaining 1 of Beta + creates EXTRA_EMPTY = 2
        val settleExtra = closingExceptions.settlePendingEmptyFifo(
            actor = adminUser,
            businessDate = testDate,
            staffId = staff1.id,
            vehicleId = vehicle1.id,
            productId = prodA.id,
            returnedQty = 3,
            remarks = "Extra empty test"
        )
        assertTrue(settleExtra is OperationResult.Success)
        assertEquals(0, db.manualOperationsDao().getAllPendingsOnce().sumOf { it.remainingQty })
        assertTrue(
            db.manualOperationsDao().getAllClearancesOnce()
                .any { it.clearanceType == "EXTRA_EMPTY" && it.extraEmptyQty == 2 }
        )
    }

    // -------------------------------------------------------------------------
    // 5. Manual V2V Transfer, Gas Exchange & Complaint Quarantine Isolation
    // -------------------------------------------------------------------------
    @Test
    fun manualExceptions_v2vTransfer_customerExchange_andQuarantineIsolation() = runBlocking {
        // Seed Store: 10 Full & 5 Empty prodA; Vehicle 1: 6 Full prodA
        assertTrue(
            purchaseTrips.recordManualPurchase(
                adminUser,
                ManualPurchaseInput(businessDate = testDate, supplierName = "Plant", productId = prodA.id, conditionStatus = "FULL", quantity = 10)
            ) is OperationResult.Success
        )
        assertTrue(
            purchaseTrips.recordManualPurchase(
                adminUser,
                ManualPurchaseInput(businessDate = testDate, supplierName = "Plant", productId = prodA.id, conditionStatus = "EMPTY", quantity = 5)
            ) is OperationResult.Success
        )
        assertTrue(
            purchaseTrips.createManualTrip(
                adminUser,
                ManualTripInput(businessDate = testDate, shiftLabel = "MORNING", staffId = staff1.id, vehicleId = vehicle1.id, lines = listOf(ManualTripLineInput(prodA.id, 6)))
            ) is OperationResult.Success
        )
        // Store now 4F / 5E prodA; Vehicle1 = 6F / 0E prodA

        // V2V insufficient blocked (try 8F > 6F)
        val blockedV2V = closingExceptions.createVehicleTransfer(
            adminUser, testDate, vehicle1.id, vehicle2.id, prodA.id, fullQty = 8, emptyQty = 0
        )
        assertTrue(blockedV2V is OperationResult.ValidationError)

        // V2V valid: 2F from Vehicle 1 -> Vehicle 2
        val okV2V = closingExceptions.createVehicleTransfer(
            adminUser, testDate, vehicle1.id, vehicle2.id, prodA.id, fullQty = 2, emptyQty = 0, remarks = "Balance load"
        )
        assertTrue(okV2V is OperationResult.Success)
        assertEquals(4 to 0, manualVehicleBalance(vehicle1.id, prodA.id))
        assertEquals(2 to 0, manualVehicleBalance(vehicle2.id, prodA.id))

        // Customer Gas Exchange: Receive Empty prodB x 1, Deliver Full prodA x 1 (mismatch requires confirmation)
        val blockedEx = closingExceptions.createCustomerExchange(
            actor = adminUser,
            businessDate = testDate,
            customerName = "Hotel Mirage",
            receivedProductId = prodB.id,
            receivedStatus = "EMPTY",
            receivedQty = 1,
            deliveredProductId = prodA.id,
            deliveredStatus = "FULL",
            deliveredQty = 1,
            mismatchConfirmed = false
        )
        assertTrue(blockedEx is OperationResult.ValidationError)

        val okEx = closingExceptions.createCustomerExchange(
            actor = adminUser,
            businessDate = testDate,
            customerName = "Hotel Mirage",
            receivedProductId = prodB.id,
            receivedStatus = "EMPTY",
            receivedQty = 1,
            deliveredProductId = prodA.id,
            deliveredStatus = "FULL",
            deliveredQty = 1,
            mismatchConfirmed = true
        )
        assertTrue(okEx is OperationResult.Success)
        assertEquals(3 to 5, manualStoreBalance(prodA.id)) // 4-1 Full
        assertEquals(0 to 1, manualStoreBalance(prodB.id)) // +1 Empty prodB

        // Complaint Replacement: Defective prodA -> COMPLAINT quarantine; Store Full -1 (3 -> 2), Store Empty UNTOUCHED at 5!
        val complaint = closingExceptions.createComplaintReplacement(
            actor = adminUser,
            businessDate = testDate,
            customerName = "Al Aman Cafe",
            returnedProductId = prodA.id,
            returnedQty = 1,
            complaintReason = "Leaking valve",
            quarantineBucket = "COMPLAINT",
            replacementProductId = prodA.id,
            replacementQty = 1,
            replacementSource = "STORE"
        )
        assertTrue(complaint is OperationResult.Success)
        assertEquals(2 to 5, manualStoreBalance(prodA.id))
        assertEquals(1, db.manualOperationsDao().getQuarantineRow("COMPLAINT", prodA.id)?.quantity)
    }

    // -------------------------------------------------------------------------
    // 6. Old Empty Collection (Both Modes, Excluded from Closing, Mode-Tag Store Empty)
    // -------------------------------------------------------------------------
    @Test
    fun oldEmptyCollection_worksInBothModes_excludedFromClosing_andTagsActiveLedgerMode() = runBlocking {
        // Set Manual Mode and allocate spare sticker to staff1
        manualSales.setOperatingModeAtomic(authOf(adminUser), AppOperatingMode.TEMPORARY_MANUAL_OPERATIONS)
        val (_, batchRes) = repository.qrSmartCoordinator.allocateStaffQrSheetWithSpares(adminUser, staff1.id, standardQuantity = 1, includeExtraSpares = 1)
        val spareQr = batchRes!!.spareQrIds.single()

        val regRes = repository.qrSmartCoordinator.registerNewOldEmptyWithSpareQr(
            actor = staff1,
            rawSpareQrCodeId = spareQr,
            productId = prodA.id,
            brandCompany = "Arab Gas",
            cylinderSizeOverride = "22 KG",
            sourceCustomerName = "Old Customer",
            businessDate = testDate
        )
        assertTrue("Old empty spare registration failed: $regRes", regRes is OperationResult.Success)
        val pendingRec = db.qrSmartDao().getAllOldEmptyCollectionsOnce().single()

        // Before Admin physical move: Store Empty = 0 and Night Closing expectedEmpty = 0 (strictly separated!)
        assertEquals(0 to 0, manualStoreBalance(prodA.id))
        assertEquals(0, closingExceptions.computeExpectedClosing(testDate, staff1.id, vehicle1.id)!!.expectedEmpty)

        // Admin verifies & moves Old Empty to Usable Store Stock -> tagged LEDGER_MODE_MANUAL!
        val moveRes = repository.qrSmartCoordinator.processOldEmptyCollection(
            admin = adminUser,
            collectionId = pendingRec.id,
            moveToUsableStoreStock = true,
            businessDate = testDate
        )
        assertTrue(moveRes is OperationResult.Success)
        assertEquals(0 to 1, manualStoreBalance(prodA.id))
        assertEquals(0 to 0, qrStoreBalance(prodA.id))
    }

    // -------------------------------------------------------------------------
    // 7. Strict RBAC & Mode-Separated Reports
    // -------------------------------------------------------------------------
    @Test
    fun rbacAndReports_ownerAndStaffBlockedFromManualWrites_reportsModeFiltered() = runBlocking {
        // Role checks
        for (nonAdmin in listOf(ownerUser, staff1)) {
            assertTrue(
                purchaseTrips.recordManualPurchase(
                    nonAdmin,
                    ManualPurchaseInput(businessDate = testDate, supplierName = "S", productId = prodA.id, quantity = 1)
                ) is OperationResult.ValidationError
            )
            assertTrue(
                purchaseTrips.createManualTrip(
                    nonAdmin,
                    ManualTripInput(businessDate = testDate, staffId = staff1.id, vehicleId = vehicle1.id, lines = listOf(ManualTripLineInput(prodA.id, 1)))
                ) is OperationResult.ValidationError
            )
            assertTrue(
                closingExceptions.confirmNightFinalClosing(
                    nonAdmin, testDate, staff1.id, vehicle1.id, 0, 0
                ) is OperationResult.ValidationError
            )
            assertTrue(
                testingReset.verifyAdminPinForReset(nonAdmin, adminUser.pin) is OperationResult.ValidationError
            )
        }

        // Report mode visibility checks
        assertTrue(ReportType.MANUAL_PURCHASE_REPORT.isVisibleInMode(AppOperatingMode.TEMPORARY_MANUAL_OPERATIONS))
        assertFalse(ReportType.QR_SCAN_HISTORY.isVisibleInMode(AppOperatingMode.TEMPORARY_MANUAL_OPERATIONS))
        assertTrue(ReportType.QR_SCAN_HISTORY.isVisibleInMode(AppOperatingMode.QR_OPERATIONS_READY))
        assertFalse(ReportType.MANUAL_PURCHASE_REPORT.isVisibleInMode(AppOperatingMode.QR_OPERATIONS_READY))

        // Manual report table builders return populated tables
        purchaseTrips.recordManualPurchase(
            adminUser,
            ManualPurchaseInput(businessDate = testDate, supplierName = "Emirates Plant", productId = prodA.id, conditionStatus = "FULL", quantity = 7, unitCostAed = 50.0)
        )
        val table = ManualReportTableBuilder.buildManualPurchaseReportTable(
            date = testDate,
            yearMonth = "2026-12",
            dailyMode = true,
            companyFilter = null,
            actorName = adminUser.displayName,
            purchases = db.manualOperationsDao().getAllPurchasesOnce()
        )
        assertTrue(table.rows.any { row -> row.any { it.contains("Emirates Plant") } })
    }

    // -------------------------------------------------------------------------
    // 8. Admin-Only 4-Step Testing Data Reset + Preservations + Exact Message
    // -------------------------------------------------------------------------
    @Test
    fun resetTestingData_clearsBothLedgers_preservesProductMasterAccountsModeAndQrSerial() = runBlocking {
        // Seed operational data in BOTH modes + advance monotonic QR serial counter
        purchaseTrips.recordManualPurchase(
            adminUser,
            ManualPurchaseInput(businessDate = testDate, supplierName = "Test Plant", productId = prodA.id, quantity = 8)
        )
        db.transactionDao().insert(
            StockTransactionEntity(
                businessDate = testDate,
                type = TransactionType.STORE_PURCHASE_FULL,
                productId = prodA.id,
                staffId = adminUser.id,
                staffName = adminUser.displayName,
                quantity = 5,
                operatingMode = StockCalculator.LEDGER_MODE_QR
            )
        )
        repository.qrSmartCoordinator.allocateStaffQrSheetWithSpares(adminUser, staff1.id, standardQuantity = 3, includeExtraSpares = 1)
        val serialBefore = db.qrSerialDao().getSerialStateOnce()!!.lastAllocatedSerial
        assertTrue(serialBefore >= 4L)

        val categoriesBefore = db.productCategoryDao().getAllOnce().size
        val productsBefore = db.productDao().getAllProductsOnce().size
        val usersBefore = db.userDao().getAllUsersOnce().size
        val vehiclesBefore = db.vehicleDao().getAllVehiclesOnce().size
        manualSales.setOperatingModeAtomic(authOf(adminUser), AppOperatingMode.QR_OPERATIONS_READY, "Pre-reset mode")

        // Wrong PIN / wrong phrase / unconfirmed blocked
        assertTrue(testingReset.verifyAdminPinForReset(adminUser, "0000") is OperationResult.ValidationError)
        assertTrue(testingReset.executeResetTestingData(adminUser, "1725", "WRONG", true) is OperationResult.ValidationError)
        assertTrue(testingReset.executeResetTestingData(adminUser, "1725", "RESET", false) is OperationResult.ValidationError)
        assertTrue(db.transactionDao().getAllTransactionsOnce().isNotEmpty())

        // Execute verified reset
        val resetRes = testingReset.executeResetTestingData(
            actor = adminUser,
            adminPin = "1725",
            typedConfirmation = "RESET",
            finalConfirmed = true
        )
        assertTrue("Reset failed: $resetRes", resetRes is OperationResult.Success)
        assertEquals(TestingDataResetCoordinator.SUCCESS_MESSAGE, (resetRes as OperationResult.Success).message)

        // Operational tables cleared completely
        assertEquals(0, db.transactionDao().getAllTransactionsOnce().size)
        assertEquals(0, db.openingStockDao().getAllOpeningsOnce().size)
        assertEquals(0, db.manualOperationsDao().getAllPurchasesOnce().size)
        assertEquals(0, db.manualOperationsDao().getAllTripsOnce().size)
        assertEquals(0, db.manualOperationsDao().getAllClosingsOnce().size)

        // Master data, Accounts/PINs, Mode, Snapshot Backup, Monotonic QR Serial preserved!
        assertEquals(categoriesBefore, db.productCategoryDao().getAllOnce().size)
        assertEquals(productsBefore, db.productDao().getAllProductsOnce().size)
        assertEquals(usersBefore, db.userDao().getAllUsersOnce().size)
        assertEquals(vehiclesBefore, db.vehicleDao().getAllVehiclesOnce().size)
        assertEquals(AppOperatingMode.QR_OPERATIONS_READY, db.adminManualSalesDao().getOperatingModeOnce()?.parsedMode)
        assertEquals(serialBefore, db.qrSerialDao().getSerialStateOnce()!!.lastAllocatedSerial)
        assertEquals("RESET_COMPLETED", testingReset.resetBackupsFlow.first().single().status)
    }

    // -------------------------------------------------------------------------
    // 9. MIGRATION_34_35 Upgrade Preserves Data & Classifies QR vs Manual Ledgers
    // -------------------------------------------------------------------------
    @Test
    fun migration34To35_preservesMasterData_andClassifiesLegacyQrVsManualTransactions() = runBlocking {
        val dbName = "migration_34_to_35_validation.db"
        context.deleteDatabase(dbName)

        val pre = Room.databaseBuilder(context, ConcordDatabase::class.java, dbName)
            .allowMainThreadQueries()
            .build()
        pre.ensureSeeded()
        val admin = pre.userDao().getAllUsersOnce().first { it.role == UserRole.ADMIN }
        val product = pre.productDao().getAllProductsOnce().first { it.isActive }
        val manualTxId = pre.transactionDao().insert(
            StockTransactionEntity(
                businessDate = testDate, type = TransactionType.STORE_PURCHASE_FULL,
                productId = product.id, staffId = admin.id, staffName = admin.displayName,
                quantity = 3, remoteId = "DMS_LEGACY_1", operatingMode = "MANUAL"
            )
        )
        val qrTxId = pre.transactionDao().insert(
            StockTransactionEntity(
                businessDate = testDate, type = TransactionType.STORE_PURCHASE_FULL,
                productId = product.id, staffId = admin.id, staffName = admin.displayName,
                quantity = 4, remoteId = "PURCHASE-QR-99", operatingMode = "MANUAL" // Simulate untagged legacy row
            )
        )
        val usersBefore = pre.userDao().getAllUsersOnce().size
        val prodsBefore = pre.productDao().getAllProductsOnce().size

        val writable = pre.openHelper.writableDatabase
        writable.execSQL("DROP TABLE IF EXISTS `manual_purchases`")
        writable.execSQL("DROP TABLE IF EXISTS `manual_final_closings`")
        writable.execSQL("PRAGMA user_version = 34")
        pre.close()

        val upgraded = Room.databaseBuilder(context, ConcordDatabase::class.java, dbName)
            .addMigrations(ConcordDatabase.MIGRATION_34_35, ConcordDatabase.MIGRATION_35_36)
            .allowMainThreadQueries()
            .build()
        try {
            assertEquals(usersBefore, upgraded.userDao().getAllUsersOnce().size)
            assertEquals(prodsBefore, upgraded.productDao().getAllProductsOnce().size)
            val txById = upgraded.transactionDao().getAllTransactionsOnce().associateBy { it.id }
            assertEquals("MANUAL", txById[manualTxId]!!.operatingMode)
            assertEquals("QR", txById[qrTxId]!!.operatingMode)
        } finally {
            upgraded.close()
            context.deleteDatabase(dbName)
        }
    }

    // -------------------------------------------------------------------------
    // 10. Compose UI Separation: Dashboards, Mode Switch Dialog & 4-Step Reset
    // -------------------------------------------------------------------------
    @Test
    fun uiModeSeparation_dashboardsHideIncompatibleModules_andDialogsWork() {
        var modeState by mutableStateOf(AppOperatingMode.TEMPORARY_MANUAL_OPERATIONS)

        composeRule.setContent {
            ConcordGasTheme {
                AdminDashboardScreen(
                    adminName = "Admin",
                    selectedDate = testDate,
                    summary = null,
                    operatingMode = modeState,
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
        composeRule.onNodeWithTag("admin_operating_mode_badge").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_daily_manual_sales_card").assertIsDisplayed()
        composeRule.onNodeWithTag("cagas_v1_anti_theft_security_dashboard").assertDoesNotExist()
        composeRule.onNodeWithTag("v96_vehicle_empty_returns_pending").assertDoesNotExist()

        // Switch Admin Dashboard live to QR Mode
        modeState = AppOperatingMode.QR_OPERATIONS_READY
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("admin_daily_manual_sales_card").assertDoesNotExist()
        composeRule.onNodeWithTag("admin_dashboard_lazy_list")
            .performScrollToNode(hasTestTag("dashboard_premium_quick_actions"))
        composeRule.onNodeWithTag("quick_action_smart_qr_scan").assertIsDisplayed()
        composeRule.onNodeWithTag("quick_action_manual_adjustment").assertDoesNotExist()
    }

    @Test
    fun staffDashboardUi_modeSeparated_singleOldEmptyCollector_zeroDuplicates() {
        var modeState by mutableStateOf(AppOperatingMode.TEMPORARY_MANUAL_OPERATIONS)

        composeRule.setContent {
            ConcordGasTheme {
                StaffDashboardScreen(
                    staffUser = staff1,
                    assignedVehicle = vehicle1,
                    selectedDate = testDate,
                    vehicleRows = emptyList(),
                    storeRows = emptyList(),
                    products = emptyList(),
                    allTransactions = emptyList(),
                    operatingMode = modeState,
                    onDateSelected = {},
                    onRecordTransaction = { _, _, _, _, _, _, _ -> },
                    onLogout = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("staff_operating_mode_badge").assertIsDisplayed()
        composeRule.onNodeWithTag("staff_manual_mode_info_card").assertIsDisplayed()
        composeRule.onNodeWithTag("staff_qr_first_operations_grid").assertDoesNotExist()
        composeRule.onNodeWithTag("staff_open_old_empty_collector_card").assertIsDisplayed()

        // Switch Staff Dashboard to QR Mode -> QR hero/grid shown, duplicate buttons absent, Old Empty kept
        modeState = AppOperatingMode.QR_OPERATIONS_READY
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("staff_manual_mode_info_card").assertDoesNotExist()
        composeRule.onNodeWithTag("staff_main_qr_scan_button").assertIsDisplayed()
        composeRule.onNodeWithTag("staff_qr_quick_empty_collection").assertDoesNotExist()
        composeRule.onNodeWithTag("staff_open_smart_exchange").assertDoesNotExist()
        composeRule.onNodeWithTag("staff_smooth_scroll_list")
            .performScrollToNode(hasTestTag("staff_open_old_empty_collector_card"))
        composeRule.onNodeWithTag("staff_open_old_empty_collector_card").assertIsDisplayed()
    }

    @Test
    fun resetDialog4StepFlow_andOperatingModeSettingsDialog_workEndToEnd() {
        var resetCalled = false
        composeRule.setContent {
            ConcordGasTheme {
                AdminTestingResetDialog(
                    onDismiss = {},
                    onVerifyAdminPin = { pin ->
                        if (pin == "1725") OperationResult.Success("OK")
                        else OperationResult.ValidationError("Wrong PIN")
                    },
                    onExecuteReset = { _, phrase, finalConfirmed, cb ->
                        if (phrase == "RESET" && finalConfirmed) {
                            resetCalled = true
                            cb(OperationResult.Success(TestingDataResetCoordinator.SUCCESS_MESSAGE))
                        } else {
                            cb(OperationResult.ValidationError("Invalid"))
                        }
                    }
                )
            }
        }
        composeRule.waitForIdle()

        // Step 1 -> Step 2
        composeRule.onNodeWithTag("reset_step1_next_btn").performClick()
        composeRule.waitForIdle()
        // Step 2: Enter valid PIN -> Step 3
        composeRule.onNodeWithTag("reset_admin_pin_input").performTextInput("1725")
        composeRule.onNodeWithTag("reset_step2_verify_pin_btn").performClick()
        composeRule.waitForIdle()
        // Step 3: Acknowledge + type RESET -> Step 4
        composeRule.onNodeWithTag("reset_acknowledge_checkbox").performClick()
        composeRule.onNodeWithTag("reset_phrase_input").performTextInput("RESET")
        composeRule.onNodeWithTag("reset_step3_next_btn").assertIsEnabled().performClick()
        composeRule.waitForIdle()
        // Step 4 -> Execute Reset -> Step 5 Success Message
        composeRule.onNodeWithTag("reset_step4_confirm_btn").performClick()
        composeRule.waitForIdle()
        assertTrue(resetCalled)
        composeRule.onNodeWithTag("reset_success_message").assertIsDisplayed()
        composeRule.onNodeWithText(TestingDataResetCoordinator.SUCCESS_MESSAGE).assertIsDisplayed()
    }

    @Test
    fun storeAndSettingsUi_showLedgerLabel_andOperatingModeConfirmation() {
        var switchedTo: AppOperatingMode? = null
        composeRule.setContent {
            ConcordGasTheme {
                AdminSettingsScreen(
                    users = emptyList(),
                    vehicles = emptyList(),
                    products = emptyList(),
                    operatingMode = AppOperatingMode.TEMPORARY_MANUAL_OPERATIONS,
                    onOperatingModeChanged = { switchedTo = it },
                    onUpdatePin = { _, _ -> },
                    onAddProduct = { _, _, _ -> },
                    onToggleProductActive = {},
                    onExportBackupJson = { "{}" },
                    onRestoreBackupJson = {},
                    onMessage = {},
                    onLogout = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("admin_operating_mode_card").assertIsDisplayed()
        composeRule.onNodeWithTag("operating_mode_qr_ready").performClick()
        composeRule.onNodeWithTag("operating_mode_confirm_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("operating_mode_confirm_btn").performClick()
        assertEquals(AppOperatingMode.QR_OPERATIONS_READY, switchedTo)
    }

    @Test
    fun storeManagementScreen_displaysModeSeparatedLedgerSubtitle() {
        composeRule.setContent {
            ConcordGasTheme {
                StoreManagementScreen(
                    selectedDate = testDate,
                    storeRows = emptyList(),
                    products = emptyList(),
                    vehicles = emptyList(),
                    transactions = emptyList(),
                    operatingMode = AppOperatingMode.TEMPORARY_MANUAL_OPERATIONS,
                    onDateSelected = {},
                    onRecordTransaction = { _, _, _, _, _, _, _ -> },
                    onUpdateOpeningStock = { _, _, _ -> },
                    onUpdateTransaction = { _, _, _, _, _, _ -> },
                    onDeleteTransaction = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Store • Inventory & Operations • Yard Full: 0  •  Empty: 0 • Manual Ledger").assertIsDisplayed()
    }
}
