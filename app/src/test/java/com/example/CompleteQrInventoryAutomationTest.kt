package com.example

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.ConcordDatabase
import com.example.data.local.CylinderQrEntity
import com.example.data.local.UserAccountEntity
import com.example.data.model.BatchScanStatus
import com.example.data.model.CylinderFillStatus
import com.example.data.model.CylinderLocationType
import com.example.data.model.OperationResult
import com.example.data.model.ProductCategory
import com.example.data.model.QrInventoryAutomationConstants
import com.example.data.model.SmartExchangeCalculator
import com.example.data.model.SmartQrBatchWorkflow
import com.example.data.model.StockCalculator
import com.example.data.model.TransactionType
import com.example.data.model.UserRole
import com.example.data.repository.InventoryRepository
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
 * 22-Scenario End-to-End Verification Suite for the
 * C&A GAS Complete Smart QR Exchange & Inventory Automation Update (v5.7.0).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CompleteQrInventoryAutomationTest {

    private lateinit var context: Context
    private lateinit var db: ConcordDatabase
    private lateinit var repository: InventoryRepository

    private val testDate = "2026-12-01"

    @Before
    fun setUp() = runTest {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, ConcordDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = InventoryRepository(db)
        repository.initializeDatabase()
        val admin = adminUser()
        db.adminManualSalesDao().upsertOperatingMode(
            com.example.data.local.AppOperatingModeConfigEntity(
                id = 1,
                operatingMode = com.example.data.local.AppOperatingMode.QR_OPERATIONS_READY.name,
                updatedByAdminId = admin.id,
                updatedByAdminName = admin.displayName,
                updatedAtMs = System.currentTimeMillis(),
                reason = "QR Automation Suite"
            )
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    private suspend fun adminUser(): UserAccountEntity =
        db.userDao().getAllUsersOnce().first { it.role == UserRole.ADMIN }

    private suspend fun allStaffUsers(): List<UserAccountEntity> =
        db.userDao().getAllUsersOnce().filter { it.role == UserRole.STAFF && it.isActive }

    private suspend fun firstStaffUser(): UserAccountEntity = allStaffUsers().first()

    private suspend fun vehicleIdFor(staff: UserAccountEntity): Long =
        db.vehicleDao().getVehicleByStaffUserId(staff.id)?.id
            ?: db.vehicleDao().getAllVehiclesOnce().first().id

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

    private suspend fun primaryLpgProductId(): Long {
        val all = db.productDao().getAllProductsOnce().filter { it.isActive }
        return all.firstOrNull { it.category == ProductCategory.COOKING_GAS }?.id ?: all.first().id
    }

    private suspend fun storeBalanceFor(productId: Long): Pair<Int, Int> {
        val openings = db.openingStockDao().getAllOpeningsOnce()
        val txs = db.transactionDao().getAllTransactionsOnce()
        return StockCalculator.currentStoreBalance(productId, openings, txs)
    }

    private suspend fun vehicleBalanceFor(vehicleId: Long, productId: Long): Pair<Int, Int> {
        val openings = db.openingStockDao().getAllOpeningsOnce()
        val txs = db.transactionDao().getAllTransactionsOnce()
        return StockCalculator.currentVehicleBalance(vehicleId, productId, openings, txs)
    }

    private suspend fun activeStaffPendingHolds() =
        db.pendingEmptyReturnDao().getAllOnce()
            .filter { it.status == "PENDING_STORE_RECEIVING" }

    private suspend fun openCustomerPendingRecords() =
        db.qrSmartDao().getAllCustomerEmptyPendingOnce()
            .filter { it.emptyPendingQty > 0 && it.status != "CLEARED" }

    // -------------------------------------------------------------------------
    // SCENARIO 1 & 2: Supplier Purchase Full (Auto-Onboard, Zero Registration Gate)
    //                 & Main Store Full Stock Verification
    // -------------------------------------------------------------------------
    @Test
    fun scenario01_02_supplierPurchaseFull_autoOnboardsWithoutRegistrationGate_andUpdatesStoreFull() = runTest {
        val admin = adminUser()
        val prodId = primaryLpgProductId()
        val beforeStore = storeBalanceFor(prodId)

        val newQrs = listOf("CAGAS-AUTO-0001", "CAGAS-AUTO-0002", "CAGAS-AUTO-0003")
        val accepted = mutableSetOf<String>()
        for (qr in newQrs) {
            val check = repository.qrSmartCoordinator.validateBatchScanItem(
                rawQrCodeId = qr,
                workflow = SmartQrBatchWorkflow.STORE_PURCHASE_FULL,
                actor = admin,
                alreadyAcceptedQrIds = accepted,
                businessDate = testDate,
                allowedProductIds = setOf(prodId)
            )
            assertEquals("Expected ACCEPTED for $qr: ${check.reason}", BatchScanStatus.ACCEPTED, check.status)
            assertTrue(check.isAutoOnboardNewQr)
            accepted += check.qrCodeId
        }

        // Duplicate scan in same batch must be blocked
        val dupCheck = repository.qrSmartCoordinator.validateBatchScanItem(
            rawQrCodeId = "CAGAS-AUTO-0001",
            workflow = SmartQrBatchWorkflow.STORE_PURCHASE_FULL,
            actor = admin,
            alreadyAcceptedQrIds = accepted,
            businessDate = testDate,
            allowedProductIds = setOf(prodId)
        )
        assertEquals(BatchScanStatus.DUPLICATE, dupCheck.status)

        val commit = repository.qrSmartCoordinator.commitSmartQrBatch(
            workflow = SmartQrBatchWorkflow.STORE_PURCHASE_FULL,
            actor = admin,
            qrCodeIds = newQrs,
            businessDate = testDate,
            supplierName = "Arab Gas LLC",
            allowedProductIds = setOf(prodId)
        )
        assertTrue("Purchase Full commit failed: $commit", commit is OperationResult.Success)

        val afterStore = storeBalanceFor(prodId)
        assertEquals(beforeStore.first + 3, afterStore.first)
        assertEquals(beforeStore.second, afterStore.second)

        for (qr in newQrs) {
            val entity = db.qrCylinderDao().getByQrCodeId(qr)
            assertNotNull("Auto-onboarded cylinder missing: $qr", entity)
            assertEquals(CylinderFillStatus.FULL, entity!!.fillStatus)
            assertEquals(CylinderLocationType.MAIN_STORE, entity.locationType)
        }
    }

    // -------------------------------------------------------------------------
    // SCENARIO 3 & 4: Supplier Empty Return (Main Store -> Supplier)
    //                 & Main Store Empty Stock Verification
    // -------------------------------------------------------------------------
    @Test
    fun scenario03_04_supplierEmptyReturn_deductsMainStoreEmpty_andMovesToRefillPlant() = runTest {
        val admin = adminUser()
        val prodId = primaryLpgProductId()
        val emptyQrs = listOf("CAGAS-EMP-0101", "CAGAS-EMP-0102")

        val purchaseEmpty = repository.qrSmartCoordinator.commitSmartQrBatch(
            workflow = SmartQrBatchWorkflow.STORE_PURCHASE_EMPTY,
            actor = admin,
            qrCodeIds = emptyQrs,
            businessDate = testDate,
            supplierName = "Emirates Gas",
            allowedProductIds = setOf(prodId)
        )
        assertTrue("Purchase Empty failed: $purchaseEmpty", purchaseEmpty is OperationResult.Success)
        assertEquals(2, storeBalanceFor(prodId).second)

        val returnRes = repository.qrSmartCoordinator.commitSmartQrBatch(
            workflow = SmartQrBatchWorkflow.STORE_SUPPLIER_EMPTY_RETURN,
            actor = admin,
            qrCodeIds = emptyQrs,
            businessDate = testDate,
            supplierName = "Emirates Gas",
            allowedProductIds = setOf(prodId)
        )
        assertTrue("Supplier Empty Return failed: $returnRes", returnRes is OperationResult.Success)

        assertEquals(0, storeBalanceFor(prodId).second)
        emptyQrs.forEach { qr ->
            val cyl = db.qrCylinderDao().getByQrCodeId(qr)!!
            assertEquals(CylinderLocationType.REFILL_PLANT, cyl.locationType)
            assertEquals(CylinderFillStatus.EMPTY, cyl.fillStatus)
        }

        // Duplicate return of same cylinders must be blocked
        val duplicateReturn = repository.qrSmartCoordinator.commitSmartQrBatch(
            workflow = SmartQrBatchWorkflow.STORE_SUPPLIER_EMPTY_RETURN,
            actor = admin,
            qrCodeIds = emptyQrs,
            businessDate = testDate,
            supplierName = "Emirates Gas",
            allowedProductIds = setOf(prodId)
        )
        assertTrue("Duplicate supplier empty return must fail", duplicateReturn !is OperationResult.Success)
    }

    // -------------------------------------------------------------------------
    // SCENARIO 5: Main Store -> Vehicle Full Transfer
    // -------------------------------------------------------------------------
    @Test
    fun scenario05_storeToVehicleFullTransfer_movesStockAndUpdatesLocation() = runTest {
        val admin = adminUser()
        val staff = firstStaffUser()
        val vehicleId = vehicleIdFor(staff)
        val prodId = primaryLpgProductId()
        val qrs = listOf("CAGAS-DISP-0001", "CAGAS-DISP-0002")

        assertTrue(
            repository.qrSmartCoordinator.commitSmartQrBatch(
                workflow = SmartQrBatchWorkflow.STORE_PURCHASE_FULL,
                actor = admin,
                qrCodeIds = qrs,
                businessDate = testDate,
                supplierName = "Arab Gas",
                allowedProductIds = setOf(prodId)
            ) is OperationResult.Success
        )

        val dispatch = repository.qrSmartCoordinator.commitSmartQrBatch(
            workflow = SmartQrBatchWorkflow.STORE_DISPATCH_TO_VEHICLE,
            actor = admin,
            qrCodeIds = qrs,
            businessDate = testDate,
            targetVehicleId = vehicleId
        )
        assertTrue("Store -> Vehicle dispatch failed: $dispatch", dispatch is OperationResult.Success)

        assertEquals(0, storeBalanceFor(prodId).first)
        assertEquals(2, vehicleBalanceFor(vehicleId, prodId).first)
        qrs.forEach { qr ->
            val cyl = db.qrCylinderDao().getByQrCodeId(qr)!!
            assertEquals(CylinderLocationType.VEHICLE, cyl.locationType)
            assertEquals(vehicleId, cyl.vehicleId)
            assertEquals(CylinderFillStatus.FULL, cyl.fillStatus)
        }
    }

    // -------------------------------------------------------------------------
    // SCENARIO 6 & 7: Vehicle -> Customer Full Delivery & Customer Empty Pending Math
    // -------------------------------------------------------------------------
    @Test
    fun scenario06_07_vehicleToCustomerFullDelivery_deductsVehicleFull_andCreatesCustomerEmptyPending() = runTest {
        val admin = adminUser()
        val staff = firstStaffUser()
        val vehicleId = vehicleIdFor(staff)
        val prodId = primaryLpgProductId()
        val qrs = listOf("CAGAS-DEL-0001", "CAGAS-DEL-0002", "CAGAS-DEL-0003")

        assertTrue(
            repository.qrSmartCoordinator.commitSmartQrBatch(
                workflow = SmartQrBatchWorkflow.STORE_PURCHASE_FULL,
                actor = admin,
                qrCodeIds = qrs,
                businessDate = testDate,
                supplierName = "Arab Gas",
                allowedProductIds = setOf(prodId)
            ) is OperationResult.Success
        )
        assertTrue(
            repository.qrSmartCoordinator.commitSmartQrBatch(
                workflow = SmartQrBatchWorkflow.STORE_DISPATCH_TO_VEHICLE,
                actor = admin,
                qrCodeIds = qrs,
                businessDate = testDate,
                targetVehicleId = vehicleId
            ) is OperationResult.Success
        )

        val delivery = repository.qrSmartCoordinator.commitSmartQrBatch(
            workflow = SmartQrBatchWorkflow.VEHICLE_CUSTOMER_FULL_DELIVERY,
            actor = staff,
            qrCodeIds = qrs,
            businessDate = testDate,
            sourceVehicleId = vehicleId,
            customerName = "Al Noor Restaurant"
        )
        assertTrue("Vehicle -> Customer delivery failed: $delivery", delivery is OperationResult.Success)

        assertEquals(0, vehicleBalanceFor(vehicleId, prodId).first)
        val customerPending = openCustomerPendingRecords().filter { it.customerName == "Al Noor Restaurant" }
        assertEquals(1, customerPending.size)
        assertEquals(3, customerPending.first().fullDeliveredQty)
        assertEquals(0, customerPending.first().emptyReceivedQty)
        assertEquals(3, customerPending.first().emptyPendingQty)
    }

    // -------------------------------------------------------------------------
    // SCENARIO 8, 9, 10, 11: Customer Empty Return -> Vehicle Empty Stock +
    //                        Staff Empty Cylinder Pending -> Confirm Store Receive
    // -------------------------------------------------------------------------
    @Test
    fun scenario08_09_10_11_customerEmptyReturn_createsStaffPending_andConfirmStoreReceiveUpdatesStoreEmpty() = runTest {
        val admin = adminUser()
        val staff = firstStaffUser()
        val vehicleId = vehicleIdFor(staff)
        val prodId = primaryLpgProductId()
        val qrs = listOf("CAGAS-LC-0001", "CAGAS-LC-0002")

        assertTrue(
            repository.qrSmartCoordinator.commitSmartQrBatch(
                workflow = SmartQrBatchWorkflow.STORE_PURCHASE_FULL,
                actor = admin,
                qrCodeIds = qrs,
                businessDate = testDate,
                supplierName = "Arab Gas",
                allowedProductIds = setOf(prodId)
            ) is OperationResult.Success
        )
        assertTrue(
            repository.qrSmartCoordinator.commitSmartQrBatch(
                workflow = SmartQrBatchWorkflow.STORE_DISPATCH_TO_VEHICLE,
                actor = admin,
                qrCodeIds = qrs,
                businessDate = testDate,
                targetVehicleId = vehicleId
            ) is OperationResult.Success
        )
        assertTrue(
            repository.qrSmartCoordinator.commitSmartQrBatch(
                workflow = SmartQrBatchWorkflow.VEHICLE_CUSTOMER_FULL_DELIVERY,
                actor = staff,
                qrCodeIds = qrs,
                businessDate = testDate,
                sourceVehicleId = vehicleId,
                customerName = "Marina Kitchen"
            ) is OperationResult.Success
        )

        for (qr in qrs) {
            val c = db.qrCylinderDao().getByQrCodeId(qr)!!
            db.qrCylinderDao().update(c.copy(fillStatus = CylinderFillStatus.EMPTY))
        }

        val collectRes = repository.qrSmartCoordinator.commitSmartQrBatch(
            workflow = SmartQrBatchWorkflow.CUSTOMER_EMPTY_COLLECTION,
            actor = staff,
            qrCodeIds = qrs,
            businessDate = testDate,
            sourceVehicleId = vehicleId,
            customerName = "Marina Kitchen"
        )
        assertTrue("Customer Empty Return failed: $collectRes", collectRes is OperationResult.Success)

        // Before Store Receive confirmation: Vehicle Empty == 2, Main Store Empty == 0 (UNCHANGED!)
        assertEquals(2, vehicleBalanceFor(vehicleId, prodId).second)
        assertEquals(0, storeBalanceFor(prodId).second)

        val pendingHolds = activeStaffPendingHolds()
        assertEquals(2, pendingHolds.size)
        pendingHolds.forEach { hold ->
            assertEquals("PENDING_STORE_RECEIVING", hold.status)
            assertEquals(staff.id, hold.staffId)
            assertEquals(vehicleId, hold.vehicleId)
            assertTrue(
                "Expected canonical pending status label in notes",
                hold.notes.contains(QrInventoryAutomationConstants.STAFF_EMPTY_PENDING_STATUS_LABEL)
            )
        }

        // Customer Empty Pending settled to 0
        val openCustPending = openCustomerPendingRecords().filter { it.customerName == "Marina Kitchen" }
        assertEquals(0, openCustPending.sumOf { it.emptyPendingQty })

        // Now Admin confirms Store Receive (Vehicle -> Main Store Empty Receiving)
        val confirmRes = repository.qrMasterCoordinator.confirmStorePhysicalEmptyReceivingBatch(
            rawQrCodeIds = qrs,
            storeActor = admin,
            businessDate = testDate
        )
        assertTrue("Confirm Store Receive failed: $confirmRes", confirmRes is OperationResult.Success)

        // After Store Receive: Vehicle Empty == 0, Main Store Empty == 2, Active Pending == 0
        assertEquals(0, vehicleBalanceFor(vehicleId, prodId).second)
        assertEquals(2, storeBalanceFor(prodId).second)
        assertEquals(0, activeStaffPendingHolds().size)

        // Duplicate Store Receive confirmation must fail cleanly (zero double-counting)
        val dupConfirm = repository.qrMasterCoordinator.confirmStorePhysicalEmptyReceivingBatch(
            rawQrCodeIds = qrs,
            storeActor = admin,
            businessDate = testDate
        )
        assertTrue("Duplicate Store Receive must fail", dupConfirm !is OperationResult.Success)
        assertEquals(2, storeBalanceFor(prodId).second)
    }

    // -------------------------------------------------------------------------
    // SCENARIO 12: Inline Missing / Damaged QR Sticker Replacement (Multi-QR)
    // -------------------------------------------------------------------------
    @Test
    fun scenario12_inlineMissingDamagedQrReplacement_retiresOldQrAndPreservesIdentity() = runTest {
        val admin = adminUser()
        val staff = firstStaffUser()
        val vehicleId = vehicleIdFor(staff)
        val prodId = primaryLpgProductId()
        val oldQr = "CAGAS-DMG-0001"

        assertTrue(
            repository.qrSmartCoordinator.commitSmartQrBatch(
                workflow = SmartQrBatchWorkflow.STORE_PURCHASE_EMPTY,
                actor = admin,
                qrCodeIds = listOf(oldQr),
                businessDate = testDate,
                supplierName = "Arab Gas",
                allowedProductIds = setOf(prodId)
            ) is OperationResult.Success
        )
        val originalEntity = db.qrCylinderDao().getByQrCodeId(oldQr)!!

        // Staff replaces damaged QR inline (no Admin pre-registration required!)
        val (res, batchResult) = repository.qrSmartCoordinator.generateAndBindReplacementQrsInline(
            actor = staff,
            productId = prodId,
            count = 1,
            oldQrCodeId = oldQr,
            customerName = "Desert Grill",
            vehicleId = vehicleId,
            reason = "Sticker torn in field",
            businessDate = testDate
        )
        assertTrue("Inline QR replacement failed: $res", res is OperationResult.Success)
        assertNotNull(batchResult)
        assertEquals(1, batchResult!!.generatedQrIds.size)
        assertEquals(listOf(oldQr), batchResult.retiredOldQrIds)

        val newQr = batchResult.generatedQrIds.first()
        val retiredOld = db.qrCylinderDao().getByQrCodeId(oldQr)!!
        val activeNew = db.qrCylinderDao().getByQrCodeId(newQr)!!
        assertFalse("Old QR must be retired (isActive=false)", retiredOld.isActive)
        assertEquals(newQr, retiredOld.replacedByQrCodeId)
        assertTrue("New QR must be active", activeNew.isActive)
        assertEquals("Cylinder identity must be preserved", originalEntity.effectiveCylinderId, activeNew.effectiveCylinderId)

        // Multi-QR generation for 3 missing stickers at once
        val (multiRes, multiBatch) = repository.qrSmartCoordinator.generateAndBindReplacementQrsInline(
            actor = staff,
            productId = prodId,
            count = 3,
            oldQrCodeId = "",
            customerName = "Desert Grill",
            vehicleId = vehicleId,
            reason = "3 missing empty stickers",
            businessDate = testDate
        )
        assertTrue("Multi inline QR generation failed: $multiRes", multiRes is OperationResult.Success)
        assertEquals(3, multiBatch!!.generatedQrIds.distinct().size)
    }

    // -------------------------------------------------------------------------
    // SCENARIO 13: Duplicate QR Scan Prevention (In-Batch & Cross-Transaction)
    // -------------------------------------------------------------------------
    @Test
    fun scenario13_duplicateQrScanBlocked_withinBatchAndAcrossTransactions() = runTest {
        val admin = adminUser()
        val prodId = primaryLpgProductId()
        val qr = "CAGAS-DUP-0001"

        repository.qrSmartCoordinator.commitSmartQrBatch(
            workflow = SmartQrBatchWorkflow.STORE_PURCHASE_FULL,
            actor = admin,
            qrCodeIds = listOf(qr, qr),
            businessDate = testDate,
            supplierName = "Arab Gas",
            allowedProductIds = setOf(prodId)
        )
        val allCyls = db.qrCylinderDao().getAllOnce().filter { it.qrCodeId == qr }
        assertTrue("Must never create duplicate cylinder rows", allCyls.size <= 1)

        val dupValidation = repository.qrSmartCoordinator.validateBatchScanItem(
            rawQrCodeId = qr,
            workflow = SmartQrBatchWorkflow.STORE_PURCHASE_FULL,
            actor = admin,
            alreadyAcceptedQrIds = setOf(qr),
            businessDate = testDate,
            allowedProductIds = setOf(prodId)
        )
        assertEquals(BatchScanStatus.DUPLICATE, dupValidation.status)
    }

    // -------------------------------------------------------------------------
    // SCENARIO 14: Partial Customer Empty Return & Full Settlement
    // -------------------------------------------------------------------------
    @Test
    fun scenario14_partialCustomerEmptyReturn_andSubsequentFullSettlement() = runTest {
        val admin = adminUser()
        val staff = firstStaffUser()
        val vehicleId = vehicleIdFor(staff)
        val prodId = primaryLpgProductId()
        val qrs = listOf("CAGAS-PART-1", "CAGAS-PART-2", "CAGAS-PART-3", "CAGAS-PART-4")

        assertTrue(
            repository.qrSmartCoordinator.commitSmartQrBatch(
                workflow = SmartQrBatchWorkflow.STORE_PURCHASE_FULL,
                actor = admin,
                qrCodeIds = qrs,
                businessDate = testDate,
                supplierName = "Arab Gas",
                allowedProductIds = setOf(prodId)
            ) is OperationResult.Success
        )
        assertTrue(
            repository.qrSmartCoordinator.commitSmartQrBatch(
                workflow = SmartQrBatchWorkflow.STORE_DISPATCH_TO_VEHICLE,
                actor = admin,
                qrCodeIds = qrs,
                businessDate = testDate,
                targetVehicleId = vehicleId
            ) is OperationResult.Success
        )
        assertTrue(
            repository.qrSmartCoordinator.commitSmartQrBatch(
                workflow = SmartQrBatchWorkflow.VEHICLE_CUSTOMER_FULL_DELIVERY,
                actor = staff,
                qrCodeIds = qrs,
                businessDate = testDate,
                sourceVehicleId = vehicleId,
                customerName = "Star Bakery"
            ) is OperationResult.Success
        )

        qrs.forEach { qr ->
            val c = db.qrCylinderDao().getByQrCodeId(qr)!!
            db.qrCylinderDao().update(c.copy(fillStatus = CylinderFillStatus.EMPTY))
        }

        // Partial return of 1 empty cylinder -> pending drops 4 -> 3 (never negative)
        assertTrue(
            repository.qrSmartCoordinator.commitSmartQrBatch(
                workflow = SmartQrBatchWorkflow.CUSTOMER_EMPTY_PENDING_RETURN,
                actor = staff,
                qrCodeIds = listOf("CAGAS-PART-1"),
                businessDate = testDate,
                sourceVehicleId = vehicleId,
                customerName = "Star Bakery"
            ) is OperationResult.Success
        )
        val afterPartial = openCustomerPendingRecords().filter { it.customerName == "Star Bakery" }
        assertEquals(3, afterPartial.sumOf { it.emptyPendingQty })

        // Return remaining 3 -> pending settles to 0
        assertTrue(
            repository.qrSmartCoordinator.commitSmartQrBatch(
                workflow = SmartQrBatchWorkflow.CUSTOMER_EMPTY_PENDING_RETURN,
                actor = staff,
                qrCodeIds = listOf("CAGAS-PART-2", "CAGAS-PART-3", "CAGAS-PART-4"),
                businessDate = testDate,
                sourceVehicleId = vehicleId,
                customerName = "Star Bakery"
            ) is OperationResult.Success
        )
        val afterFinal = openCustomerPendingRecords().filter { it.customerName == "Star Bakery" }
        assertEquals(0, afterFinal.sumOf { it.emptyPendingQty })
    }

    // -------------------------------------------------------------------------
    // SCENARIO 15: Strict Brand Separation (Arab Gas vs Emirates Gas)
    // -------------------------------------------------------------------------
    @Test
    fun scenario15_strictBrandSeparation_arabGasEmptyNeverOffsetsEmiratesGasPending() = runTest {
        val prodId = primaryLpgProductId()
        val prod = db.productDao().getProductById(prodId)!!

        // 1. Calculator-level check: 2 Arab Gas Full + 1 Emirates Gas Empty -> NEVER offset!
        val fullArab = listOf(
            com.example.data.model.BatchScanItemResult(
                qrCodeId = "CAGAS-ARAB-1",
                status = BatchScanStatus.ACCEPTED,
                productId = prodId,
                productName = prod.name,
                brandCompany = "Arab Gas",
                detectedFillStatus = CylinderFillStatus.FULL
            ),
            com.example.data.model.BatchScanItemResult(
                qrCodeId = "CAGAS-ARAB-2",
                status = BatchScanStatus.ACCEPTED,
                productId = prodId,
                productName = prod.name,
                brandCompany = "Arab Gas",
                detectedFillStatus = CylinderFillStatus.FULL
            )
        )
        val emptyEmirates = listOf(
            com.example.data.model.BatchScanItemResult(
                qrCodeId = "CAGAS-EMIR-1",
                status = BatchScanStatus.ACCEPTED,
                productId = prodId,
                productName = prod.name,
                brandCompany = "Emirates Gas",
                detectedFillStatus = CylinderFillStatus.EMPTY
            )
        )
        val summary = SmartExchangeCalculator.computeSummary(fullArab, emptyEmirates)
        assertTrue("Cross-brand return must trigger excess/mismatch error", summary.hasExcessEmptyError)
        assertEquals("Arab Gas pending must remain 2", 2, summary.emptyPendingTotal)
        assertEquals(2, summary.productLines.size)

        // 2. DB-level check: Emirates Gas pending MUST NOT be reduced by an Arab Gas empty return
        val admin = adminUser()
        val staff = firstStaffUser()
        val vehicleId = vehicleIdFor(staff)
        val emiratesFullQr = "CAGAS-EMIR-FULL-1"
        val arabEmptyQr = "CAGAS-ARAB-EMPTY-1"

        // Ensure vehicle has 1 Full opening stock so delivery succeeds cleanly
        assertTrue(
            repository.setOpeningStockForDate(
                scope = StockCalculator.SCOPE_VEHICLE,
                vehicleId = vehicleId,
                productId = prodId,
                date = testDate,
                desiredOpeningFull = 1,
                desiredOpeningEmpty = 0,
                admin = admin
            ) is OperationResult.Success
        )

        db.qrCylinderDao().insert(
            CylinderQrEntity(
                qrCodeId = emiratesFullQr,
                cylinderIdentityId = "ID-EMIR-1",
                companyName = "Emirates Gas",
                productId = prodId,
                productName = prod.name,
                gasCategory = prod.category,
                fillStatus = CylinderFillStatus.FULL,
                locationType = CylinderLocationType.VEHICLE,
                vehicleId = vehicleId,
                vehicleName = "Vehicle"
            )
        )
        db.qrCylinderDao().insert(
            CylinderQrEntity(
                qrCodeId = arabEmptyQr,
                cylinderIdentityId = "ID-ARAB-1",
                companyName = "Arab Gas",
                productId = prodId,
                productName = prod.name,
                gasCategory = prod.category,
                fillStatus = CylinderFillStatus.EMPTY,
                locationType = CylinderLocationType.CUSTOMER,
                customerName = "Brand Test Hotel"
            )
        )

        assertTrue(
            repository.qrSmartCoordinator.commitSmartQrBatch(
                workflow = SmartQrBatchWorkflow.VEHICLE_CUSTOMER_FULL_DELIVERY,
                actor = staff,
                qrCodeIds = listOf(emiratesFullQr),
                businessDate = testDate,
                sourceVehicleId = vehicleId,
                customerName = "Brand Test Hotel"
            ) is OperationResult.Success
        )

        assertTrue(
            repository.qrSmartCoordinator.commitSmartQrBatch(
                workflow = SmartQrBatchWorkflow.CUSTOMER_EMPTY_COLLECTION,
                actor = staff,
                qrCodeIds = listOf(arabEmptyQr),
                businessDate = testDate,
                sourceVehicleId = vehicleId,
                customerName = "Brand Test Hotel"
            ) is OperationResult.Success
        )

        val emiratesPending = openCustomerPendingRecords()
            .filter {
                it.customerName == "Brand Test Hotel" &&
                    QrInventoryAutomationConstants.normalizeBrandKey(it.brandCompany, it.productName) == "EMIRATES GAS"
            }
        assertEquals(
            "Emirates Gas pending must NEVER be offset by Arab Gas empty return",
            1,
            emiratesPending.sumOf { it.emptyPendingQty }
        )
    }

    // -------------------------------------------------------------------------
    // SCENARIO 16: All 7 Staff Accounts Have Smart Batch QR Access & Staff Isolation
    // -------------------------------------------------------------------------
    @Test
    fun scenario16_allStaffAccountsExecuteSmartBatchQr_withStaffIsolation() = runTest {
        val staffList = allStaffUsers()
        val prodId = primaryLpgProductId()
        assertEquals("Expected all 7 seeded Staff accounts", 7, staffList.size)

        staffList.forEachIndexed { idx, staff ->
            val qr = "CAGAS-STAFF-$idx-001"
            val vehId = vehicleIdFor(staff)
            val prod = db.productDao().getProductById(prodId)!!
            db.qrCylinderDao().insert(
                CylinderQrEntity(
                    qrCodeId = qr,
                    cylinderIdentityId = "ID-STAFF-$idx",
                    companyName = "Arab Gas",
                    productId = prodId,
                    productName = prod.name,
                    gasCategory = prod.category,
                    fillStatus = CylinderFillStatus.EMPTY,
                    locationType = CylinderLocationType.CUSTOMER,
                    customerName = "Customer $idx"
                )
            )
            val res = repository.qrSmartCoordinator.commitSmartQrBatch(
                workflow = SmartQrBatchWorkflow.CUSTOMER_EMPTY_COLLECTION,
                actor = staff,
                qrCodeIds = listOf(qr),
                businessDate = testDate,
                sourceVehicleId = vehId,
                customerName = "Customer $idx"
            )
            assertTrue("Staff ${staff.displayName} must be able to run Smart Batch QR: $res", res is OperationResult.Success)
        }

        val allHolds = activeStaffPendingHolds()
        staffList.forEach { staff ->
            val mine = allHolds.filter { it.staffId == staff.id }
            assertEquals("Expected exactly 1 pending empty hold for ${staff.displayName}", 1, mine.size)
        }
    }

    // -------------------------------------------------------------------------
    // SCENARIO 17 & 18: Admin Permissions & Owner/Supervisor Read-Only Enforcement
    // -------------------------------------------------------------------------
    @Test
    fun scenario17_18_ownerAndSupervisorAreStrictlyReadOnly_whileAdminHasFullControl() = runTest {
        val prodId = primaryLpgProductId()
        val owner = ownerUser()
        val supervisor = supervisorUser()

        val ownerBatch = repository.qrSmartCoordinator.commitSmartQrBatch(
            workflow = SmartQrBatchWorkflow.STORE_PURCHASE_FULL,
            actor = owner,
            qrCodeIds = listOf("CAGAS-OWN-1"),
            businessDate = testDate,
            supplierName = "Arab Gas",
            allowedProductIds = setOf(prodId)
        )
        assertTrue("Owner must be blocked from QR batch commit", ownerBatch !is OperationResult.Success)

        val (supInline, _) = repository.qrSmartCoordinator.generateAndBindReplacementQrsInline(
            actor = supervisor,
            productId = prodId,
            count = 1,
            businessDate = testDate
        )
        assertTrue("Supervisor must be blocked from inline QR generation", supInline !is OperationResult.Success)

        val ownerConfirm = repository.qrMasterCoordinator.confirmStorePhysicalEmptyReceivingBatch(
            rawQrCodeIds = listOf("CAGAS-ANY-1"),
            storeActor = owner,
            businessDate = testDate
        )
        assertTrue("Owner must be blocked from Store Receive confirmation", ownerConfirm !is OperationResult.Success)

        val ownerUnlock = repository.grantManualStockPermission(
            admin = owner,
            targetUserId = firstStaffUser().id,
            reason = "Not allowed"
        )
        assertTrue("Owner must be blocked from granting manual stock unlock", ownerUnlock !is OperationResult.Success)
    }

    // -------------------------------------------------------------------------
    // SCENARIO 19: Manual Stock Lock (DEFAULT LOCKED) + Admin Unlock + Audit Log + Re-Lock
    // -------------------------------------------------------------------------
    @Test
    fun scenario19_manualStockLockedByDefault_unlocksWithReason_logsAudit_andRelocks() = runTest {
        val admin = adminUser()
        val staff = firstStaffUser()
        val prodId = primaryLpgProductId()
        val vehicleId = vehicleIdFor(staff)

        // 1. Default state is LOCKED for BOTH Staff and Admin
        assertFalse("Staff must be locked by default", repository.isManualStockUnlockedFor(staff.id))
        assertFalse("Admin must be locked by default", repository.isManualStockUnlockedFor(admin.id))

        val blockedAttempt = repository.recordManualStockTransaction(
            type = TransactionType.STORE_PURCHASE_FULL,
            productId = prodId,
            vehicleId = null,
            quantity = 5,
            businessDate = testDate,
            actor = staff,
            reason = "Unauthorized manual try"
        )
        assertTrue("Manual stock entry must be blocked when locked", blockedAttempt !is OperationResult.Success)

        // 2. Admin grants explicit unlock with mandatory reason
        val grant = repository.grantManualStockPermission(
            admin = admin,
            targetUserId = staff.id,
            reason = "Approved emergency stock audit",
            durationMinutes = 60L
        )
        assertTrue("Admin unlock failed: $grant", grant is OperationResult.Success)
        assertTrue("Staff should now be unlocked", repository.isManualStockUnlockedFor(staff.id))

        // 3. Staff performs manual entry -> succeeds and writes immutable audit log
        // Seed store full first so vehicle receive has stock
        assertTrue(
            repository.setOpeningStockForDate(
                scope = StockCalculator.SCOPE_STORE,
                vehicleId = 0L,
                productId = prodId,
                date = testDate,
                desiredOpeningFull = 10,
                desiredOpeningEmpty = 0,
                admin = admin
            ) is OperationResult.Success
        )

        val allowedEntry = repository.recordManualStockTransaction(
            type = TransactionType.VEHICLE_FULL_RECEIVED,
            productId = prodId,
            vehicleId = vehicleId,
            quantity = 2,
            businessDate = testDate,
            actor = staff,
            reason = "Emergency opening reconciliation"
        )
        assertTrue("Unlocked manual entry should succeed: $allowedEntry", allowedEntry is OperationResult.Success)

        val logs = db.manualStockControlDao().getAllAuditLogsOnce()
        val changeLog = logs.firstOrNull { it.eventKind == "MANUAL_STOCK_CHANGE" && it.usedByUserId == staff.id }
        assertNotNull("Expected MANUAL_STOCK_CHANGE audit log", changeLog)
        assertEquals(admin.displayName, changeLog!!.grantedByAdminName)
        assertEquals(staff.displayName, changeLog.usedByName)
        assertEquals(2, changeLog.deltaQuantity)
        assertTrue(changeLog.reason.contains("Emergency opening reconciliation"))

        // 4. Admin revokes/re-locks permission -> blocked again
        val revoke = repository.revokeManualStockPermission(
            admin = admin,
            targetUserId = staff.id,
            reason = "Audit completed"
        )
        assertTrue("Admin lock/revoke failed: $revoke", revoke is OperationResult.Success)
        assertFalse("Staff must be locked again after revoke", repository.isManualStockUnlockedFor(staff.id))
    }

    // -------------------------------------------------------------------------
    // SCENARIO 20: Offline / Retry Idempotency (Zero Double-Counting)
    // -------------------------------------------------------------------------
    @Test
    fun scenario20_idempotentBatchTransaction_preventsDoubleCountingOnRetry() = runTest {
        val admin = adminUser()
        val prodId = primaryLpgProductId()
        val qrs = listOf("CAGAS-IDEM-0001", "CAGAS-IDEM-0002")
        val fixedBatchId = "BATCH-RETRY-TEST-001"

        val firstAttempt = repository.qrSmartCoordinator.commitSmartQrBatch(
            workflow = SmartQrBatchWorkflow.STORE_PURCHASE_FULL,
            actor = admin,
            qrCodeIds = qrs,
            businessDate = testDate,
            supplierName = "Arab Gas",
            batchTransactionId = fixedBatchId,
            allowedProductIds = setOf(prodId)
        )
        assertTrue("First attempt failed: $firstAttempt", firstAttempt is OperationResult.Success)
        assertEquals(2, storeBalanceFor(prodId).first)

        // Exact retry with same batchTransactionId must not double-add stock
        val retryAttempt = repository.qrSmartCoordinator.commitSmartQrBatch(
            workflow = SmartQrBatchWorkflow.STORE_PURCHASE_FULL,
            actor = admin,
            qrCodeIds = qrs,
            businessDate = testDate,
            supplierName = "Arab Gas",
            batchTransactionId = fixedBatchId,
            allowedProductIds = setOf(prodId)
        )
        assertEquals("Stock must remain exactly 2 after retry ($retryAttempt)", 2, storeBalanceFor(prodId).first)
    }

    // -------------------------------------------------------------------------
    // SCENARIO 21: Safe Non-Destructive Room Migration v15 -> v16
    // -------------------------------------------------------------------------
    @Test
    fun scenario21_safeRoomMigration15To16_preservesAllExistingDataAndCreatesManualLockTables() {
        val dbName = "migration_15_to_16_test.db"
        context.deleteDatabase(dbName)
        val sqliteDb = context.openOrCreateDatabase(dbName, Context.MODE_PRIVATE, null)
        sqliteDb.execSQL("CREATE TABLE IF NOT EXISTS legacy_sentinel (id INTEGER PRIMARY KEY, label TEXT NOT NULL)")
        sqliteDb.execSQL("INSERT INTO legacy_sentinel (id, label) VALUES (1, 'PRESERVED_DATA')")
        sqliteDb.close()

        val helper = FrameworkSQLiteOpenHelperFactory().create(
            androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(15) {
                    override fun onCreate(db: SupportSQLiteDatabase) = Unit
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        val writable = helper.writableDatabase
        ConcordDatabase.MIGRATION_15_16.migrate(writable)

        val legacyCursor = writable.query("SELECT label FROM legacy_sentinel WHERE id = 1")
        assertTrue(legacyCursor.moveToFirst())
        assertEquals("PRESERVED_DATA", legacyCursor.getString(0))
        legacyCursor.close()

        writable.execSQL(
            """
            INSERT INTO manual_stock_permissions (
                targetUserId, targetUserName, targetUserRole, isUnlocked,
                grantedByAdminId, grantedByAdminName, grantReason,
                grantedAtMs, expiresAtMs, revokedByAdminName, revokedAtMs, updatedAtMs
            ) VALUES (7, 'Nadeem', 'STAFF', 0, 1, 'Admin', '', 0, 0, '', 0, 1000)
            """.trimIndent()
        )
        val permCursor = writable.query("SELECT targetUserName, isUnlocked FROM manual_stock_permissions WHERE targetUserId = 7")
        assertTrue(permCursor.moveToFirst())
        assertEquals("Nadeem", permCursor.getString(0))
        assertEquals(0, permCursor.getInt(1))
        permCursor.close()

        writable.close()
        helper.close()
        context.deleteDatabase(dbName)
    }

    // -------------------------------------------------------------------------
    // SCENARIO 22: Full 8-Bucket AutomatedStockSummary End-to-End Reconciliation
    // -------------------------------------------------------------------------
    @Test
    fun scenario22_fullLifecycle_reconcilesAll8AutomatedStockBucketsAccurately() = runTest {
        val admin = adminUser()
        val staff = firstStaffUser()
        val vehicleId = vehicleIdFor(staff)
        val prodId = primaryLpgProductId()

        // Step 1: Purchase 5 Full into Main Store
        val fullQrs = (1..5).map { "CAGAS-E2E-000$it" }
        assertTrue(
            repository.qrSmartCoordinator.commitSmartQrBatch(
                workflow = SmartQrBatchWorkflow.STORE_PURCHASE_FULL,
                actor = admin,
                qrCodeIds = fullQrs,
                businessDate = testDate,
                supplierName = "Arab Gas",
                allowedProductIds = setOf(prodId)
            ) is OperationResult.Success
        )

        // Step 2: Dispatch 4 Full from Store -> Vehicle
        val vehQrs = fullQrs.take(4)
        assertTrue(
            repository.qrSmartCoordinator.commitSmartQrBatch(
                workflow = SmartQrBatchWorkflow.STORE_DISPATCH_TO_VEHICLE,
                actor = admin,
                qrCodeIds = vehQrs,
                businessDate = testDate,
                targetVehicleId = vehicleId
            ) is OperationResult.Success
        )

        // Step 3: Deliver 3 Full from Vehicle -> Customer
        val custQrs = vehQrs.take(3)
        assertTrue(
            repository.qrSmartCoordinator.commitSmartQrBatch(
                workflow = SmartQrBatchWorkflow.VEHICLE_CUSTOMER_FULL_DELIVERY,
                actor = staff,
                qrCodeIds = custQrs,
                businessDate = testDate,
                sourceVehicleId = vehicleId,
                customerName = "Grand Palace Hotel"
            ) is OperationResult.Success
        )

        // Step 4: Customer returns 2 Empty cylinders to Vehicle
        val returning2 = custQrs.take(2)
        returning2.forEach { qr ->
            val c = db.qrCylinderDao().getByQrCodeId(qr)!!
            db.qrCylinderDao().update(c.copy(fillStatus = CylinderFillStatus.EMPTY))
        }
        assertTrue(
            repository.qrSmartCoordinator.commitSmartQrBatch(
                workflow = SmartQrBatchWorkflow.CUSTOMER_EMPTY_COLLECTION,
                actor = staff,
                qrCodeIds = returning2,
                businessDate = testDate,
                sourceVehicleId = vehicleId,
                customerName = "Grand Palace Hotel"
            ) is OperationResult.Success
        )

        val midSummary = repository.computeAutomatedStockSummary()
        assertEquals(1, midSummary.mainStoreFull)
        assertEquals(0, midSummary.mainStoreEmpty)
        assertEquals(1, midSummary.vehicleFull)
        assertEquals(2, midSummary.vehicleEmpty)
        assertEquals(3, midSummary.customerDeliveredFull)
        assertEquals(1, midSummary.customerEmptyPending)
        assertEquals(2, midSummary.staffEmptyReceivePending)
        assertEquals(0, midSummary.supplierReturnedEmpty)

        // Step 5: Store confirms receiving 1 of the 2 returning Empty cylinders
        assertTrue(
            repository.qrMasterCoordinator.confirmStorePhysicalEmptyReceivingBatch(
                rawQrCodeIds = listOf(returning2.first()),
                storeActor = admin,
                businessDate = testDate
            ) is OperationResult.Success
        )

        // Step 6: Store returns that 1 Empty cylinder to Supplier
        assertTrue(
            repository.qrSmartCoordinator.commitSmartQrBatch(
                workflow = SmartQrBatchWorkflow.STORE_SUPPLIER_EMPTY_RETURN,
                actor = admin,
                qrCodeIds = listOf(returning2.first()),
                businessDate = testDate,
                supplierName = "Arab Gas",
                allowedProductIds = setOf(prodId)
            ) is OperationResult.Success
        )

        val finalSummary = repository.computeAutomatedStockSummary()
        assertEquals(1, finalSummary.mainStoreFull)
        assertEquals(0, finalSummary.mainStoreEmpty)
        assertEquals(1, finalSummary.vehicleFull)
        assertEquals(1, finalSummary.vehicleEmpty)
        assertEquals(3, finalSummary.customerDeliveredFull)
        assertEquals(1, finalSummary.customerEmptyPending)
        assertEquals(1, finalSummary.staffEmptyReceivePending)
        assertEquals(1, finalSummary.supplierReturnedEmpty)
    }
}
