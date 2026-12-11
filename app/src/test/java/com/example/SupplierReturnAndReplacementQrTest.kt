package com.example

import android.content.Context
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
import com.example.data.local.CylinderQrEntity
import com.example.data.local.OpeningStockEntity
import com.example.data.local.ProductEntity
import com.example.data.local.QrReplacementHistoryEntity
import com.example.data.local.SmartQrMasterOperation
import com.example.data.local.SupplierEmptyReturnBatchEntity
import com.example.data.local.SupplierEntity
import com.example.data.local.UserAccountEntity
import com.example.data.local.VehicleEntity
import com.example.data.model.BatchScanItemResult
import com.example.data.model.BatchScanStatus
import com.example.data.model.CylinderFillStatus
import com.example.data.model.CylinderLifecycleStatus
import com.example.data.model.CylinderLocationType
import com.example.data.model.OperationResult
import com.example.data.model.ProductCategory
import com.example.data.model.StockCalculator
import com.example.data.model.UserRole
import com.example.data.repository.InventoryRepository
import com.example.data.repository.OfflineSyncReport
import com.example.data.repository.SmartQrScanMasterCoordinator
import com.example.data.repository.VehicleTransferQrBreakdown
import com.example.ui.screens.SmartQrScanMasterScreen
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

/**
 * Acceptance tests for C&A GAS Supplier Empty Return & Supplier Cylinder Replacement
 * inside Smart QR Scan (Admin + Staff QR-only, Owner/Supervisor View-Only, zero double-counting,
 * atomic rollback, and idempotent offline sync).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp")
class SupplierReturnAndReplacementQrTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: ConcordDatabase
    private lateinit var repository: InventoryRepository
    private lateinit var coordinator: SmartQrScanMasterCoordinator

    private lateinit var adminUser: UserAccountEntity
    private lateinit var staffUser: UserAccountEntity
    private lateinit var ownerUser: UserAccountEntity
    private lateinit var supervisorUser: UserAccountEntity

    private lateinit var vehicleA: VehicleEntity
    private lateinit var lpg22: ProductEntity
    private lateinit var oxygen: ProductEntity
    private lateinit var supplierArab: SupplierEntity
    private lateinit var supplierEmirates: SupplierEntity

    private val testDate = "2026-12-10"

    @Before
    fun setup(): Unit = runBlocking {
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
        val staffId = db.userDao().insert(
            UserAccountEntity(
                username = "staff_ali",
                displayName = "Ali Staff",
                role = UserRole.STAFF,
                pinHash = "2222",
                isActive = true
            )
        )
        val ownerId = db.userDao().insert(
            UserAccountEntity(
                username = "owner",
                displayName = "Owner View",
                role = UserRole.OWNER_VIEW,
                pinHash = "3333",
                isActive = true
            )
        )
        val supId = db.userDao().insert(
            UserAccountEntity(
                username = "supervisor",
                displayName = "Supervisor View",
                role = UserRole.SUPERVISOR,
                pinHash = "4444",
                isActive = true
            )
        )
        val users = db.userDao().getAllUsersOnce()
        adminUser = users.first { it.id == adminId }
        staffUser = users.first { it.id == staffId }
        ownerUser = users.first { it.id == ownerId }
        supervisorUser = users.first { it.id == supId }

        val vId = db.vehicleDao().insert(VehicleEntity(name = "Vehicle 01", staffUserId = staffId, isActive = true))
        vehicleA = db.vehicleDao().getAllVehiclesOnce().first { it.id == vId }

        val pLpgId = db.productDao().insert(
            ProductEntity(name = "22 KG LPG", category = ProductCategory.COOKING_GAS, sortOrder = 1, isActive = true)
        )
        val pOxId = db.productDao().insert(
            ProductEntity(name = "Oxygen 40L", category = ProductCategory.INDUSTRIAL_GAS, sortOrder = 2, isActive = true)
        )
        val prods = db.productDao().getAllProductsOnce()
        lpg22 = prods.first { it.id == pLpgId }
        oxygen = prods.first { it.id == pOxId }

        val s1 = db.supplierDao().insert(SupplierEntity(companyName = "Arab Gas Refill Plant", isActive = true))
        val s2 = db.supplierDao().insert(SupplierEntity(companyName = "Emirates Gas Plant", isActive = true))
        val allSup = db.supplierDao().getAllSuppliersOnce()
        supplierArab = allSup.first { it.id == s1 }
        supplierEmirates = allSup.first { it.id == s2 }

        // Seed opening balances: Store has 5 Full & 5 Empty for 22 KG LPG, 3 Full & 3 Empty for Oxygen
        db.openingStockDao().upsert(
            OpeningStockEntity(scope = StockCalculator.SCOPE_STORE, vehicleId = 0L, productId = lpg22.id, openingFull = 5, openingEmpty = 5)
        )
        db.openingStockDao().upsert(
            OpeningStockEntity(scope = StockCalculator.SCOPE_STORE, vehicleId = 0L, productId = oxygen.id, openingFull = 3, openingEmpty = 3)
        )
        db.openingStockDao().upsert(
            OpeningStockEntity(scope = StockCalculator.SCOPE_VEHICLE, vehicleId = vehicleA.id, productId = lpg22.id, openingFull = 2, openingEmpty = 2)
        )
    }

    @After
    fun teardown() {
        db.close()
    }

    private suspend fun seedCylinder(
        qr: String,
        product: ProductEntity,
        brand: String,
        fillStatus: CylinderFillStatus,
        locationType: CylinderLocationType,
        vehicle: VehicleEntity? = null
    ) {
        db.qrCylinderDao().insert(
            CylinderQrEntity(
                qrCodeId = qr,
                companyName = brand,
                productId = product.id,
                productName = product.name,
                cylinderSize = product.name,
                gasCategory = product.category,
                fillStatus = fillStatus,
                locationType = locationType,
                vehicleId = vehicle?.id,
                vehicleName = vehicle?.name.orEmpty(),
                isActive = true,
                lifecycleStatus = when {
                    fillStatus == CylinderFillStatus.FULL -> CylinderLifecycleStatus.AVAILABLE_FULL.name
                    locationType == CylinderLocationType.MAIN_STORE -> CylinderLifecycleStatus.STORE_EMPTY_RECEIVED.name
                    else -> CylinderLifecycleStatus.CUSTOMER_RETURNED_PENDING_STORE.name
                }
            )
        )
    }

    @Test
    fun test01_adminSupplierEmptyReturn_reducesStoreEmptyAtomicallyAndRecordsHistory(): Unit = runBlocking {
        seedCylinder("CA-EMP-001", lpg22, "Arab Gas", CylinderFillStatus.EMPTY, CylinderLocationType.MAIN_STORE)
        seedCylinder("CA-EMP-002", lpg22, "Arab Gas", CylinderFillStatus.EMPTY, CylinderLocationType.MAIN_STORE)

        val beforeBalance = StockCalculator.currentStoreBalance(
            lpg22.id,
            db.openingStockDao().getAllOpeningsOnce(),
            db.transactionDao().getAllTransactionsOnce()
        )
        assertEquals(5 to 5, beforeBalance)

        val key = "SUP-RET-ADMIN-001"
        val res = coordinator.commitSupplierEmptyReturnAtomic(
            actor = adminUser,
            supplierId = supplierArab.id,
            supplierName = supplierArab.companyName,
            qrCodeIds = listOf("CA-EMP-001", "CA-EMP-002"),
            expectedProductId = lpg22.id,
            expectedBrand = "Arab Gas",
            categoryName = lpg22.category.displayName,
            businessDate = testDate,
            notes = "Gate Pass GP-41",
            idempotencyKey = key
        )
        assertTrue("Expected success, got $res", res is OperationResult.Success)

        // Store Full unchanged (5), Store Empty reduced 5 -> 3
        val afterBalance = StockCalculator.currentStoreBalance(
            lpg22.id,
            db.openingStockDao().getAllOpeningsOnce(),
            db.transactionDao().getAllTransactionsOnce()
        )
        assertEquals(5 to 3, afterBalance)

        // Both QRs updated to REFILL_PLANT with supplierName
        val c1 = db.qrCylinderDao().getByQrCodeId("CA-EMP-001")!!
        val c2 = db.qrCylinderDao().getByQrCodeId("CA-EMP-002")!!
        assertEquals(CylinderLocationType.REFILL_PLANT, c1.locationType)
        assertEquals(supplierArab.companyName, c1.supplierName)
        assertEquals(CylinderLocationType.REFILL_PLANT, c2.locationType)

        // Supplier-wise return batch & items recorded
        val batches = db.purchaseAndSupplierReturnDao().getAllSupplierReturnBatchesOnce()
        assertEquals(1, batches.size)
        assertEquals(supplierArab.companyName, batches.first().supplierName)
        assertEquals(2, batches.first().handoverScannedQty)
        assertEquals(adminUser.displayName, batches.first().verifiedByName)
        assertTrue(batches.first().qrSerialsCsv.contains("CA-EMP-001"))
        assertTrue(batches.first().qrSerialsCsv.contains("CA-EMP-002"))
        assertEquals(2, db.purchaseAndSupplierReturnDao().getSupplierReturnItemsOnce(key).size)

        // Movement ledger recorded
        val ledger = db.smartQrScanMasterDao().getLedgerByIdempotencyKey(key)
        assertNotNull(ledger)
        assertEquals(SmartQrMasterOperation.SUPPLIER_EMPTY_RETURN.name, ledger!!.operationType)
        assertEquals(5, ledger.sourceEmptyBefore)
        assertEquals(3, ledger.sourceEmptyAfter)

        // Duplicate transaction with same key blocked
        val dupSubmit = coordinator.commitSupplierEmptyReturnAtomic(
            actor = adminUser,
            supplierName = supplierArab.companyName,
            qrCodeIds = listOf("CA-EMP-001"),
            businessDate = testDate,
            idempotencyKey = key
        )
        assertTrue(dupSubmit is OperationResult.ValidationError)

        // Already-returned QR blocked on next scan
        val rescan = coordinator.validateQrForOperation(
            operation = SmartQrMasterOperation.SUPPLIER_EMPTY_RETURN,
            rawQrCodeId = "CA-EMP-001",
            actor = adminUser,
            businessDate = testDate
        )
        assertEquals(BatchScanStatus.INVALID, rescan.status)
    }

    @Test
    fun test02_staffSupplierEmptyReturn_succeedsAndBlocksInvalidAndDuplicateScans(): Unit = runBlocking {
        seedCylinder("CA-EMP-STF-1", lpg22, "Arab Gas", CylinderFillStatus.EMPTY, CylinderLocationType.MAIN_STORE)
        seedCylinder("CA-EMP-STF-2", lpg22, "Emirates Gas", CylinderFillStatus.EMPTY, CylinderLocationType.MAIN_STORE)
        seedCylinder("CA-FULL-STF-1", lpg22, "Arab Gas", CylinderFillStatus.FULL, CylinderLocationType.MAIN_STORE)
        seedCylinder("CA-VEH-EMP-1", lpg22, "Arab Gas", CylinderFillStatus.EMPTY, CylinderLocationType.VEHICLE, vehicleA)

        // Full cylinder rejected
        val fullReject = coordinator.validateQrForOperation(
            operation = SmartQrMasterOperation.SUPPLIER_EMPTY_RETURN,
            rawQrCodeId = "CA-FULL-STF-1",
            actor = staffUser,
            businessDate = testDate
        )
        assertEquals(BatchScanStatus.INVALID, fullReject.status)

        // Vehicle cylinder rejected (not in Main Store)
        val vehReject = coordinator.validateQrForOperation(
            operation = SmartQrMasterOperation.SUPPLIER_EMPTY_RETURN,
            rawQrCodeId = "CA-VEH-EMP-1",
            actor = staffUser,
            businessDate = testDate
        )
        assertEquals(BatchScanStatus.INVALID, vehReject.status)

        // Brand mismatch rejected (Emirates Gas when Arab Gas selected)
        val brandReject = coordinator.validateQrForOperation(
            operation = SmartQrMasterOperation.SUPPLIER_EMPTY_RETURN,
            rawQrCodeId = "CA-EMP-STF-2",
            actor = staffUser,
            expectedBrand = "Arab Gas",
            businessDate = testDate
        )
        assertEquals(BatchScanStatus.PRODUCT_MISMATCH, brandReject.status)

        // Duplicate QR inside batch blocked
        val dupBatch = coordinator.commitSupplierEmptyReturnAtomic(
            actor = staffUser,
            supplierName = supplierArab.companyName,
            qrCodeIds = listOf("CA-EMP-STF-1", "CA-EMP-STF-1"),
            businessDate = testDate
        )
        assertTrue(dupBatch is OperationResult.ValidationError)

        // Valid Staff QR commit succeeds
        val res = coordinator.commitSupplierEmptyReturnAtomic(
            actor = staffUser,
            supplierId = supplierArab.id,
            supplierName = supplierArab.companyName,
            qrCodeIds = listOf("CA-EMP-STF-1"),
            expectedProductId = lpg22.id,
            expectedBrand = "Arab Gas",
            businessDate = testDate
        )
        assertTrue("Expected Staff success, got $res", res is OperationResult.Success)

        val afterBalance = StockCalculator.currentStoreBalance(
            lpg22.id,
            db.openingStockDao().getAllOpeningsOnce(),
            db.transactionDao().getAllTransactionsOnce()
        )
        assertEquals(5 to 4, afterBalance)

        val batch = db.purchaseAndSupplierReturnDao().getAllSupplierReturnBatchesOnce().first()
        assertEquals(staffUser.displayName, batch.verifiedByName)
    }

    @Test
    fun test03_adminSupplierReplacement_linksOldAndNewQrWithZeroDoubleCounting(): Unit = runBlocking {
        seedCylinder("CA-OLD-FULL-01", lpg22, "Emirates Gas", CylinderFillStatus.FULL, CylinderLocationType.MAIN_STORE)

        val stockBefore = StockCalculator.currentStoreBalance(
            lpg22.id,
            db.openingStockDao().getAllOpeningsOnce(),
            db.transactionDao().getAllTransactionsOnce()
        )
        val activeCountBefore = db.qrCylinderDao().countActive()

        val res = coordinator.commitSupplierReplacementAtomic(
            actor = adminUser,
            supplierName = supplierEmirates.companyName,
            rawOldQrCodeId = "CA-OLD-FULL-01",
            rawNewQrCodeId = "CA-NEW-FULL-901",
            businessDate = testDate,
            notes = "Valve leak replaced by supplier"
        )
        assertTrue("Expected success, got $res", res is OperationResult.Success)

        // ZERO double-counting: Store Full & Empty unchanged AND active cylinder count unchanged!
        val stockAfter = StockCalculator.currentStoreBalance(
            lpg22.id,
            db.openingStockDao().getAllOpeningsOnce(),
            db.transactionDao().getAllTransactionsOnce()
        )
        assertEquals(stockBefore, stockAfter)
        assertEquals(activeCountBefore, db.qrCylinderDao().countActive())

        // Old QR retired and linked to replacement QR
        val oldCyl = db.qrCylinderDao().getByQrCodeId("CA-OLD-FULL-01")!!
        assertFalse(oldCyl.isActive)
        assertEquals("CA-NEW-FULL-901", oldCyl.replacedByQrCodeId)
        assertEquals(CylinderLocationType.SUPPLIER, oldCyl.locationType)
        assertEquals(supplierEmirates.companyName, oldCyl.supplierName)

        // New QR active with identical product, brand, category, status, and linked identity
        val newCyl = db.qrCylinderDao().getByQrCodeId("CA-NEW-FULL-901")!!
        assertTrue(newCyl.isActive)
        assertEquals(oldCyl.effectiveCylinderId, newCyl.cylinderIdentityId)
        assertEquals(lpg22.id, newCyl.productId)
        assertEquals("Emirates Gas", newCyl.companyName)
        assertEquals(ProductCategory.COOKING_GAS, newCyl.gasCategory)
        assertEquals(CylinderFillStatus.FULL, newCyl.fillStatus)
        assertEquals(CylinderLocationType.MAIN_STORE, newCyl.locationType)

        // Replacement history persisted with old QR, new QR, supplier, user
        val replacements = db.qrSmartDao().getAllReplacementsOnce()
        assertEquals(1, replacements.size)
        assertEquals("CA-OLD-FULL-01", replacements.first().oldQrCodeId)
        assertEquals("CA-NEW-FULL-901", replacements.first().newQrCodeId)
        assertEquals(supplierEmirates.companyName, replacements.first().verifiedByAdminName)
        assertEquals(adminUser.displayName, replacements.first().staffName)
    }

    @Test
    fun test04_staffSupplierReplacement_succeedsAndBlocksSameQrAndAlreadyActiveQr(): Unit = runBlocking {
        seedCylinder("CA-OLD-EMP-02", oxygen, "C&A GAS", CylinderFillStatus.EMPTY, CylinderLocationType.MAIN_STORE)
        seedCylinder("CA-ACTIVE-099", oxygen, "C&A GAS", CylinderFillStatus.EMPTY, CylinderLocationType.MAIN_STORE)

        // Same QR scanned twice blocked
        val sameQrCheck = coordinator.validateSupplierReplacementNewQr(
            rawNewQrCodeId = "CA-OLD-EMP-02",
            rawOldQrCodeId = "CA-OLD-EMP-02",
            actor = staffUser,
            businessDate = testDate
        )
        assertEquals(BatchScanStatus.DUPLICATE, sameQrCheck.status)

        // Already-active QR blocked as replacement (never silently overwritten!)
        val activeQrCheck = coordinator.validateSupplierReplacementNewQr(
            rawNewQrCodeId = "CA-ACTIVE-099",
            rawOldQrCodeId = "CA-OLD-EMP-02",
            actor = staffUser,
            businessDate = testDate
        )
        assertEquals(BatchScanStatus.DUPLICATE, activeQrCheck.status)

        val activeCommitBlocked = coordinator.commitSupplierReplacementAtomic(
            actor = staffUser,
            supplierName = supplierArab.companyName,
            rawOldQrCodeId = "CA-OLD-EMP-02",
            rawNewQrCodeId = "CA-ACTIVE-099",
            businessDate = testDate
        )
        assertTrue(activeCommitBlocked is OperationResult.ValidationError)
        // Confirm CA-ACTIVE-099 was untouched
        assertTrue(db.qrCylinderDao().getByQrCodeId("CA-ACTIVE-099")!!.isActive)

        // Valid Staff replacement succeeds with zero stock change
        val stockBefore = StockCalculator.currentStoreBalance(
            oxygen.id,
            db.openingStockDao().getAllOpeningsOnce(),
            db.transactionDao().getAllTransactionsOnce()
        )
        val staffRes = coordinator.commitSupplierReplacementAtomic(
            actor = staffUser,
            supplierName = supplierArab.companyName,
            rawOldQrCodeId = "CA-OLD-EMP-02",
            rawNewQrCodeId = "CA-NEW-OX-902",
            businessDate = testDate
        )
        assertTrue("Expected Staff replacement success, got $staffRes", staffRes is OperationResult.Success)
        val stockAfter = StockCalculator.currentStoreBalance(
            oxygen.id,
            db.openingStockDao().getAllOpeningsOnce(),
            db.transactionDao().getAllTransactionsOnce()
        )
        assertEquals(stockBefore, stockAfter)

        // Scanning the retired old QR again is blocked
        val rescanOld = coordinator.validateQrForOperation(
            operation = SmartQrMasterOperation.SUPPLIER_REPLACEMENT,
            rawQrCodeId = "CA-OLD-EMP-02",
            actor = staffUser,
            businessDate = testDate
        )
        assertEquals(BatchScanStatus.INVALID, rescanOld.status)
    }

    @Test
    fun test05_ownerAndSupervisorStrictlyViewOnlyForBothSupplierOperations(): Unit = runBlocking {
        seedCylinder("CA-RO-001", lpg22, "Arab Gas", CylinderFillStatus.EMPTY, CylinderLocationType.MAIN_STORE)

        for (roUser in listOf(ownerUser, supervisorUser)) {
            val retRes = coordinator.commitSupplierEmptyReturnAtomic(
                actor = roUser,
                supplierName = supplierArab.companyName,
                qrCodeIds = listOf("CA-RO-001"),
                businessDate = testDate
            )
            assertTrue("${roUser.role} must be blocked from Supplier Empty Return", retRes is OperationResult.ValidationError)

            val repRes = coordinator.commitSupplierReplacementAtomic(
                actor = roUser,
                supplierName = supplierArab.companyName,
                rawOldQrCodeId = "CA-RO-001",
                rawNewQrCodeId = "CA-RO-NEW-001",
                businessDate = testDate
            )
            assertTrue("${roUser.role} must be blocked from Supplier Replacement", repRes is OperationResult.ValidationError)
        }
    }

    @Test
    fun test06_offlineQueueSyncIdempotencyAndAtomicRollback(): Unit = runBlocking {
        seedCylinder("CA-OFF-RET-1", lpg22, "Arab Gas", CylinderFillStatus.EMPTY, CylinderLocationType.MAIN_STORE)
        seedCylinder("CA-OFF-REP-1", lpg22, "Arab Gas", CylinderFillStatus.FULL, CylinderLocationType.MAIN_STORE)
        seedCylinder("CA-ROLLBACK-1", lpg22, "Arab Gas", CylinderFillStatus.EMPTY, CylinderLocationType.MAIN_STORE)

        // Simulated DB rollback leaves zero partial updates
        val rbRes = coordinator.commitSupplierEmptyReturnAtomic(
            actor = adminUser,
            supplierName = supplierArab.companyName,
            qrCodeIds = listOf("CA-ROLLBACK-1"),
            businessDate = testDate,
            simulateFailureBeforeCommit = true
        )
        assertTrue(rbRes is OperationResult.ValidationError)
        assertEquals(CylinderLocationType.MAIN_STORE, db.qrCylinderDao().getByQrCodeId("CA-ROLLBACK-1")!!.locationType)
        assertEquals(5, StockCalculator.currentStoreBalance(lpg22.id, db.openingStockDao().getAllOpeningsOnce(), db.transactionDao().getAllTransactionsOnce()).second)

        // Queue both operations offline
        val q1 = coordinator.enqueueOfflineOperation(
            actor = staffUser,
            operation = SmartQrMasterOperation.SUPPLIER_EMPTY_RETURN,
            qrCodeIds = listOf("CA-OFF-RET-1"),
            customerName = supplierArab.companyName,
            businessDate = testDate,
            idempotencyKey = "OFF-SUP-RET-KEY-1"
        )
        val q2 = coordinator.enqueueOfflineOperation(
            actor = staffUser,
            operation = SmartQrMasterOperation.SUPPLIER_REPLACEMENT,
            qrCodeIds = listOf("CA-OFF-REP-1", "CA-OFF-REP-NEW-1"),
            customerName = supplierArab.companyName,
            businessDate = testDate,
            idempotencyKey = "OFF-SUP-REP-KEY-1"
        )
        assertTrue(q1 is OperationResult.Success)
        assertTrue(q2 is OperationResult.Success)

        val sync1 = coordinator.syncPendingOfflineQueue(adminUser)
        assertEquals(2, sync1.syncedCount)
        assertEquals(0, sync1.conflictCount)

        // Store Empty reduced exactly once (5 -> 4), Store Full unchanged (5)
        val afterSync1 = StockCalculator.currentStoreBalance(
            lpg22.id,
            db.openingStockDao().getAllOpeningsOnce(),
            db.transactionDao().getAllTransactionsOnce()
        )
        assertEquals(5 to 4, afterSync1)
        assertFalse(db.qrCylinderDao().getByQrCodeId("CA-OFF-REP-1")!!.isActive)
        assertTrue(db.qrCylinderDao().getByQrCodeId("CA-OFF-REP-NEW-1")!!.isActive)

        // Re-syncing does not duplicate anything
        val sync2 = coordinator.syncPendingOfflineQueue(adminUser)
        assertEquals(0, sync2.processedCount)
        assertEquals(0, sync2.syncedCount)
        val afterSync2 = StockCalculator.currentStoreBalance(
            lpg22.id,
            db.openingStockDao().getAllOpeningsOnce(),
            db.transactionDao().getAllTransactionsOnce()
        )
        assertEquals(5 to 4, afterSync2)
    }

    @Test
    fun test07_composeUiShowsBothSupplierOperationsForAdminAndStaff() {
        val sampleBatch = SupplierEmptyReturnBatchEntity(
            returnKey = "KEY-1",
            returnReference = "SQR-SR-01",
            businessDate = testDate,
            supplierName = supplierArab.companyName,
            categoryName = lpg22.category.displayName,
            productId = lpg22.id,
            productName = lpg22.name,
            brandName = "Arab Gas",
            returnReason = "Supplier Empty Return",
            plannedQty = 2,
            handoverScannedQty = 2,
            qrSerialsCsv = "CA-EMP-001,CA-EMP-002",
            preparedById = staffUser.id,
            preparedByName = staffUser.displayName,
            verifiedById = staffUser.id,
            verifiedByName = staffUser.displayName
        )
        val sampleReplacement = QrReplacementHistoryEntity(
            replacementCode = "SQR-SREP-01",
            cylinderIdentityId = "CA-OLD-001",
            oldQrCodeId = "CA-OLD-001",
            newQrCodeId = "CA-NEW-901",
            productId = lpg22.id,
            productName = lpg22.name,
            categoryName = lpg22.category.displayName,
            brandCompany = "Arab Gas",
            cylinderSize = "22 KG",
            fillStatus = "FULL",
            locationType = "MAIN_STORE",
            locationLabel = "Main Store",
            staffId = staffUser.id,
            staffName = staffUser.displayName,
            verifiedByAdminName = supplierArab.companyName,
            reason = "Supplier Replacement (${supplierArab.companyName})"
        )

        composeRule.setContent {
            ConcordGasTheme(darkTheme = false) {
                SmartQrScanMasterScreen(
                    currentUser = staffUser,
                    assignedVehicle = vehicleA,
                    vehicles = listOf(vehicleA),
                    products = listOf(lpg22, oxygen),
                    cylinders = emptyList(),
                    ledger = emptyList(),
                    pendingFullReturns = emptyList(),
                    pendingEmptyRecords = emptyList(),
                    offlineQueue = emptyList(),
                    initialOperation = SmartQrMasterOperation.SUPPLIER_EMPTY_RETURN,
                    suppliers = listOf(supplierArab, supplierEmirates),
                    supplierEmptyReturnBatches = listOf(sampleBatch),
                    qrReplacements = listOf(sampleReplacement),
                    onValidateQr = { _, qr, _, _, _, _ -> BatchScanItemResult(qr, BatchScanStatus.ACCEPTED, "OK") },
                    onPreviewVehicleTransfer = { _, _, _, _, _ ->
                        VehicleTransferQrBreakdown(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0)
                    },
                    onCommitLoadingEmpty = { _, _, _, _, _ -> OperationResult.Success("OK") },
                    onCommitEmptyReturn = { _, _, _, _, _, _ -> OperationResult.Success("OK") },
                    onRecordPendingEmpty = { _, _, _, _, _, _ -> OperationResult.Success("OK") },
                    onVerifyPendingEmptyQrReturn = { _, _, _, _ -> OperationResult.Success("OK") },
                    onCommitFullStoreExchange = { _, _, _, _, _ -> OperationResult.Success("OK") },
                    onSubmitFullReturnPending = { _, _, _, _, _ -> OperationResult.Success("OK") },
                    onConfirmFullReturnStoreReceipt = { _, _ -> OperationResult.Success("OK") },
                    onCommitVehicleTransfer = { _, _, _, _, _, _, _, _ -> OperationResult.Success("OK") },
                    onEnqueueOffline = { _, _, _, _, _, _, _, _ -> OperationResult.Success("OK") },
                    onSyncOfflineQueue = { OfflineSyncReport(0, 0, 0, 0) },
                    onBack = {}
                )
            }
        }

        // Both operation buttons visible inside Smart QR Scan
        composeRule.onNodeWithTag(SmartQrMasterOperation.SUPPLIER_EMPTY_RETURN.testTagKey).assertIsDisplayed()
        composeRule.onNodeWithTag(SmartQrMasterOperation.SUPPLIER_REPLACEMENT.testTagKey).assertIsDisplayed()
        composeRule.onNodeWithText("Supplier Empty Return", substring = true).assertIsDisplayed()

        // Scroll to Supplier Return History card
        composeRule.onNodeWithTag("smart_qr_master_lazy_list")
            .performScrollToNode(hasTestTag("smart_qr_supplier_return_history_card"))
        composeRule.onNodeWithTag("smart_qr_supplier_return_history_card").assertIsDisplayed()

        // Switch to Supplier Replacement and verify Dual-QR cards & Replacement History render
        composeRule.onNodeWithTag("smart_qr_master_lazy_list")
            .performScrollToNode(hasTestTag(SmartQrMasterOperation.SUPPLIER_REPLACEMENT.testTagKey))
        composeRule.onNodeWithTag(SmartQrMasterOperation.SUPPLIER_REPLACEMENT.testTagKey).performClick()

        composeRule.onNodeWithTag("smart_qr_master_lazy_list")
            .performScrollToNode(hasTestTag("smart_qr_sup_rep_old_card"))
        composeRule.onNodeWithTag("smart_qr_sup_rep_old_card").assertIsDisplayed()
        composeRule.onNodeWithTag("smart_qr_sup_rep_new_card").assertIsDisplayed()

        composeRule.onNodeWithTag("smart_qr_master_lazy_list")
            .performScrollToNode(hasTestTag("smart_qr_supplier_replacement_history_card"))
        composeRule.onNodeWithTag("smart_qr_supplier_replacement_history_card").assertIsDisplayed()
    }
}
