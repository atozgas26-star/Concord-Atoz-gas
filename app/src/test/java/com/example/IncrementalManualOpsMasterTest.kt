package com.example

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.ConcordDatabase
import com.example.data.local.OpeningStockEntity
import com.example.data.local.ProductEntity
import com.example.data.local.UserAccountEntity
import com.example.data.local.VehicleEntity
import com.example.data.model.OperationResult
import com.example.data.model.StockCalculator
import com.example.data.model.UserRole
import com.example.data.repository.InventoryRepository
import com.example.data.repository.ManualClosingAndExceptionsCoordinator
import com.example.data.repository.ManualPurchaseAndTripCoordinator
import com.example.data.repository.ManualTripInput
import com.example.data.repository.ManualTripLineInput
import com.example.data.repository.SimplifiedNightClosingLineInput
import com.example.export.ManualReportTableBuilder
import com.example.ui.screens.ManualTripsPanel
import com.example.ui.screens.StaffManualOperationsScreen
import com.example.ui.screens.VehicleNightClosingEntryTab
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
class IncrementalManualOpsMasterTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: ConcordDatabase
    private lateinit var repository: InventoryRepository
    private lateinit var purchaseTrips: ManualPurchaseAndTripCoordinator
    private lateinit var closingExceptions: ManualClosingAndExceptionsCoordinator

    private lateinit var adminUser: UserAccountEntity
    private lateinit var ownerUser: UserAccountEntity
    private lateinit var supervisorUser: UserAccountEntity
    private lateinit var staff1: UserAccountEntity
    private lateinit var staff2: UserAccountEntity
    private lateinit var vehicle1: VehicleEntity
    private lateinit var vehicle2: VehicleEntity
    private lateinit var oxygenProd: ProductEntity
    private lateinit var nitrogenProd: ProductEntity
    private lateinit var allActiveProducts: List<ProductEntity>

    private val testDate = "2026-12-17"

    @Before
    fun setUp() = runBlocking {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, ConcordDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = InventoryRepository(db)
        repository.initializeDatabase()
        purchaseTrips = ManualPurchaseAndTripCoordinator(db)
        closingExceptions = ManualClosingAndExceptionsCoordinator(db)

        val users = db.userDao().getAllUsersOnce()
        adminUser = users.first { it.role == UserRole.ADMIN }
        ownerUser = users.firstOrNull { it.role == UserRole.OWNER_VIEW } ?: run {
            val id = db.userDao().insert(
                UserAccountEntity(username = "owner_ro", displayName = "Owner View", role = UserRole.OWNER_VIEW, pin = "8888")
            )
            db.userDao().getUserById(id)!!
        }
        supervisorUser = users.firstOrNull { it.role == UserRole.SUPERVISOR } ?: run {
            val id = db.userDao().insert(
                UserAccountEntity(username = "sup_ro", displayName = "Supervisor", role = UserRole.SUPERVISOR, pin = "7777")
            )
            db.userDao().getUserById(id)!!
        }
        val staffs = users.filter { it.role == UserRole.STAFF && it.isActive }
        staff1 = staffs[0]
        staff2 = staffs[1]
        val vehicles = db.vehicleDao().getAllVehiclesOnce()
        vehicle1 = vehicles.first { it.staffUserId == staff1.id }
        vehicle2 = vehicles.first { it.staffUserId == staff2.id }

        allActiveProducts = db.productDao().getAllProductsOnce().filter { it.isActive }
        oxygenProd = allActiveProducts.firstOrNull { it.name.contains("Oxygen", ignoreCase = true) } ?: allActiveProducts[0]
        nitrogenProd = allActiveProducts.firstOrNull { it.name.contains("Nitrogen", ignoreCase = true) && it.id != oxygenProd.id }
            ?: allActiveProducts.first { it.id != oxygenProd.id }
    }

    @After
    fun tearDown() {
        db.close()
    }

    private suspend fun seedManualOpening(
        storeFull: Int = 100,
        storeEmpty: Int = 20,
        vehFull: Int = 10,
        vehEmpty: Int = 5,
        product: ProductEntity = oxygenProd,
        vehicle: VehicleEntity = vehicle1,
        staff: UserAccountEntity = staff1
    ) {
        db.openingStockDao().upsert(
            OpeningStockEntity(
                scope = StockCalculator.SCOPE_STORE,
                vehicleId = 0L,
                productId = product.id,
                openingFull = storeFull,
                openingEmpty = storeEmpty,
                operatingMode = StockCalculator.LEDGER_MODE_MANUAL
            )
        )
        db.openingStockDao().upsert(
            OpeningStockEntity(
                scope = StockCalculator.SCOPE_VEHICLE,
                vehicleId = vehicle.id,
                productId = product.id,
                openingFull = vehFull,
                openingEmpty = vehEmpty,
                operatingMode = StockCalculator.LEDGER_MODE_MANUAL
            )
        )
    }

    private suspend fun storeBal(productId: Long): Pair<Int, Int> {
        val openings = db.openingStockDao().getOpeningsByModeOnce(StockCalculator.LEDGER_MODE_MANUAL)
        val txs = db.transactionDao().getTransactionsByModeOnce(StockCalculator.LEDGER_MODE_MANUAL)
        return StockCalculator.currentStoreBalance(productId, openings, txs)
    }

    private suspend fun vehBal(vehicleId: Long, productId: Long): Pair<Int, Int> {
        val openings = db.openingStockDao().getOpeningsByModeOnce(StockCalculator.LEDGER_MODE_MANUAL)
        val txs = db.transactionDao().getTransactionsByModeOnce(StockCalculator.LEDGER_MODE_MANUAL)
        return StockCalculator.currentVehicleBalance(vehicleId, productId, openings, txs)
    }

    // -------------------------------------------------------------------------
    // TEST 1: Sequential Manual Trips + Staff Self-Service + Admin Edit Audit + Product Customization
    // -------------------------------------------------------------------------
    @Test
    fun test1_manualTrips_sequentialUnlimited_balancesAndAdminEditAuditAndCustomization() = runBlocking {
        seedManualOpening(storeFull = 100, storeEmpty = 20, vehFull = 10, vehEmpty = 5, product = oxygenProd)

        assertEquals(1, purchaseTrips.getNextTripNumber(testDate, staff1.id, vehicle1.id))

        // Trip 1 recorded by Staff on own assigned vehicle: 2 Empties unloaded, 4 Full loaded
        val trip1 = purchaseTrips.createManualTrip(
            actor = staff1,
            input = ManualTripInput(
                tripKey = "TRP_TEST_1",
                businessDate = testDate,
                staffId = staff1.id,
                vehicleId = vehicle1.id,
                lines = listOf(ManualTripLineInput(productId = oxygenProd.id, fullLoadedQty = 4, emptyReturnedQty = 2)),
                remarks = "First trip"
            )
        )
        assertTrue("Trip 1 should succeed: $trip1", trip1 is OperationResult.Success)
        assertEquals(2, purchaseTrips.getNextTripNumber(testDate, staff1.id, vehicle1.id))

        // Trip 2 recorded by Staff: 1 Empty unloaded, 3 Full loaded
        val trip2 = purchaseTrips.createManualTrip(
            actor = staff1,
            input = ManualTripInput(
                tripKey = "TRP_TEST_2",
                businessDate = testDate,
                staffId = staff1.id,
                vehicleId = vehicle1.id,
                lines = listOf(ManualTripLineInput(productId = oxygenProd.id, fullLoadedQty = 3, emptyReturnedQty = 1)),
                remarks = "Second trip"
            )
        )
        assertTrue("Trip 2 should succeed: $trip2", trip2 is OperationResult.Success)
        assertEquals(3, purchaseTrips.getNextTripNumber(testDate, staff1.id, vehicle1.id))

        // Verify exact totals:
        // Store Full = Opening(100) - 7 = 93
        // Store Empty = Opening(20) + 3 = 23
        // Vehicle Full = Opening(10) + 7 = 17
        // Vehicle Empty = Opening(5) - 3 = 2
        assertEquals(93 to 23, storeBal(oxygenProd.id))
        assertEquals(17 to 2, vehBal(vehicle1.id, oxygenProd.id))

        val savedTrips = db.manualOperationsDao().getActiveTripsOnce().sortedBy { it.tripNumber }
        assertEquals(listOf(1, 2), savedTrips.map { it.tripNumber })
        assertEquals(listOf("SAVED", "SAVED"), savedTrips.map { it.saveStatus })

        // Staff CANNOT create trip on another Staff's vehicle
        val crossVehBlock = purchaseTrips.createManualTrip(
            actor = staff1,
            input = ManualTripInput(
                businessDate = testDate,
                staffId = staff1.id,
                vehicleId = vehicle2.id,
                lines = listOf(ManualTripLineInput(productId = oxygenProd.id, fullLoadedQty = 1, emptyReturnedQty = 0))
            )
        )
        assertTrue(crossVehBlock is OperationResult.ValidationError)

        // Admin Edit Trip 2: update Full Loaded from 3 -> 5 (requires audit reason, no double-counting)
        val editRes = purchaseTrips.updateManualTrip(
            actor = adminUser,
            tripId = savedTrips[1].id,
            updatedLines = listOf(ManualTripLineInput(productId = oxygenProd.id, fullLoadedQty = 5, emptyReturnedQty = 1)),
            newRemarks = "Loaded 2 extra cylinders",
            correctionReason = "Gate slip revision"
        )
        assertTrue("Admin edit should succeed: $editRes", editRes is OperationResult.Success)
        assertEquals(91 to 23, storeBal(oxygenProd.id))
        assertEquals(19 to 2, vehBal(vehicle1.id, oxygenProd.id))
        val updatedTrip2 = db.manualOperationsDao().getTripById(savedTrips[1].id)!!
        assertEquals("EDITED", updatedTrip2.saveStatus)
        assertEquals(1, updatedTrip2.editCount)

        // Admin product customization: disable nitrogenProd in Manual Trips -> Staff blocked from selecting it
        assertTrue(purchaseTrips.setProductEnabledInManualTrips(adminUser, nitrogenProd.id, false) is OperationResult.Success)
        assertFalse(db.productDao().getProductById(nitrogenProd.id)!!.enabledInManualTrips)
        val disabledBlock = purchaseTrips.createManualTrip(
            actor = staff1,
            input = ManualTripInput(
                businessDate = testDate,
                staffId = staff1.id,
                vehicleId = vehicle1.id,
                lines = listOf(ManualTripLineInput(productId = nitrogenProd.id, fullLoadedQty = 0, emptyReturnedQty = 1))
            )
        )
        assertTrue(disabledBlock is OperationResult.ValidationError)
        // Re-enable for clean state
        assertTrue(purchaseTrips.setProductEnabledInManualTrips(adminUser, nitrogenProd.id, true) is OperationResult.Success)
    }

    // -------------------------------------------------------------------------
    // TEST 2: Simplified Night Closing (Full Sold ONLY + Auto Carry-Forward)
    // -------------------------------------------------------------------------
    @Test
    fun test2_simplifiedNightClosing_fullSoldOnly_andAutoCarryForward() = runBlocking {
        seedManualOpening(storeFull = 100, storeEmpty = 20, vehFull = 10, vehEmpty = 5, product = oxygenProd)

        // Load 7 Full across trips -> Vehicle Full becomes 17
        assertTrue(
            purchaseTrips.createManualTrip(
                actor = staff1,
                input = ManualTripInput(
                    businessDate = testDate,
                    staffId = staff1.id,
                    vehicleId = vehicle1.id,
                    lines = listOf(ManualTripLineInput(productId = oxygenProd.id, fullLoadedQty = 7, emptyReturnedQty = 0))
                )
            ) is OperationResult.Success
        )

        val rowsBeforeClose = closingExceptions.computeSimplifiedClosingRows(testDate, staff1.id, vehicle1.id)
        val oxBefore = rowsBeforeClose.first { it.productId == oxygenProd.id }
        assertEquals(10, oxBefore.openingFull)
        assertEquals(5, oxBefore.openingEmpty)
        assertEquals(7, oxBefore.todayFullLoaded)
        assertEquals(17, oxBefore.currentRemainingFull)

        // Full Sold = 12 -> Remaining Full = 10 + 7 - 12 = 5
        val closeRes = closingExceptions.saveSimplifiedNightSalesClosing(
            actor = adminUser,
            businessDate = testDate,
            staffId = staff1.id,
            vehicleId = vehicle1.id,
            fullSoldLines = listOf(SimplifiedNightClosingLineInput(productId = oxygenProd.id, fullSoldQty = 12)),
            remarks = "Day closing complete",
            closingKey = "NCLS_TEST_1"
        )
        assertTrue("Night closing should succeed: $closeRes", closeRes is OperationResult.Success)
        assertEquals(5 to 5, vehBal(vehicle1.id, oxygenProd.id))

        // Verify automatic next-day Opening Snapshot carry-forward
        val nextDaySnapshots = db.manualOperationsDao().getOpeningSnapshotsForStaffDate("2026-12-18", staff1.id, vehicle1.id)
        val nextOxSnap = nextDaySnapshots.firstOrNull { it.productId == oxygenProd.id }
        assertNotNull(nextOxSnap)
        assertEquals(5, nextOxSnap!!.openingFull)
        assertEquals(5, nextOxSnap.openingEmpty)
        assertTrue(nextOxSnap.isAutoCarriedForward)
    }

    // -------------------------------------------------------------------------
    // TEST 3: 2-Step Customer Cylinder Replacement (Complaint Management)
    // -------------------------------------------------------------------------
    @Test
    fun test3_twoStepComplaintReplacement_vehicleComplaintStockThenAdminStoreApproval() = runBlocking {
        seedManualOpening(storeFull = 100, storeEmpty = 20, vehFull = 10, vehEmpty = 5, product = oxygenProd)

        // Step 1: Staff records Complaint Return of 1 defective cylinder (Gas Leakage)
        val step1 = closingExceptions.recordStaffComplaintReturn(
            actor = staff1,
            businessDate = testDate,
            staffId = staff1.id,
            vehicleId = vehicle1.id,
            customerName = "Al Futtaim Workshop",
            productId = oxygenProd.id,
            complaintQty = 1,
            complaintReason = "Gas Leakage",
            remarks = "Valve leak reported by customer",
            complaintKey = "CMP_TEST_1"
        )
        assertTrue("Step 1 complaint should succeed: $step1", step1 is OperationResult.Success)

        val vehComplaint = db.manualOperationsDao().getVehicleComplaintRow(vehicle1.id, oxygenProd.id)
        assertNotNull(vehComplaint)
        assertEquals(1, vehComplaint!!.quantity)
        // Store Full & Normal Empty & Vehicle Normal Empty must remain completely untouched!
        assertEquals(100 to 20, storeBal(oxygenProd.id))
        assertEquals(10 to 5, vehBal(vehicle1.id, oxygenProd.id))

        val savedComplaint = db.manualOperationsDao().getActiveComplaintsOnce().single()
        assertEquals("PENDING_STORE_REPLACEMENT", savedComplaint.fulfillmentStatus)
        assertFalse(savedComplaint.receivedAtStore)

        // Step 2: Staff is BLOCKED from approving Store replacement; Admin approves it
        val staffAttempt = closingExceptions.approveStoreComplaintReplacement(staff1, savedComplaint.id)
        assertTrue(staffAttempt is OperationResult.ValidationError)

        val step2 = closingExceptions.approveStoreComplaintReplacement(
            actor = adminUser,
            complaintId = savedComplaint.id,
            approvalRemarks = "Replaced from Main Store Full"
        )
        assertTrue("Step 2 approval should succeed: $step2", step2 is OperationResult.Success)

        // Store Full reduced by 1 (99), Normal Store Empty STILL 20!
        assertEquals(99 to 20, storeBal(oxygenProd.id))
        // Vehicle Complaint Stock becomes 0, Store Complaint Stock becomes 1
        assertEquals(0, db.manualOperationsDao().getVehicleComplaintRow(vehicle1.id, oxygenProd.id)!!.quantity)
        assertEquals(1, db.manualOperationsDao().getQuarantineRow("COMPLAINT", oxygenProd.id)!!.quantity)
    }

    // -------------------------------------------------------------------------
    // TEST 4: Cross-Category Full-to-Empty Exchange + Allowed Rule Enforcement
    // -------------------------------------------------------------------------
    @Test
    fun test4_crossCategoryExchange_updatesFullOutAndOtherEmptyIn_enforcesAllowedRules() = runBlocking {
        seedManualOpening(storeFull = 100, storeEmpty = 20, vehFull = 10, vehEmpty = 5, product = oxygenProd)
        seedManualOpening(storeFull = 50, storeEmpty = 10, vehFull = 4, vehEmpty = 2, product = nitrogenProd)

        // Admin configures Oxygen (Full) <-> Nitrogen (Empty) as an allowed rule
        assertTrue(
            closingExceptions.saveAllowedExchangeCombo(
                actor = adminUser,
                fullProductId = oxygenProd.id,
                emptyProductId = nitrogenProd.id,
                isEnabled = true
            ) is OperationResult.Success
        )

        // Unconfigured reverse direction for Staff is blocked once rules exist
        val unconfigured = closingExceptions.createCrossCategoryExchange(
            actor = staff1,
            businessDate = testDate,
            staffId = staff1.id,
            vehicleId = vehicle1.id,
            customerName = "Emirates Steel",
            fullProductGivenId = nitrogenProd.id,
            fullGivenQty = 1,
            emptyProductReceivedId = oxygenProd.id,
            emptyReceivedQty = 1,
            exchangeKey = "EX_UNCONF"
        )
        assertTrue(unconfigured is OperationResult.ValidationError)

        // Staff records Oxygen Full Given (1) & Nitrogen Empty Received (1)
        val ok = closingExceptions.createCrossCategoryExchange(
            actor = staff1,
            businessDate = testDate,
            staffId = staff1.id,
            vehicleId = vehicle1.id,
            customerName = "Emirates Steel",
            fullProductGivenId = oxygenProd.id,
            fullGivenQty = 1,
            emptyProductReceivedId = nitrogenProd.id,
            emptyReceivedQty = 1,
            remarks = "Approved swap",
            exchangeKey = "EX_TEST_1"
        )
        assertTrue("Cross-category exchange should succeed: $ok", ok is OperationResult.Success)

        // Oxygen Full drops 10 -> 9 (Empty unchanged at 5)
        // Nitrogen Empty rises 2 -> 3 (Full unchanged at 4)
        assertEquals(9 to 5, vehBal(vehicle1.id, oxygenProd.id))
        assertEquals(4 to 3, vehBal(vehicle1.id, nitrogenProd.id))

        // Negative stock blocked
        val negAttempt = closingExceptions.createCrossCategoryExchange(
            actor = staff1,
            businessDate = testDate,
            staffId = staff1.id,
            vehicleId = vehicle1.id,
            customerName = "Emirates Steel",
            fullProductGivenId = oxygenProd.id,
            fullGivenQty = 50,
            emptyProductReceivedId = nitrogenProd.id,
            emptyReceivedQty = 50,
            exchangeKey = "EX_NEG"
        )
        assertTrue(negAttempt is OperationResult.ValidationError)
    }

    // -------------------------------------------------------------------------
    // TEST 5: Duplicate Submission Protection + Old Empty Collection Flow + RBAC + Reports
    // -------------------------------------------------------------------------
    @Test
    fun test5_duplicateProtection_oldEmptyFlow_rbacAndReports() = runBlocking {
        seedManualOpening(storeFull = 100, storeEmpty = 20, vehFull = 10, vehEmpty = 5, product = oxygenProd)

        // Duplicate Trip Key blocked
        val tInput = ManualTripInput(
            tripKey = "DUP_TRP",
            businessDate = testDate,
            staffId = staff1.id,
            vehicleId = vehicle1.id,
            lines = listOf(ManualTripLineInput(productId = oxygenProd.id, fullLoadedQty = 2, emptyReturnedQty = 0))
        )
        assertTrue(purchaseTrips.createManualTrip(staff1, tInput) is OperationResult.Success)
        assertTrue(purchaseTrips.createManualTrip(staff1, tInput) is OperationResult.ValidationError)

        // Old Empty Collection: Staff collects 3 empties -> Vehicle Empty +3 (8), Store Empty STILL 20!
        val oecRes = closingExceptions.recordManualOldEmptyCollection(
            actor = staff1,
            businessDate = testDate,
            staffId = staff1.id,
            vehicleId = vehicle1.id,
            productId = oxygenProd.id,
            quantity = 3,
            customerName = "Old Yard",
            collectionKey = "OEC_DUP"
        )
        assertTrue(oecRes is OperationResult.Success)
        assertEquals(12 to 8, vehBal(vehicle1.id, oxygenProd.id))
        assertEquals(98 to 20, storeBal(oxygenProd.id))
        // Duplicate Old Empty key blocked
        assertTrue(
            closingExceptions.recordManualOldEmptyCollection(
                actor = staff1,
                businessDate = testDate,
                staffId = staff1.id,
                vehicleId = vehicle1.id,
                productId = oxygenProd.id,
                quantity = 3,
                collectionKey = "OEC_DUP"
            ) is OperationResult.ValidationError
        )

        // Unload those 3 empties in Trip 2 -> Vehicle Empty 8 -> 5, Store Empty 20 -> 23 (zero double-counting!)
        assertTrue(
            purchaseTrips.createManualTrip(
                actor = staff1,
                input = ManualTripInput(
                    tripKey = "UNLOAD_OEC",
                    businessDate = testDate,
                    staffId = staff1.id,
                    vehicleId = vehicle1.id,
                    lines = listOf(ManualTripLineInput(productId = oxygenProd.id, fullLoadedQty = 0, emptyReturnedQty = 3))
                )
            ) is OperationResult.Success
        )
        assertEquals(12 to 5, vehBal(vehicle1.id, oxygenProd.id))
        assertEquals(98 to 23, storeBal(oxygenProd.id))

        // Duplicate Complaint & Duplicate Approval blocked
        assertTrue(
            closingExceptions.recordStaffComplaintReturn(
                staff1, testDate, staff1.id, vehicle1.id, "Cust A", oxygenProd.id, 1, "No Gas", complaintKey = "CMP_DUP"
            ) is OperationResult.Success
        )
        assertTrue(
            closingExceptions.recordStaffComplaintReturn(
                staff1, testDate, staff1.id, vehicle1.id, "Cust A", oxygenProd.id, 1, "No Gas", complaintKey = "CMP_DUP"
            ) is OperationResult.ValidationError
        )
        val cmpId = db.manualOperationsDao().getActiveComplaintsOnce().single().id
        assertTrue(closingExceptions.approveStoreComplaintReplacement(adminUser, cmpId) is OperationResult.Success)
        assertTrue(closingExceptions.approveStoreComplaintReplacement(adminUser, cmpId) is OperationResult.ValidationError)

        // Duplicate Night Closing blocked
        assertTrue(
            closingExceptions.saveSimplifiedNightSalesClosing(
                adminUser, testDate, staff1.id, vehicle1.id,
                listOf(SimplifiedNightClosingLineInput(oxygenProd.id, 4)), closingKey = "CLS_1"
            ) is OperationResult.Success
        )
        assertTrue(
            closingExceptions.saveSimplifiedNightSalesClosing(
                adminUser, testDate, staff1.id, vehicle1.id,
                listOf(SimplifiedNightClosingLineInput(oxygenProd.id, 1)), closingKey = "CLS_2"
            ) is OperationResult.ValidationError
        )

        // RBAC: Owner View & Supervisor are strictly Read-Only
        listOf(ownerUser, supervisorUser).forEach { readOnly ->
            assertTrue(purchaseTrips.createManualTrip(readOnly, tInput.copy(tripKey = "RO_${readOnly.id}")) is OperationResult.ValidationError)
            assertTrue(purchaseTrips.setProductEnabledInManualTrips(readOnly, oxygenProd.id, false) is OperationResult.ValidationError)
            assertTrue(
                closingExceptions.recordManualOldEmptyCollection(
                    readOnly, testDate, staff1.id, vehicle1.id, oxygenProd.id, 1, collectionKey = "RO_OEC_${readOnly.id}"
                ) is OperationResult.ValidationError
            )
            assertTrue(
                closingExceptions.saveSimplifiedNightSalesClosing(
                    readOnly, "2026-12-19", staff1.id, vehicle1.id, emptyList(), closingKey = "RO_CLS_${readOnly.id}"
                ) is OperationResult.ValidationError
            )
        }

        // Reports verification from real transactions
        val trips = db.manualOperationsDao().getActiveTripsOnce()
        val oecs = db.manualOperationsDao().getActiveOldEmptyCollectionsOnce()
        val cmps = db.manualOperationsDao().getActiveComplaintsOnce()
        val vehCmps = db.manualOperationsDao().getVehicleComplaintStockOnce()

        val staffTripReport = ManualReportTableBuilder.buildStaffTripReportTable(
            date = testDate, yearMonth = "2026-12", dailyMode = true,
            vehicleFilterId = vehicle1.id, actorName = adminUser.displayName,
            trips = trips
        )
        assertTrue(staffTripReport.rows.any { row -> row.any { it.contains("Trip 1") } })

        val emptyColReport = ManualReportTableBuilder.buildDailyEmptyCollectionReportTable(
            date = testDate, yearMonth = "2026-12", dailyMode = true,
            vehicleFilterId = vehicle1.id, actorName = adminUser.displayName,
            collections = oecs
        )
        assertEquals("3", emptyColReport.footerTotals!![7])

        val cmpPendingReport = ManualReportTableBuilder.buildComplaintPendingReportTable(
            date = testDate, actorName = adminUser.displayName,
            vehicleFilterId = vehicle1.id, vehicleComplaintStock = vehCmps, complaints = cmps
        )
        assertEquals("0", cmpPendingReport.footerTotals!![5])
    }

    // -------------------------------------------------------------------------
    // MIGRATION_35_36 Verification: Preserves Existing Data, Users, PINs & QR Serials
    // -------------------------------------------------------------------------
    @Test
    fun migration35To36_preservesExistingData_andAddsNewColumnsAndTables() = runBlocking {
        val dbName = "migration_35_to_36_test.db"
        context.deleteDatabase(dbName)
        val pre = Room.databaseBuilder(context, ConcordDatabase::class.java, dbName)
            .allowMainThreadQueries()
            .build()
        pre.ensureSeeded()
        val usersBefore = pre.userDao().getAllUsersOnce().size
        val prodsBefore = pre.productDao().getAllProductsOnce().size

        val raw = pre.openHelper.writableDatabase
        raw.execSQL("DROP TABLE IF EXISTS `manual_vehicle_complaint_stock`")
        raw.execSQL("DROP TABLE IF EXISTS `manual_allowed_exchange_combos`")
        raw.execSQL("DROP TABLE IF EXISTS `manual_old_empty_collections`")
        raw.execSQL("PRAGMA user_version = 35")
        pre.close()

        val upgraded = Room.databaseBuilder(context, ConcordDatabase::class.java, dbName)
            .addMigrations(ConcordDatabase.MIGRATION_35_36)
            .allowMainThreadQueries()
            .build()
        try {
            assertEquals(usersBefore, upgraded.userDao().getAllUsersOnce().size)
            val prods = upgraded.productDao().getAllProductsOnce()
            assertEquals(prodsBefore, prods.size)
            assertTrue(prods.all { it.enabledInManualTrips })
            // Verify new tables work seamlessly post-migration
            assertEquals(0, upgraded.manualOperationsDao().getVehicleComplaintStockOnce().size)
            assertEquals(0, upgraded.manualOperationsDao().getAllowedExchangeCombosOnce().size)
            assertEquals(0, upgraded.manualOperationsDao().getActiveOldEmptyCollectionsOnce().size)
        } finally {
            upgraded.close()
            context.deleteDatabase(dbName)
        }
    }

    // -------------------------------------------------------------------------
    // Compose UI Tests: Simplified Night Closing, Sequential Trips, Staff 5-Tab Screen
    // -------------------------------------------------------------------------
    @Test
    fun composeUi_simplifiedNightClosingAndTripsAndStaffManualScreen_renderAccurately() {
        var screenMode by mutableStateOf("CLOSING")
        val enabledOnlyProducts = allActiveProducts.take(3).mapIndexed { index, p ->
            p.copy(enabledInManualTrips = index < 2)
        }

        composeRule.setContent {
            ConcordGasTheme {
                when (screenMode) {
                    "CLOSING" -> {
                        VehicleNightClosingEntryTab(
                            salesDate = testDate,
                            onSalesDateChange = {},
                            staffList = listOf(staff1),
                            vehicles = listOf(vehicle1),
                            selectedStaffId = staff1.id,
                            onSelectStaff = {},
                            categories = emptyList(),
                            products = enabledOnlyProducts,
                            openings = emptyList(),
                            allTransactions = emptyList(),
                            returnSubmissions = emptyList(),
                            isBusy = false,
                            manualTrips = emptyList(),
                            onSaveSimplifiedNightClosing = { _, _, _, _, _, _ -> },
                            onSaveNightSalesAndClosing = { _, _, _, _, _, _, _ -> }
                        )
                    }
                    "TRIPS" -> {
                        ManualTripsPanel(
                            businessDate = testDate,
                            onDateChanged = {},
                            staffList = listOf(staff1),
                            vehicles = listOf(vehicle1),
                            activeProducts = enabledOnlyProducts,
                            trips = emptyList(),
                            tripItems = emptyList(),
                            isBusy = false,
                            isAdmin = true,
                            onCreateTrip = { _, _ -> },
                            onUpdateTrip = { _, _, _, _, _ -> },
                            onToggleProductManualTrip = { _, _ -> },
                            onDeleteTrip = { _, _ -> }
                        )
                    }
                    "STAFF" -> {
                        StaffManualOperationsScreen(
                            staffUser = staff1,
                            assignedVehicle = vehicle1,
                            initialDate = testDate,
                            products = enabledOnlyProducts,
                            myTrips = emptyList(),
                            myCollections = emptyList(),
                            myComplaints = emptyList(),
                            myExchanges = emptyList(),
                            myVehicleComplaintStock = emptyList(),
                            allowedExchangeCombos = emptyList(),
                            isBusy = false,
                            onCreateTrip = { _, _ -> },
                            onRecordOldEmptyCollection = { _, _, _, _, _, _, _, _ -> },
                            onRecordComplaintReturn = { _, _, _, _, _, _, _, _, _ -> },
                            onCreateCrossExchange = { _, _, _, _, _, _, _, _, _, _ -> },
                            onBack = {}
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()

        // 1. Simplified Night Sales Closing removes Morning/Afternoon/Evening shift badges & duplicate Empty Col. fields
        composeRule.onNodeWithTag("vehicle_night_closing_list")
            .performScrollToNode(hasTestTag("vnc_confirm_closing_btn"))
        composeRule.onNodeWithTag("vnc_confirm_closing_btn").assertIsDisplayed()
        composeRule.onNodeWithText("MORNING").assertDoesNotExist()
        composeRule.onNodeWithText("AFTERNOON").assertDoesNotExist()
        composeRule.onNodeWithText("EVENING").assertDoesNotExist()
        composeRule.onNodeWithText("Empty Col.").assertDoesNotExist()

        // 2. Sequential Manual Trips shows Next: Trip 1 & Admin Customize button, no Morning/Afternoon/Evening chips
        screenMode = "TRIPS"
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("manual_trip_next_badge").assertIsDisplayed()
        composeRule.onNodeWithText("Next: Trip 1").assertIsDisplayed()
        composeRule.onNodeWithTag("manual_trip_customize_products_btn").assertIsDisplayed()
        composeRule.onNodeWithText("MORNING").assertDoesNotExist()

        // 3. Staff Manual Operations 5-Tab Screen shows all 5 tabs & filters out disabled 3rd product
        screenMode = "STAFF"
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("staff_manual_tab_trips").assertIsDisplayed()
        composeRule.onNodeWithTag("staff_manual_tab_old_empty").assertIsDisplayed()
        composeRule.onNodeWithTag("staff_manual_tab_complaint").assertIsDisplayed()
        composeRule.onNodeWithTag("staff_manual_tab_exchange").assertIsDisplayed()
        composeRule.onNodeWithTag("staff_manual_tab_history").assertIsDisplayed()
        composeRule.onNodeWithText(enabledOnlyProducts[2].name).assertDoesNotExist()
        composeRule.onNodeWithTag("staff_manual_tab_complaint").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("staff_complaint_list")
            .performScrollToNode(hasTestTag("staff_complaint_save_btn"))
        composeRule.onNodeWithTag("staff_complaint_save_btn").assertIsDisplayed()
    }
}
