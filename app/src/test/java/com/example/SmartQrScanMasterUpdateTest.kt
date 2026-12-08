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
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AntiTheftAlertType
import com.example.data.local.ConcordDatabase
import com.example.data.local.CylinderQrEntity
import com.example.data.local.OpeningStockEntity
import com.example.data.local.ProductEntity
import com.example.data.local.SmartQrMasterOperation
import com.example.data.local.UserAccountEntity
import com.example.data.local.VehicleEntity
import com.example.data.model.BatchScanStatus
import com.example.data.model.CylinderFillStatus
import com.example.data.model.CylinderLifecycleStatus
import com.example.data.model.CylinderLocationType
import com.example.data.model.OperationResult
import com.example.data.model.ProductCategory
import com.example.data.model.StaffFeaturePermission
import com.example.data.model.StockCalculator
import com.example.data.model.UserRole
import com.example.data.repository.InventoryRepository
import com.example.data.repository.SmartQrScanMasterCoordinator
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.SmartQrScanMasterScreen
import com.example.ui.screens.StaffDashboardScreen
import com.example.ui.theme.ConcordGasTheme
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * **C&A GAS – COMPLETE SMART QR SCAN & INVENTORY MASTER UPDATE (v10.3.0) ACCEPTANCE TEST SUITE**
 *
 * Covers ALL 19 mandatory scenarios (Section 17) + Room v28 -> v29 non-destructive migration:
 *  - Test 1: Store Full to Vehicle (FULL_CYLINDER_STORE_EXCHANGE)
 *  - Test 2: Vehicle Full back to Store (2-phase PENDING_STORE_CONFIRM -> Store physical confirm)
 *  - Test 3: Store Empty to Vehicle (LOADING_EMPTY)
 *  - Test 4: Customer Empty Return (EMPTY_RETURN)
 *  - Test 5: Pending Empty Receipt (PENDING_EMPTY — physical QR required to clear)
 *  - Test 6: Vehicle A Full to Vehicle B (5 -> 0, 0 -> 5)
 *  - Test 7: Vehicle A Empty to Vehicle B (5 -> 0, 0 -> 5)
 *  - Test 8: Multiple QR Transfer (LPG Arab Gas + Emirates Gas + Oxygen + MCG + NCC)
 *  - Test 9: Extra Full Calculation (verified scans only; zero manual stock creation)
 *  - Test 10: Extra Empty Calculation (verified scans only; shortage tracking)
 *  - Test 11: Invalid, Unknown & Inactive/Retired QR Rejection
 *  - Test 12: Duplicate QR Rejection
 *  - Test 13: Wrong Product Rejection
 *  - Test 14: Wrong Brand Rejection (Arab Gas vs Emirates Gas never mixed)
 *  - Test 15: Wrong Vehicle Ownership Rejection + Admin Investigation Alert
 *  - Test 16: Offline Synchronization (Idempotent sync + conflict without silent overwrite)
 *  - Test 17: Database Transaction Failure Rollback & Safe Retry
 *  - Test 18: Dashboard Separate Vehicle Transfer Removal (Admin & Staff) while Smart QR Scan remains prominent
 *  - Test 19: Smart QR Scan Accessibility & All 6 Operations in Compose UI
 *  - Test 20: Room v28 -> v29 Non-Destructive Migration Preservation
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp")
class SmartQrScanMasterUpdateTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: ConcordDatabase
    private lateinit var repository: InventoryRepository
    private lateinit var coordinator: SmartQrScanMasterCoordinator

    private lateinit var adminUser: UserAccountEntity
    private lateinit var staffA: UserAccountEntity
    private lateinit var staffB: UserAccountEntity
    private lateinit var ownerUser: UserAccountEntity

    private lateinit var vehicleA: VehicleEntity
    private lateinit var vehicleB: VehicleEntity

    private lateinit var lpg22: ProductEntity
    private lateinit var oxygen: ProductEntity
    private lateinit var mcg22: ProductEntity
    private lateinit var nccProduct: ProductEntity

    private val testDate = "2026-12-08"

    @Before
    fun setup() = runBlocking {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, ConcordDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = InventoryRepository(db)
        coordinator = repository.smartQrScanMasterCoordinator

        val adminId = db.userDao().insert(
            UserAccountEntity(
                username = "admin",
                displayName = "C&A Admin",
                role = UserRole.ADMIN,
                pinHash = "1234",
                isActive = true
            )
        )
        val staffAId = db.userDao().insert(
            UserAccountEntity(
                username = "staff_a",
                displayName = "Driver A",
                role = UserRole.STAFF,
                pinHash = "1111",
                isActive = true
            )
        )
        val staffBId = db.userDao().insert(
            UserAccountEntity(
                username = "staff_b",
                displayName = "Driver B",
                role = UserRole.STAFF,
                pinHash = "2222",
                isActive = true
            )
        )
        val ownerId = db.userDao().insert(
            UserAccountEntity(
                username = "owner",
                displayName = "C&A Owner",
                role = UserRole.OWNER_VIEW,
                pinHash = "9999",
                isActive = true
            )
        )
        adminUser = db.userDao().getUserById(adminId)!!
        staffA = db.userDao().getUserById(staffAId)!!
        staffB = db.userDao().getUserById(staffBId)!!
        ownerUser = db.userDao().getUserById(ownerId)!!

        val vehAId = db.vehicleDao().insert(VehicleEntity(name = "Vehicle A", staffUserId = staffAId, isActive = true))
        val vehBId = db.vehicleDao().insert(VehicleEntity(name = "Vehicle B", staffUserId = staffBId, isActive = true))
        vehicleA = db.vehicleDao().getVehicleById(vehAId)!!
        vehicleB = db.vehicleDao().getVehicleById(vehBId)!!

        val lpgId = db.productDao().insert(ProductEntity(category = ProductCategory.COOKING_GAS, name = "LPG 22 KG", cylinderSizeKg = "22 KG", isActive = true))
        val oxyId = db.productDao().insert(ProductEntity(category = ProductCategory.INDUSTRIAL_GAS, name = "Oxygen", cylinderSizeKg = "40 L", isActive = true))
        val mcgId = db.productDao().insert(ProductEntity(category = ProductCategory.MCG_CUTTING_GAS, name = "MCG 22 KG", cylinderSizeKg = "22 KG", isActive = true))
        val nccId = db.productDao().insert(ProductEntity(category = ProductCategory.INDUSTRIAL_GAS, name = "NCC 40L Industrial", cylinderSizeKg = "40 L", isActive = true))
        lpg22 = db.productDao().getProductById(lpgId)!!
        oxygen = db.productDao().getProductById(oxyId)!!
        mcg22 = db.productDao().getProductById(mcgId)!!
        nccProduct = db.productDao().getProductById(nccId)!!
    }

    @After
    fun tearDown() {
        db.close()
    }

    private suspend fun seedOpening(
        productId: Long,
        vehicleId: Long? = null,
        full: Int = 0,
        empty: Int = 0
    ) {
        db.openingStockDao().upsert(
            OpeningStockEntity(
                scope = if (vehicleId == null) "STORE" else "VEHICLE",
                vehicleId = vehicleId ?: 0L,
                productId = productId,
                openingFull = full,
                openingEmpty = empty
            )
        )
    }

    private suspend fun seedCylinder(
        qrId: String,
        product: ProductEntity,
        brand: String,
        fillStatus: CylinderFillStatus,
        location: CylinderLocationType,
        vehicle: VehicleEntity? = null,
        customerName: String = "",
        isActive: Boolean = true,
        replacedBy: String = ""
    ): CylinderQrEntity {
        val entity = CylinderQrEntity(
            qrCodeId = qrId,
            companyName = brand,
            productId = product.id,
            productName = product.name,
            cylinderSize = product.cylinderSizeKg,
            gasCategory = product.category,
            fillStatus = fillStatus,
            locationType = location,
            lifecycleStatus = if (location == CylinderLocationType.CUSTOMER) "CUSTOMER_DELIVERED" else "",
            vehicleId = vehicle?.id,
            vehicleName = vehicle?.name ?: "",
            customerName = customerName,
            isActive = isActive,
            replacedByQrCodeId = replacedBy
        )
        db.qrCylinderDao().insert(entity)
        return entity
    }

    private suspend fun storeBalance(productId: Long): Pair<Int, Int> {
        val openings = db.openingStockDao().getAllOpeningsOnce()
        val txs = db.transactionDao().getAllTransactionsOnce()
        return StockCalculator.currentStoreBalance(productId, openings, txs)
    }

    private suspend fun vehicleBalance(vehicleId: Long, productId: Long): Pair<Int, Int> {
        val openings = db.openingStockDao().getAllOpeningsOnce()
        val txs = db.transactionDao().getAllTransactionsOnce()
        return StockCalculator.currentVehicleBalance(vehicleId, productId, openings, txs)
    }

    // =========================================================================
    // TEST 1: Store Full to Vehicle (FULL_CYLINDER_STORE_EXCHANGE)
    // =========================================================================
    @Test
    fun test01_storeFullToVehicleExchange() = runBlocking {
        seedOpening(lpg22.id, null, full = 10, empty = 5)
        seedOpening(lpg22.id, vehicleA.id, full = 0, empty = 0)
        seedCylinder("CA-SF-001", lpg22, "Arab Gas", CylinderFillStatus.FULL, CylinderLocationType.MAIN_STORE)
        seedCylinder("CA-SF-002", lpg22, "Arab Gas", CylinderFillStatus.FULL, CylinderLocationType.MAIN_STORE)
        seedCylinder("CA-SE-BAD", lpg22, "Arab Gas", CylinderFillStatus.EMPTY, CylinderLocationType.MAIN_STORE)

        // Reject Empty cylinder for Full Cylinder Store Exchange
        val badVal = coordinator.validateQrForOperation(
            operation = SmartQrMasterOperation.FULL_CYLINDER_STORE_EXCHANGE,
            rawQrCodeId = "CA-SE-BAD",
            actor = staffA
        )
        assertEquals(BatchScanStatus.INVALID, badVal.status)

        val res = coordinator.commitFullStoreExchangeAtomic(
            actor = staffA,
            destinationVehicleId = vehicleA.id,
            qrCodeIds = listOf("CA-SF-001", "CA-SF-002"),
            businessDate = testDate
        )
        assertTrue(res is OperationResult.Success)
        assertEquals(8 to 5, storeBalance(lpg22.id))
        assertEquals(2 to 0, vehicleBalance(vehicleA.id, lpg22.id))
        assertEquals(CylinderLocationType.VEHICLE, db.qrCylinderDao().getByQrCodeId("CA-SF-001")!!.locationType)
        assertEquals(vehicleA.id, db.qrCylinderDao().getByQrCodeId("CA-SF-001")!!.vehicleId)
    }

    // =========================================================================
    // TEST 2: Vehicle Full back to Store (2-Phase Pending -> Store Confirm)
    // =========================================================================
    @Test
    fun test02_vehicleFullReturnToStoreTwoPhase() = runBlocking {
        seedOpening(lpg22.id, null, full = 5, empty = 0)
        seedOpening(lpg22.id, vehicleA.id, full = 3, empty = 0)
        seedCylinder("CA-VF-101", lpg22, "Arab Gas", CylinderFillStatus.FULL, CylinderLocationType.VEHICLE, vehicleA)

        // Phase 1: Vehicle submits Full return -> PENDING_STORE_CONFIRM (stock unchanged until Store confirms)
        val submitRes = coordinator.submitFullReturnToStorePendingAtomic(
            actor = staffA,
            sourceVehicleId = vehicleA.id,
            qrCodeIds = listOf("CA-VF-101"),
            businessDate = testDate
        )
        assertTrue(submitRes is OperationResult.Success)
        assertEquals(5 to 0, storeBalance(lpg22.id))
        assertEquals(3 to 0, vehicleBalance(vehicleA.id, lpg22.id))
        assertNotNull(db.smartQrScanMasterDao().getActivePendingFullReturnByQr("CA-VF-101"))

        // Phase 2: Store staff physically verifies QR -> Vehicle Full -1, Store Full +1
        val confirmRes = coordinator.confirmFullReturnStoreReceiptAtomic(
            storeActor = adminUser,
            rawQrCodeId = "CA-VF-101",
            businessDate = testDate
        )
        assertTrue(confirmRes is OperationResult.Success)
        assertEquals(6 to 0, storeBalance(lpg22.id))
        assertEquals(2 to 0, vehicleBalance(vehicleA.id, lpg22.id))
        assertEquals(CylinderLocationType.MAIN_STORE, db.qrCylinderDao().getByQrCodeId("CA-VF-101")!!.locationType)

        // Duplicate Store confirmation must be blocked!
        val dupConfirm = coordinator.confirmFullReturnStoreReceiptAtomic(
            storeActor = adminUser,
            rawQrCodeId = "CA-VF-101",
            businessDate = testDate
        )
        assertTrue(dupConfirm is OperationResult.ValidationError)
        assertEquals(6 to 0, storeBalance(lpg22.id))
    }

    // =========================================================================
    // TEST 3: Store Empty to Vehicle (LOADING_EMPTY)
    // =========================================================================
    @Test
    fun test03_storeEmptyToVehicleLoading() = runBlocking {
        seedOpening(lpg22.id, null, full = 4, empty = 6)
        seedOpening(lpg22.id, vehicleA.id, full = 0, empty = 1)
        seedCylinder("CA-LE-001", lpg22, "Arab Gas", CylinderFillStatus.EMPTY, CylinderLocationType.MAIN_STORE)
        seedCylinder("CA-LE-002", lpg22, "Arab Gas", CylinderFillStatus.EMPTY, CylinderLocationType.MAIN_STORE)

        val res = coordinator.commitLoadingEmptyAtomic(
            actor = staffA,
            destinationVehicleId = vehicleA.id,
            qrCodeIds = listOf("CA-LE-001", "CA-LE-002"),
            businessDate = testDate
        )
        assertTrue(res is OperationResult.Success)
        assertEquals(4 to 4, storeBalance(lpg22.id))
        assertEquals(0 to 3, vehicleBalance(vehicleA.id, lpg22.id))
        assertEquals(vehicleA.id, db.qrCylinderDao().getByQrCodeId("CA-LE-001")!!.vehicleId)
    }

    // =========================================================================
    // TEST 4: Customer Empty Return (EMPTY_RETURN)
    // =========================================================================
    @Test
    fun test04_customerEmptyReturn() = runBlocking {
        seedOpening(oxygen.id, null, full = 2, empty = 2)
        seedOpening(oxygen.id, vehicleA.id, full = 0, empty = 0)
        seedCylinder("CA-ER-001", oxygen, "C&A Industrial", CylinderFillStatus.EMPTY, CylinderLocationType.CUSTOMER, customerName = "Al Noor Steel")
        seedCylinder("CA-ER-002", oxygen, "C&A Industrial", CylinderFillStatus.EMPTY, CylinderLocationType.CUSTOMER, customerName = "Al Noor Steel")

        // Return 1 to Vehicle A, 1 to Main Store
        val vehRet = coordinator.commitEmptyReturnAtomic(
            actor = staffA,
            customerName = "Al Noor Steel",
            receivingVehicleId = vehicleA.id,
            qrCodeIds = listOf("CA-ER-001"),
            businessDate = testDate
        )
        assertTrue(vehRet is OperationResult.Success)
        assertEquals(0 to 1, vehicleBalance(vehicleA.id, oxygen.id))

        val storeRet = coordinator.commitEmptyReturnAtomic(
            actor = adminUser,
            customerName = "Al Noor Steel",
            receivingVehicleId = null,
            qrCodeIds = listOf("CA-ER-002"),
            businessDate = testDate
        )
        assertTrue(storeRet is OperationResult.Success)
        assertEquals(2 to 3, storeBalance(oxygen.id))
        assertEquals(CylinderLocationType.MAIN_STORE, db.qrCylinderDao().getByQrCodeId("CA-ER-002")!!.locationType)
    }

    // =========================================================================
    // TEST 5: Pending Empty Receipt (Must NEVER clear without physical QR)
    // =========================================================================
    @Test
    fun test05_pendingEmptyRequiresPhysicalQrToClear() = runBlocking {
        seedOpening(lpg22.id, null, full = 0, empty = 0)
        seedCylinder("CA-PE-001", lpg22, "Emirates Gas", CylinderFillStatus.EMPTY, CylinderLocationType.CUSTOMER, customerName = "Desert Cafe")

        val recRes = coordinator.recordPendingEmptyAtomic(
            actor = staffA,
            customerName = "Desert Cafe",
            productId = lpg22.id,
            brandCompany = "Emirates Gas",
            pendingQty = 1,
            vehicleId = vehicleA.id,
            businessDate = testDate
        )
        assertTrue(recRes is OperationResult.Success)
        val pendingId = (recRes as OperationResult.Success).createdId!!

        // Attempting to clear with empty QR list must FAIL!
        val manualClearBlocked = coordinator.verifyPendingEmptyQrReturnAtomic(
            actor = staffA,
            pendingRecordId = pendingId,
            qrCodeIds = emptyList(),
            receivingVehicleId = vehicleA.id,
            businessDate = testDate
        )
        assertTrue(manualClearBlocked is OperationResult.ValidationError)

        // Physical QR verification transitions Pending -> CLEARED and updates stock
        val verifiedRes = coordinator.verifyPendingEmptyQrReturnAtomic(
            actor = staffA,
            pendingRecordId = pendingId,
            qrCodeIds = listOf("CA-PE-001"),
            receivingVehicleId = null,
            businessDate = testDate
        )
        assertTrue(verifiedRes is OperationResult.Success)
        val updatedRec = db.qrSmartDao().getCustomerEmptyPendingById(pendingId)!!
        assertEquals("CLEARED", updatedRec.status)
        assertEquals(0, updatedRec.emptyPendingQty)
        assertEquals(0 to 1, storeBalance(lpg22.id))
    }

    // =========================================================================
    // TEST 6: Vehicle A Full to Vehicle B (5 -> 0, 0 -> 5 exact spec example)
    // =========================================================================
    @Test
    fun test06_vehicleAFullToVehicleBExactBalance() = runBlocking {
        seedOpening(lpg22.id, vehicleA.id, full = 5, empty = 0)
        seedOpening(lpg22.id, vehicleB.id, full = 0, empty = 0)
        val qrs = (1..5).map { i ->
            val id = "CA-V2VF-00$i"
            seedCylinder(id, lpg22, "Arab Gas", CylinderFillStatus.FULL, CylinderLocationType.VEHICLE, vehicleA)
            id
        }

        val res = coordinator.commitVehicleToVehicleTransferAtomic(
            actor = staffA,
            fromVehicleId = vehicleA.id,
            toVehicleId = vehicleB.id,
            qrCodeIds = qrs,
            businessDate = testDate
        )
        assertTrue(res is OperationResult.Success)
        assertEquals(0 to 0, vehicleBalance(vehicleA.id, lpg22.id))
        assertEquals(5 to 0, vehicleBalance(vehicleB.id, lpg22.id))
        qrs.forEach { qr ->
            assertEquals(vehicleB.id, db.qrCylinderDao().getByQrCodeId(qr)!!.vehicleId)
        }
    }

    // =========================================================================
    // TEST 7: Vehicle A Empty to Vehicle B (5 -> 0, 0 -> 5 exact spec example)
    // =========================================================================
    @Test
    fun test07_vehicleAEmptyToVehicleBExactBalance() = runBlocking {
        seedOpening(lpg22.id, vehicleA.id, full = 0, empty = 5)
        seedOpening(lpg22.id, vehicleB.id, full = 0, empty = 0)
        val qrs = (1..5).map { i ->
            val id = "CA-V2VE-00$i"
            seedCylinder(id, lpg22, "Arab Gas", CylinderFillStatus.EMPTY, CylinderLocationType.VEHICLE, vehicleA)
            id
        }

        val res = coordinator.commitVehicleToVehicleTransferAtomic(
            actor = staffA,
            fromVehicleId = vehicleA.id,
            toVehicleId = vehicleB.id,
            qrCodeIds = qrs,
            businessDate = testDate
        )
        assertTrue(res is OperationResult.Success)
        assertEquals(0 to 0, vehicleBalance(vehicleA.id, lpg22.id))
        assertEquals(0 to 5, vehicleBalance(vehicleB.id, lpg22.id))
        qrs.forEach { qr ->
            assertEquals(vehicleB.id, db.qrCylinderDao().getByQrCodeId(qr)!!.vehicleId)
        }
    }

    // =========================================================================
    // TEST 8: Multiple QR Transfer across LPG (Arab + Emirates), Oxygen, MCG & NCC
    // =========================================================================
    @Test
    fun test08_multipleQrUniversalProductTransferIncludingNcc() = runBlocking {
        listOf(lpg22, oxygen, mcg22, nccProduct).forEach { prod ->
            seedOpening(prod.id, vehicleA.id, full = 4, empty = 4)
            seedOpening(prod.id, vehicleB.id, full = 0, empty = 0)
        }
        val qrs = listOf(
            seedCylinder("CA-M-ARAB", lpg22, "Arab Gas", CylinderFillStatus.FULL, CylinderLocationType.VEHICLE, vehicleA).qrCodeId,
            seedCylinder("CA-M-EMIR", lpg22, "Emirates Gas", CylinderFillStatus.EMPTY, CylinderLocationType.VEHICLE, vehicleA).qrCodeId,
            seedCylinder("CA-M-OXY", oxygen, "C&A Industrial", CylinderFillStatus.FULL, CylinderLocationType.VEHICLE, vehicleA).qrCodeId,
            seedCylinder("CA-M-MCG", mcg22, "C&A MCG", CylinderFillStatus.EMPTY, CylinderLocationType.VEHICLE, vehicleA).qrCodeId,
            seedCylinder("CA-M-NCC", nccProduct, "NCC", CylinderFillStatus.FULL, CylinderLocationType.VEHICLE, vehicleA).qrCodeId
        )

        val res = coordinator.commitVehicleToVehicleTransferAtomic(
            actor = adminUser,
            fromVehicleId = vehicleA.id,
            toVehicleId = vehicleB.id,
            qrCodeIds = qrs,
            businessDate = testDate
        )
        assertTrue(res is OperationResult.Success)
        assertEquals(1 to 1, vehicleBalance(vehicleB.id, lpg22.id))
        assertEquals(1 to 0, vehicleBalance(vehicleB.id, oxygen.id))
        assertEquals(0 to 1, vehicleBalance(vehicleB.id, mcg22.id))
        assertEquals(1 to 0, vehicleBalance(vehicleB.id, nccProduct.id))
        assertEquals(3 to 4, vehicleBalance(vehicleA.id, nccProduct.id))
    }

    // =========================================================================
    // TEST 9: Extra Full Calculation (Verified Scans Only — Zero Manual Creation)
    // =========================================================================
    @Test
    fun test09_extraFullCalculationVerifiedScansOnly() = runBlocking {
        seedOpening(lpg22.id, vehicleA.id, full = 10, empty = 0)
        seedOpening(lpg22.id, vehicleB.id, full = 0, empty = 0)
        val qrs = (1..7).map { i ->
            val id = "CA-EXF-00$i"
            seedCylinder(id, lpg22, "Arab Gas", CylinderFillStatus.FULL, CylinderLocationType.VEHICLE, vehicleA)
            id
        }

        // Expected 5 Full, physically scanned 7 Full -> Extra Full = 2, Transferred = 7
        val res = coordinator.commitVehicleToVehicleTransferAtomic(
            actor = adminUser,
            fromVehicleId = vehicleA.id,
            toVehicleId = vehicleB.id,
            qrCodeIds = qrs,
            expectedFullQty = 5,
            expectedEmptyQty = 0,
            businessDate = testDate
        )
        assertTrue(res is OperationResult.Success)
        val ledger = db.smartQrScanMasterDao().getAllLedgerOnce().first()
        assertEquals(7, ledger.fullTransferredQty)
        assertEquals(2, ledger.extraFullQty)
        assertEquals(0, ledger.shortageFullQty)
        assertEquals(3 to 0, vehicleBalance(vehicleA.id, lpg22.id))
        assertEquals(7 to 0, vehicleBalance(vehicleB.id, lpg22.id))

        // Reverse check: Expected 10, but only 2 QRs physically scanned -> NEVER creates 10; moves ONLY 2 + logs shortage 8!
        val qrs2 = (8..9).map { i ->
            val id = "CA-EXF-00$i"
            seedCylinder(id, lpg22, "Arab Gas", CylinderFillStatus.FULL, CylinderLocationType.VEHICLE, vehicleA)
            id
        }
        val res2 = coordinator.commitVehicleToVehicleTransferAtomic(
            actor = adminUser,
            fromVehicleId = vehicleA.id,
            toVehicleId = vehicleB.id,
            qrCodeIds = qrs2,
            expectedFullQty = 10,
            businessDate = testDate
        )
        assertTrue(res2 is OperationResult.Success)
        val ledger2 = db.smartQrScanMasterDao().getAllLedgerOnce().first()
        assertEquals(2, ledger2.fullTransferredQty)
        assertEquals(0, ledger2.extraFullQty)
        assertEquals(8, ledger2.shortageFullQty)
        assertEquals(9 to 0, vehicleBalance(vehicleB.id, lpg22.id))
    }

    // =========================================================================
    // TEST 10: Extra Empty Calculation (Verified Scans Only)
    // =========================================================================
    @Test
    fun test10_extraEmptyCalculationVerifiedScansOnly() = runBlocking {
        seedOpening(lpg22.id, vehicleA.id, full = 0, empty = 8)
        seedOpening(lpg22.id, vehicleB.id, full = 0, empty = 0)
        val qrs = (1..6).map { i ->
            val id = "CA-EXE-00$i"
            seedCylinder(id, lpg22, "Arab Gas", CylinderFillStatus.EMPTY, CylinderLocationType.VEHICLE, vehicleA)
            id
        }

        val res = coordinator.commitVehicleToVehicleTransferAtomic(
            actor = staffA,
            fromVehicleId = vehicleA.id,
            toVehicleId = vehicleB.id,
            qrCodeIds = qrs,
            expectedFullQty = 0,
            expectedEmptyQty = 4,
            businessDate = testDate
        )
        assertTrue(res is OperationResult.Success)
        val ledger = db.smartQrScanMasterDao().getAllLedgerOnce().first()
        assertEquals(6, ledger.emptyTransferredQty)
        assertEquals(2, ledger.extraEmptyQty)
        assertEquals(0, ledger.shortageEmptyQty)
        assertEquals(0 to 2, vehicleBalance(vehicleA.id, lpg22.id))
        assertEquals(0 to 6, vehicleBalance(vehicleB.id, lpg22.id))
    }

    // =========================================================================
    // TEST 11: Invalid, Unknown & Inactive QR Rejection
    // =========================================================================
    @Test
    fun test11_invalidUnknownAndInactiveQrRejected() = runBlocking {
        seedCylinder("CA-RET-001", lpg22, "Arab Gas", CylinderFillStatus.FULL, CylinderLocationType.MAIN_STORE, isActive = false, replacedBy = "CA-NEW-001")

        val shortInvalid = coordinator.validateQrForOperation(SmartQrMasterOperation.FULL_CYLINDER_STORE_EXCHANGE, "X", staffA)
        assertEquals(BatchScanStatus.INVALID, shortInvalid.status)

        val unknown = coordinator.validateQrForOperation(SmartQrMasterOperation.FULL_CYLINDER_STORE_EXCHANGE, "CA-UNKNOWN-999", staffA)
        assertEquals(BatchScanStatus.INVALID, unknown.status)

        val inactive = coordinator.validateQrForOperation(SmartQrMasterOperation.FULL_CYLINDER_STORE_EXCHANGE, "CA-RET-001", staffA)
        assertEquals(BatchScanStatus.INVALID, inactive.status)
    }

    // =========================================================================
    // TEST 12: Duplicate QR Rejection
    // =========================================================================
    @Test
    fun test12_duplicateQrRejected() = runBlocking {
        seedCylinder("CA-DUP-001", lpg22, "Arab Gas", CylinderFillStatus.EMPTY, CylinderLocationType.MAIN_STORE)

        val dupInBatch = coordinator.validateQrForOperation(
            operation = SmartQrMasterOperation.LOADING_EMPTY,
            rawQrCodeId = "CA-DUP-001",
            actor = staffA,
            alreadyScannedQrIds = setOf("CA-DUP-001")
        )
        assertEquals(BatchScanStatus.DUPLICATE, dupInBatch.status)

        val dupCommit = coordinator.commitLoadingEmptyAtomic(
            actor = staffA,
            destinationVehicleId = vehicleA.id,
            qrCodeIds = listOf("CA-DUP-001", "CA-DUP-001"),
            businessDate = testDate
        )
        assertTrue(dupCommit is OperationResult.ValidationError)
    }

    // =========================================================================
    // TEST 13: Wrong Product Rejection
    // =========================================================================
    @Test
    fun test13_wrongProductRejected() = runBlocking {
        seedCylinder("CA-OXY-001", oxygen, "C&A Industrial", CylinderFillStatus.FULL, CylinderLocationType.MAIN_STORE)

        val wrongProd = coordinator.validateQrForOperation(
            operation = SmartQrMasterOperation.FULL_CYLINDER_STORE_EXCHANGE,
            rawQrCodeId = "CA-OXY-001",
            actor = staffA,
            expectedProductId = lpg22.id
        )
        assertEquals(BatchScanStatus.PRODUCT_MISMATCH, wrongProd.status)
        assertTrue(wrongProd.reason.contains("Wrong product", ignoreCase = true))
    }

    // =========================================================================
    // TEST 14: Wrong Brand Rejection (Arab Gas vs Emirates Gas never mixed)
    // =========================================================================
    @Test
    fun test14_wrongBrandRejectedNeverMixesArabAndEmirates() = runBlocking {
        seedCylinder("CA-EMIR-001", lpg22, "Emirates Gas", CylinderFillStatus.FULL, CylinderLocationType.MAIN_STORE)

        val wrongBrand = coordinator.validateQrForOperation(
            operation = SmartQrMasterOperation.FULL_CYLINDER_STORE_EXCHANGE,
            rawQrCodeId = "CA-EMIR-001",
            actor = staffA,
            expectedProductId = lpg22.id,
            expectedBrand = "Arab Gas"
        )
        assertEquals(BatchScanStatus.PRODUCT_MISMATCH, wrongBrand.status)
        assertTrue(wrongBrand.reason.contains("Wrong brand", ignoreCase = true))
    }

    // =========================================================================
    // TEST 15: Wrong Vehicle Ownership Rejection + Admin Investigation Alert
    // =========================================================================
    @Test
    fun test15_wrongVehicleOwnershipRejectedAndAlerted() = runBlocking {
        seedOpening(lpg22.id, vehicleA.id, full = 3, empty = 0)
        seedOpening(lpg22.id, vehicleB.id, full = 3, empty = 0)
        // Cylinder physically belongs to Vehicle B, NOT Vehicle A!
        seedCylinder("CA-OWN-B1", lpg22, "Arab Gas", CylinderFillStatus.FULL, CylinderLocationType.VEHICLE, vehicleB)

        val wrongOwner = coordinator.validateQrForOperation(
            operation = SmartQrMasterOperation.VEHICLE_TO_VEHICLE_TRANSFER,
            rawQrCodeId = "CA-OWN-B1",
            actor = staffA,
            sourceVehicleId = vehicleA.id,
            businessDate = testDate
        )
        assertEquals(BatchScanStatus.INVALID, wrongOwner.status)
        assertTrue(wrongOwner.reason.contains("ownership", ignoreCase = true))

        val alerts = db.antiTheftDao().getAllAlertsOnce()
        assertTrue(alerts.any { it.alertType == AntiTheftAlertType.UNAUTHORIZED_VEHICLE && it.qrCodeId == "CA-OWN-B1" })
    }

    // =========================================================================
    // TEST 16: Offline Synchronization (Idempotent + Conflict Protection)
    // =========================================================================
    @Test
    fun test16_offlineSyncIdempotentAndConflictPreserved() = runBlocking {
        seedOpening(lpg22.id, null, full = 3, empty = 0)
        seedOpening(lpg22.id, vehicleA.id, full = 0, empty = 0)
        seedCylinder("CA-OFF-001", lpg22, "Arab Gas", CylinderFillStatus.FULL, CylinderLocationType.MAIN_STORE)
        seedCylinder("CA-OFF-CONF", lpg22, "Arab Gas", CylinderFillStatus.FULL, CylinderLocationType.VEHICLE, vehicleB) // already moved elsewhere!

        val q1 = coordinator.enqueueOfflineOperation(
            actor = staffA,
            operation = SmartQrMasterOperation.FULL_CYLINDER_STORE_EXCHANGE,
            qrCodeIds = listOf("CA-OFF-001"),
            targetVehicleId = vehicleA.id,
            businessDate = testDate,
            idempotencyKey = "OFF-KEY-VALID-1"
        )
        assertTrue(q1 is OperationResult.Success)

        val q2 = coordinator.enqueueOfflineOperation(
            actor = staffA,
            operation = SmartQrMasterOperation.FULL_CYLINDER_STORE_EXCHANGE,
            qrCodeIds = listOf("CA-OFF-CONF"),
            targetVehicleId = vehicleA.id,
            businessDate = testDate,
            idempotencyKey = "OFF-KEY-CONFLICT-2"
        )
        assertTrue(q2 is OperationResult.Success)

        val report = coordinator.syncPendingOfflineQueue(adminUser)
        assertEquals(2, report.processedCount)
        assertEquals(1, report.syncedCount)
        assertEquals(1, report.conflictCount)

        // Stock reflects ONLY the valid synced QR (CA-OFF-001), never overwritten by conflict
        assertEquals(2 to 0, storeBalance(lpg22.id))
        assertEquals(1 to 0, vehicleBalance(vehicleA.id, lpg22.id))
        assertEquals(vehicleB.id, db.qrCylinderDao().getByQrCodeId("CA-OFF-CONF")!!.vehicleId)
        assertTrue(db.antiTheftDao().getAllAlertsOnce().any { it.alertType == AntiTheftAlertType.OFFLINE_CONFLICT })

        // Re-running sync does NOT double apply
        val report2 = coordinator.syncPendingOfflineQueue(adminUser)
        assertEquals(0, report2.processedCount)
        assertEquals(2 to 0, storeBalance(lpg22.id))
    }

    // =========================================================================
    // TEST 17: Database Transaction Failure Rollback & Safe Retry
    // =========================================================================
    @Test
    fun test17_databaseFailureRollsBackCleanlyAndAllowsSafeRetry() = runBlocking {
        seedOpening(lpg22.id, vehicleA.id, full = 2, empty = 0)
        seedOpening(lpg22.id, vehicleB.id, full = 0, empty = 0)
        seedCylinder("CA-RB-001", lpg22, "Arab Gas", CylinderFillStatus.FULL, CylinderLocationType.VEHICLE, vehicleA)

        // Simulated mid-transaction failure -> MUST roll back completely
        val failed = coordinator.commitVehicleToVehicleTransferAtomic(
            actor = staffA,
            fromVehicleId = vehicleA.id,
            toVehicleId = vehicleB.id,
            qrCodeIds = listOf("CA-RB-001"),
            businessDate = testDate,
            idempotencyKey = "RB-KEY-1",
            simulateFailureBeforeCommit = true
        )
        assertTrue(failed is OperationResult.ValidationError)
        assertEquals(2 to 0, vehicleBalance(vehicleA.id, lpg22.id))
        assertEquals(0 to 0, vehicleBalance(vehicleB.id, lpg22.id))
        assertEquals(vehicleA.id, db.qrCylinderDao().getByQrCodeId("CA-RB-001")!!.vehicleId)

        // Safe retry with SAME idempotencyKey now succeeds cleanly!
        val retried = coordinator.commitVehicleToVehicleTransferAtomic(
            actor = staffA,
            fromVehicleId = vehicleA.id,
            toVehicleId = vehicleB.id,
            qrCodeIds = listOf("CA-RB-001"),
            businessDate = testDate,
            idempotencyKey = "RB-KEY-1",
            simulateFailureBeforeCommit = false
        )
        assertTrue(retried is OperationResult.Success)
        assertEquals(1 to 0, vehicleBalance(vehicleA.id, lpg22.id))
        assertEquals(1 to 0, vehicleBalance(vehicleB.id, lpg22.id))
        assertEquals(vehicleB.id, db.qrCylinderDao().getByQrCodeId("CA-RB-001")!!.vehicleId)
    }

    // =========================================================================
    // TEST 18: Dashboard Separate Vehicle Transfer Removed on Admin & Staff
    // =========================================================================
    @Test
    fun test18_dashboardRemovesSeparateVehicleTransferAndKeepsSmartQrScan() {
        var adminOpenedSmartQr = false
        composeRule.setContent {
            ConcordGasTheme(darkTheme = false) {
                AdminDashboardScreen(
                    adminName = adminUser.displayName,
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
                    onOpenQrSmartScan = { adminOpenedSmartQr = true },
                    onLogout = {}
                )
            }
        }
        composeRule.onNodeWithTag("admin_dashboard_lazy_list")
            .performScrollToNode(hasTestTag("dashboard_premium_quick_actions"))
        composeRule.onNodeWithTag("quick_action_smart_qr_scan").assertIsDisplayed().performClick()
        assertTrue(adminOpenedSmartQr)
        // Separate Dashboard Vehicle Transfer button MUST NOT exist
        composeRule.onNodeWithTag("quick_action_vehicle_qr_transfer").assertDoesNotExist()
    }

    @Test
    fun test18b_staffDashboardRemovesSeparateVehicleTransferAndKeepsSmartQrScan() {
        var staffOpenedSmartQr = false
        composeRule.setContent {
            ConcordGasTheme(darkTheme = false) {
                StaffDashboardScreen(
                    staffUser = staffA,
                    assignedVehicle = vehicleA,
                    selectedDate = testDate,
                    vehicleRows = emptyList(),
                    storeRows = emptyList(),
                    products = listOf(lpg22),
                    allVehicles = listOf(vehicleA, vehicleB),
                    allTransactions = emptyList(),
                    allowedFeatures = StaffFeaturePermission.entries.toSet(),
                    onDateSelected = {},
                    onRecordTransaction = { _, _, _, _, _, _, _ -> },
                    onOpenSimpleQrScanner = { staffOpenedSmartQr = true },
                    onLogout = {}
                )
            }
        }
        composeRule.onNodeWithTag("staff_main_qr_scan_button").assertIsDisplayed().performClick()
        assertTrue(staffOpenedSmartQr)
        // Separate Staff Dashboard Vehicle QR Transfer shortcut MUST NOT exist
        composeRule.onNodeWithTag("staff_open_vehicle_qr_transfer").assertDoesNotExist()
    }

    // =========================================================================
    // TEST 19: Smart QR Scan Accessibility & All 6 Operations in Compose UI
    // =========================================================================
    @Test
    fun test19_smartQrScanMasterScreenExposesAll6OpsAndExecutesVehicleTransfer() {
        runBlocking {
            seedOpening(lpg22.id, vehicleA.id, full = 3, empty = 0)
            seedOpening(lpg22.id, vehicleB.id, full = 0, empty = 0)
            seedCylinder("CA-UI-001", lpg22, "Arab Gas", CylinderFillStatus.FULL, CylinderLocationType.VEHICLE, vehicleA)
            seedCylinder("CA-UI-002", lpg22, "Arab Gas", CylinderFillStatus.FULL, CylinderLocationType.VEHICLE, vehicleA)
        }

        composeRule.setContent {
            ConcordGasTheme(darkTheme = false) {
                SmartQrScanMasterScreen(
                    currentUser = adminUser,
                    assignedVehicle = null,
                    vehicles = listOf(vehicleA, vehicleB),
                    products = listOf(lpg22, oxygen, mcg22, nccProduct),
                    cylinders = emptyList(),
                    ledger = emptyList(),
                    pendingFullReturns = emptyList(),
                    pendingEmptyRecords = emptyList(),
                    offlineQueue = emptyList(),
                    onValidateQr = { op, rawQr, scanned, srcVeh, expProd, expBrand ->
                        coordinator.validateQrForOperation(op, rawQr, adminUser, scanned, srcVeh, expProd, expBrand, businessDate = testDate)
                    },
                    onPreviewVehicleTransfer = { from, to, items, expF, expE ->
                        coordinator.previewVehicleToVehicleBreakdown(from, to, items, expF, expE)
                    },
                    onCommitLoadingEmpty = { dest, qrs, ep, eb, n ->
                        coordinator.commitLoadingEmptyAtomic(adminUser, dest, qrs, ep, eb, testDate, n)
                    },
                    onCommitEmptyReturn = { cust, recv, qrs, ep, eb, n ->
                        coordinator.commitEmptyReturnAtomic(adminUser, cust, recv, qrs, ep, eb, testDate, n)
                    },
                    onRecordPendingEmpty = { cust, p, b, q, v, n ->
                        coordinator.recordPendingEmptyAtomic(adminUser, cust, "", p, b, q, v, testDate, n)
                    },
                    onVerifyPendingEmptyQrReturn = { id, qrs, recv, n ->
                        coordinator.verifyPendingEmptyQrReturnAtomic(adminUser, id, qrs, recv, testDate, n)
                    },
                    onCommitFullStoreExchange = { dest, qrs, ep, eb, n ->
                        coordinator.commitFullStoreExchangeAtomic(adminUser, dest, qrs, ep, eb, testDate, n)
                    },
                    onSubmitFullReturnPending = { src, qrs, ep, eb, n ->
                        coordinator.submitFullReturnToStorePendingAtomic(adminUser, src, qrs, ep, eb, testDate, n)
                    },
                    onConfirmFullReturnStoreReceipt = { qr, n ->
                        coordinator.confirmFullReturnStoreReceiptAtomic(adminUser, qr, testDate, n)
                    },
                    onCommitVehicleTransfer = { from, to, qrs, expF, expE, ep, eb, n ->
                        coordinator.commitVehicleToVehicleTransferAtomic(adminUser, from, to, qrs, expF, expE, ep, eb, testDate, n)
                    },
                    onEnqueueOffline = { op, qrs, src, dst, cust, ef, ee, n ->
                        coordinator.enqueueOfflineOperation(adminUser, op, qrs, src, dst, cust, ef, ee, businessDate = testDate, notes = n)
                    },
                    onSyncOfflineQueue = { coordinator.syncPendingOfflineQueue(adminUser) },
                    onBack = {}
                )
            }
        }

        // Verify ALL SIX final operations are visibly rendered inside Smart QR Scan
        SmartQrMasterOperation.entries.forEach { op ->
            composeRule.onNodeWithTag(op.testTagKey).assertIsDisplayed()
        }

        // Select Operation 6: Vehicle-to-Vehicle Transfer inside Smart QR Scan
        composeRule.onNodeWithTag(SmartQrMasterOperation.VEHICLE_TO_VEHICLE_TRANSFER.testTagKey).performClick()

        // Scan 2 Full QRs from Vehicle A -> Vehicle B
        composeRule.onNodeWithTag("smart_qr_master_lazy_list")
            .performScrollToNode(hasTestTag("smart_qr_serial_input"))
        composeRule.onNodeWithTag("smart_qr_serial_input").performTextInput("CA-UI-001")
        composeRule.onNodeWithTag("smart_qr_scan_submit").performClick()
        composeRule.waitUntil(5_000) {
            runCatching {
                composeRule.onNodeWithText("1 Scanned", substring = true).assertExists()
                true
            }.getOrDefault(false)
        }

        composeRule.onNodeWithTag("smart_qr_serial_input").performTextInput("CA-UI-002")
        composeRule.onNodeWithTag("smart_qr_scan_submit").performClick()
        composeRule.waitUntil(5_000) {
            runCatching {
                composeRule.onNodeWithText("2 Scanned", substring = true).assertExists()
                true
            }.getOrDefault(false)
        }

        // Scroll to live breakdown card and confirm button, then commit transfer
        composeRule.onNodeWithTag("smart_qr_master_lazy_list")
            .performScrollToNode(hasTestTag("smart_qr_v2v_breakdown_card"))
        composeRule.onNodeWithTag("smart_qr_v2v_breakdown_card").assertIsDisplayed()

        composeRule.onNodeWithTag("smart_qr_master_lazy_list")
            .performScrollToNode(hasTestTag("smart_qr_confirm_button"))
        composeRule.onNodeWithTag("smart_qr_confirm_button").performClick()

        composeRule.waitUntil(5_000) {
            runBlocking { vehicleBalance(vehicleB.id, lpg22.id).first == 2 }
        }
        runBlocking {
            assertEquals(1 to 0, vehicleBalance(vehicleA.id, lpg22.id))
            assertEquals(2 to 0, vehicleBalance(vehicleB.id, lpg22.id))
        }

        // Switch to Live Reports & History tab and confirm it renders cleanly
        composeRule.onNodeWithTag("smart_qr_master_lazy_list")
            .performScrollToNode(hasTestTag("smart_qr_tab_reports"))
        composeRule.onNodeWithTag("smart_qr_tab_reports").performClick()
        composeRule.onNodeWithTag("smart_qr_live_reports_panel").assertIsDisplayed()
    }

    // =========================================================================
    // TEST 20: Room v28 -> v29 Non-Destructive Migration Preservation
    // =========================================================================
    @Test
    fun test20_roomMigration28To29PreservesExistingRecords() {
        val dbName = "migration_28_29_test_${System.currentTimeMillis()}.db"
        val factory = FrameworkSQLiteOpenHelperFactory()
        val helper = factory.create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(28) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL("CREATE TABLE IF NOT EXISTS legacy_qr_probe (id INTEGER PRIMARY KEY NOT NULL, qr TEXT NOT NULL)")
                        db.execSQL("INSERT INTO legacy_qr_probe (id, qr) VALUES (1, 'CA-LEGACY-0001')")
                    }
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
                })
                .build()
        )
        val rawDb = helper.writableDatabase
        ConcordDatabase.MIGRATION_28_29.migrate(rawDb)

        // Verify legacy data untouched AND all 3 new v29 tables created cleanly
        rawDb.query("SELECT qr FROM legacy_qr_probe WHERE id = 1").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("CA-LEGACY-0001", c.getString(0))
        }
        listOf("smart_qr_movement_ledger", "smart_qr_pending_full_returns", "smart_qr_offline_queue").forEach { tbl ->
            rawDb.query("SELECT name FROM sqlite_master WHERE type='table' AND name='$tbl'").use { c ->
                assertTrue("Table $tbl must exist after MIGRATION_28_29", c.moveToFirst())
            }
        }
        rawDb.close()
        helper.close()
        context.deleteDatabase(dbName)
    }
}
