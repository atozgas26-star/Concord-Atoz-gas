package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AntiTheftAlertType
import com.example.data.local.ConcordDatabase
import com.example.data.local.CylinderQrEntity
import com.example.data.local.OpeningStockEntity
import com.example.data.local.ProductEntity
import com.example.data.local.UserAccountEntity
import com.example.data.local.VehicleEntity
import com.example.data.model.BatchScanStatus
import com.example.data.model.CylinderFillStatus
import com.example.data.model.CylinderLifecycleStatus
import com.example.data.model.CylinderLocationType
import com.example.data.model.DirectSalePaymentMethod
import com.example.data.model.DirectSalePaymentStatus
import com.example.data.model.OperationResult
import com.example.data.model.ProductCategory
import com.example.data.model.SmartExchangeOperation
import com.example.data.model.StaffFeaturePermission
import com.example.data.model.TransactionType
import com.example.data.model.UserRole
import com.example.data.repository.SmartExchangeSystemCoordinator
import com.example.ui.components.SmartExchangeDashboardCard
import com.example.ui.screens.SmartExchangeScreen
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
 * **C&A GAS – COMPLETE SMART EXCHANGE SYSTEM UPDATE (v10.2.0) ACCEPTANCE TEST SUITE**
 *
 * Covers ALL 12 mandatory tests (TEST 1 – TEST 12) plus Room v27 -> v28 non-destructive migration:
 *  - TEST 1: Full Delivery + Same-Product Empty Collection in ONE transaction (pending Store receive)
 *  - TEST 2: Full Delivery + Cross-Product Empty Collection (Full Oxygen + Empty Nitrogen) in ONE TX
 *  - TEST 3: Store Physical Receive Scan transitions Pending -> STORE_EMPTY_RECEIVED (+1 Store Empty ONCE)
 *  - TEST 4: Independent Operation 2 (Empty Cylinder Collection) + Store Receive
 *  - TEST 5: Independent Operation 3 (Direct Full Cylinder Sale — Paid Purchase, ZERO empty return, blocks resale)
 *  - TEST 6: Independent Operation 4 (Old Empty Collection – Customer) + Store Receive + Separate History
 *  - TEST 7: Duplicate QR Scan Prevention (same draft, cross-list, already-collected, already-delivered)
 *  - TEST 8: Wrong Product, Wrong Fill Status, Unknown QR & Retired QR Rejection with Audit Logs
 *  - TEST 9: Multi-Category Strict Filtering & Brand Balance Separation (Arab Gas vs Emirates Gas, Industrial, MCG)
 *  - TEST 10: RBAC & Identical Admin/Staff Smart Exchange Dashboard Card + Restricted Manual Edit Guard
 *  - TEST 11: Atomic Rollback on Mid-Transaction Failure & Idempotency Guard
 *  - TEST 12: End-to-End Compose UI Flow across Operations + Review + One-Click Confirm & Store Receive
 *  - TEST 13: Room v27 -> v28 Non-Destructive Migration Preservation
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp")
class SmartExchangeSystemUpdateTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: ConcordDatabase
    private lateinit var repository: com.example.data.repository.InventoryRepository
    private lateinit var coordinator: SmartExchangeSystemCoordinator

    private lateinit var adminUser: UserAccountEntity
    private lateinit var staffUser: UserAccountEntity
    private lateinit var ownerUser: UserAccountEntity
    private lateinit var vehicle1: VehicleEntity

    private lateinit var lpg22Product: ProductEntity
    private lateinit var oxygenProduct: ProductEntity
    private lateinit var nitrogenProduct: ProductEntity
    private lateinit var mcg22Product: ProductEntity

    private val testDate = "2026-12-08"

    @Before
    fun setup() = runBlocking {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, ConcordDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = com.example.data.repository.InventoryRepository(db)
        repository.initializeDatabase()
        coordinator = repository.smartExchangeSystemCoordinator

        adminUser = db.userDao().getAllUsersOnce().first { it.role == UserRole.ADMIN }
        staffUser = db.userDao().getAllUsersOnce().first { it.role == UserRole.STAFF }
        ownerUser = db.userDao().getAllUsersOnce().firstOrNull { it.role == UserRole.OWNER_VIEW }
            ?: UserAccountEntity(
                id = 998L,
                username = "owner_view",
                displayName = "Owner View",
                pinHash = "hash",
                role = UserRole.OWNER_VIEW
            )

        val vehicles = db.vehicleDao().getAllVehiclesOnce()
        vehicle1 = vehicles.firstOrNull { it.staffUserId == staffUser.id } ?: vehicles.first()

        val allProducts = db.productDao().getAllProductsOnce().filter { it.isActive }
        lpg22Product = allProducts.first { it.category == ProductCategory.COOKING_GAS }
        val indProducts = allProducts.filter { it.category == ProductCategory.INDUSTRIAL_GAS }
        oxygenProduct = indProducts.firstOrNull { it.name.contains("Oxygen", ignoreCase = true) } ?: indProducts[0]
        nitrogenProduct = indProducts.firstOrNull { it.name.contains("Nitrogen", ignoreCase = true) }
            ?: indProducts.first { it.id != oxygenProduct.id }
        mcg22Product = allProducts.firstOrNull { it.category == ProductCategory.MCG_CUTTING_GAS }
            ?: run {
                val id = db.productDao().insert(
                    ProductEntity(
                        category = ProductCategory.MCG_CUTTING_GAS,
                        name = "MCG 22 KG",
                        cylinderSizeKg = "22 KG",
                        isActive = true
                    )
                )
                db.productDao().getAllProductsOnce().first { it.id == id }
            }

        // Seed opening balances (Main Store + Staff Assigned Vehicle)
        listOf(lpg22Product, oxygenProduct, nitrogenProduct, mcg22Product).forEach { prod ->
            repository.setOpeningStockForDate(
                scope = com.example.data.model.StockCalculator.SCOPE_STORE,
                vehicleId = 0L,
                productId = prod.id,
                date = testDate,
                desiredOpeningFull = 10,
                desiredOpeningEmpty = 0,
                admin = adminUser
            )
            repository.setOpeningStockForDate(
                scope = com.example.data.model.StockCalculator.SCOPE_VEHICLE,
                vehicleId = vehicle1.id,
                productId = prod.id,
                date = testDate,
                desiredOpeningFull = 5,
                desiredOpeningEmpty = 0,
                admin = adminUser
            )
        }
    }

    @After
    fun teardown() {
        db.close()
    }

    private suspend fun seedCylinder(
        qrCodeId: String,
        product: ProductEntity,
        companyName: String = "C&A GAS",
        fillStatus: CylinderFillStatus,
        locationType: CylinderLocationType,
        lifecycleStatus: CylinderLifecycleStatus,
        vehicleId: Long? = null,
        customerName: String = "",
        isActive: Boolean = true,
        replacedBy: String = ""
    ) {
        db.qrCylinderDao().insert(
            CylinderQrEntity(
                qrCodeId = qrCodeId,
                productId = product.id,
                productName = product.name,
                companyName = companyName,
                cylinderSize = product.name,
                fillStatus = fillStatus,
                locationType = locationType,
                vehicleId = vehicleId,
                vehicleName = if (vehicleId == vehicle1.id) vehicle1.name else "",
                customerName = customerName,
                lifecycleStatus = lifecycleStatus.name,
                isActive = isActive,
                replacedByQrCodeId = replacedBy
            )
        )
    }

    private suspend fun storeEmptyInwardCount(productId: Long): Int =
        db.transactionDao().getAllTransactionsOnce()
            .filter { it.productId == productId && it.type == TransactionType.STORE_EMPTY_INWARD }
            .sumOf { it.quantity }

    private suspend fun fullOutwardCount(productId: Long): Int =
        db.transactionDao().getAllTransactionsOnce()
            .filter {
                it.productId == productId && (
                    it.type == TransactionType.VEHICLE_CUSTOMER_SALE ||
                        it.type == TransactionType.STORE_FULL_DISPATCH_DIRECT
                    )
            }
            .sumOf { it.quantity }

    // =========================================================================
    // TEST 1: SAME-PRODUCT FULL DELIVERY + EMPTY COLLECTION IN ONE TRANSACTION
    // =========================================================================
    @Test
    fun test01_fullDeliveryAndSameProductEmptyCollection_singleTx_pendingStoreReceive() = runBlocking {
        seedCylinder("CA-LPG-F1", lpg22Product, "Arab Gas", CylinderFillStatus.FULL, CylinderLocationType.VEHICLE, CylinderLifecycleStatus.AVAILABLE_FULL, vehicleId = vehicle1.id)
        seedCylinder("CA-LPG-E1", lpg22Product, "Arab Gas", CylinderFillStatus.EMPTY, CylinderLocationType.CUSTOMER, CylinderLifecycleStatus.DELIVERED_TO_CUSTOMER, customerName = "Al Noor Restaurant")

        val res = coordinator.commitFullCylinderDeliveryAtomic(
            actor = staffUser,
            customerName = "Al Noor Restaurant",
            customerPhone = "0501234567",
            selectedFullProductIds = setOf(lpg22Product.id),
            selectedEmptyProductIds = setOf(lpg22Product.id),
            fullQrCodeIds = listOf("CA-LPG-F1"),
            emptyQrCodeIds = listOf("CA-LPG-E1"),
            sourceVehicleId = vehicle1.id,
            businessDate = testDate,
            transactionId = "SMX-DEL-TEST01"
        )
        assertTrue("Expected success, got $res", res is OperationResult.Success)
        assertTrue((res as OperationResult.Success).message.contains("SMX-DEL-TEST01"))

        val fullCyl = db.qrCylinderDao().getByQrCodeId("CA-LPG-F1")!!
        val emptyCyl = db.qrCylinderDao().getByQrCodeId("CA-LPG-E1")!!
        assertEquals(CylinderLifecycleStatus.DELIVERED_TO_CUSTOMER.name, fullCyl.lifecycleStatus)
        assertEquals(CylinderLocationType.CUSTOMER, fullCyl.locationType)
        assertEquals(CylinderLifecycleStatus.CUSTOMER_RETURNED_PENDING_STORE.name, emptyCyl.lifecycleStatus)

        // Full stock deducted by 1; Store Empty Stock MUST STILL BE 0 until Store physical scan!
        assertEquals(1, fullOutwardCount(lpg22Product.id))
        assertEquals(0, storeEmptyInwardCount(lpg22Product.id))
        assertNotNull(db.pendingEmptyReturnDao().getActiveHoldByQr("CA-LPG-E1"))
    }

    // =========================================================================
    // TEST 2: CROSS-PRODUCT FULL OXYGEN + EMPTY NITROGEN IN ONE TRANSACTION
    // =========================================================================
    @Test
    fun test02_crossProductDelivery_fullOxygenAndEmptyNitrogen_singleTx_noStockMixing() = runBlocking {
        seedCylinder("CA-OXY-F1", oxygenProduct, "C&A Industrial", CylinderFillStatus.FULL, CylinderLocationType.MAIN_STORE, CylinderLifecycleStatus.AVAILABLE_FULL)
        seedCylinder("CA-NIT-E1", nitrogenProduct, "C&A Industrial", CylinderFillStatus.EMPTY, CylinderLocationType.CUSTOMER, CylinderLifecycleStatus.DELIVERED_TO_CUSTOMER, customerName = "Gulf Fab LLC")

        val res = coordinator.commitFullCylinderDeliveryAtomic(
            actor = adminUser,
            customerName = "Gulf Fab LLC",
            customerPhone = "0559998888",
            selectedFullProductIds = setOf(oxygenProduct.id),
            selectedEmptyProductIds = setOf(nitrogenProduct.id),
            fullQrCodeIds = listOf("CA-OXY-F1"),
            emptyQrCodeIds = listOf("CA-NIT-E1"),
            sourceVehicleId = null,
            businessDate = testDate,
            transactionId = "SMX-DEL-TEST02"
        )
        assertTrue("Cross-product delivery must succeed, got $res", res is OperationResult.Success)

        // Verify strict separation: Oxygen Full deducted by 1; Nitrogen Full untouched (0)
        assertEquals(1, fullOutwardCount(oxygenProduct.id))
        assertEquals(0, fullOutwardCount(nitrogenProduct.id))

        // Nitrogen cylinder keeps its exact Nitrogen product identity & moves to CUSTOMER_RETURNED_PENDING_STORE
        val nitCyl = db.qrCylinderDao().getByQrCodeId("CA-NIT-E1")!!
        assertEquals(nitrogenProduct.id, nitCyl.productId)
        assertEquals("Nitrogen", nitCyl.productName)
        assertEquals(CylinderLifecycleStatus.CUSTOMER_RETURNED_PENDING_STORE.name, nitCyl.lifecycleStatus)

        // Store Empty Stock for BOTH Oxygen and Nitrogen must still be 0 before Store physical scan
        assertEquals(0, storeEmptyInwardCount(oxygenProduct.id))
        assertEquals(0, storeEmptyInwardCount(nitrogenProduct.id))
    }

    // =========================================================================
    // TEST 3: STORE PHYSICAL RECEIPT SCAN (+1 STORE EMPTY ONCE, DUPLICATE BLOCKED)
    // =========================================================================
    @Test
    fun test03_storePhysicalReceive_updatesStoreEmptyOnce_andBlocksDuplicateReceipt() = runBlocking {
        seedCylinder("CA-OXY-F2", oxygenProduct, "C&A Industrial", CylinderFillStatus.FULL, CylinderLocationType.MAIN_STORE, CylinderLifecycleStatus.AVAILABLE_FULL)
        seedCylinder("CA-NIT-E2", nitrogenProduct, "C&A Industrial", CylinderFillStatus.EMPTY, CylinderLocationType.CUSTOMER, CylinderLifecycleStatus.DELIVERED_TO_CUSTOMER, customerName = "Gulf Fab LLC")

        val delivery = coordinator.commitFullCylinderDeliveryAtomic(
            actor = adminUser,
            customerName = "Gulf Fab LLC",
            customerPhone = "",
            selectedFullProductIds = setOf(oxygenProduct.id),
            selectedEmptyProductIds = setOf(nitrogenProduct.id),
            fullQrCodeIds = listOf("CA-OXY-F2"),
            emptyQrCodeIds = listOf("CA-NIT-E2"),
            sourceVehicleId = null,
            businessDate = testDate
        )
        assertTrue(delivery is OperationResult.Success)
        assertEquals(0, storeEmptyInwardCount(nitrogenProduct.id))

        // First Store physical scan succeeds and increases Nitrogen Store Empty Stock by +1
        val firstReceive = coordinator.confirmStorePhysicalReceiveQrAtomic(
            actor = adminUser,
            rawQrCodeId = "CA-NIT-E2",
            businessDate = testDate
        )
        assertTrue("First Store receive should succeed: $firstReceive", firstReceive is OperationResult.Success)
        assertEquals(1, storeEmptyInwardCount(nitrogenProduct.id))
        assertEquals(0, storeEmptyInwardCount(oxygenProduct.id))
        val receivedCyl = db.qrCylinderDao().getByQrCodeId("CA-NIT-E2")!!
        assertEquals(CylinderLifecycleStatus.STORE_EMPTY_RECEIVED.name, receivedCyl.lifecycleStatus)
        assertEquals(CylinderLocationType.MAIN_STORE, receivedCyl.locationType)

        // Second Store physical scan of SAME QR MUST be blocked (no double count!)
        val secondReceive = coordinator.confirmStorePhysicalReceiveQrAtomic(
            actor = adminUser,
            rawQrCodeId = "CA-NIT-E2",
            businessDate = testDate
        )
        assertTrue("Second Store receive must be rejected", secondReceive is OperationResult.ValidationError)
        assertEquals(1, storeEmptyInwardCount(nitrogenProduct.id))
    }

    // =========================================================================
    // TEST 4: INDEPENDENT OPERATION 2 – EMPTY CYLINDER COLLECTION
    // =========================================================================
    @Test
    fun test04_standaloneEmptyCollection_marksPendingUntilStoreReceive() = runBlocking {
        seedCylinder("CA-MCG-E1", mcg22Product, "C&A MCG", CylinderFillStatus.EMPTY, CylinderLocationType.CUSTOMER, CylinderLifecycleStatus.DELIVERED_TO_CUSTOMER, customerName = "Metro Steel")
        seedCylinder("CA-MCG-E2", mcg22Product, "C&A MCG", CylinderFillStatus.EMPTY, CylinderLocationType.CUSTOMER, CylinderLifecycleStatus.DELIVERED_TO_CUSTOMER, customerName = "Metro Steel")

        val res = coordinator.commitStandaloneEmptyCollectionAtomic(
            actor = staffUser,
            customerName = "Metro Steel",
            customerPhone = "0527771111",
            selectedProductIds = setOf(mcg22Product.id),
            emptyQrCodeIds = listOf("CA-MCG-E1", "CA-MCG-E2"),
            sourceVehicleId = vehicle1.id,
            businessDate = testDate
        )
        assertTrue("Standalone empty collection should succeed: $res", res is OperationResult.Success)
        assertEquals(0, storeEmptyInwardCount(mcg22Product.id))
        assertEquals(CylinderLifecycleStatus.CUSTOMER_RETURNED_PENDING_STORE.name, db.qrCylinderDao().getByQrCodeId("CA-MCG-E1")!!.lifecycleStatus)
        assertEquals(CylinderLifecycleStatus.CUSTOMER_RETURNED_PENDING_STORE.name, db.qrCylinderDao().getByQrCodeId("CA-MCG-E2")!!.lifecycleStatus)

        // Confirm Store receipt for both -> +2 Store Empty Stock
        assertTrue(coordinator.confirmStorePhysicalReceiveQrAtomic(adminUser, "CA-MCG-E1", testDate) is OperationResult.Success)
        assertTrue(coordinator.confirmStorePhysicalReceiveQrAtomic(adminUser, "CA-MCG-E2", testDate) is OperationResult.Success)
        assertEquals(2, storeEmptyInwardCount(mcg22Product.id))
    }

    // =========================================================================
    // TEST 5: INDEPENDENT OPERATION 3 – DIRECT FULL CYLINDER SALE (NO EMPTY RETURN!)
    // =========================================================================
    @Test
    fun test05_directFullSale_transfersOwnership_zeroEmptyReturn_andBlocksResale() = runBlocking {
        seedCylinder("CA-SALE-F1", lpg22Product, "Emirates Gas", CylinderFillStatus.FULL, CylinderLocationType.MAIN_STORE, CylinderLifecycleStatus.AVAILABLE_FULL)
        seedCylinder("CA-SALE-F2", lpg22Product, "Emirates Gas", CylinderFillStatus.FULL, CylinderLocationType.MAIN_STORE, CylinderLifecycleStatus.AVAILABLE_FULL)

        val saleRes = coordinator.commitDirectFullSaleAtomic(
            actor = adminUser,
            customerName = "Oasis Catering LLC",
            customerPhone = "0508884444",
            selectedProductIds = setOf(lpg22Product.id),
            fullQrCodeIds = listOf("CA-SALE-F1", "CA-SALE-F2"),
            unitSalePrice = 245.50,
            paymentMethod = DirectSalePaymentMethod.CARD,
            paymentStatus = DirectSalePaymentStatus.PAID,
            sourceVehicleId = null,
            businessDate = testDate
        )
        assertTrue("Direct Full Sale should succeed: $saleRes", saleRes is OperationResult.Success)

        // Full stock deducted by 2; ZERO empty holds or store empty stock created
        assertEquals(2, fullOutwardCount(lpg22Product.id))
        assertEquals(0, storeEmptyInwardCount(lpg22Product.id))
        assertTrue(db.pendingEmptyReturnDao().getAllOnce().none { it.status == "PENDING_STORE_RECEIVING" })

        // Both cylinders marked SOLD_TO_CUSTOMER with ownerCustomerName
        val sold1 = db.qrCylinderDao().getByQrCodeId("CA-SALE-F1")!!
        assertEquals(CylinderLifecycleStatus.SOLD_TO_CUSTOMER.name, sold1.lifecycleStatus)
        assertEquals("Oasis Catering LLC", sold1.ownerCustomerName)

        // Direct sale ledger persisted with exact auto-calculated total (2 * 245.50 = 491.00)
        val sales = db.smartExchangeDirectSaleDao().getAllSalesOnce()
        assertEquals(1, sales.size)
        assertEquals(491.0, sales.first().totalAmount, 0.001)
        assertEquals("CARD", sales.first().paymentMethod)
        assertEquals("PAID", sales.first().paymentStatus)

        // Attempting to resell or re-deliver the sold QR MUST be blocked
        val reScan = coordinator.validateAvailableFullQr(
            rawQrCodeId = "CA-SALE-F1",
            actor = adminUser,
            selectedProductIds = setOf(lpg22Product.id),
            alreadyScannedQrIds = emptySet(),
            businessDate = testDate
        )
        assertEquals(BatchScanStatus.INVALID, reScan.status)
        assertTrue(reScan.reason.contains("Already sold", ignoreCase = true))
    }

    // =========================================================================
    // TEST 6: INDEPENDENT OPERATION 4 – OLD EMPTY COLLECTION – CUSTOMER
    // =========================================================================
    @Test
    fun test06_oldEmptyCollectionCustomer_separateOperation_andStoreReceiveOnce() = runBlocking {
        seedCylinder("CA-OLD-E1", oxygenProduct, "C&A Industrial", CylinderFillStatus.EMPTY, CylinderLocationType.CUSTOMER, CylinderLifecycleStatus.SOLD_TO_CUSTOMER, customerName = "Legacy Workshop")

        val oldRes = coordinator.commitOldEmptyCustomerCollectionAtomic(
            actor = staffUser,
            customerName = "Legacy Workshop",
            customerPhone = "0561112222",
            selectedProductIds = setOf(oxygenProduct.id),
            oldEmptyQrCodeIds = listOf("CA-OLD-E1"),
            businessDate = testDate
        )
        assertTrue("Old Empty Collection should succeed: $oldRes", oldRes is OperationResult.Success)

        // Marked CUSTOMER_OLD_EMPTY_COLLECTED, separate OldEmptyCollectionEntity created, Store Empty Stock still 0
        val cyl = db.qrCylinderDao().getByQrCodeId("CA-OLD-E1")!!
        assertEquals(CylinderLifecycleStatus.CUSTOMER_OLD_EMPTY_COLLECTED.name, cyl.lifecycleStatus)
        assertEquals(0, storeEmptyInwardCount(oxygenProduct.id))
        val oldRec = db.qrSmartDao().getActiveOldEmptyByQr("CA-OLD-E1")
        assertNotNull(oldRec)

        // Store physical receive transitions Old Empty -> STORE_EMPTY_RECEIVED and adds +1 ONCE
        val receive = coordinator.confirmStorePhysicalReceiveQrAtomic(adminUser, "CA-OLD-E1", testDate)
        assertTrue("Store receive for Old Empty should succeed: $receive", receive is OperationResult.Success)
        assertEquals(1, storeEmptyInwardCount(oxygenProduct.id))
        assertEquals(CylinderLifecycleStatus.STORE_EMPTY_RECEIVED.name, db.qrCylinderDao().getByQrCodeId("CA-OLD-E1")!!.lifecycleStatus)

        // Re-scanning Old Empty at Store is rejected
        val dupReceive = coordinator.confirmStorePhysicalReceiveQrAtomic(adminUser, "CA-OLD-E1", testDate)
        assertTrue(dupReceive is OperationResult.ValidationError)
        assertEquals(1, storeEmptyInwardCount(oxygenProduct.id))
    }

    // =========================================================================
    // TEST 7: DUPLICATE QR SCANNING BLOCKED (DRAFT, CROSS-LIST & RE-SCAN)
    // =========================================================================
    @Test
    fun test07_duplicateQrScans_blockedInDraftAndAfterCollection() = runBlocking {
        seedCylinder("CA-DUP-F1", lpg22Product, "Arab Gas", CylinderFillStatus.FULL, CylinderLocationType.MAIN_STORE, CylinderLifecycleStatus.AVAILABLE_FULL)
        seedCylinder("CA-DUP-E1", lpg22Product, "Arab Gas", CylinderFillStatus.EMPTY, CylinderLocationType.CUSTOMER, CylinderLifecycleStatus.DELIVERED_TO_CUSTOMER, customerName = "C1")

        // Duplicate inside temporary draft list
        val dupFull = coordinator.validateAvailableFullQr(
            rawQrCodeId = "CA-DUP-F1",
            actor = adminUser,
            selectedProductIds = setOf(lpg22Product.id),
            alreadyScannedQrIds = setOf("CA-DUP-F1"),
            businessDate = testDate
        )
        assertEquals(BatchScanStatus.DUPLICATE, dupFull.status)

        // Commit collection of CA-DUP-E1, then attempt to collect it again
        assertTrue(
            coordinator.commitStandaloneEmptyCollectionAtomic(
                actor = adminUser,
                customerName = "C1",
                customerPhone = "",
                selectedProductIds = setOf(lpg22Product.id),
                emptyQrCodeIds = listOf("CA-DUP-E1"),
                sourceVehicleId = null,
                businessDate = testDate
            ) is OperationResult.Success
        )
        val reCollect = coordinator.validateEmptyCollectionQr(
            rawQrCodeId = "CA-DUP-E1",
            actor = adminUser,
            selectedProductIds = setOf(lpg22Product.id),
            alreadyScannedQrIds = emptySet(),
            businessDate = testDate
        )
        assertEquals(BatchScanStatus.DUPLICATE, reCollect.status)
        assertTrue(db.qrSmartDao().getAllAuditEventsOnce().any { it.activeQrCodeId == "CA-DUP-E1" && it.eventType == "SCAN_REJECTED" })
    }

    // =========================================================================
    // TEST 8: WRONG PRODUCT, WRONG FILL STATUS, UNKNOWN & RETIRED QR REJECTION
    // =========================================================================
    @Test
    fun test08_wrongProduct_wrongFillStatus_unknownAndRetiredQr_allRejectedWithAudit() = runBlocking {
        seedCylinder("CA-WR-OXY", oxygenProduct, "C&A Industrial", CylinderFillStatus.FULL, CylinderLocationType.MAIN_STORE, CylinderLifecycleStatus.AVAILABLE_FULL)
        seedCylinder("CA-WR-RET", oxygenProduct, "C&A Industrial", CylinderFillStatus.FULL, CylinderLocationType.MAIN_STORE, CylinderLifecycleStatus.AVAILABLE_FULL, isActive = false, replacedBy = "CA-NEW-OXY")

        // Wrong product: Oxygen scanned while Nitrogen selected
        val wrongProd = coordinator.validateAvailableFullQr("CA-WR-OXY", adminUser, setOf(nitrogenProduct.id), emptySet(), businessDate = testDate)
        assertEquals(BatchScanStatus.PRODUCT_MISMATCH, wrongProd.status)

        // Wrong fill status: FULL Oxygen scanned in EMPTY collection slot
        val wrongFill = coordinator.validateEmptyCollectionQr("CA-WR-OXY", adminUser, setOf(oxygenProduct.id), emptySet(), businessDate = testDate)
        assertEquals(BatchScanStatus.INVALID, wrongFill.status)

        // Unknown / unregistered QR
        val unknown = coordinator.validateAvailableFullQr("CA-UNKNOWN-999", adminUser, setOf(oxygenProduct.id), emptySet(), businessDate = testDate)
        assertEquals(BatchScanStatus.INVALID, unknown.status)
        assertTrue(unknown.reason.contains("Unknown", ignoreCase = true))

        // Retired QR
        val retired = coordinator.validateAvailableFullQr("CA-WR-RET", adminUser, setOf(oxygenProduct.id), emptySet(), businessDate = testDate)
        assertEquals(BatchScanStatus.INVALID, retired.status)
        assertTrue(retired.reason.contains("Retired", ignoreCase = true))

        val audits = db.qrSmartDao().getAllAuditEventsOnce()
        assertTrue(audits.size >= 4)
    }

    // =========================================================================
    // TEST 9: BRAND & PRODUCT SEPARATION (ARAB GAS VS EMIRATES GAS)
    // =========================================================================
    @Test
    fun test09_lpgBrandIdentityPreservedSeparately_andNeverMixed() = runBlocking {
        seedCylinder("CA-ARAB-F1", lpg22Product, "Arab Gas", CylinderFillStatus.FULL, CylinderLocationType.MAIN_STORE, CylinderLifecycleStatus.AVAILABLE_FULL)
        seedCylinder("CA-EMIR-E1", lpg22Product, "Emirates Gas", CylinderFillStatus.EMPTY, CylinderLocationType.CUSTOMER, CylinderLifecycleStatus.DELIVERED_TO_CUSTOMER, customerName = "Hotel Star")

        val res = coordinator.commitFullCylinderDeliveryAtomic(
            actor = adminUser,
            customerName = "Hotel Star",
            customerPhone = "",
            selectedFullProductIds = setOf(lpg22Product.id),
            selectedEmptyProductIds = setOf(lpg22Product.id),
            fullQrCodeIds = listOf("CA-ARAB-F1"),
            emptyQrCodeIds = listOf("CA-EMIR-E1"),
            sourceVehicleId = null,
            businessDate = testDate
        )
        assertTrue(res is OperationResult.Success)
        assertEquals("Arab Gas", db.qrCylinderDao().getByQrCodeId("CA-ARAB-F1")!!.companyName)
        assertEquals("Emirates Gas", db.qrCylinderDao().getByQrCodeId("CA-EMIR-E1")!!.companyName)
    }

    // =========================================================================
    // TEST 10: RBAC + IDENTICAL ADMIN/STAFF DASHBOARD CARD + MANUAL EDIT GUARD
    // =========================================================================
    @Test
    fun test10_rbac_identicalDashboardCard_andRestrictedManualEditBlockedForStaff() = runBlocking {
        // Owner/Supervisor cannot write Smart Exchange transactions
        val ownerBlocked = coordinator.commitDirectFullSaleAtomic(
            actor = ownerUser,
            customerName = "Blocked Buyer",
            customerPhone = "",
            selectedProductIds = setOf(lpg22Product.id),
            fullQrCodeIds = listOf("CA-ANY"),
            unitSalePrice = 100.0,
            paymentMethod = DirectSalePaymentMethod.CASH,
            paymentStatus = DirectSalePaymentStatus.PAID,
            sourceVehicleId = null,
            businessDate = testDate
        )
        assertTrue(ownerBlocked is OperationResult.ValidationError)

        // Staff attempting Admin-only manual stock edit is blocked and logged in anti-theft alerts
        val staffBlocked = coordinator.guardRestrictedAdminAction(
            actor = staffUser,
            actionDescription = "Manual Stock Edit",
            targetRef = "STORE_EMPTY_OVERRIDE",
            businessDate = testDate
        )
        assertTrue(staffBlocked is OperationResult.ValidationError)
        val alerts = db.antiTheftDao().getAllAlertsOnce()
        assertTrue(alerts.any { it.alertType == AntiTheftAlertType.UNAUTHORIZED_ADJUSTMENT && it.staffId == staffUser.id })

        // Verify shared SmartExchangeDashboardCard displays ALL 4 independent operations + Store Receive
        var clickedOp: SmartExchangeOperation? = null
        composeRule.setContent {
            ConcordGasTheme {
                SmartExchangeDashboardCard(
                    pendingStoreReceiveCount = 3,
                    isReadOnly = false,
                    onOpenOperation = { clickedOp = it }
                )
            }
        }
        composeRule.onNodeWithTag("smart_exchange_dashboard_card").assertIsDisplayed()
        composeRule.onNodeWithTag("smart_exchange_dashboard_qr_scan_btn").assertIsDisplayed()
        composeRule.onNodeWithTag(SmartExchangeOperation.FULL_CYLINDER_DELIVERY.testTagKey).assertIsDisplayed()
        composeRule.onNodeWithTag(SmartExchangeOperation.EMPTY_CYLINDER_COLLECTION.testTagKey).assertIsDisplayed()
        composeRule.onNodeWithTag(SmartExchangeOperation.DIRECT_FULL_CYLINDER_SALE.testTagKey).assertIsDisplayed()
        composeRule.onNodeWithTag(SmartExchangeOperation.OLD_EMPTY_COLLECTION_CUSTOMER.testTagKey).assertIsDisplayed()
        composeRule.onNodeWithTag(SmartExchangeOperation.STORE_EMPTY_RECEIVING.testTagKey).assertIsDisplayed()

        composeRule.onNodeWithTag(SmartExchangeOperation.DIRECT_FULL_CYLINDER_SALE.testTagKey).performClick()
        assertEquals(SmartExchangeOperation.DIRECT_FULL_CYLINDER_SALE, clickedOp)
    }

    // =========================================================================
    // TEST 11: ATOMIC ROLLBACK ON FAILURE & IDEMPOTENCY GUARD
    // =========================================================================
    @Test
    fun test11_atomicRollbackOnFailure_andDuplicateTxIdIdempotencyGuard() = runBlocking {
        seedCylinder("CA-ATOM-F1", oxygenProduct, "C&A Industrial", CylinderFillStatus.FULL, CylinderLocationType.MAIN_STORE, CylinderLifecycleStatus.AVAILABLE_FULL)
        seedCylinder("CA-ATOM-E1", nitrogenProduct, "C&A Industrial", CylinderFillStatus.EMPTY, CylinderLocationType.CUSTOMER, CylinderLifecycleStatus.DELIVERED_TO_CUSTOMER, customerName = "Atomic Co")

        // Simulate failure mid-transaction -> EVERYTHING must roll back!
        val failed = coordinator.commitFullCylinderDeliveryAtomic(
            actor = adminUser,
            customerName = "Atomic Co",
            customerPhone = "",
            selectedFullProductIds = setOf(oxygenProduct.id),
            selectedEmptyProductIds = setOf(nitrogenProduct.id),
            fullQrCodeIds = listOf("CA-ATOM-F1"),
            emptyQrCodeIds = listOf("CA-ATOM-E1"),
            sourceVehicleId = null,
            businessDate = testDate,
            transactionId = "SMX-DEL-ATOM",
            simulateFailureBeforeCommit = true
        )
        assertTrue(failed is OperationResult.ValidationError)
        assertEquals(0, fullOutwardCount(oxygenProduct.id))
        assertEquals(CylinderLifecycleStatus.AVAILABLE_FULL.name, db.qrCylinderDao().getByQrCodeId("CA-ATOM-F1")!!.lifecycleStatus)
        assertEquals(CylinderLifecycleStatus.DELIVERED_TO_CUSTOMER.name, db.qrCylinderDao().getByQrCodeId("CA-ATOM-E1")!!.lifecycleStatus)
        assertTrue(db.pendingEmptyReturnDao().getAllOnce().none { it.status == "PENDING_STORE_RECEIVING" })

        // Retry with same transactionId -> succeeds ONCE
        val ok = coordinator.commitFullCylinderDeliveryAtomic(
            actor = adminUser,
            customerName = "Atomic Co",
            customerPhone = "",
            selectedFullProductIds = setOf(oxygenProduct.id),
            selectedEmptyProductIds = setOf(nitrogenProduct.id),
            fullQrCodeIds = listOf("CA-ATOM-F1"),
            emptyQrCodeIds = listOf("CA-ATOM-E1"),
            sourceVehicleId = null,
            businessDate = testDate,
            transactionId = "SMX-DEL-ATOM"
        )
        assertTrue(ok is OperationResult.Success)
        assertEquals(1, fullOutwardCount(oxygenProduct.id))

        // Duplicate submit with same transactionId -> blocked by idempotency guard
        val dup = coordinator.commitFullCylinderDeliveryAtomic(
            actor = adminUser,
            customerName = "Atomic Co",
            customerPhone = "",
            selectedFullProductIds = setOf(oxygenProduct.id),
            selectedEmptyProductIds = setOf(nitrogenProduct.id),
            fullQrCodeIds = listOf("CA-ATOM-F1"),
            emptyQrCodeIds = listOf("CA-ATOM-E1"),
            sourceVehicleId = null,
            businessDate = testDate,
            transactionId = "SMX-DEL-ATOM"
        )
        assertTrue(dup is OperationResult.ValidationError)
        assertEquals(1, fullOutwardCount(oxygenProduct.id))
    }

    // =========================================================================
    // TEST 12: END-TO-END COMPOSE UI FLOW (CROSS-PRODUCT DELIVERY + STORE RECEIVE)
    // =========================================================================
    @Test
    fun test12_composeUiEndToEnd_crossProductFullDelivery_andStoreReceive() {
        runBlocking {
            seedCylinder("CA-UI-OXY-F1", oxygenProduct, "C&A Industrial", CylinderFillStatus.FULL, CylinderLocationType.MAIN_STORE, CylinderLifecycleStatus.AVAILABLE_FULL)
            seedCylinder("CA-UI-NIT-E1", nitrogenProduct, "C&A Industrial", CylinderFillStatus.EMPTY, CylinderLocationType.CUSTOMER, CylinderLifecycleStatus.DELIVERED_TO_CUSTOMER, customerName = "UI Fab LLC")
        }

        val allProducts = listOf(lpg22Product, oxygenProduct, nitrogenProduct, mcg22Product)

        composeRule.setContent {
            ConcordGasTheme {
                SmartExchangeScreen(
                    viewerRole = UserRole.ADMIN,
                    actorDisplayName = adminUser.displayName,
                    staffPermissions = StaffFeaturePermission.entries.toSet(),
                    products = allProducts,
                    vehicles = listOf(vehicle1),
                    assignedVehicleId = null,
                    knownCustomerNames = listOf("UI Fab LLC"),
                    pendingRecords = emptyList(),
                    auditEvents = emptyList(),
                    onValidateFullQr = { raw, prods, scannedFull, scannedEmpty, srcVeh ->
                        coordinator.validateAvailableFullQr(raw, adminUser, prods, scannedFull + scannedEmpty, srcVeh, businessDate = testDate)
                    },
                    onValidateEmptyQr = { raw, prods, scannedEmpty, scannedFull ->
                        coordinator.validateEmptyCollectionQr(raw, adminUser, prods, scannedEmpty + scannedFull, businessDate = testDate)
                    },
                    onCommitSmartExchange = { _, _, _, _, _, _, _, _, _, _ -> },
                    onValidatePendingReturnQr = { _, _, _, _ -> error("unused") },
                    onCommitPendingReturnBatch = { _, _, _, _, _ -> },
                    initialOperation = SmartExchangeOperation.FULL_CYLINDER_DELIVERY,
                    onValidateSystemFullQr = { raw, prods, scanned, srcVeh ->
                        coordinator.validateAvailableFullQr(raw, adminUser, prods, scanned, srcVeh, businessDate = testDate)
                    },
                    onValidateSystemEmptyQr = { raw, prods, scanned, isOld ->
                        coordinator.validateEmptyCollectionQr(raw, adminUser, prods, scanned, isOldEmptyCollection = isOld, businessDate = testDate)
                    },
                    onCommitFullDelivery = { cName, cPhone, fProds, eProds, fQrs, eQrs, srcVeh, note ->
                        coordinator.commitFullCylinderDeliveryAtomic(
                            actor = adminUser,
                            customerName = cName,
                            customerPhone = cPhone,
                            selectedFullProductIds = fProds,
                            selectedEmptyProductIds = eProds,
                            fullQrCodeIds = fQrs,
                            emptyQrCodeIds = eQrs,
                            sourceVehicleId = srcVeh,
                            businessDate = testDate,
                            notes = note
                        )
                    },
                    onCommitStandaloneEmptyCollection = { cName, cPhone, prods, eQrs, srcVeh, note ->
                        coordinator.commitStandaloneEmptyCollectionAtomic(adminUser, cName, cPhone, prods, eQrs, srcVeh, testDate, note)
                    },
                    onCommitDirectFullSale = { cName, cPhone, prods, fQrs, price, method, status, srcVeh, note ->
                        coordinator.commitDirectFullSaleAtomic(adminUser, cName, cPhone, prods, fQrs, price, method, status, srcVeh, testDate, note)
                    },
                    onCommitOldEmptyCustomerCollection = { cName, cPhone, prods, oldQrs, note ->
                        coordinator.commitOldEmptyCustomerCollectionAtomic(adminUser, cName, cPhone, prods, oldQrs, testDate, note)
                    },
                    onConfirmStorePhysicalReceiveQr = { raw, note ->
                        coordinator.confirmStorePhysicalReceiveQrAtomic(adminUser, raw, testDate, note)
                    },
                    onBack = {}
                )
            }
        }

        // Fill customer name
        composeRule.onNodeWithTag("fd_customer_name_input").performTextInput("UI Fab LLC")

        // Step A: Select INDUSTRIAL GAS -> Oxygen (LPG products hidden while Industrial selected!)
        composeRule.onNodeWithTag("full_delivery_panel_list").performScrollToNode(hasTestTag("fd_full_cat_industrial"))
        composeRule.onNodeWithTag("fd_full_cat_industrial").performClick()
        composeRule.onNodeWithTag("full_delivery_panel_list").performScrollToNode(hasTestTag("fd_full_prod_${oxygenProduct.id}"))
        composeRule.onNodeWithTag("fd_full_prod_${oxygenProduct.id}").performClick()
        composeRule.onNodeWithTag("full_delivery_panel_list").performScrollToNode(hasTestTag("fd_full_qr_input"))
        composeRule.onNodeWithTag("fd_full_qr_input").performTextInput("CA-UI-OXY-F1")
        composeRule.onNodeWithTag("fd_full_qr_add_btn").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodes(hasTestTag("fd_full_feedback")).fetchSemanticsNodes().isNotEmpty()
        }

        // Step B: Select INDUSTRIAL GAS -> Nitrogen (cross-product empty inside SAME transaction!)
        composeRule.onNodeWithTag("full_delivery_panel_list").performScrollToNode(hasTestTag("fd_empty_cat_industrial"))
        composeRule.onNodeWithTag("fd_empty_cat_industrial").performClick()
        composeRule.onNodeWithTag("full_delivery_panel_list").performScrollToNode(hasTestTag("fd_empty_prod_${nitrogenProduct.id}"))
        composeRule.onNodeWithTag("fd_empty_prod_${nitrogenProduct.id}").performClick()
        composeRule.onNodeWithTag("full_delivery_panel_list").performScrollToNode(hasTestTag("fd_empty_qr_input"))
        composeRule.onNodeWithTag("fd_empty_qr_input").performTextInput("CA-UI-NIT-E1")
        composeRule.onNodeWithTag("fd_empty_qr_add_btn").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodes(hasTestTag("fd_empty_feedback")).fetchSemanticsNodes().isNotEmpty()
        }

        // Step C & D: Review Transaction & ONE-CLICK CONFIRM & SAVE DELIVERY
        composeRule.onNodeWithTag("full_delivery_panel_list").performScrollToNode(hasTestTag("fd_review_transaction_btn"))
        composeRule.onNodeWithTag("fd_review_transaction_btn").performClick()
        composeRule.onNodeWithTag("full_delivery_panel_list").performScrollToNode(hasTestTag("fd_review_summary_card"))
        composeRule.onNodeWithTag("fd_review_summary_card").assertIsDisplayed()
        composeRule.onNodeWithTag("full_delivery_panel_list").performScrollToNode(hasTestTag("fd_confirm_save_delivery_btn"))
        composeRule.onNodeWithTag("fd_confirm_save_delivery_btn").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodes(hasTestTag("fd_commit_feedback")).fetchSemanticsNodes().isNotEmpty()
        }

        runBlocking {
            assertEquals(1, fullOutwardCount(oxygenProduct.id))
            assertEquals(0, storeEmptyInwardCount(nitrogenProduct.id))
            assertEquals(
                CylinderLifecycleStatus.CUSTOMER_RETURNED_PENDING_STORE.name,
                db.qrCylinderDao().getByQrCodeId("CA-UI-NIT-E1")!!.lifecycleStatus
            )
        }

        // Switch to Store Physical Receive chip & confirm receipt of CA-UI-NIT-E1
        composeRule.onNodeWithTag("op_chip_store_empty_receiving").performClick()
        composeRule.onNodeWithTag("sr_qr_input").performTextInput("CA-UI-NIT-E1")
        composeRule.onNodeWithTag("sr_confirm_receive_btn").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodes(hasTestTag("sr_receive_feedback")).fetchSemanticsNodes().isNotEmpty()
        }

        runBlocking {
            assertEquals(1, storeEmptyInwardCount(nitrogenProduct.id))
            assertEquals(
                CylinderLifecycleStatus.STORE_EMPTY_RECEIVED.name,
                db.qrCylinderDao().getByQrCodeId("CA-UI-NIT-E1")!!.lifecycleStatus
            )
        }
    }

    // =========================================================================
    // TEST 13: ROOM v27 -> v28 NON-DESTRUCTIVE MIGRATION PRESERVES EXISTING DATA
    // =========================================================================
    @Test
    fun test13_roomMigration27to28_preservesLegacyQrRecordsAndAddsDirectSalesTable() {
        val dbName = "migration_test_27_28_${System.nanoTime()}.db"
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(27) {
                    override fun onCreate(sqLiteDb: SupportSQLiteDatabase) {
                        sqLiteDb.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `cylinder_qr_registry` (
                                `qrCodeId` TEXT NOT NULL,
                                `productId` INTEGER NOT NULL,
                                `productName` TEXT NOT NULL,
                                `companyName` TEXT NOT NULL,
                                `cylinderSize` TEXT NOT NULL,
                                `fillStatus` TEXT NOT NULL,
                                `locationType` TEXT NOT NULL,
                                `vehicleId` INTEGER,
                                `vehicleName` TEXT NOT NULL,
                                `customerName` TEXT NOT NULL,
                                `supplierName` TEXT NOT NULL,
                                `registeredByUserId` INTEGER NOT NULL,
                                `registeredByUserName` TEXT NOT NULL,
                                `registeredAtMs` INTEGER NOT NULL,
                                `lastUpdatedAtMs` INTEGER NOT NULL,
                                `isActive` INTEGER NOT NULL,
                                `replacedByQrCodeId` TEXT NOT NULL,
                                `replacedFromQrCodeId` TEXT NOT NULL,
                                `notes` TEXT NOT NULL,
                                PRIMARY KEY(`qrCodeId`)
                            )
                            """.trimIndent()
                        )
                        sqLiteDb.execSQL(
                            """
                            INSERT INTO `cylinder_qr_registry` VALUES (
                                'CA-LEGACY-0001', 1, '22 KG LPG', 'Arab Gas', '22 KG',
                                'FULL', 'MAIN_STORE', NULL, '', '', '', 1, 'Admin',
                                1000, 1000, 1, '', '', 'Pre-v28 legacy QR'
                            )
                            """.trimIndent()
                        )
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
                })
                .build()
        )
        val writable = helper.writableDatabase
        ConcordDatabase.MIGRATION_27_28.migrate(writable)

        // Legacy QR row still intact with default lifecycleStatus & ownerCustomerName columns
        writable.query("SELECT qrCodeId, lifecycleStatus, ownerCustomerName FROM cylinder_qr_registry WHERE qrCodeId = 'CA-LEGACY-0001'").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("CA-LEGACY-0001", cursor.getString(0))
            assertEquals("", cursor.getString(1))
            assertEquals("", cursor.getString(2))
        }

        // New smart_exchange_direct_sales table exists and accepts inserts
        writable.execSQL(
            """
            INSERT INTO `smart_exchange_direct_sales` (
                `transactionId`, `businessDate`, `customerName`, `customerPhone`,
                `productId`, `productName`, `categoryName`, `brandCompany`, `cylinderSize`,
                `quantity`, `qrCodeIdsCsv`, `unitSalePrice`, `totalAmount`,
                `paymentMethod`, `paymentStatus`, `sourceVehicleId`, `sourceLocationLabel`,
                `actorId`, `actorName`, `actorRole`, `notes`, `timestampMs`
            ) VALUES (
                'SMX-SALE-MIG', '2026-12-08', 'Migrated Buyer', '0500000000',
                1, '22 KG LPG', 'LPG GAS', 'Arab Gas', '22 KG',
                1, 'CA-LEGACY-0001', 200.0, 200.0,
                'CASH', 'PAID', NULL, 'Main Store',
                1, 'Admin', 'ADMIN', '', 2000
            )
            """.trimIndent()
        )
        writable.query("SELECT COUNT(*) FROM smart_exchange_direct_sales").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals(1, cursor.getInt(0))
        }
        helper.close()
        context.deleteDatabase(dbName)
    }
}
