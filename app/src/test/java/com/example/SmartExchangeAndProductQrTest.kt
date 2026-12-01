package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.ConcordDatabase
import com.example.data.local.UserAccountEntity
import com.example.data.model.BatchScanStatus
import com.example.data.model.CylinderFillStatus
import com.example.data.model.CylinderLocationType
import com.example.data.model.OperationResult
import com.example.data.model.ProductCategory
import com.example.data.model.SmartExchangeCalculator
import com.example.data.model.SmartQrBatchWorkflow
import com.example.data.model.StaffFeaturePermission
import com.example.data.model.StockCalculator
import com.example.data.model.UserRole
import com.example.data.repository.InventoryRepository
import com.example.data.repository.SmartExchangeCoordinator
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Comprehensive verification suite for **C&A SMART EXCHANGE + Product-Based Multiple QR Scanning**
 * (Acceptance Requirements Section 11).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SmartExchangeAndProductQrTest {

    private lateinit var context: Context
    private lateinit var db: ConcordDatabase
    private lateinit var repository: InventoryRepository

    private val testDate = "2026-11-30"

    @Before
    fun setUp() = runTest {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, ConcordDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = InventoryRepository(db)
        repository.initializeDatabase()
    }

    @After
    fun tearDown() {
        db.close()
    }

    private suspend fun adminUser(): UserAccountEntity =
        db.userDao().getAllUsersOnce().first { it.role == UserRole.ADMIN }

    private suspend fun staffUser(): UserAccountEntity =
        db.userDao().getAllUsersOnce().first { it.role == UserRole.STAFF }

    private suspend fun ownerUser(): UserAccountEntity =
        db.userDao().getAllUsersOnce().firstOrNull { it.role == UserRole.OWNER_VIEW }
            ?: UserAccountEntity(
                id = 998L,
                username = "owner",
                displayName = "Owner View",
                pinHash = "hash",
                role = UserRole.OWNER_VIEW
            )

    private suspend fun supervisorUser(): UserAccountEntity =
        db.userDao().getAllUsersOnce().firstOrNull { it.role == UserRole.SUPERVISOR }
            ?: UserAccountEntity(
                id = 999L,
                username = "supervisor",
                displayName = "Supervisor View",
                pinHash = "hash",
                role = UserRole.SUPERVISOR
            )

    private suspend fun lpgProductId(): Long {
        val all = db.productDao().getAllProductsOnce().filter { it.isActive }
        return all.firstOrNull { it.category == ProductCategory.COOKING_GAS }?.id ?: all.first().id
    }

    private suspend fun industrialProductIds(): Pair<Long, Long> {
        val ind = db.productDao().getAllProductsOnce()
            .filter { it.isActive && it.category != ProductCategory.COOKING_GAS }
        assertTrue("Expected at least 2 industrial gas products", ind.size >= 2)
        return ind[0].id to ind[1].id
    }

    private suspend fun setStoreOpening(prodId: Long, full: Int, empty: Int, admin: UserAccountEntity) {
        val res = repository.setOpeningStockForDate(
            scope = StockCalculator.SCOPE_STORE,
            vehicleId = 0L,
            productId = prodId,
            date = testDate,
            desiredOpeningFull = full,
            desiredOpeningEmpty = empty,
            admin = admin
        )
        assertTrue("Opening stock setup failed: $res", res is OperationResult.Success)
    }

    private suspend fun setVehicleOpening(vehicleId: Long, prodId: Long, full: Int, empty: Int, admin: UserAccountEntity) {
        val res = repository.setOpeningStockForDate(
            scope = StockCalculator.SCOPE_VEHICLE,
            vehicleId = vehicleId,
            productId = prodId,
            date = testDate,
            desiredOpeningFull = full,
            desiredOpeningEmpty = empty,
            admin = admin
        )
        assertTrue("Vehicle opening stock setup failed: $res", res is OperationResult.Success)
    }

    private suspend fun seedCylinder(
        qrId: String,
        prodId: Long,
        company: String,
        fill: CylinderFillStatus,
        loc: CylinderLocationType,
        vehicleId: Long? = null,
        party: String = "",
        admin: UserAccountEntity
    ) {
        val res = repository.qrCoordinator.registerPermanentCylinder(
            actor = admin,
            rawQrCodeId = qrId,
            companyName = company,
            productId = prodId,
            initialFillStatus = fill,
            initialLocationType = loc,
            initialVehicleId = vehicleId,
            supplierOrCustomerName = party,
            businessDate = testDate
        )
        assertTrue("Seed cylinder $qrId failed: $res", res is OperationResult.Success)
    }

    private suspend fun storeStockFor(prodId: Long): Pair<Int, Int> {
        val rows = repository.observeStoreStock(testDate).first()
        val row = rows.first { it.product.id == prodId }
        return row.storeFullBalance to row.storeEmptyBalance
    }

    private suspend fun vehicleStockFor(vehicleId: Long, prodId: Long): Pair<Int, Int> {
        val rows = repository.observeVehicleStock(vehicleId, testDate).first()
        val row = rows.first { it.product.id == prodId }
        return row.fullBalance to row.emptyBalance
    }

    // -------------------------------------------------------------------------
    // 1. MANDATORY PRODUCT SELECTION & PRODUCT MISMATCH / STATUS / DUPLICATE
    // -------------------------------------------------------------------------

    @Test
    fun `mandatory product selection blocks scanning with empty selection and rejects mismatched products`() = runTest {
        val admin = adminUser()
        val lpgId = lpgProductId()
        val (oxyId, argonId) = industrialProductIds()

        seedCylinder("CAGAS-001001", lpgId, "CONCORD", CylinderFillStatus.FULL, CylinderLocationType.MAIN_STORE, admin = admin)
        seedCylinder("CAGAS-001002", oxyId, "CONCORD", CylinderFillStatus.FULL, CylinderLocationType.MAIN_STORE, admin = admin)
        seedCylinder("CAGAS-001003", argonId, "CONCORD", CylinderFillStatus.EMPTY, CylinderLocationType.CUSTOMER, party = "Apex Metal", admin = admin)

        // A. Empty product selection rejected across Smart Exchange Full, Empty, Pending Return, and Batch Scanner
        val noProdFull = repository.smartExchangeCoordinator.validateFullCylinderScan(
            rawQrCodeId = "CAGAS-001001",
            actor = admin,
            selectedProductIds = emptySet(),
            alreadyScannedFullQrIds = emptySet()
        )
        assertEquals(BatchScanStatus.INVALID, noProdFull.status)

        val noProdEmpty = repository.smartExchangeCoordinator.validateEmptyCylinderScan(
            rawQrCodeId = "CAGAS-001003",
            actor = admin,
            selectedProductIds = emptySet(),
            alreadyScannedEmptyQrIds = emptySet()
        )
        assertEquals(BatchScanStatus.INVALID, noProdEmpty.status)

        val noProdBatch = repository.qrSmartCoordinator.validateBatchScanItem(
            rawQrCodeId = "CAGAS-001001",
            workflow = SmartQrBatchWorkflow.CUSTOMER_CYLINDER_EXCHANGE,
            actor = admin,
            alreadyAcceptedQrIds = emptySet(),
            businessDate = testDate,
            allowedProductIds = emptySet()
        )
        assertEquals(BatchScanStatus.INVALID, noProdBatch.status)

        // B. Select ONLY LPG -> Scanning Oxygen QR must return PRODUCT_MISMATCH!
        val mismatchFull = repository.smartExchangeCoordinator.validateFullCylinderScan(
            rawQrCodeId = "CAGAS-001002",
            actor = admin,
            selectedProductIds = setOf(lpgId),
            alreadyScannedFullQrIds = emptySet()
        )
        assertEquals(BatchScanStatus.PRODUCT_MISMATCH, mismatchFull.status)

        val mismatchBatch = repository.qrSmartCoordinator.validateBatchScanItem(
            rawQrCodeId = "CAGAS-001002",
            workflow = SmartQrBatchWorkflow.CUSTOMER_CYLINDER_EXCHANGE,
            actor = admin,
            alreadyAcceptedQrIds = emptySet(),
            businessDate = testDate,
            allowedProductIds = setOf(lpgId)
        )
        assertEquals(BatchScanStatus.PRODUCT_MISMATCH, mismatchBatch.status)

        // C. Wrong Full/Empty status rejected
        val emptyInFullScanner = repository.smartExchangeCoordinator.validateFullCylinderScan(
            rawQrCodeId = "CAGAS-001003",
            actor = admin,
            selectedProductIds = setOf(argonId),
            alreadyScannedFullQrIds = emptySet()
        )
        assertEquals(BatchScanStatus.INVALID, emptyInFullScanner.status)

        val fullInEmptyScanner = repository.smartExchangeCoordinator.validateEmptyCylinderScan(
            rawQrCodeId = "CAGAS-001001",
            actor = admin,
            selectedProductIds = setOf(lpgId),
            alreadyScannedEmptyQrIds = emptySet()
        )
        assertEquals(BatchScanStatus.INVALID, fullInEmptyScanner.status)

        // D. Duplicate QR rejected
        val dupFull = repository.smartExchangeCoordinator.validateFullCylinderScan(
            rawQrCodeId = "CAGAS-001001",
            actor = admin,
            selectedProductIds = setOf(lpgId),
            alreadyScannedFullQrIds = setOf("CAGAS-001001")
        )
        assertEquals(BatchScanStatus.DUPLICATE, dupFull.status)

        val dupEmpty = repository.smartExchangeCoordinator.validateEmptyCylinderScan(
            rawQrCodeId = "CAGAS-001003",
            actor = admin,
            selectedProductIds = setOf(argonId),
            alreadyScannedEmptyQrIds = setOf("CAGAS-001003")
        )
        assertEquals(BatchScanStatus.DUPLICATE, dupEmpty.status)
    }

    // -------------------------------------------------------------------------
    // 2. MULTI-PRODUCT SMART EXCHANGE + AUTO PENDING + ATOMIC STOCK UPDATE
    // -------------------------------------------------------------------------

    @Test
    fun `smart exchange multi-product full delivery and empty return calculates exact pending and never counts pending as store stock`() = runTest {
        val admin = adminUser()
        val lpgId = lpgProductId()
        val (oxyId, argonId) = industrialProductIds()

        setStoreOpening(lpgId, full = 10, empty = 5, admin = admin)
        setStoreOpening(oxyId, full = 10, empty = 5, admin = admin)
        setStoreOpening(argonId, full = 10, empty = 5, admin = admin)

        // Seed 4 FULL cylinders (2 LPG + 1 Oxygen + 1 Argon) in Store
        seedCylinder("CAGAS-002001", lpgId, "CONCORD", CylinderFillStatus.FULL, CylinderLocationType.MAIN_STORE, admin = admin)
        seedCylinder("CAGAS-002002", lpgId, "CONCORD", CylinderFillStatus.FULL, CylinderLocationType.MAIN_STORE, admin = admin)
        seedCylinder("CAGAS-002003", oxyId, "CONCORD", CylinderFillStatus.FULL, CylinderLocationType.MAIN_STORE, admin = admin)
        seedCylinder("CAGAS-002004", argonId, "CONCORD", CylinderFillStatus.FULL, CylinderLocationType.MAIN_STORE, admin = admin)

        // Seed 3 EMPTY cylinders returned by customer (1 LPG + 1 Oxygen + 1 Argon) -> 1 LPG Empty Pending!
        seedCylinder("CAGAS-002101", lpgId, "CONCORD", CylinderFillStatus.EMPTY, CylinderLocationType.CUSTOMER, party = "Star Kitchen", admin = admin)
        seedCylinder("CAGAS-002102", oxyId, "CONCORD", CylinderFillStatus.EMPTY, CylinderLocationType.CUSTOMER, party = "Star Kitchen", admin = admin)
        seedCylinder("CAGAS-002103", argonId, "CONCORD", CylinderFillStatus.EMPTY, CylinderLocationType.CUSTOMER, party = "Star Kitchen", admin = admin)

        val selectedAll = setOf(lpgId, oxyId, argonId)
        val fullScans = listOf("CAGAS-002001", "CAGAS-002002", "CAGAS-002003", "CAGAS-002004").map { qr ->
            repository.smartExchangeCoordinator.validateFullCylinderScan(qr, admin, selectedAll, emptySet())
        }
        assertTrue(fullScans.all { it.status == BatchScanStatus.ACCEPTED })

        val emptyScans = listOf("CAGAS-002101", "CAGAS-002102", "CAGAS-002103").map { qr ->
            repository.smartExchangeCoordinator.validateEmptyCylinderScan(qr, admin, selectedAll, emptySet())
        }
        assertTrue(emptyScans.all { it.status == BatchScanStatus.ACCEPTED })

        // Verify Automatic Pending Calculation: 4 Full - 3 Empty = 1 Pending (LPG only!)
        val summary = SmartExchangeCalculator.computeSummary(fullScans, emptyScans)
        assertEquals(4, summary.fullDeliveredTotal)
        assertEquals(3, summary.emptyReturnedTotal)
        assertEquals(1, summary.emptyPendingTotal)
        assertFalse(summary.hasExcessEmptyError)
        assertEquals(1, summary.productLines.first { it.productId == lpgId }.emptyPendingQty)
        assertEquals(0, summary.productLines.first { it.productId == oxyId }.emptyPendingQty)
        assertEquals(0, summary.productLines.first { it.productId == argonId }.emptyPendingQty)

        // Must require Add Pending confirmation when pending > 0
        val blockedWithoutAddPending = repository.smartExchangeCoordinator.commitSmartExchangeAtomic(
            actor = admin,
            customerName = "Star Kitchen",
            customerPhone = "9876543210",
            selectedFullProductIds = selectedAll,
            selectedEmptyProductIds = selectedAll,
            fullQrCodeIds = listOf("CAGAS-002001", "CAGAS-002002", "CAGAS-002003", "CAGAS-002004"),
            emptyQrCodeIds = listOf("CAGAS-002101", "CAGAS-002102", "CAGAS-002103"),
            addPendingConfirmed = false,
            sourceVehicleId = null,
            businessDate = testDate
        )
        assertTrue("Expected ValidationError before Add Pending", blockedWithoutAddPending is OperationResult.ValidationError)

        // Stock must remain completely untouched before successful save!
        assertEquals(10 to 5, storeStockFor(lpgId))

        // Commit atomically WITH Add Pending confirmed
        val saved = repository.smartExchangeCoordinator.commitSmartExchangeAtomic(
            actor = admin,
            customerName = "Star Kitchen",
            customerPhone = "9876543210",
            selectedFullProductIds = selectedAll,
            selectedEmptyProductIds = selectedAll,
            fullQrCodeIds = listOf("CAGAS-002001", "CAGAS-002002", "CAGAS-002003", "CAGAS-002004"),
            emptyQrCodeIds = listOf("CAGAS-002101", "CAGAS-002102", "CAGAS-002103"),
            addPendingConfirmed = true,
            sourceVehicleId = null,
            businessDate = testDate
        )
        assertTrue("Smart Exchange save failed: $saved", saved is OperationResult.Success)

        // Verify Store Stock:
        // LPG: Full 10 - 2 = 8; Empty 5 + 1 returned = 6 (Pending 1 is NOT counted as available Store Stock!)
        assertEquals(8 to 6, storeStockFor(lpgId))
        // Oxygen: Full 10 - 1 = 9; Empty 5 + 1 = 6
        assertEquals(9 to 6, storeStockFor(oxyId))
        // Argon: Full 10 - 1 = 9; Empty 5 + 1 = 6
        assertEquals(9 to 6, storeStockFor(argonId))

        // Verify ONLY 1 Customer Empty Pending record created (for LPG, NOT for Oxygen/Argon which had 0 pending!)
        val pendingRecords = db.qrSmartDao().getAllCustomerEmptyPendingOnce()
        assertEquals(1, pendingRecords.size)
        val rec = pendingRecords.first()
        assertEquals("Star Kitchen", rec.customerName)
        assertEquals("9876543210", rec.customerPhone)
        assertEquals(lpgId, rec.productId)
        assertEquals(2, rec.fullDeliveredQty)
        assertEquals(1, rec.emptyReceivedQty)
        assertEquals(1, rec.emptyPendingQty)
        assertEquals("PARTIAL", rec.status)
        assertTrue(rec.exchangeBatchCode.startsWith("SMX-"))
    }

    // -------------------------------------------------------------------------
    // 3. NEGATIVE PENDING BLOCK & ZERO-PENDING NO UNNECESSARY RECORD
    // -------------------------------------------------------------------------

    @Test
    fun `negative pending is strictly rejected and equal exchange creates zero pending records`() = runTest {
        val admin = adminUser()
        val lpgId = lpgProductId()
        setStoreOpening(lpgId, full = 10, empty = 5, admin = admin)

        seedCylinder("CAGAS-003001", lpgId, "CONCORD", CylinderFillStatus.FULL, CylinderLocationType.MAIN_STORE, admin = admin)
        seedCylinder("CAGAS-003101", lpgId, "CONCORD", CylinderFillStatus.EMPTY, CylinderLocationType.CUSTOMER, party = "Delta Hotel", admin = admin)
        seedCylinder("CAGAS-003102", lpgId, "CONCORD", CylinderFillStatus.EMPTY, CylinderLocationType.CUSTOMER, party = "Delta Hotel", admin = admin)

        // 1 Full vs 2 Empty -> Excess Empty Error (Negative pending prohibited!)
        val excessRes = repository.smartExchangeCoordinator.commitSmartExchangeAtomic(
            actor = admin,
            customerName = "Delta Hotel",
            customerPhone = "9000011111",
            selectedFullProductIds = setOf(lpgId),
            selectedEmptyProductIds = setOf(lpgId),
            fullQrCodeIds = listOf("CAGAS-003001"),
            emptyQrCodeIds = listOf("CAGAS-003101", "CAGAS-003102"),
            addPendingConfirmed = true,
            sourceVehicleId = null,
            businessDate = testDate
        )
        assertTrue("Expected negative pending rejection, got $excessRes", excessRes is OperationResult.ValidationError)
        assertEquals(10 to 5, storeStockFor(lpgId)) // Atomic rollback / no change

        // 1 Full vs 1 Empty -> Exact balance -> Succeeds without Add Pending and creates ZERO pending records
        val exactRes = repository.smartExchangeCoordinator.commitSmartExchangeAtomic(
            actor = admin,
            customerName = "Delta Hotel",
            customerPhone = "9000011111",
            selectedFullProductIds = setOf(lpgId),
            selectedEmptyProductIds = setOf(lpgId),
            fullQrCodeIds = listOf("CAGAS-003001"),
            emptyQrCodeIds = listOf("CAGAS-003101"),
            addPendingConfirmed = false,
            sourceVehicleId = null,
            businessDate = testDate
        )
        assertTrue("Expected balanced exchange success: $exactRes", exactRes is OperationResult.Success)
        assertEquals(9 to 6, storeStockFor(lpgId))
        assertTrue("No pending record should be created when pending == 0", db.qrSmartDao().getAllCustomerEmptyPendingOnce().isEmpty())
    }

    // -------------------------------------------------------------------------
    // 4. FUTURE PENDING EMPTY RETURN: MANUAL SEARCH, QR AUTO-ID, PARTIAL RETURN
    // -------------------------------------------------------------------------

    @Test
    fun `future pending empty return supports manual search, QR auto-identification, partial returns, and stock update only on save`() = runTest {
        val admin = adminUser()
        val lpgId = lpgProductId()
        setStoreOpening(lpgId, full = 10, empty = 4, admin = admin)

        // Deliver 2 Full LPG with 0 Empty Returned -> Pending = 2
        seedCylinder("CAGAS-004001", lpgId, "CONCORD", CylinderFillStatus.FULL, CylinderLocationType.MAIN_STORE, admin = admin)
        seedCylinder("CAGAS-004002", lpgId, "CONCORD", CylinderFillStatus.FULL, CylinderLocationType.MAIN_STORE, admin = admin)

        val saveEx = repository.smartExchangeCoordinator.commitSmartExchangeAtomic(
            actor = admin,
            customerName = "Royal Bakery",
            customerPhone = "9123456789",
            selectedFullProductIds = setOf(lpgId),
            selectedEmptyProductIds = emptySet(),
            fullQrCodeIds = listOf("CAGAS-004001", "CAGAS-004002"),
            emptyQrCodeIds = emptyList(),
            addPendingConfirmed = true,
            sourceVehicleId = null,
            businessDate = testDate
        )
        assertTrue("Initial Smart Exchange failed: $saveEx", saveEx is OperationResult.Success)
        assertEquals(8 to 4, storeStockFor(lpgId)) // 2 Pending NOT added to Empty stock

        val allPending = db.qrSmartDao().getAllCustomerEmptyPendingOnce()
        assertEquals(1, allPending.size)
        val pendingRec = allPending.first()
        assertEquals(2, pendingRec.emptyPendingQty)

        // A. Manual Search by Name, Mobile, Product, Brand, Pending Transaction ID
        assertEquals(1, SmartExchangeCoordinator.searchPendingRecords(allPending, "Royal Bakery").size)
        assertEquals(1, SmartExchangeCoordinator.searchPendingRecords(allPending, "9123456789").size)
        assertEquals(1, SmartExchangeCoordinator.searchPendingRecords(allPending, pendingRec.productName).size)
        assertEquals(1, SmartExchangeCoordinator.searchPendingRecords(allPending, "CONCORD").size)
        assertEquals(1, SmartExchangeCoordinator.searchPendingRecords(allPending, pendingRec.exchangeBatchCode).size)

        // Customer uses the 2 delivered cylinders; now they are EMPTY at customer premises
        val cyl1 = db.qrCylinderDao().getByQrCodeId("CAGAS-004001")!!
        val cyl2 = db.qrCylinderDao().getByQrCodeId("CAGAS-004002")!!
        db.qrCylinderDao().update(cyl1.copy(fillStatus = CylinderFillStatus.EMPTY))
        db.qrCylinderDao().update(cyl2.copy(fillStatus = CylinderFillStatus.EMPTY))

        // B. QR Scanner Auto-Identification (WITHOUT selecting pending record manually!)
        val scan1 = repository.smartExchangeCoordinator.identifyAndValidatePendingReturnQr(
            rawQrCodeId = "CAGAS-004001",
            actor = admin,
            selectedProductIds = setOf(lpgId),
            alreadyScannedItems = emptyList(),
            selectedPendingRecordId = null,
            businessDate = testDate
        )
        assertEquals(BatchScanStatus.ACCEPTED, scan1.status)
        assertTrue(scan1.matchedAutomaticallyByQr)
        assertEquals("Royal Bakery", scan1.customerName)
        assertEquals("9123456789", scan1.customerPhone)
        assertEquals(pendingRec.id, scan1.pendingRecordId)
        assertEquals(2, scan1.originalPendingQty)
        assertEquals(1, scan1.remainingPendingAfterScan)

        // Duplicate scan in same return batch rejected
        val dupScan1 = repository.smartExchangeCoordinator.identifyAndValidatePendingReturnQr(
            rawQrCodeId = "CAGAS-004001",
            actor = admin,
            selectedProductIds = setOf(lpgId),
            alreadyScannedItems = listOf(scan1),
            selectedPendingRecordId = null,
            businessDate = testDate
        )
        assertEquals(BatchScanStatus.DUPLICATE, dupScan1.status)

        // Store Empty stock MUST NOT increase before SAVE ENTRY!
        assertEquals(8 to 4, storeStockFor(lpgId))

        // C. PARTIAL RETURN SAVE #1 (1 of 2 returned -> Remaining 1, status PARTIAL)
        val savePartial1 = repository.smartExchangeCoordinator.commitPendingEmptyReturnBatchAtomic(
            actor = admin,
            selectedProductIds = setOf(lpgId),
            acceptedItems = listOf(scan1),
            sourceVehicleId = null,
            businessDate = testDate
        )
        assertTrue("Partial return 1 failed: $savePartial1", savePartial1 is OperationResult.Success)
        assertEquals(8 to 5, storeStockFor(lpgId)) // Empty stock increased by +1 ONLY after save!

        val afterPartial1 = db.qrSmartDao().getCustomerEmptyPendingById(pendingRec.id)!!
        assertEquals(1, afterPartial1.emptyReceivedQty)
        assertEquals(1, afterPartial1.emptyPendingQty)
        assertEquals("PARTIAL", afterPartial1.status)

        // D. FINAL RETURN SAVE #2 (2nd cylinder returned -> Remaining 0, status CLEARED)
        val scan2 = repository.smartExchangeCoordinator.identifyAndValidatePendingReturnQr(
            rawQrCodeId = "CAGAS-004002",
            actor = admin,
            selectedProductIds = setOf(lpgId),
            alreadyScannedItems = emptyList(),
            selectedPendingRecordId = null,
            businessDate = testDate
        )
        assertEquals(BatchScanStatus.ACCEPTED, scan2.status)
        assertEquals(1, scan2.originalPendingQty)
        assertEquals(0, scan2.remainingPendingAfterScan)

        val savePartial2 = repository.smartExchangeCoordinator.commitPendingEmptyReturnBatchAtomic(
            actor = admin,
            selectedProductIds = setOf(lpgId),
            acceptedItems = listOf(scan2),
            sourceVehicleId = null,
            businessDate = testDate
        )
        assertTrue("Partial return 2 failed: $savePartial2", savePartial2 is OperationResult.Success)
        assertEquals(8 to 6, storeStockFor(lpgId)) // Empty stock increased to 6

        val afterPartial2 = db.qrSmartDao().getCustomerEmptyPendingById(pendingRec.id)!!
        assertEquals(2, afterPartial2.emptyReceivedQty)
        assertEquals(0, afterPartial2.emptyPendingQty)
        assertEquals("CLEARED", afterPartial2.status)
    }

    // -------------------------------------------------------------------------
    // 5. ROLE ACCESS CONTROL: ADMIN, STAFF PERMISSION, OWNER VIEW & SUPERVISOR
    // -------------------------------------------------------------------------

    @Test
    fun `role access enforces Admin full, Staff permission-controlled, and Owner plus Supervisor strictly read-only`() = runTest {
        val admin = adminUser()
        val staff = staffUser()
        val owner = ownerUser()
        val supervisor = supervisorUser()
        val vehicleId = db.vehicleDao().getAllVehiclesOnce().first().id
        val lpgId = lpgProductId()

        // Permission matrix verification
        assertTrue(SmartExchangeCoordinator.hasWriteAccess(UserRole.ADMIN))
        assertTrue(SmartExchangeCoordinator.hasViewAccess(UserRole.ADMIN))

        assertTrue(SmartExchangeCoordinator.hasWriteAccess(UserRole.STAFF, setOf(StaffFeaturePermission.SMART_EXCHANGE)))
        assertFalse(SmartExchangeCoordinator.hasWriteAccess(UserRole.STAFF, emptySet()))
        assertFalse(SmartExchangeCoordinator.hasViewAccess(UserRole.STAFF, emptySet()))

        assertFalse(SmartExchangeCoordinator.hasWriteAccess(UserRole.OWNER_VIEW))
        assertTrue(SmartExchangeCoordinator.hasViewAccess(UserRole.OWNER_VIEW))
        assertFalse(SmartExchangeCoordinator.hasWriteAccess(UserRole.SUPERVISOR))
        assertTrue(SmartExchangeCoordinator.hasViewAccess(UserRole.SUPERVISOR))

        setVehicleOpening(vehicleId, lpgId, full = 6, empty = 2, admin = admin)
        seedCylinder("CAGAS-005001", lpgId, "CONCORD", CylinderFillStatus.FULL, CylinderLocationType.VEHICLE, vehicleId = vehicleId, admin = admin)

        // Owner View write attempt strictly blocked
        val ownerAttempt = repository.smartExchangeCoordinator.commitSmartExchangeAtomic(
            actor = owner,
            customerName = "Test Cust",
            customerPhone = "",
            selectedFullProductIds = setOf(lpgId),
            selectedEmptyProductIds = emptySet(),
            fullQrCodeIds = listOf("CAGAS-005001"),
            emptyQrCodeIds = emptyList(),
            addPendingConfirmed = true,
            sourceVehicleId = vehicleId,
            businessDate = testDate
        )
        assertTrue(ownerAttempt is OperationResult.ValidationError)

        // Supervisor write attempt strictly blocked
        val supervisorAttempt = repository.smartExchangeCoordinator.commitSmartExchangeAtomic(
            actor = supervisor,
            customerName = "Test Cust",
            customerPhone = "",
            selectedFullProductIds = setOf(lpgId),
            selectedEmptyProductIds = emptySet(),
            fullQrCodeIds = listOf("CAGAS-005001"),
            emptyQrCodeIds = emptyList(),
            addPendingConfirmed = true,
            sourceVehicleId = vehicleId,
            businessDate = testDate
        )
        assertTrue(supervisorAttempt is OperationResult.ValidationError)

        // Staff WITHOUT SMART_EXCHANGE permission strictly blocked
        val staffDenied = repository.smartExchangeCoordinator.commitSmartExchangeAtomic(
            actor = staff,
            customerName = "Test Cust",
            customerPhone = "",
            selectedFullProductIds = setOf(lpgId),
            selectedEmptyProductIds = emptySet(),
            fullQrCodeIds = listOf("CAGAS-005001"),
            emptyQrCodeIds = emptyList(),
            addPendingConfirmed = true,
            sourceVehicleId = vehicleId,
            businessDate = testDate,
            staffPermissions = setOf(StaffFeaturePermission.MY_VEHICLE_STOCK) // No SMART_EXCHANGE
        )
        assertTrue(staffDenied is OperationResult.ValidationError)
        assertEquals(6 to 2, vehicleStockFor(vehicleId, lpgId))

        // Staff WITH SMART_EXCHANGE permission succeeds and updates Vehicle Stock accurately
        val staffAllowed = repository.smartExchangeCoordinator.commitSmartExchangeAtomic(
            actor = staff,
            customerName = "Metro Cafe",
            customerPhone = "9988776655",
            selectedFullProductIds = setOf(lpgId),
            selectedEmptyProductIds = emptySet(),
            fullQrCodeIds = listOf("CAGAS-005001"),
            emptyQrCodeIds = emptyList(),
            addPendingConfirmed = true,
            sourceVehicleId = vehicleId,
            businessDate = testDate,
            staffPermissions = setOf(StaffFeaturePermission.SMART_EXCHANGE)
        )
        assertTrue("Permitted Staff Smart Exchange failed: $staffAllowed", staffAllowed is OperationResult.Success)
        assertEquals(5 to 2, vehicleStockFor(vehicleId, lpgId)) // 1 Full delivered, 1 Pending NOT counted as Empty stock!
    }
}
