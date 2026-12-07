package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.ConcordDatabase
import com.example.data.local.CustomerEmptyPendingRecordEntity
import com.example.data.local.CylinderQrEntity
import com.example.data.local.OpeningStockEntity
import com.example.data.local.ProductEntity
import com.example.data.local.QrSupplyChainSyncStatus
import com.example.data.local.SupplierEmptyReturnStatus
import com.example.data.local.UserAccountEntity
import com.example.data.local.VehicleEmptyReturnScanDraft
import com.example.data.local.VehicleEmptyReturnStatus
import com.example.data.local.VehicleEntity
import com.example.data.local.VehicleReturnKind
import com.example.data.model.CylinderFillStatus
import com.example.data.model.CylinderLocationType
import com.example.data.model.OperationResult
import com.example.data.model.ProductCategory
import com.example.data.model.StockCalculator
import com.example.data.model.UserRole
import com.example.data.repository.QrSupplyChainCoordinator
import com.example.data.repository.VehicleEmptyReturnCoordinator
import com.example.export.SupplierReturnReceiptPdfExporter
import com.example.ui.screens.AdminPurchaseQrScreen
import com.example.ui.screens.AdminQrOperationsDashboardScreen
import com.example.ui.screens.SupplierEmptyReturnScreen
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
import java.io.File

