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
import com.example.data.local.AntiTheftAlertType
import com.example.data.local.ConcordDatabase
import com.example.data.local.CustomerProfileEntity
import com.example.data.local.CylinderQrEntity
import com.example.data.local.OpeningStockEntity
import com.example.data.local.ProductEntity
import com.example.data.local.QrReplacementHistoryEntity
import com.example.data.local.SmartQrMasterOperation
import com.example.data.local.SmartQrOfflineQueueEntity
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
import com.example.data.model.StaffFeaturePermission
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
 * Acceptance & security regression tests for C&A GAS Smart QR Scan permissions & workflows:
 * - Supplier Empty Return: Admin ONLY (UI + Coordinator + Offline Sync + Anti-Theft alert).
 * - Supplier Replacement: Admin ONLY (UI + Coordinator + Offline Sync + Anti-Theft alert).
 * - Customer Cylinder Replacement: Admin + Authorized Staff (UI + Coordinator + Offline Sync + Customer History).
 * - Owner & Supervisor: strictly View-Only across all three operations.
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
    private lateinit var vehicleB: VehicleEntity
    private lateinit var lpg22: ProductEntity
    private lateinit var oxygen: ProductEntity
    private lateinit var supplierArab: SupplierEntity
    private lateinit var supplierEmirates: SupplierEntity
    private lateinit var customerAlNoor: CustomerProfileEntity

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

        val vIdA = db.vehicleDao().insert(VehicleEntity(name = "Vehicle 01", staffUserId = staffId, isActive = true))
        val vIdB = db.vehicleDao().insert(VehicleEntity(name = "Vehicle 02", staffUserId = 0L, isActive = true))
        val allVehicles = db.vehicleDao().getAllVehiclesOnce()
        vehicleA = allVehicles.first { it.id == vIdA }
        vehicleB = allVehicles.first { it.id == vIdB }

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

        val cId = db.enterprise4Dao().insertCustomer(
            CustomerProfileEntity(
                customerCode = "CUS-1001",
                name = "Al Noor Restaurant",
                mobileNumber = "0501234567",
                normalizedMobile = "971501234567",
                address = "UAQ Industrial",
                referralCode = "REF-1001",
                status = "ACTIVE"
            )
        )
        customerAlNoor = db.enterprise4Dao().getAllCustomersOnce().first { it.id == cId }

        // Seed opening balances: Store has 5 Full & 5 Empty 22 KG LPG, 3 Full & 3 Empty Oxygen; Vehicle A has 2 Full & 2 Empty 22 KG LPG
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
        vehicle: VehicleEntity? = null,
        customerName: String = ""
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
                customerName = customerName,
                isActive = true,
                lifecycleStatus = when {
                    locationType == CylinderLocationType.CUSTOMER -> CylinderLifecycleStatus.DELIVERED_TO_CUSTOMER.name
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
        assertTrue("Expected Admin success, got $res", res is OperationResult.Success)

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
    fun test02_staffBlockedFromSupplierEmptyReturn_backendAndOfflineQueueSecurity(): Unit = runBlocking {
        seedCylinder("CA-EMP-STF-1", lpg22, "Arab Gas", CylinderFillStatus.EMPTY, CylinderLocationType.MAIN_STORE)
        val fullPerms = StaffFeaturePermission.entries.toSet()

        // 1. Direct QR validation blocked for Staff even with full StaffFeaturePermissions
        val valRes = coordinator.validateQrForOperation(
            operation = SmartQrMasterOperation.SUPPLIER_EMPTY_RETURN,
            rawQrCodeId = "CA-EMP-STF-1",
            actor = staffUser,
            staffPermissions = fullPerms,
            businessDate = testDate
        )
        assertEquals(BatchScanStatus.INVALID, valRes.status)
        assertTrue(valRes.reason.contains("Admin", ignoreCase = true))

        // 2. Direct commit blocked for Staff
        val commitRes = coordinator.commitSupplierEmptyReturnAtomic(
            actor = staffUser,
            supplierId = supplierArab.id,
            supplierName = supplierArab.companyName,
            qrCodeIds = listOf("CA-EMP-STF-1"),
            expectedProductId = lpg22.id,
            expectedBrand = "Arab Gas",
            businessDate = testDate
        )
        assertTrue("Staff must be blocked from Supplier Empty Return", commitRes is OperationResult.ValidationError)

        // 3. Offline enqueue blocked for Staff
        val queueRes = coordinator.enqueueOfflineOperation(
            actor = staffUser,
            operation = SmartQrMasterOperation.SUPPLIER_EMPTY_RETURN,
            qrCodeIds = listOf("CA-EMP-STF-1"),
            customerName = supplierArab.companyName,
            businessDate = testDate,
            idempotencyKey = "STAFF-BYPASS-RET-1",
            staffPermissions = fullPerms
        )
        assertTrue("Staff must be blocked from queueing Supplier Empty Return", queueRes is OperationResult.ValidationError)

        // 4. Even if an offline queue row is tampered/pre-seeded with Staff role, sync must block into CONFLICT
        db.smartQrScanMasterDao().insertOfflineQueueIgnore(
            SmartQrOfflineQueueEntity(
                idempotencyKey = "TAMPER-SUP-RET-1",
                operationType = SmartQrMasterOperation.SUPPLIER_EMPTY_RETURN.name,
                businessDate = testDate,
                qrCodeIdsCsv = "CA-EMP-STF-1",
                customerName = supplierArab.companyName,
                actorId = staffUser.id,
                actorName = staffUser.displayName,
                actorRole = staffUser.role.name,
                syncStatus = "QUEUED"
            )
        )
        val syncReport = coordinator.syncPendingOfflineQueue(adminUser)
        assertEquals(0, syncReport.syncedCount)
        assertEquals(1, syncReport.conflictCount)
        val conflictItem = db.smartQrScanMasterDao().getAllOfflineQueueOnce().first { it.idempotencyKey == "TAMPER-SUP-RET-1" }
        assertEquals("CONFLICT", conflictItem.syncStatus)

        // Store Empty stock untouched & QR still at MAIN_STORE
        assertEquals(
            5 to 5,
            StockCalculator.currentStoreBalance(lpg22.id, db.openingStockDao().getAllOpeningsOnce(), db.transactionDao().getAllTransactionsOnce())
        )
        assertEquals(CylinderLocationType.MAIN_STORE, db.qrCylinderDao().getByQrCodeId("CA-EMP-STF-1")!!.locationType)

        // Security audit alert logged
        val alerts = db.antiTheftDao().getAllAlertsOnce()
        assertTrue(alerts.any { it.alertType == AntiTheftAlertType.UNAUTHORIZED_ADJUSTMENT && it.staffId == staffUser.id })
    }

    @Test
    fun test03_adminSupplierReplacement_linksOldAndNewQrAndBlocksSameOrActiveQr(): Unit = runBlocking {
        seedCylinder("CA-OLD-FULL-01", lpg22, "Emirates Gas", CylinderFillStatus.FULL, CylinderLocationType.MAIN_STORE)
        seedCylinder("CA-ACTIVE-099", lpg22, "Emirates Gas", CylinderFillStatus.FULL, CylinderLocationType.MAIN_STORE)

        // Same QR scanned twice blocked
        val sameQrCheck = coordinator.validateSupplierReplacementNewQr(
            rawNewQrCodeId = "CA-OLD-FULL-01",
            rawOldQrCodeId = "CA-OLD-FULL-01",
            actor = adminUser,
            businessDate = testDate
        )
        assertEquals(BatchScanStatus.DUPLICATE, sameQrCheck.status)

        // Already-active QR blocked as replacement (never silently overwritten)
        val activeQrCheck = coordinator.validateSupplierReplacementNewQr(
            rawNewQrCodeId = "CA-ACTIVE-099",
            rawOldQrCodeId = "CA-OLD-FULL-01",
            actor = adminUser,
            businessDate = testDate
        )
        assertEquals(BatchScanStatus.DUPLICATE, activeQrCheck.status)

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
        assertTrue("Expected Admin replacement success, got $res", res is OperationResult.Success)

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

        // Re-scanning retired old QR blocked
        val rescanOld = coordinator.validateQrForOperation(
            operation = SmartQrMasterOperation.SUPPLIER_REPLACEMENT,
            rawQrCodeId = "CA-OLD-FULL-01",
            actor = adminUser,
            businessDate = testDate
        )
        assertEquals(BatchScanStatus.INVALID, rescanOld.status)
    }

    @Test
    fun test04_staffBlockedFromSupplierReplacement_backendAndOfflineQueueSecurity(): Unit = runBlocking {
        seedCylinder("CA-OLD-EMP-02", oxygen, "C&A GAS", CylinderFillStatus.EMPTY, CylinderLocationType.MAIN_STORE)
        val fullPerms = StaffFeaturePermission.entries.toSet()

        // Old QR validation blocked for Staff
        val oldCheck = coordinator.validateQrForOperation(
            operation = SmartQrMasterOperation.SUPPLIER_REPLACEMENT,
            rawQrCodeId = "CA-OLD-EMP-02",
            actor = staffUser,
            staffPermissions = fullPerms,
            businessDate = testDate
        )
        assertEquals(BatchScanStatus.INVALID, oldCheck.status)

        // New QR validation blocked for Staff
        val newCheck = coordinator.validateSupplierReplacementNewQr(
            rawNewQrCodeId = "CA-NEW-OX-902",
            rawOldQrCodeId = "CA-OLD-EMP-02",
            actor = staffUser,
            businessDate = testDate
        )
        assertEquals(BatchScanStatus.INVALID, newCheck.status)

        // Commit blocked for Staff
        val commitRes = coordinator.commitSupplierReplacementAtomic(
            actor = staffUser,
            supplierName = supplierArab.companyName,
            rawOldQrCodeId = "CA-OLD-EMP-02",
            rawNewQrCodeId = "CA-NEW-OX-902",
            businessDate = testDate
        )
        assertTrue("Staff must be blocked from Supplier Replacement", commitRes is OperationResult.ValidationError)

        // Enqueue blocked for Staff
        val queueRes = coordinator.enqueueOfflineOperation(
            actor = staffUser,
            operation = SmartQrMasterOperation.SUPPLIER_REPLACEMENT,
            qrCodeIds = listOf("CA-OLD-EMP-02", "CA-NEW-OX-902"),
            customerName = supplierArab.companyName,
            businessDate = testDate,
            idempotencyKey = "STAFF-BYPASS-REP-1",
            staffPermissions = fullPerms
        )
        assertTrue("Staff must be blocked from queueing Supplier Replacement", queueRes is OperationResult.ValidationError)

        // Tampered offline queue row rejected to CONFLICT
        db.smartQrScanMasterDao().insertOfflineQueueIgnore(
            SmartQrOfflineQueueEntity(
                idempotencyKey = "TAMPER-SUP-REP-1",
                operationType = SmartQrMasterOperation.SUPPLIER_REPLACEMENT.name,
                businessDate = testDate,
                qrCodeIdsCsv = "CA-OLD-EMP-02,CA-NEW-OX-902",
                customerName = supplierArab.companyName,
                actorId = staffUser.id,
                actorName = staffUser.displayName,
                actorRole = staffUser.role.name,
                syncStatus = "QUEUED"
            )
        )
        val syncReport = coordinator.syncPendingOfflineQueue(adminUser)
        assertEquals(0, syncReport.syncedCount)
        assertEquals(1, syncReport.conflictCount)

        // Original cylinder remains active & untouched
        assertTrue(db.qrCylinderDao().getByQrCodeId("CA-OLD-EMP-02")!!.isActive)
        assertTrue(db.qrSmartDao().getAllReplacementsOnce().isEmpty())
    }

    @Test
    fun test05_ownerAndSupervisorStrictlyViewOnlyForSupplierAndCustomerReplacement(): Unit = runBlocking {
        seedCylinder("CA-RO-001", lpg22, "Arab Gas", CylinderFillStatus.EMPTY, CylinderLocationType.MAIN_STORE)
        seedCylinder("CA-RO-CUS-001", lpg22, "Arab Gas", CylinderFillStatus.FULL, CylinderLocationType.CUSTOMER, customerName = customerAlNoor.name)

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

            val cusValOld = coordinator.validateCustomerReplacementOldQr(
                rawOldQrCodeId = "CA-RO-CUS-001",
                customerName = customerAlNoor.name,
                actor = roUser,
                businessDate = testDate
            )
            assertEquals(BatchScanStatus.INVALID, cusValOld.status)

            val cusRes = coordinator.commitCustomerCylinderReplacementAtomic(
                actor = roUser,
                customerId = customerAlNoor.id,
                customerCode = customerAlNoor.customerCode,
                customerName = customerAlNoor.name,
                sourceVehicleId = vehicleA.id,
                rawOldQrCodeId = "CA-RO-CUS-001",
                rawNewQrCodeId = "CA-RO-CUS-NEW-1",
                businessDate = testDate
            )
            assertTrue("${roUser.role} must be blocked from Customer Cylinder Replacement", cusRes is OperationResult.ValidationError)
        }
    }

    @Test
    fun test06_customerCylinderReplacement_physicalStockSwapLinksAndCustomerHistory(): Unit = runBlocking {
        seedCylinder(
            qr = "CA-CUS-DMG-01",
            product = lpg22,
            brand = "Arab Gas",
            fillStatus = CylinderFillStatus.FULL,
            locationType = CylinderLocationType.CUSTOMER,
            customerName = customerAlNoor.name
        )
        seedCylinder(
            qr = "CA-VEH-NEW-01",
            product = lpg22,
            brand = "Arab Gas",
            fillStatus = CylinderFillStatus.FULL,
            locationType = CylinderLocationType.VEHICLE,
            vehicle = vehicleA
        )
        seedCylinder(
            qr = "CA-OTHER-VEH-01",
            product = lpg22,
            brand = "Arab Gas",
            fillStatus = CylinderFillStatus.FULL,
            locationType = CylinderLocationType.VEHICLE,
            vehicle = vehicleB
        )

        // Customer mismatch rejected
        val mismatchCust = coordinator.validateCustomerReplacementOldQr(
            rawOldQrCodeId = "CA-CUS-DMG-01",
            customerName = "Different Customer LLC",
            actor = staffUser,
            businessDate = testDate
        )
        assertEquals(BatchScanStatus.INVALID, mismatchCust.status)

        // Wrong vehicle rejected for replacement Full QR + logs UNAUTHORIZED_VEHICLE alert
        val wrongVeh = coordinator.validateCustomerReplacementNewQr(
            rawNewQrCodeId = "CA-OTHER-VEH-01",
            rawOldQrCodeId = "CA-CUS-DMG-01",
            sourceVehicleId = vehicleA.id,
            actor = staffUser,
            businessDate = testDate
        )
        assertEquals(BatchScanStatus.INVALID, wrongVeh.status)

        // Same QR rejected
        val sameQr = coordinator.validateCustomerReplacementNewQr(
            rawNewQrCodeId = "CA-CUS-DMG-01",
            rawOldQrCodeId = "CA-CUS-DMG-01",
            sourceVehicleId = vehicleA.id,
            actor = staffUser,
            businessDate = testDate
        )
        assertEquals(BatchScanStatus.DUPLICATE, sameQr.status)

        val vehBefore = StockCalculator.currentVehicleBalance(
            vehicleA.id,
            lpg22.id,
            db.openingStockDao().getAllOpeningsOnce(),
            db.transactionDao().getAllTransactionsOnce()
        )
        assertEquals(2 to 2, vehBefore)

        val key = "CUS-REP-STAFF-01"
        val res = coordinator.commitCustomerCylinderReplacementAtomic(
            actor = staffUser,
            customerId = customerAlNoor.id,
            customerCode = customerAlNoor.customerCode,
            customerName = customerAlNoor.name,
            sourceVehicleId = vehicleA.id,
            rawOldQrCodeId = "CA-CUS-DMG-01",
            rawNewQrCodeId = "CA-VEH-NEW-01",
            businessDate = testDate,
            notes = "Damaged valve regulator",
            idempotencyKey = key
        )
        assertTrue("Expected Customer Replacement success for Staff, got $res", res is OperationResult.Success)

        // Vehicle A Full decreases 2 -> 1, Vehicle A Empty increases 2 -> 3
        val vehAfter = StockCalculator.currentVehicleBalance(
            vehicleA.id,
            lpg22.id,
            db.openingStockDao().getAllOpeningsOnce(),
            db.transactionDao().getAllTransactionsOnce()
        )
        assertEquals(1 to 3, vehAfter)

        // Linked identities & locations updated
        val oldAfter = db.qrCylinderDao().getByQrCodeId("CA-CUS-DMG-01")!!
        val newAfter = db.qrCylinderDao().getByQrCodeId("CA-VEH-NEW-01")!!
        assertEquals(CylinderLocationType.VEHICLE, oldAfter.locationType)
        assertEquals(vehicleA.id, oldAfter.vehicleId)
        assertEquals(CylinderFillStatus.EMPTY, oldAfter.fillStatus)
        assertEquals(CylinderLocationType.CUSTOMER, newAfter.locationType)
        assertEquals(customerAlNoor.name, newAfter.customerName)
        assertEquals(CylinderFillStatus.FULL, newAfter.fillStatus)
        assertEquals(oldAfter.effectiveCylinderId, newAfter.cylinderIdentityId)

        // Customer-wise replacement history + ledger saved
        val replacements = db.qrSmartDao().getAllReplacementsOnce()
        assertEquals(1, replacements.size)
        assertEquals("CA-CUS-DMG-01", replacements.first().oldQrCodeId)
        assertEquals("CA-VEH-NEW-01", replacements.first().newQrCodeId)
        assertEquals(CylinderLocationType.CUSTOMER.name, replacements.first().locationType)
        assertTrue(replacements.first().locationLabel.contains(customerAlNoor.name))

        val ledger = db.smartQrScanMasterDao().getLedgerByIdempotencyKey(key)
        assertNotNull(ledger)
        assertEquals(SmartQrMasterOperation.CUSTOMER_CYLINDER_REPLACEMENT.name, ledger!!.operationType)
        assertEquals(customerAlNoor.id, ledger.customerId)
        assertEquals(customerAlNoor.name, ledger.customerName)

        // Duplicate transaction with same key blocked
        val dupRes = coordinator.commitCustomerCylinderReplacementAtomic(
            actor = staffUser,
            customerId = customerAlNoor.id,
            customerCode = customerAlNoor.customerCode,
            customerName = customerAlNoor.name,
            sourceVehicleId = vehicleA.id,
            rawOldQrCodeId = "CA-CUS-DMG-01",
            rawNewQrCodeId = "CA-VEH-NEW-01",
            businessDate = testDate,
            idempotencyKey = key
        )
        assertTrue(dupRes is OperationResult.ValidationError)
    }

    @Test
    fun test07_customerReplacement_oneToOneUnusedQrSwapOfflineSyncAndRollback(): Unit = runBlocking {
        seedCylinder(
            qr = "CA-CUS-STKR-1",
            product = oxygen,
            brand = "C&A GAS",
            fillStatus = CylinderFillStatus.FULL,
            locationType = CylinderLocationType.CUSTOMER,
            customerName = customerAlNoor.name
        )
        seedCylinder(
            qr = "CA-CUS-RB-1",
            product = lpg22,
            brand = "Arab Gas",
            fillStatus = CylinderFillStatus.FULL,
            locationType = CylinderLocationType.CUSTOMER,
            customerName = customerAlNoor.name
        )
        seedCylinder(
            qr = "CA-VEH-RB-1",
            product = lpg22,
            brand = "Arab Gas",
            fillStatus = CylinderFillStatus.FULL,
            locationType = CylinderLocationType.VEHICLE,
            vehicle = vehicleA
        )

        // Simulated DB rollback leaves zero partial updates
        val rbRes = coordinator.commitCustomerCylinderReplacementAtomic(
            actor = adminUser,
            customerId = customerAlNoor.id,
            customerCode = customerAlNoor.customerCode,
            customerName = customerAlNoor.name,
            sourceVehicleId = vehicleA.id,
            rawOldQrCodeId = "CA-CUS-RB-1",
            rawNewQrCodeId = "CA-VEH-RB-1",
            businessDate = testDate,
            simulateFailureBeforeCommit = true
        )
        assertTrue(rbRes is OperationResult.ValidationError)
        assertEquals(CylinderLocationType.CUSTOMER, db.qrCylinderDao().getByQrCodeId("CA-CUS-RB-1")!!.locationType)
        assertEquals(CylinderLocationType.VEHICLE, db.qrCylinderDao().getByQrCodeId("CA-VEH-RB-1")!!.locationType)
        assertEquals(2 to 2, StockCalculator.currentVehicleBalance(vehicleA.id, lpg22.id, db.openingStockDao().getAllOpeningsOnce(), db.transactionDao().getAllTransactionsOnce()))

        // Offline queue Customer Cylinder Replacement (1:1 Unused QR swap) by Staff
        val qRes = coordinator.enqueueOfflineOperation(
            actor = staffUser,
            operation = SmartQrMasterOperation.CUSTOMER_CYLINDER_REPLACEMENT,
            qrCodeIds = listOf("CA-CUS-STKR-1", "CA-CUS-STKR-NEW-1"),
            sourceVehicleId = vehicleA.id,
            customerName = customerAlNoor.name,
            businessDate = testDate,
            notes = "Peeling QR label replaced offline",
            idempotencyKey = "OFF-CUS-REP-1"
        )
        assertTrue("Expected offline queue success, got $qRes", qRes is OperationResult.Success)

        val sync1 = coordinator.syncPendingOfflineQueue(staffUser)
        assertEquals(1, sync1.syncedCount)
        assertEquals(0, sync1.conflictCount)

        val oldStickerCyl = db.qrCylinderDao().getByQrCodeId("CA-CUS-STKR-1")!!
        val newStickerCyl = db.qrCylinderDao().getByQrCodeId("CA-CUS-STKR-NEW-1")!!
        assertFalse(oldStickerCyl.isActive)
        assertEquals("CA-CUS-STKR-NEW-1", oldStickerCyl.replacedByQrCodeId)
        assertTrue(newStickerCyl.isActive)
        assertEquals(oldStickerCyl.effectiveCylinderId, newStickerCyl.cylinderIdentityId)
        assertEquals(CylinderLocationType.CUSTOMER, newStickerCyl.locationType)
        assertEquals(customerAlNoor.name, newStickerCyl.customerName)

        // Second sync skips already-synced item cleanly
        val sync2 = coordinator.syncPendingOfflineQueue(staffUser)
        assertEquals(0, sync2.processedCount)
        assertEquals(0, sync2.syncedCount)
    }

    @Test
    fun test08_composeUiBlocksSupplierOpsForStaffAndSupportsCustomerReplacement() {
        runBlocking {
            seedCylinder(
                qr = "CA-UI-OLD-1",
                product = lpg22,
                brand = "Arab Gas",
                fillStatus = CylinderFillStatus.FULL,
                locationType = CylinderLocationType.CUSTOMER,
                customerName = customerAlNoor.name
            )
            seedCylinder(
                qr = "CA-UI-NEW-1",
                product = lpg22,
                brand = "Arab Gas",
                fillStatus = CylinderFillStatus.FULL,
                locationType = CylinderLocationType.VEHICLE,
                vehicle = vehicleA
            )
        }

        var committedCustomerName = ""
        var committedOldQr = ""
        var committedNewQr = ""
        val replacementsState = androidx.compose.runtime.mutableStateListOf<QrReplacementHistoryEntity>()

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
                    // Attempt direct navigation bypass to Admin-only SUPPLIER_EMPTY_RETURN
                    initialOperation = SmartQrMasterOperation.SUPPLIER_EMPTY_RETURN,
                    customers = listOf(customerAlNoor),
                    preselectedCustomerId = customerAlNoor.id,
                    suppliers = listOf(supplierArab, supplierEmirates),
                    supplierEmptyReturnBatches = emptyList(),
                    qrReplacements = replacementsState,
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
                    onValidateCustomerReplacementOldQr = { rawOld, custName ->
                        coordinator.validateCustomerReplacementOldQr(rawOld, custName, staffUser, businessDate = testDate)
                    },
                    onValidateCustomerReplacementNewQr = { rawNew, rawOld, vehId ->
                        coordinator.validateCustomerReplacementNewQr(rawNew, rawOld, vehId, staffUser, businessDate = testDate)
                    },
                    onCommitCustomerReplacement = { cId, cCode, cName, vehId, oldQr, newQr, notes ->
                        val res = coordinator.commitCustomerCylinderReplacementAtomic(
                            actor = staffUser,
                            customerId = cId,
                            customerCode = cCode,
                            customerName = cName,
                            sourceVehicleId = vehId,
                            rawOldQrCodeId = oldQr,
                            rawNewQrCodeId = newQr,
                            businessDate = testDate,
                            notes = notes
                        )
                        if (res is OperationResult.Success) {
                            committedCustomerName = cName
                            committedOldQr = oldQr
                            committedNewQr = newQr
                            replacementsState.addAll(db.qrSmartDao().getAllReplacementsOnce())
                        }
                        res
                    },
                    onBack = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Staff must NEVER see Supplier Empty Return or Supplier Replacement in UI (even if initialOperation requested it)
        composeRule.onNodeWithTag(SmartQrMasterOperation.SUPPLIER_EMPTY_RETURN.testTagKey).assertDoesNotExist()
        composeRule.onNodeWithTag(SmartQrMasterOperation.SUPPLIER_REPLACEMENT.testTagKey).assertDoesNotExist()
        composeRule.onNodeWithTag("smart_qr_supplier_return_history_card").assertDoesNotExist()
        composeRule.onNodeWithTag("smart_qr_supplier_replacement_history_card").assertDoesNotExist()

        // Customer Cylinder Replacement MUST be visible & accessible to Staff
        composeRule.onNodeWithTag("smart_qr_master_lazy_list")
            .performScrollToNode(hasTestTag(SmartQrMasterOperation.CUSTOMER_CYLINDER_REPLACEMENT.testTagKey))
        composeRule.onNodeWithTag(SmartQrMasterOperation.CUSTOMER_CYLINDER_REPLACEMENT.testTagKey).assertIsDisplayed()
        composeRule.onNodeWithTag(SmartQrMasterOperation.CUSTOMER_CYLINDER_REPLACEMENT.testTagKey).performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("smart_qr_master_lazy_list")
            .performScrollToNode(hasTestTag("smart_qr_cus_rep_old_card"))
        composeRule.onNodeWithTag("smart_qr_cus_rep_old_card").assertIsDisplayed()
        composeRule.onNodeWithTag("smart_qr_cus_rep_new_card").assertIsDisplayed()

        // Scan Old Customer QR, then New Vehicle Replacement QR
        composeRule.onNodeWithTag("smart_qr_master_lazy_list")
            .performScrollToNode(hasTestTag("smart_qr_serial_input"))
        composeRule.onNodeWithTag("smart_qr_serial_input").performTextInput("CA-UI-OLD-1")
        composeRule.onNodeWithTag("smart_qr_scan_submit").performClick()
        composeRule.waitUntil(5_000) {
            runCatching {
                composeRule.onNodeWithText("OLD / DAMAGED: CA-UI-OLD-1", substring = true).assertExists()
                true
            }.getOrDefault(false)
        }

        composeRule.onNodeWithTag("smart_qr_serial_input").performTextInput("CA-UI-NEW-1")
        composeRule.onNodeWithTag("smart_qr_scan_submit").performClick()
        composeRule.waitUntil(5_000) {
            runCatching {
                composeRule.onNodeWithText("REPLACEMENT QR: CA-UI-NEW-1", substring = true).assertExists()
                true
            }.getOrDefault(false)
        }

        // Confirm Customer Replacement
        composeRule.onNodeWithTag("smart_qr_master_lazy_list")
            .performScrollToNode(hasTestTag("smart_qr_confirm_button"))
        composeRule.onNodeWithTag("smart_qr_confirm_button").performClick()
        composeRule.waitUntil(5_000) { committedCustomerName.isNotBlank() }

        assertEquals(customerAlNoor.name, committedCustomerName)
        assertEquals("CA-UI-OLD-1", committedOldQr)
        assertEquals("CA-UI-NEW-1", committedNewQr)

        // Customer-wise Replacement History card visible with persisted record
        composeRule.onNodeWithTag("smart_qr_master_lazy_list")
            .performScrollToNode(hasTestTag("smart_qr_customer_replacement_history_card"))
        composeRule.onNodeWithTag("smart_qr_customer_replacement_history_card").assertIsDisplayed()
        composeRule.onNodeWithText("CA-UI-NEW-1", substring = true).assertIsDisplayed()
    }

    @Test
    fun test09_composeUiShowsSupplierAndCustomerOperationsForAdmin() {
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
            preparedById = adminUser.id,
            preparedByName = adminUser.displayName,
            verifiedById = adminUser.id,
            verifiedByName = adminUser.displayName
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
            staffId = adminUser.id,
            staffName = adminUser.displayName,
            verifiedByAdminName = supplierArab.companyName,
            reason = "Supplier Replacement (${supplierArab.companyName})"
        )

        composeRule.setContent {
            ConcordGasTheme(darkTheme = false) {
                SmartQrScanMasterScreen(
                    currentUser = adminUser,
                    assignedVehicle = null,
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
        composeRule.waitForIdle()

        // Admin sees Supplier Empty Return, Supplier Replacement, and Customer Cylinder Replacement
        composeRule.onNodeWithTag(SmartQrMasterOperation.SUPPLIER_EMPTY_RETURN.testTagKey).assertIsDisplayed()
        composeRule.onNodeWithTag(SmartQrMasterOperation.SUPPLIER_REPLACEMENT.testTagKey).assertIsDisplayed()
        composeRule.onNodeWithTag(SmartQrMasterOperation.CUSTOMER_CYLINDER_REPLACEMENT.testTagKey).assertIsDisplayed()

        // Admin sees Supplier Return History card
        composeRule.onNodeWithTag("smart_qr_master_lazy_list")
            .performScrollToNode(hasTestTag("smart_qr_supplier_return_history_card"))
        composeRule.onNodeWithTag("smart_qr_supplier_return_history_card").assertIsDisplayed()

        // Admin switches to Supplier Replacement & sees Dual-QR cards + Supplier Replacement History
        composeRule.onNodeWithTag("smart_qr_master_lazy_list")
            .performScrollToNode(hasTestTag(SmartQrMasterOperation.SUPPLIER_REPLACEMENT.testTagKey))
        composeRule.onNodeWithTag(SmartQrMasterOperation.SUPPLIER_REPLACEMENT.testTagKey).performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("smart_qr_master_lazy_list")
            .performScrollToNode(hasTestTag("smart_qr_sup_rep_old_card"))
        composeRule.onNodeWithTag("smart_qr_sup_rep_old_card").assertIsDisplayed()
        composeRule.onNodeWithTag("smart_qr_sup_rep_new_card").assertIsDisplayed()

        composeRule.onNodeWithTag("smart_qr_master_lazy_list")
            .performScrollToNode(hasTestTag("smart_qr_supplier_replacement_history_card"))
        composeRule.onNodeWithTag("smart_qr_supplier_replacement_history_card").assertIsDisplayed()
    }
}