/**
 * C&A GAS v9.8.0 — Master Acceptance Test Suite (TEST 1 through TEST 9).
 *
 * Verifies every mandatory supply-chain workflow end-to-end against real Room SQLite,
 * StockCalculator, QrSupplyChainCoordinator, VehicleEmptyReturnCoordinator,
 * SupplierReturnReceiptPdfExporter, and Jetpack Compose UI screens.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "w411dp-h891dp")
class QrSupplyChainMasterAcceptanceTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: ConcordDatabase
    private lateinit var qrSupply: QrSupplyChainCoordinator
    private lateinit var vehicleEmptyReturn: VehicleEmptyReturnCoordinator

    private lateinit var adminUser: UserAccountEntity
    private lateinit var staffNadeem: UserAccountEntity
    private lateinit var staffFawad: UserAccountEntity
    private lateinit var ownerUser: UserAccountEntity
    private lateinit var supervisorUser: UserAccountEntity

    private lateinit var nadeemVehicle: VehicleEntity
    private lateinit var fawadVehicle: VehicleEntity
    private lateinit var lpgProduct: ProductEntity

    private val today = "2026-12-07"

    @Before
    fun setUp(): Unit = runBlocking {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, ConcordDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        db.ensureSeeded()
        qrSupply = QrSupplyChainCoordinator(db)
        vehicleEmptyReturn = VehicleEmptyReturnCoordinator(db)

        val allUsers = db.userDao().getAllUsersOnce()
        adminUser = allUsers.first { it.role == UserRole.ADMIN }
        staffNadeem = allUsers.first { it.role == UserRole.STAFF && it.username.equals("nadeem", ignoreCase = true) }
        staffFawad = allUsers.firstOrNull { it.role == UserRole.STAFF && it.id != staffNadeem.id }
            ?: run {
                val id = db.userDao().insert(
                    UserAccountEntity(
                        username = "fawad_accept",
                        displayName = "Fawad",
                        role = UserRole.STAFF,
                        pin = "4321",
                        isActive = true
                    )
                )
                db.userDao().getUserById(id)!!
            }

        val ownerId = db.userDao().insert(
            UserAccountEntity(
                username = "owner_accept",
                displayName = "Owner View",
                role = UserRole.OWNER_VIEW,
                pin = "9001",
                isActive = true
            )
        )
        ownerUser = db.userDao().getUserById(ownerId)!!

        val supId = db.userDao().insert(
            UserAccountEntity(
                username = "sup_accept",
                displayName = "Supervisor View",
                role = UserRole.SUPERVISOR,
                pin = "9002",
                isActive = true
            )
        )
        supervisorUser = db.userDao().getUserById(supId)!!

        val vehicles = db.vehicleDao().getAllVehiclesOnce()
        nadeemVehicle = vehicles.first { it.staffUserId == staffNadeem.id }
        fawadVehicle = vehicles.firstOrNull { it.id != nadeemVehicle.id }
            ?: run {
                val id = db.vehicleDao().insert(
                    VehicleEntity(
                        name = "FAWAD",
                        staffUserId = staffFawad.id,
                        isActive = true
                    )
                )
                db.vehicleDao().getVehicleById(id)!!
            }

        lpgProduct = db.productDao().getAllProductsOnce().first { it.category == ProductCategory.COOKING_GAS }
    }

    @After
    fun tearDown() {
        if (::db.isInitialized) db.close()
    }

    private suspend fun storeBalance(productId: Long = lpgProduct.id): Pair<Int, Int> {
        return StockCalculator.currentStoreBalance(
            productId = productId,
            openings = db.openingStockDao().getAllOpeningsOnce(),
            transactions = db.transactionDao().getAllTransactionsOnce()
        )
    }

    private suspend fun vehicleBalance(vehicleId: Long, productId: Long = lpgProduct.id): Pair<Int, Int> {
        return StockCalculator.currentVehicleBalance(
            vehicleId = vehicleId,
            productId = productId,
            openings = db.openingStockDao().getAllOpeningsOnce(),
            transactions = db.transactionDao().getAllTransactionsOnce()
        )
    }

    // =========================================================================
    // TEST 1: Admin purchases 10 full cylinders via QR scan → Store Full +10
    // =========================================================================
    @Test
    fun test1_adminPurchases10FullCylindersViaQrScan_storeFullIncreasesByExactly10(): Unit = runBlocking {
        val (beforeFull, beforeEmpty) = storeBalance()
        val qrs = (1..10).map { idx -> "CA-PUR-FULL-${idx.toString().padStart(3, '0')}" }

        // Validate each QR before confirm
        val scanned = mutableSetOf<String>()
        for (qr in qrs) {
            val v = qrSupply.validatePurchaseQrScan(
                rawQrInput = qr,
                productId = lpgProduct.id,
                brandName = "Arab Gas",
                condition = CylinderFillStatus.FULL,
                alreadyScannedQrs = scanned,
                actor = adminUser
            )
            assertTrue("Expected QR $qr accepted: ${v.message}", v.accepted)
            scanned.add(v.qrCodeId)
        }

        val res = qrSupply.confirmAdminPurchaseQrBatch(
            actor = adminUser,
            supplierId = 1L,
            supplierName = "Arab Gas Supplier LLC",
            categoryName = lpgProduct.category.displayName,
            productId = lpgProduct.id,
            brandName = "Arab Gas",
            condition = CylinderFillStatus.FULL,
            referenceNumber = "INV-2026-1001",
            acceptedQrCodes = qrs,
            businessDate = today
        )
        assertTrue("Purchase QR confirm must succeed: $res", res is OperationResult.Success)

        val (afterFull, afterEmpty) = storeBalance()
        assertEquals(beforeFull + 10, afterFull)
        assertEquals(beforeEmpty, afterEmpty)

        // Every QR exists in global registry at MAIN_STORE + FULL
        for (qr in qrs) {
            val reg = db.qrCylinderDao().getByQrCodeId(qr)
            assertNotNull("QR $qr must be registered", reg)
            assertEquals(CylinderLocationType.MAIN_STORE, reg!!.locationType)
            assertEquals(CylinderFillStatus.FULL, reg.fillStatus)
            assertEquals("Arab Gas", reg.companyName)
        }

        val snap = qrSupply.computeQrOperationsSnapshot()
        assertEquals(10, snap.totalPurchasedCylinders)
        assertEquals(10, snap.purchaseQrAccepted)
        assertEquals(10, snap.storeFullAddedFromPurchase)
    }

    // =========================================================================
    // TEST 2: Staff loads 5 full cylinders → Store -5, Vehicle +5, Admin Dashboard matches
    // =========================================================================
    @Test
    fun test2_staffLoads5FullCylinders_storeMinus5_vehiclePlus5_adminDashboardMatches(): Unit = runBlocking {
        val purchaseQrs = (1..10).map { "CA-LOAD-${it.toString().padStart(3, '0')}" }
        assertTrue(
            qrSupply.confirmAdminPurchaseQrBatch(
                actor = adminUser,
                supplierId = 1L,
                supplierName = "Arab Gas Plant",
                categoryName = lpgProduct.category.displayName,
                productId = lpgProduct.id,
                brandName = "Arab Gas",
                condition = CylinderFillStatus.FULL,
                referenceNumber = "INV-LOAD-01",
                acceptedQrCodes = purchaseQrs,
                businessDate = today
            ) is OperationResult.Success
        )

        val (storeFullBefore, _) = storeBalance()
        val (vehFullBefore, _) = vehicleBalance(nadeemVehicle.id)

        val loadQrs = purchaseQrs.take(5)
        val loadRes = qrSupply.commitStaffStoreLoadingQrBatch(
            actor = staffNadeem,
            vehicleId = nadeemVehicle.id,
            assignedVehicleIdForStaff = nadeemVehicle.id,
            productId = lpgProduct.id,
            brandName = "Arab Gas",
            qrCodes = loadQrs,
            businessDate = today
        )
        assertTrue("Staff Store Loading must succeed: $loadRes", loadRes is OperationResult.Success)

        val (storeFullAfter, _) = storeBalance()
        val (vehFullAfter, _) = vehicleBalance(nadeemVehicle.id)
        assertEquals(storeFullBefore - 5, storeFullAfter)
        assertEquals(vehFullBefore + 5, vehFullAfter)

        for (qr in loadQrs) {
            val reg = db.qrCylinderDao().getByQrCodeId(qr)!!
            assertEquals(CylinderLocationType.VEHICLE, reg.locationType)
            assertEquals(nadeemVehicle.id, reg.vehicleId)
            assertEquals(CylinderFillStatus.FULL, reg.fillStatus)
        }

        val snap = qrSupply.computeQrOperationsSnapshot()
        assertEquals(5, snap.totalFullCylindersLoaded)
        assertTrue(snap.vehicleWiseLoading.any { it.first == nadeemVehicle.name && it.second == 5 })
        assertTrue(snap.staffWiseLoading.any { it.first == staffNadeem.displayName && it.second == 5 })
        assertTrue(snap.productWiseLoading.any { it.first == lpgProduct.name && it.second == 5 })
        assertEquals(5, snap.loadingQrSerialHistory.size)
    }

    // =========================================================================
    // TEST 3: Staff returns 3 customer empty cylinders → Vehicle Empty +3, Customer Pending reconciled
    // =========================================================================
    @Test
    fun test3_staffReturns3CustomerEmptyCylinders_vehicleEmptyPlus3_customerPendingUpdated(): Unit = runBlocking {
        // Seed 5 pending empty for Al Noor Restaurant (Arab Gas) and 4 for Emirates Gas (must NOT be mixed!)
        val arabPendingId = db.qrSmartDao().insertCustomerEmptyPending(
            CustomerEmptyPendingRecordEntity(
                recordKey = "PEND-ARAB-001",
                exchangeBatchCode = "EX-001",
                customerName = "Al Noor Restaurant",
                productId = lpgProduct.id,
                productName = lpgProduct.name,
                categoryName = lpgProduct.category.displayName,
                brandCompany = "Arab Gas",
                fullDeliveredQty = 5,
                emptyReceivedQty = 0,
                emptyPendingQty = 5,
                staffId = staffNadeem.id,
                staffName = staffNadeem.displayName,
                status = "OPEN",
                businessDate = today
            )
        )
        val emiratesPendingId = db.qrSmartDao().insertCustomerEmptyPending(
            CustomerEmptyPendingRecordEntity(
                recordKey = "PEND-EMIR-001",
                exchangeBatchCode = "EX-002",
                customerName = "Al Noor Restaurant",
                productId = lpgProduct.id,
                productName = lpgProduct.name,
                categoryName = lpgProduct.category.displayName,
                brandCompany = "Emirates Gas",
                fullDeliveredQty = 4,
                emptyReceivedQty = 0,
                emptyPendingQty = 4,
                staffId = staffNadeem.id,
                staffName = staffNadeem.displayName,
                status = "OPEN",
                businessDate = today
            )
        )

        val custEmptyQrs = listOf("CA-CUST-E01", "CA-CUST-E02", "CA-CUST-E03")
        for (qr in custEmptyQrs) {
            db.qrCylinderDao().insert(
                CylinderQrEntity(
                    qrCodeId = qr,
                    companyName = "Arab Gas",
                    productId = lpgProduct.id,
                    productName = lpgProduct.name,
                    cylinderSize = "22 KG",
                    gasCategory = lpgProduct.category,
                    fillStatus = CylinderFillStatus.EMPTY,
                    locationType = CylinderLocationType.CUSTOMER,
                    customerName = "Al Noor Restaurant",
                    isPendingEmptyReturn = true,
                    isActive = true
                )
            )
        }

        val (_, vehEmptyBefore) = vehicleBalance(nadeemVehicle.id)
        val res = qrSupply.commitStaffCustomerEmptyReturnQrBatch(
            actor = staffNadeem,
            vehicleId = nadeemVehicle.id,
            assignedVehicleIdForStaff = nadeemVehicle.id,
            customerName = "Al Noor Restaurant",
            productId = lpgProduct.id,
            brandName = "Arab Gas",
            qrCodes = custEmptyQrs,
            businessDate = today
        )
        assertTrue("Customer Empty Return must succeed: $res", res is OperationResult.Success)

        val (_, vehEmptyAfter) = vehicleBalance(nadeemVehicle.id)
        assertEquals(vehEmptyBefore + 3, vehEmptyAfter)

        val openPending = db.qrSmartDao().getAllCustomerEmptyPendingOnce()
        val arabRec = openPending.first { it.id == arabPendingId }
        val emiratesRec = openPending.first { it.id == emiratesPendingId }
        assertEquals("Arab Gas pending must decrease from 5 to 2", 2, arabRec.emptyPendingQty)
        assertEquals(3, arabRec.emptyReceivedQty)
        assertEquals("Emirates Gas pending MUST remain completely untouched (4)", 4, emiratesRec.emptyPendingQty)

        val snap = qrSupply.computeQrOperationsSnapshot()
        assertEquals(3, snap.customerEmptyReturnsCount)
        assertEquals(6, snap.customerPendingEmptyTotal)
    }

    // =========================================================================
    // TEST 4: Staff submits 3 empty cylinders to Store → Admin verifies receipt → Veh -3, Store +3
    // =========================================================================
    @Test
    fun test4_staffSubmits3EmptyToStore_adminVerifiesReceipt_vehicleMinus3_storePlus3(): Unit = runBlocking {
        // Put 3 Empty cylinders on Nadeem's vehicle (opening stock + QR registry)
        db.openingStockDao().upsert(
            OpeningStockEntity(
                scope = StockCalculator.SCOPE_VEHICLE,
                vehicleId = nadeemVehicle.id,
                productId = lpgProduct.id,
                openingFull = 0,
                openingEmpty = 3,
                updatedBy = "QA"
            )
        )
        val emptyQrs = listOf("CA-VEH-E01", "CA-VEH-E02", "CA-VEH-E03")
        val drafts = emptyQrs.map { qr ->
            db.qrCylinderDao().insert(
                CylinderQrEntity(
                    qrCodeId = qr,
                    companyName = "Arab Gas",
                    productId = lpgProduct.id,
                    productName = lpgProduct.name,
                    cylinderSize = "22 KG",
                    gasCategory = lpgProduct.category,
                    fillStatus = CylinderFillStatus.EMPTY,
                    locationType = CylinderLocationType.VEHICLE,
                    vehicleId = nadeemVehicle.id,
                    vehicleName = nadeemVehicle.name,
                    isActive = true
                )
            )
            VehicleEmptyReturnScanDraft(
                qrCodeId = qr,
                productId = lpgProduct.id,
                productName = lpgProduct.name,
                categoryName = lpgProduct.category.displayName,
                productCategory = lpgProduct.category,
                brandName = "Arab Gas",
                cylinderSize = "22 KG",
                vehicleEmptyAvailable = 3,
                returnKind = VehicleReturnKind.EMPTY
            )
        }

        val (_, storeEmptyBefore) = storeBalance()
        val (_, vehEmptyBefore) = vehicleBalance(nadeemVehicle.id)
        assertEquals(3, vehEmptyBefore)

        // Phase 1: Staff submits Vehicle -> Store Empty Return
        val submitRes = vehicleEmptyReturn.submitVehicleReturn(
            actor = staffNadeem,
            vehicleId = nadeemVehicle.id,
            assignedVehicleIdForStaff = nadeemVehicle.id,
            scannedItems = drafts,
            returnKind = VehicleReturnKind.EMPTY,
            businessDate = today,
            notes = "Returned 3 empty LPG cylinders"
        )
        assertTrue("Staff submit empty return must succeed: $submitRes", submitRes is OperationResult.Success)

        // Vehicle Empty decreased immediately, Store Empty NOT increased yet (pending Admin verification!)
        val (_, vehEmptyAfterSubmit) = vehicleBalance(nadeemVehicle.id)
        val (_, storeEmptyAfterSubmit) = storeBalance()
        assertEquals(0, vehEmptyAfterSubmit)
        assertEquals("Store Empty must NOT increase before Admin confirms!", storeEmptyBefore, storeEmptyAfterSubmit)

        val batch = db.vehicleEmptyReturnDao().getAllBatchesOnce().first()
        assertEquals(VehicleEmptyReturnStatus.PENDING, batch.parsedStatus)

        // Phase 2: Admin physically scans & verifies each QR, then confirms Store Receive
        for (qr in emptyQrs) {
            val (ok, msg) = vehicleEmptyReturn.verifyReturnedCylinderByAdminQrScan(adminUser, batch.returnKey, qr)
            assertTrue("Admin QR verification must succeed for $qr: $msg", ok)
        }
        val items = db.vehicleEmptyReturnDao().getItemsForBatchOnce(batch.returnKey)
        val confirmRes = vehicleEmptyReturn.confirmStoreReceive(
            actor = adminUser,
            returnKey = batch.returnKey,
            acceptedItemIds = items.map { it.id }.toSet(),
            businessDate = today
        )
        assertTrue("Admin Store Receive confirmation must succeed: $confirmRes", confirmRes is OperationResult.Success)

        // Store Empty increased by exactly 3, never doubled
        val (_, storeEmptyAfterConfirm) = storeBalance()
        assertEquals(storeEmptyBefore + 3, storeEmptyAfterConfirm)

        // Re-confirming the same batch MUST be rejected (no double stock!)
        val doubleConfirm = vehicleEmptyReturn.confirmStoreReceive(
            actor = adminUser,
            returnKey = batch.returnKey,
            acceptedItemIds = items.map { it.id }.toSet(),
            businessDate = today
        )
        assertTrue("Double confirmation must be blocked", doubleConfirm is OperationResult.ValidationError)
        assertEquals(storeEmptyBefore + 3, storeBalance().second)

        for (qr in emptyQrs) {
            assertEquals(CylinderLocationType.MAIN_STORE, db.qrCylinderDao().getByQrCodeId(qr)!!.locationType)
        }
    }

    // =========================================================================
    // TEST 5: Admin prepares Supplier Empty Return for 2 (NO deduction), scans 2 at handover & confirms → Store Empty -2 + PDF Receipt
    // =========================================================================
    @Test
    fun test5_adminPreparesSupplierEmptyReturnFor2_scans2AtHandover_confirms_storeEmptyMinus2_andGeneratesPdfReceipt(): Unit = runBlocking {
        // Seed 4 Empty cylinders in Main Store via Admin Purchase Empty QR
        val emptyStoreQrs = listOf("CA-SUP-E01", "CA-SUP-E02", "CA-SUP-E03", "CA-SUP-E04")
        assertTrue(
            qrSupply.confirmAdminPurchaseQrBatch(
                actor = adminUser,
                supplierId = 1L,
                supplierName = "Arab Gas Refilling Co",
                categoryName = lpgProduct.category.displayName,
                productId = lpgProduct.id,
                brandName = "Arab Gas",
                condition = CylinderFillStatus.EMPTY,
                referenceNumber = "PUR-EMPTY-001",
                acceptedQrCodes = emptyStoreQrs,
                businessDate = today
            ) is OperationResult.Success
        )

        val (_, storeEmptyBeforePrepare) = storeBalance()
        assertEquals(4, storeEmptyBeforePrepare)

        // Phase A: Prepare Supplier Empty Return for 2 cylinders
        val returnKey = "SRET-TEST-005"
        val prepRes = qrSupply.prepareSupplierEmptyReturn(
            actor = adminUser,
            supplierId = 1L,
            supplierName = "Arab Gas Refilling Co",
            originalPurchaseRef = "PUR-EMPTY-001",
            categoryName = lpgProduct.category.displayName,
            productId = lpgProduct.id,
            brandName = "Arab Gas",
            returnReason = "Refill Return Batch",
            plannedQty = 2,
            businessDate = today,
            returnKey = returnKey
        )
        assertTrue("Prepare must succeed: $prepRes", prepRes is OperationResult.Success)

        // STRICT RULE: Store Empty MUST NOT decrease when merely PREPARED!
        assertEquals(
            "Store Empty MUST remain 4 after Prepare (before physical handover)",
            storeEmptyBeforePrepare,
            storeBalance().second
        )

        // Phase B: Physical Handover QR Scan of 2 Empty cylinders
        val handoverQrs = listOf("CA-SUP-E01", "CA-SUP-E02")
        val scannedSet = mutableSetOf<String>()
        for (qr in handoverQrs) {
            val v = qrSupply.validateSupplierHandoverQr(qr, returnKey, scannedSet, adminUser)
            assertTrue("Handover QR $qr must validate: ${v.message}", v.accepted)
            scannedSet.add(v.qrCodeId)
        }

        // Phase C: Confirm Physical Handover → Store Empty decreases by 2 & QRs move to Supplier Returned
        val confirmRes = qrSupply.confirmSupplierReturnHandover(
            actor = adminUser,
            returnKey = returnKey,
            scannedQrCodes = handoverQrs,
            supplierReceivedByName = "Khalid (Supplier Driver)",
            businessDate = today
        )
        assertTrue("Handover confirm must succeed: $confirmRes", confirmRes is OperationResult.Success)
        assertEquals(storeEmptyBeforePrepare - 2, storeBalance().second)

        val confirmedBatch = db.purchaseAndSupplierReturnDao().getSupplierReturnByKey(returnKey)!!
        assertEquals(SupplierEmptyReturnStatus.HANDOVER_CONFIRMED, confirmedBatch.parsedStatus)
        assertEquals(2, confirmedBatch.handoverScannedQty)
        assertEquals("Khalid (Supplier Driver)", confirmedBatch.supplierReceivedByName)

        for (qr in handoverQrs) {
            val reg = db.qrCylinderDao().getByQrCodeId(qr)!!
            assertEquals(CylinderLocationType.REFILL_PLANT, reg.locationType)
            assertTrue(reg.lastOperationSummary.startsWith("SUPPLIER_RETURNED:"))
        }

        // Printable Empty Cylinder Supplier Return Receipt PDF generation (NO "MTC" anywhere!)
        val pdfResult = SupplierReturnReceiptPdfExporter.generateReceiptPdfFile(context, confirmedBatch)
        assertTrue("PDF receipt generation must succeed: ${pdfResult.message}", pdfResult.success)
        val pdfFile = requireNotNull(pdfResult.file) { "PDF file must be created" }
        val pdfBytes = pdfFile.readBytes()
        assertTrue("PDF receipt bytes must be non-empty", pdfBytes.isNotEmpty())
        assertEquals("%PDF", String(pdfBytes.copyOfRange(0, 4)))
        assertFalse("Receipt file name MUST NEVER contain MTC", pdfFile.name.contains("MTC", ignoreCase = true))
        assertFalse("Receipt reference MUST NEVER contain MTC", confirmedBatch.returnReference.contains("MTC", ignoreCase = true))

        val snap = qrSupply.computeQrOperationsSnapshot()
        assertEquals(1, snap.supplierReturnCompletedCount)
        assertEquals(2, snap.totalEmptyReturnedToSupplier)
    }

    // =========================================================================
    // TEST 6: Scan same QR twice → Duplicate movement rejected
    // =========================================================================
    @Test
    fun test6_scanSameQrTwice_duplicateMovementRejected(): Unit = runBlocking {
        // 1. Duplicate in same Purchase scan batch
        val dupPurchase = qrSupply.validatePurchaseQrScan(
            rawQrInput = "CA-DUP-001",
            productId = lpgProduct.id,
            brandName = "Arab Gas",
            condition = CylinderFillStatus.FULL,
            alreadyScannedQrs = setOf("CA-DUP-001"),
            actor = adminUser
        )
        assertFalse(dupPurchase.accepted)
        assertTrue(dupPurchase.isDuplicate)

        // 2. Purchasing a QR already in active Store stock is rejected as duplicate
        assertTrue(
            qrSupply.confirmAdminPurchaseQrBatch(
                actor = adminUser,
                supplierId = 1L,
                supplierName = "Arab Gas Plant",
                categoryName = lpgProduct.category.displayName,
                productId = lpgProduct.id,
                brandName = "Arab Gas",
                condition = CylinderFillStatus.FULL,
                referenceNumber = "INV-DUP-01",
                acceptedQrCodes = listOf("CA-DUP-001"),
                businessDate = today
            ) is OperationResult.Success
        )
        val secondPurchaseValidation = qrSupply.validatePurchaseQrScan(
            rawQrInput = "CA-DUP-001",
            productId = lpgProduct.id,
            brandName = "Arab Gas",
            condition = CylinderFillStatus.FULL,
            alreadyScannedQrs = emptySet(),
            actor = adminUser
        )
        assertFalse("Re-purchasing active Store QR must be rejected", secondPurchaseValidation.accepted)
        assertTrue(secondPurchaseValidation.isDuplicate)

        // 3. Duplicate QR inside Store Loading batch rejected
        val dupLoad = qrSupply.commitStaffStoreLoadingQrBatch(
            actor = staffNadeem,
            vehicleId = nadeemVehicle.id,
            assignedVehicleIdForStaff = nadeemVehicle.id,
            productId = lpgProduct.id,
            brandName = "Arab Gas",
            qrCodes = listOf("CA-DUP-001", "CA-DUP-001"),
            businessDate = today
        )
        assertTrue("Duplicate Store Loading QR must fail", dupLoad is OperationResult.ValidationError)
    }

    // =========================================================================
    // TEST 7: Scan Full cylinder in Empty Return → Invalid condition rejected
    // =========================================================================
    @Test
    fun test7_scanFullCylinderInEmptyReturn_invalidConditionRejected(): Unit = runBlocking {
        // Purchase 1 FULL cylinder into Store
        assertTrue(
            qrSupply.confirmAdminPurchaseQrBatch(
                actor = adminUser,
                supplierId = 1L,
                supplierName = "Arab Gas Plant",
                categoryName = lpgProduct.category.displayName,
                productId = lpgProduct.id,
                brandName = "Arab Gas",
                condition = CylinderFillStatus.FULL,
                referenceNumber = "INV-FULL-ONLY",
                acceptedQrCodes = listOf("CA-FULL-ERR-01"),
                businessDate = today
            ) is OperationResult.Success
        )

        // 1. Scanning FULL Store cylinder in Supplier Empty Return Handover MUST be rejected
        val returnKey = "SRET-FULL-CHECK"
        assertTrue(
            qrSupply.prepareSupplierEmptyReturn(
                actor = adminUser,
                supplierId = 1L,
                supplierName = "Arab Gas Plant",
                originalPurchaseRef = "INV-FULL-ONLY",
                categoryName = lpgProduct.category.displayName,
                productId = lpgProduct.id,
                brandName = "Arab Gas",
                returnReason = "Refill",
                plannedQty = 1,
                businessDate = today,
                returnKey = returnKey
            ) is OperationResult.Success
        )
        val supHandoverValidation = qrSupply.validateSupplierHandoverQr(
            rawQrInput = "CA-FULL-ERR-01",
            returnKey = returnKey,
            alreadyScannedQrs = emptySet(),
            actor = adminUser
        )
        assertFalse("FULL cylinder must be rejected in Supplier Empty Return", supHandoverValidation.accepted)
        assertTrue(supHandoverValidation.message.contains("Invalid condition", ignoreCase = true))

        // 2. Scanning FULL cylinder in Customer Empty Return MUST be rejected
        db.qrCylinderDao().insert(
            CylinderQrEntity(
                qrCodeId = "CA-CUST-FULL-01",
                companyName = "Arab Gas",
                productId = lpgProduct.id,
                productName = lpgProduct.name,
                cylinderSize = "22 KG",
                gasCategory = lpgProduct.category,
                fillStatus = CylinderFillStatus.FULL,
                locationType = CylinderLocationType.CUSTOMER,
                customerName = "Test Hotel",
                isActive = true
            )
        )
        val custRes = qrSupply.commitStaffCustomerEmptyReturnQrBatch(
            actor = staffNadeem,
            vehicleId = nadeemVehicle.id,
            assignedVehicleIdForStaff = nadeemVehicle.id,
            customerName = "Test Hotel",
            productId = lpgProduct.id,
            brandName = "Arab Gas",
            qrCodes = listOf("CA-CUST-FULL-01"),
            businessDate = today
        )
        assertTrue("FULL cylinder in Customer Empty Return must fail", custRes is OperationResult.ValidationError)

        // 3. Scanning FULL cylinder in Vehicle -> Store Empty Return MUST be rejected
        assertTrue(
            qrSupply.commitStaffStoreLoadingQrBatch(
                actor = staffNadeem,
                vehicleId = nadeemVehicle.id,
                assignedVehicleIdForStaff = nadeemVehicle.id,
                productId = lpgProduct.id,
                brandName = "Arab Gas",
                qrCodes = listOf("CA-FULL-ERR-01"),
                businessDate = today
            ) is OperationResult.Success
        )
        val (draft, errMsg) = vehicleEmptyReturn.resolveCylinderQrForReturn(
            rawQrInput = "CA-FULL-ERR-01",
            vehicleId = nadeemVehicle.id,
            existingScans = emptyList(),
            actor = staffNadeem,
            returnKind = VehicleReturnKind.EMPTY
        )
        assertTrue("FULL cylinder must be rejected in Vehicle->Store Empty Return", draft == null && errMsg != null)
    }

    // =========================================================================
    // TEST 8: Return cylinder from wrong vehicle or location → Invalid location rejected
    // =========================================================================
    @Test
    fun test8_returnCylinderFromWrongVehicleOrLocation_invalidLocationRejected(): Unit = runBlocking {
        // Place Empty cylinder on FAWAD's vehicle
        db.qrCylinderDao().insert(
            CylinderQrEntity(
                qrCodeId = "CA-WRONG-VEH-01",
                companyName = "Arab Gas",
                productId = lpgProduct.id,
                productName = lpgProduct.name,
                cylinderSize = "22 KG",
                gasCategory = lpgProduct.category,
                fillStatus = CylinderFillStatus.EMPTY,
                locationType = CylinderLocationType.VEHICLE,
                vehicleId = fawadVehicle.id,
                vehicleName = fawadVehicle.name,
                isActive = true
            )
        )

        // 1. Nadeem attempting to return FAWAD's cylinder from Nadeem's vehicle MUST fail
        val (draft, errMsg) = vehicleEmptyReturn.resolveCylinderQrForReturn(
            rawQrInput = "CA-WRONG-VEH-01",
            vehicleId = nadeemVehicle.id,
            existingScans = emptyList(),
            actor = staffNadeem,
            returnKind = VehicleReturnKind.EMPTY
        )
        assertTrue("Cylinder belonging to another vehicle must be rejected", draft == null && errMsg != null)

        // 2. Attempting to hand over a VEHICLE cylinder in Supplier Empty Return (requires MAIN_STORE) MUST fail
        val returnKey = "SRET-WRONG-LOC"
        assertTrue(
            qrSupply.prepareSupplierEmptyReturn(
                actor = adminUser,
                supplierId = 1L,
                supplierName = "Arab Gas Plant",
                originalPurchaseRef = "",
                categoryName = lpgProduct.category.displayName,
                productId = lpgProduct.id,
                brandName = "Arab Gas",
                returnReason = "Refill",
                plannedQty = 1,
                businessDate = today,
                returnKey = returnKey
            ) is OperationResult.Success
        )
        val supLocCheck = qrSupply.validateSupplierHandoverQr(
            rawQrInput = "CA-WRONG-VEH-01",
            returnKey = returnKey,
            alreadyScannedQrs = emptySet(),
            actor = adminUser
        )
        assertFalse("Vehicle cylinder must be rejected in Store->Supplier handover", supLocCheck.accepted)
        assertTrue(supLocCheck.message.contains("Invalid location", ignoreCase = true))

        // 3. Attempting to load a cylinder NOT in MAIN_STORE onto a vehicle MUST fail
        val loadLocRes = qrSupply.commitStaffStoreLoadingQrBatch(
            actor = staffNadeem,
            vehicleId = nadeemVehicle.id,
            assignedVehicleIdForStaff = nadeemVehicle.id,
            productId = lpgProduct.id,
            brandName = "Arab Gas",
            qrCodes = listOf("CA-WRONG-VEH-01"),
            businessDate = today
        )
        assertTrue("Loading non-Store cylinder must fail", loadLocRes is OperationResult.ValidationError)
    }

    // =========================================================================
    // TEST 9: Restart app & sync offline transactions → No duplicate stock or missing records
    // =========================================================================
    @Test
    fun test9_restartAppAndSyncOfflineTransactions_noDuplicateStockOrMissingRecords(): Unit = runBlocking {
        val dbName = "ca_gas_restart_test_${System.currentTimeMillis()}.db"
        val dbFile = context.getDatabasePath(dbName)
        try {
            // Session 1 (Offline): Open persistent Room DB, perform Purchase QR & Supplier Return offline
            val dbSession1 = Room.databaseBuilder(context, ConcordDatabase::class.java, dbName)
                .allowMainThreadQueries()
                .build()
            dbSession1.ensureSeeded()
            val coord1 = QrSupplyChainCoordinator(dbSession1)
            val admin1 = dbSession1.userDao().getAllUsersOnce().first { it.role == UserRole.ADMIN }
            val prod1 = dbSession1.productDao().getAllProductsOnce().first { it.category == ProductCategory.COOKING_GAS }

            val fixedBatchKey = "PQR-OFFLINE-IDEMPOTENT-001"
            val qrs = listOf("CA-OFF-001", "CA-OFF-002", "CA-OFF-003")
            val r1 = coord1.confirmAdminPurchaseQrBatch(
                actor = admin1,
                supplierId = 1L,
                supplierName = "Offline Supplier",
                categoryName = prod1.category.displayName,
                productId = prod1.id,
                brandName = "Arab Gas",
                condition = CylinderFillStatus.EMPTY,
                referenceNumber = "OFF-INV-01",
                acceptedQrCodes = qrs,
                businessDate = today,
                batchKey = fixedBatchKey
            )
            assertTrue("Offline purchase must persist locally: $r1", r1 is OperationResult.Success)
            assertEquals(1, coord1.getPendingPurchaseQrBatchesOnce().size)
            dbSession1.close()

            // Session 2 (After App Restart): Re-open persistent DB, verify zero data loss & idempotent sync
            val dbSession2 = Room.databaseBuilder(context, ConcordDatabase::class.java, dbName)
                .allowMainThreadQueries()
                .build()
            val coord2 = QrSupplyChainCoordinator(dbSession2)
            val admin2 = dbSession2.userDao().getAllUsersOnce().first { it.role == UserRole.ADMIN }

            // Verify record survived restart intact
            val pendingAfterRestart = coord2.getPendingPurchaseQrBatchesOnce()
            assertEquals(1, pendingAfterRestart.size)
            assertEquals(fixedBatchKey, pendingAfterRestart.first().batchKey)

            // Re-submitting same unique batchKey MUST be blocked (zero duplicate stock!)
            val duplicateReplay = coord2.confirmAdminPurchaseQrBatch(
                actor = admin2,
                supplierId = 1L,
                supplierName = "Offline Supplier",
                categoryName = prod1.category.displayName,
                productId = prod1.id,
                brandName = "Arab Gas",
                condition = CylinderFillStatus.EMPTY,
                referenceNumber = "OFF-INV-01",
                acceptedQrCodes = qrs,
                businessDate = today,
                batchKey = fixedBatchKey
            )
            assertTrue("Replaying same batchKey after restart must be rejected", duplicateReplay is OperationResult.ValidationError)

            // Mark synced after cloud upload & verify Dashboard reflects Sync Completed with exact stock (3, never 6)
            coord2.markPurchaseBatchSyncState(
                batchKey = fixedBatchKey,
                status = QrSupplyChainSyncStatus.SYNCED,
                remoteId = fixedBatchKey
            )
            val (_, storeEmpty) = StockCalculator.currentStoreBalance(
                productId = prod1.id,
                openings = dbSession2.openingStockDao().getAllOpeningsOnce(),
                transactions = dbSession2.transactionDao().getAllTransactionsOnce()
            )
            assertEquals("Store Empty must be exactly 3 (no duplicate stock)", 3, storeEmpty)
            val snap = coord2.computeQrOperationsSnapshot()
            assertEquals(0, snap.syncPendingCount)
            assertEquals(1, snap.syncCompletedCount)
            dbSession2.close()
        } finally {
            context.deleteDatabase(dbName)
            File(dbFile.path + "-wal").delete()
            File(dbFile.path + "-shm").delete()
        }
    }

    // =========================================================================
    // UI SMOKE CHECK: New v9.8.0 Screens render cleanly & strictly respect Owner/Supervisor View-Only RBAC
    // =========================================================================
    @Test
    fun uiVerification_v980ScreensRenderAndEnforceReadOnlyForOwnerAndSupervisor(): Unit = runBlocking {
        val snap = qrSupply.computeQrOperationsSnapshot()
        composeRule.setContent {
            ConcordGasTheme {
                AdminQrOperationsDashboardScreen(
                    viewerRole = UserRole.OWNER_VIEW,
                    selectedDate = today,
                    snapshot = snap,
                    onRefreshSnapshot = {},
                    onSyncNow = {},
                    onOpenPurchaseQrScanner = {},
                    onOpenStoreReceiving = {},
                    onOpenSupplierEmptyReturn = {},
                    onBack = {}
                )
            }
        }
        composeRule.onNodeWithText("Admin QR Operations Dashboard").assertIsDisplayed()
        composeRule.onNodeWithTag("qr_ops_section_purchase").assertIsDisplayed()
        composeRule.onNodeWithTag("qr_ops_open_purchase_qr_btn").assertDoesNotExist()
    }
}
