package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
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
import com.example.data.local.ConcordDatabase
import com.example.data.local.CylinderQrEntity
import com.example.data.local.OpeningStockEntity
import com.example.data.local.ProductEntity
import com.example.data.local.SivanCylinderSize
import com.example.data.local.SivanItemOutcome
import com.example.data.local.SivanPurchaseBrand
import com.example.data.local.SivanPurchaseStatus
import com.example.data.local.UserAccountEntity
import com.example.data.local.VehicleEntity
import com.example.data.model.CylinderFillStatus
import com.example.data.model.CylinderLifecycleStatus
import com.example.data.model.CylinderLocationType
import com.example.data.model.OperationResult
import com.example.data.model.ProductCategory
import com.example.data.model.SmartExchangeOperation
import com.example.data.model.StaffFeaturePermission
import com.example.data.model.StockCalculator
import com.example.data.model.TransactionType
import com.example.data.model.UserRole
import com.example.data.repository.InventoryRepository
import com.example.data.repository.SivanPurchaseCoordinator
import com.example.data.repository.SmartExchangeSystemCoordinator
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.SivanPurchaseQrScreen
import com.example.ui.screens.StaffDashboardScreen
import com.example.ui.theme.ConcordGasTheme
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * **C&A GAS – FINAL STAFF DASHBOARD & SIVAN PURCHASE UPDATE (v11.1.0) – 12-SCENARIO E2E TEST SUITE**
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp")
class SivanPurchaseAndStaffDashboardUpdateTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: ConcordDatabase
    private lateinit var repository: InventoryRepository
    private lateinit var sivanCoordinator: SivanPurchaseCoordinator
    private lateinit var smartExchangeCoordinator: SmartExchangeSystemCoordinator

    private lateinit var adminUser: UserAccountEntity
    private lateinit var ownerUser: UserAccountEntity
    private lateinit var sivanStaff: UserAccountEntity
    private lateinit var sivanVehicle: VehicleEntity
    private lateinit var sixStaffUsers: List<UserAccountEntity>
    private lateinit var sixStaffVehicles: List<VehicleEntity>

    private lateinit var lpg11: ProductEntity
    private lateinit var lpg22: ProductEntity
    private lateinit var lpg44: ProductEntity
    private lateinit var oxygenProduct: ProductEntity

    private val testDate = "2026-12-08"

    @Before
    fun setup() {
        runBlocking {
            context = ApplicationProvider.getApplicationContext()
            db = Room.inMemoryDatabaseBuilder(context, ConcordDatabase::class.java)
                .allowMainThreadQueries()
                .build()
            repository = InventoryRepository(db)
            sivanCoordinator = repository.sivanPurchaseCoordinator
            smartExchangeCoordinator = repository.smartExchangeSystemCoordinator

            val adminId = db.userDao().insert(
                UserAccountEntity(
                    username = "admin",
                    displayName = "Admin",
                    pin = "1234",
                    role = UserRole.ADMIN,
                    isActive = true
                )
            )
            val ownerId = db.userDao().insert(
                UserAccountEntity(
                    username = "owner",
                    displayName = "Owner",
                    pin = "0000",
                    role = UserRole.OWNER_VIEW,
                    isActive = true
                )
            )
            val sivanId = db.userDao().insert(
                UserAccountEntity(
                    username = "sivan",
                    displayName = "Sivan",
                    pin = "5555",
                    role = UserRole.STAFF,
                    isActive = true
                )
            )
            adminUser = db.userDao().getUserById(adminId)!!
            ownerUser = db.userDao().getUserById(ownerId)!!
            sivanStaff = db.userDao().getUserById(sivanId)!!

            val sivanVehId = db.vehicleDao().insert(
                VehicleEntity(name = "SIVAN", staffUserId = sivanId, isActive = true)
            )
            sivanVehicle = db.vehicleDao().getVehicleById(sivanVehId)!!

            val staffRoster = listOf(
                Triple("nadeem", "Nadeem", "NADEEM"),
                Triple("fazalamin", "Fazalamin", "FAZALAMIN"),
                Triple("fawad", "Fawad", "FAWAD"),
                Triple("ragavan", "Ragavan", "RAGAVAN"),
                Triple("jinu", "Jinu", "JINU"),
                Triple("sajan", "SAJAN", "SAJAN")
            )
            val createdStaff = mutableListOf<UserAccountEntity>()
            val createdVehicles = mutableListOf<VehicleEntity>()
            staffRoster.forEachIndexed { idx, (uname, dname, vname) ->
                val uid = db.userDao().insert(
                    UserAccountEntity(
                        username = uname,
                        displayName = dname,
                        pin = "${1001 + idx}",
                        role = UserRole.STAFF,
                        isActive = true
                    )
                )
                val vid = db.vehicleDao().insert(
                    VehicleEntity(
                        name = vname,
                        staffUserId = uid,
                        isActive = true
                    )
                )
                createdStaff.add(db.userDao().getUserById(uid)!!)
                createdVehicles.add(db.vehicleDao().getVehicleById(vid)!!)
            }
            sixStaffUsers = createdStaff
            sixStaffVehicles = createdVehicles

            val lpg11Id = db.productDao().insert(
                ProductEntity(
                    name = "LPG 11 KG",
                    category = ProductCategory.COOKING_GAS,
                    cylinderSizeKg = "11 KG",
                    isActive = true
                )
            )
            val lpg22Id = db.productDao().insert(
                ProductEntity(
                    name = "LPG 22 KG",
                    category = ProductCategory.COOKING_GAS,
                    cylinderSizeKg = "22 KG",
                    isActive = true
                )
            )
            val lpg44Id = db.productDao().insert(
                ProductEntity(
                    name = "LPG 44 KG",
                    category = ProductCategory.COOKING_GAS,
                    cylinderSizeKg = "44 KG",
                    isActive = true
                )
            )
            val oxyId = db.productDao().insert(
                ProductEntity(
                    name = "Oxygen 47L",
                    category = ProductCategory.INDUSTRIAL_GAS,
                    cylinderSizeKg = "47L",
                    isActive = true
                )
            )
            lpg11 = db.productDao().getProductById(lpg11Id)!!
            lpg22 = db.productDao().getProductById(lpg22Id)!!
            lpg44 = db.productDao().getProductById(lpg44Id)!!
            oxygenProduct = db.productDao().getProductById(oxyId)!!

            listOf(lpg11, lpg22, lpg44).forEach { prod ->
                db.openingStockDao().upsert(
                    OpeningStockEntity(
                        scope = "STORE",
                        vehicleId = 0L,
                        productId = prod.id,
                        openingFull = 0,
                        openingEmpty = 5
                    )
                )
            }
        }
    }

    @After
    fun tearDown() {
        db.close()
    }

    private suspend fun registerCylinder(
        qr: String,
        brand: String,
        product: ProductEntity,
        size: String,
        fill: CylinderFillStatus,
        location: CylinderLocationType,
        lifecycle: CylinderLifecycleStatus = CylinderLifecycleStatus.AVAILABLE_FULL,
        vehicle: VehicleEntity? = null,
        customerName: String = ""
    ) {
        db.qrCylinderDao().insert(
            CylinderQrEntity(
                qrCodeId = qr,
                companyName = brand,
                productId = product.id,
                productName = product.name,
                cylinderSize = size,
                gasCategory = product.category,
                fillStatus = fill,
                locationType = location,
                vehicleId = vehicle?.id,
                vehicleName = vehicle?.name.orEmpty(),
                customerName = customerName,
                isActive = true,
                physicalSerialNumber = qr,
                lifecycleStatus = lifecycle.name
            )
        )
    }

    // 1. Smart Exchange dashboard navigation & final Staff Dashboard order
    @Test
    fun test01_staffDashboardFinalOrder_smartExchangeFirst_sivanPurchaseSecond_noSeparateOldEmptyCard() {
        var openedSmartExchange = false
        var openedSivanPurchase = false

        composeRule.setContent {
            ConcordGasTheme {
                StaffDashboardScreen(
                    staffUser = sivanStaff,
                    assignedVehicle = sivanVehicle,
                    selectedDate = testDate,
                    vehicleRows = emptyList(),
                    storeRows = emptyList(),
                    products = listOf(lpg11, lpg22, lpg44),
                    allTransactions = emptyList(),
                    allVehicles = listOf(sivanVehicle) + sixStaffVehicles,
                    onDateSelected = {},
                    onRecordTransaction = { _, _, _, _, _, _, _ -> },
                    onOpenSmartExchange = { openedSmartExchange = true },
                    onOpenSivanPurchase = { openedSivanPurchase = true },
                    sivanPendingReceivingCount = 2,
                    onLogout = {}
                )
            }
        }

        val smartExchangeCard = composeRule.onNodeWithTag("staff_hero_smart_exchange_card")
        smartExchangeCard.assertIsDisplayed()
        composeRule.onNodeWithText("SMART EXCHANGE").assertIsDisplayed()
        composeRule.onNodeWithText("Scan & Exchange Cylinders").assertIsDisplayed()

        val sivanCard = composeRule.onNodeWithTag("staff_hero_sivan_purchase_card")
        sivanCard.assertIsDisplayed()
        composeRule.onNodeWithText("SIVAN PURCHASE QR SCAN").assertIsDisplayed()
        composeRule.onNodeWithText("Cooking Gas Refill Purchase").assertIsDisplayed()

        val smartBounds = smartExchangeCard.getUnclippedBoundsInRoot()
        val sivanBounds = sivanCard.getUnclippedBoundsInRoot()
        assertTrue(
            "SMART EXCHANGE must be positioned at TOP above SIVAN PURCHASE QR SCAN",
            smartBounds.top < sivanBounds.top && smartBounds.bottom <= sivanBounds.top
        )

        val separateOldEmptyCards = composeRule.onAllNodesWithText("OLD EMPTY COLLECTION", substring = true, ignoreCase = true)
            .fetchSemanticsNodes()
        assertEquals(
            "Old Empty Collection must stay INSIDE Smart Exchange, NOT as a separate Staff Dashboard card",
            0,
            separateOldEmptyCards.size
        )

        smartExchangeCard.performClick()
        assertTrue("Clicking SMART EXCHANGE card must open Smart Exchange directly", openedSmartExchange)

        sivanCard.performClick()
        assertTrue("Clicking SIVAN PURCHASE QR SCAN card must open SIVAN Purchase screen", openedSivanPurchase)
    }

    // 2. Old Empty Collection inside existing Smart Exchange module
    @Test
    fun test02_oldEmptyCollectionInsideSmartExchange_holdsPendingUntilStoreConfirm() = runBlocking<Unit> {
        assertTrue(
            "Old Empty Collection must exist inside SmartExchangeOperation",
            SmartExchangeOperation.entries.contains(SmartExchangeOperation.OLD_EMPTY_COLLECTION_CUSTOMER)
        )

        val oldQr = "CAGAS-OLD-9001"
        registerCylinder(
            qr = oldQr,
            brand = "Arab Gas",
            product = lpg22,
            size = "22 KG",
            fill = CylinderFillStatus.EMPTY,
            location = CylinderLocationType.CUSTOMER,
            lifecycle = CylinderLifecycleStatus.DELIVERED_TO_CUSTOMER,
            customerName = "Al Madina Kitchen"
        )

        val storeBefore = StockCalculator.currentStoreBalance(
            lpg22.id,
            db.openingStockDao().getAllOpeningsOnce(),
            db.transactionDao().getAllTransactionsOnce()
        )

        val result = smartExchangeCoordinator.commitOldEmptyCustomerCollectionAtomic(
            actor = sixStaffUsers.first(),
            customerName = "Al Madina Kitchen",
            customerPhone = "0501234567",
            selectedProductIds = setOf(lpg22.id),
            oldEmptyQrCodeIds = listOf(oldQr),
            businessDate = testDate,
            notes = "Collected via Smart Exchange Old Empty"
        )
        assertTrue("Old Empty Collection inside Smart Exchange should succeed: $result", result is OperationResult.Success)

        val storeAfter = StockCalculator.currentStoreBalance(
            lpg22.id,
            db.openingStockDao().getAllOpeningsOnce(),
            db.transactionDao().getAllTransactionsOnce()
        )
        assertEquals("Store Empty must remain unchanged while pending Store Receive", storeBefore.second, storeAfter.second)
        val updatedCyl = db.qrCylinderDao().getByQrCodeId(oldQr)!!
        assertEquals(CylinderLifecycleStatus.CUSTOMER_OLD_EMPTY_COLLECTED, updatedCyl.resolvedLifecycleStatus)
    }

    // 3. Smart Exchange QR scanning (Full Delivery + Empty Collection)
    @Test
    fun test03_smartExchangeQrScanning_fullDeliveryAndEmptyExchangeAtomic() = runBlocking<Unit> {
        val nadeem = sixStaffUsers[0]
        val nadeemVehicle = sixStaffVehicles[0]

        db.openingStockDao().upsert(
            OpeningStockEntity(
                scope = "VEHICLE",
                vehicleId = nadeemVehicle.id,
                productId = lpg22.id,
                openingFull = 2,
                openingEmpty = 0
            )
        )
        val fullQr = "CAGAS-EX-FULL-01"
        val emptyQr = "CAGAS-EX-EMP-01"
        registerCylinder(
            qr = fullQr,
            brand = "Arab Gas",
            product = lpg22,
            size = "22 KG",
            fill = CylinderFillStatus.FULL,
            location = CylinderLocationType.VEHICLE,
            lifecycle = CylinderLifecycleStatus.AVAILABLE_FULL,
            vehicle = nadeemVehicle
        )
        registerCylinder(
            qr = emptyQr,
            brand = "Arab Gas",
            product = lpg22,
            size = "22 KG",
            fill = CylinderFillStatus.EMPTY,
            location = CylinderLocationType.CUSTOMER,
            lifecycle = CylinderLifecycleStatus.DELIVERED_TO_CUSTOMER,
            customerName = "Royal Restaurant"
        )

        val commitRes = smartExchangeCoordinator.commitFullCylinderDeliveryAtomic(
            actor = nadeem,
            customerName = "Royal Restaurant",
            customerPhone = "0559876543",
            selectedFullProductIds = setOf(lpg22.id),
            selectedEmptyProductIds = setOf(lpg22.id),
            fullQrCodeIds = listOf(fullQr),
            emptyQrCodeIds = listOf(emptyQr),
            sourceVehicleId = nadeemVehicle.id,
            businessDate = testDate
        )
        assertTrue("Smart Exchange Full+Empty QR scan must commit cleanly: $commitRes", commitRes is OperationResult.Success)

        val deliveredCyl = db.qrCylinderDao().getByQrCodeId(fullQr)!!
        assertEquals(CylinderLifecycleStatus.DELIVERED_TO_CUSTOMER, deliveredCyl.resolvedLifecycleStatus)
        assertEquals("Royal Restaurant", deliveredCyl.customerName)

        val returnedEmpty = db.qrCylinderDao().getByQrCodeId(emptyQr)!!
        assertEquals(CylinderLifecycleStatus.CUSTOMER_RETURNED_PENDING_STORE, returnedEmpty.resolvedLifecycleStatus)
    }

    // 4. SIVAN Arab Gas purchase (strictly ONLY Arab Gas & Emirates Gas)
    @Test
    fun test04_sivanArabGasPurchase_onlyTwoBrandsAllowedAndPreservesQrSerial() = runBlocking<Unit> {
        assertEquals(
            listOf(SivanPurchaseBrand.ARAB_GAS, SivanPurchaseBrand.EMIRATES_GAS),
            SivanPurchaseCoordinator.ALLOWED_BRANDS
        )
        assertEquals(2, SivanPurchaseBrand.entries.size)
        assertEquals(
            listOf(SivanCylinderSize.KG_11, SivanCylinderSize.KG_22, SivanCylinderSize.KG_44),
            SivanPurchaseCoordinator.ALLOWED_SIZES
        )

        val existingArabQr = "CAGAS-ARAB-22-001"
        registerCylinder(
            qr = existingArabQr,
            brand = "Arab Gas",
            product = lpg22,
            size = "22 KG",
            fill = CylinderFillStatus.EMPTY,
            location = CylinderLocationType.SUPPLIER,
            lifecycle = CylinderLifecycleStatus.AT_REFILL_PLANT
        )

        val check = sivanCoordinator.validateSivanPurchaseQr(
            rawQrCodeId = existingArabQr,
            selectedBrand = SivanPurchaseBrand.ARAB_GAS,
            selectedSize = SivanCylinderSize.KG_22,
            actor = sivanStaff
        )
        assertTrue("Arab Gas 22 KG QR must validate cleanly: ${check.message}", check.accepted)
        assertEquals(existingArabQr, check.qrCodeId)

        val submit = sivanCoordinator.submitSivanPurchaseBatchAtomic(
            actor = sivanStaff,
            brand = SivanPurchaseBrand.ARAB_GAS,
            cylinderSize = SivanCylinderSize.KG_22,
            qrCodeIds = listOf(existingArabQr),
            vehicleId = sivanVehicle.id,
            vehicleName = sivanVehicle.name,
            businessDate = testDate,
            batchKey = "BATCH-ARAB-01"
        )
        assertTrue("Arab Gas SIVAN purchase must submit: $submit", submit is OperationResult.Success)

        val batch = db.sivanPurchaseDao().getBatchByKey("BATCH-ARAB-01")!!
        assertEquals("Arab Gas", batch.brandName)
        assertEquals("22 KG", batch.cylinderSize)
        assertEquals(SivanPurchaseStatus.PENDING_STORE_RECEIVING, batch.parsedStatus)
        assertEquals(listOf(existingArabQr), batch.qrSerialList)
    }

    // 5. SIVAN Emirates Gas purchase & strict cross-brand separation
    @Test
    fun test05_sivanEmiratesGasPurchase_rejectsArabGasBrandMismatchAndCommitsEmirates() = runBlocking<Unit> {
        val arabQr = "CAGAS-ARAB-11-002"
        val emiratesQr = "CAGAS-EMIR-11-001"
        registerCylinder(
            qr = arabQr,
            brand = "Arab Gas",
            product = lpg11,
            size = "11 KG",
            fill = CylinderFillStatus.EMPTY,
            location = CylinderLocationType.SUPPLIER,
            lifecycle = CylinderLifecycleStatus.AT_REFILL_PLANT
        )
        registerCylinder(
            qr = emiratesQr,
            brand = "Emirates Gas",
            product = lpg11,
            size = "11 KG",
            fill = CylinderFillStatus.EMPTY,
            location = CylinderLocationType.SUPPLIER,
            lifecycle = CylinderLifecycleStatus.AT_REFILL_PLANT
        )

        val mismatch = sivanCoordinator.validateSivanPurchaseQr(
            rawQrCodeId = arabQr,
            selectedBrand = SivanPurchaseBrand.EMIRATES_GAS,
            selectedSize = SivanCylinderSize.KG_11,
            actor = sivanStaff
        )
        assertFalse("Arab Gas QR must be rejected when Emirates Gas is selected", mismatch.accepted)
        assertTrue(mismatch.message.contains("Wrong brand", ignoreCase = true))

        val sizeMismatch = sivanCoordinator.validateSivanPurchaseQr(
            rawQrCodeId = emiratesQr,
            selectedBrand = SivanPurchaseBrand.EMIRATES_GAS,
            selectedSize = SivanCylinderSize.KG_44,
            actor = sivanStaff
        )
        assertFalse("11 KG QR must be rejected when 44 KG is selected", sizeMismatch.accepted)
        assertTrue(sizeMismatch.message.contains("Wrong cylinder size", ignoreCase = true))

        val submit = sivanCoordinator.submitSivanPurchaseBatchAtomic(
            actor = sivanStaff,
            brand = SivanPurchaseBrand.EMIRATES_GAS,
            cylinderSize = SivanCylinderSize.KG_11,
            qrCodeIds = listOf(emiratesQr),
            vehicleId = sivanVehicle.id,
            vehicleName = sivanVehicle.name,
            businessDate = testDate,
            batchKey = "BATCH-EMIRATES-01"
        )
        assertTrue("Emirates Gas purchase must submit: $submit", submit is OperationResult.Success)
        val batch = db.sivanPurchaseDao().getBatchByKey("BATCH-EMIRATES-01")!!
        assertEquals("Emirates Gas", batch.brandName)
        assertEquals("11 KG", batch.cylinderSize)
        assertEquals(lpg11.id, batch.productId)
    }

    // 6. Multiple QR scanning in a single SIVAN purchase session + UI
    @Test
    fun test06_multipleQrScanning_singleSessionAndUiOnlyTwoBrands() {
        var submittedBrand: SivanPurchaseBrand? = null
        var submittedSize: SivanCylinderSize? = null
        var submittedQrs: List<String> = emptyList()
        var submitFinished = false

        composeRule.setContent {
            ConcordGasTheme {
                SivanPurchaseQrScreen(
                    currentUser = sivanStaff,
                    assignedVehicle = sivanVehicle,
                    allUsers = listOf(adminUser, sivanStaff) + sixStaffUsers,
                    allVehicles = listOf(sivanVehicle) + sixStaffVehicles,
                    batches = emptyList(),
                    items = emptyList(),
                    distributions = emptyList(),
                    onValidateQr = { rawQr, brand, size, already ->
                        sivanCoordinator.validateSivanPurchaseQr(
                            rawQrCodeId = rawQr,
                            selectedBrand = brand,
                            selectedSize = size,
                            actor = sivanStaff,
                            alreadyScannedQrIds = already
                        )
                    },
                    onSubmitPurchaseBatch = { brand, size, qrs, vid, vname, dupCount, notes ->
                        val res = sivanCoordinator.submitSivanPurchaseBatchAtomic(
                            actor = sivanStaff,
                            brand = brand,
                            cylinderSize = size,
                            qrCodeIds = qrs,
                            vehicleId = vid,
                            vehicleName = vname,
                            duplicateAttemptsCount = dupCount,
                            businessDate = testDate,
                            notes = notes
                        )
                        submittedBrand = brand
                        submittedSize = size
                        submittedQrs = qrs
                        submitFinished = true
                        res
                    },
                    onConfirmStoreReceiving = { _, _, _, _, _ -> OperationResult.Success("OK") },
                    onAdminVerifyBatch = { _, _ -> OperationResult.Success("OK") },
                    onDistributeToStaff = { _, _, _, _ -> OperationResult.Success("OK") },
                    onBack = {}
                )
            }
        }

        composeRule.onNodeWithTag("sivan_brand_arab_gas").assertIsDisplayed()
        composeRule.onNodeWithTag("sivan_brand_emirates_gas").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithText("ADNOC", substring = true, ignoreCase = true).fetchSemanticsNodes().size)

        composeRule.onNodeWithTag("sivan_brand_arab_gas").performClick()
        composeRule.onNodeWithTag("sivan_size_44kg").performClick()

        val multiQrs = listOf("CAGAS-MULTI-44-01", "CAGAS-MULTI-44-02", "CAGAS-MULTI-44-03")
        multiQrs.forEach { qr ->
            composeRule.onNodeWithTag("sivan_qr_input").performTextInput(qr)
            composeRule.onNodeWithTag("sivan_qr_add_button").performClick()
            composeRule.waitUntil(5_000L) {
                composeRule.onAllNodesWithText(qr, substring = true).fetchSemanticsNodes().isNotEmpty()
            }
        }

        composeRule.onNodeWithTag("sivan_scan_counters_card").assertIsDisplayed()
        composeRule.onNodeWithTag("sivan_scan_lazy_column")
            .performScrollToNode(hasTestTag("sivan_submit_pending_button"))
        composeRule.onNodeWithTag("sivan_submit_pending_button").performClick()
        composeRule.waitUntil(5_000L) { submitFinished }
        composeRule.waitForIdle()

        assertEquals(SivanPurchaseBrand.ARAB_GAS, submittedBrand)
        assertEquals(SivanCylinderSize.KG_44, submittedSize)
        assertEquals(multiQrs, submittedQrs)
    }

    // 7. Duplicate QR & invalid / non-LPG QR rejection
    @Test
    fun test07_duplicateAndInvalidQrRejection() = runBlocking<Unit> {
        val qr1 = "CAGAS-DUP-22-001"
        val oxyQr = "CAGAS-OXY-47-001"
        registerCylinder(
            qr = oxyQr,
            brand = "C&A GAS",
            product = oxygenProduct,
            size = "47L",
            fill = CylinderFillStatus.EMPTY,
            location = CylinderLocationType.SUPPLIER,
            lifecycle = CylinderLifecycleStatus.AT_REFILL_PLANT
        )

        val noBrand = sivanCoordinator.validateSivanPurchaseQr(qr1, null, SivanCylinderSize.KG_22, sivanStaff)
        assertFalse(noBrand.accepted)

        val noSize = sivanCoordinator.validateSivanPurchaseQr(qr1, SivanPurchaseBrand.ARAB_GAS, null, sivanStaff)
        assertFalse(noSize.accepted)

        val invalid = sivanCoordinator.validateSivanPurchaseQr("X1", SivanPurchaseBrand.ARAB_GAS, SivanCylinderSize.KG_22, sivanStaff)
        assertFalse(invalid.accepted)
        assertTrue(invalid.message.contains("Invalid QR", ignoreCase = true))

        val nonLpg = sivanCoordinator.validateSivanPurchaseQr(oxyQr, SivanPurchaseBrand.ARAB_GAS, SivanCylinderSize.KG_22, sivanStaff)
        assertFalse(nonLpg.accepted)
        assertTrue(nonLpg.message.contains("not Cooking Gas LPG", ignoreCase = true))

        val inSessionDup = sivanCoordinator.validateSivanPurchaseQr(
            rawQrCodeId = qr1,
            selectedBrand = SivanPurchaseBrand.ARAB_GAS,
            selectedSize = SivanCylinderSize.KG_22,
            actor = sivanStaff,
            alreadyScannedQrIds = setOf(qr1)
        )
        assertFalse(inSessionDup.accepted)
        assertTrue(inSessionDup.isDuplicate)

        val dupBatch = sivanCoordinator.submitSivanPurchaseBatchAtomic(
            actor = sivanStaff,
            brand = SivanPurchaseBrand.ARAB_GAS,
            cylinderSize = SivanCylinderSize.KG_22,
            qrCodeIds = listOf(qr1, qr1),
            businessDate = testDate
        )
        assertTrue(dupBatch is OperationResult.ValidationError)

        val firstSubmit = sivanCoordinator.submitSivanPurchaseBatchAtomic(
            actor = sivanStaff,
            brand = SivanPurchaseBrand.ARAB_GAS,
            cylinderSize = SivanCylinderSize.KG_22,
            qrCodeIds = listOf(qr1),
            businessDate = testDate,
            batchKey = "BATCH-DUP-FIRST"
        )
        assertTrue(firstSubmit is OperationResult.Success)

        val secondCheck = sivanCoordinator.validateSivanPurchaseQr(
            rawQrCodeId = qr1,
            selectedBrand = SivanPurchaseBrand.ARAB_GAS,
            selectedSize = SivanCylinderSize.KG_22,
            actor = sivanStaff
        )
        assertFalse("QR already pending in another batch must be blocked", secondCheck.accepted)
        assertTrue(secondCheck.isDuplicate)
    }

    // 8. Pending Store Receiving (Main Store Stock MUST NOT increase yet)
    @Test
    fun test08_pendingStoreReceiving_doesNotIncreaseMainStoreStock() = runBlocking<Unit> {
        val (fullBefore, emptyBefore) = StockCalculator.currentStoreBalance(
            lpg22.id,
            db.openingStockDao().getAllOpeningsOnce(),
            db.transactionDao().getAllTransactionsOnce()
        )
        assertEquals(0, fullBefore)

        val qrs = listOf("CAGAS-PEND-01", "CAGAS-PEND-02", "CAGAS-PEND-03")
        val submit = sivanCoordinator.submitSivanPurchaseBatchAtomic(
            actor = sivanStaff,
            brand = SivanPurchaseBrand.ARAB_GAS,
            cylinderSize = SivanCylinderSize.KG_22,
            qrCodeIds = qrs,
            vehicleId = sivanVehicle.id,
            vehicleName = sivanVehicle.name,
            businessDate = testDate,
            batchKey = "BATCH-PENDING-TEST"
        )
        assertTrue(submit is OperationResult.Success)

        val (fullAfterScan, emptyAfterScan) = StockCalculator.currentStoreBalance(
            lpg22.id,
            db.openingStockDao().getAllOpeningsOnce(),
            db.transactionDao().getAllTransactionsOnce()
        )
        assertEquals("Scanning alone MUST NOT increase Main Store Full Stock", fullBefore, fullAfterScan)
        assertEquals(emptyBefore, emptyAfterScan)

        val batch = db.sivanPurchaseDao().getBatchByKey("BATCH-PENDING-TEST")!!
        assertEquals(SivanPurchaseStatus.PENDING_STORE_RECEIVING, batch.parsedStatus)
        assertEquals(3, batch.pendingCount)
        assertEquals(0, batch.acceptedCount)
    }

    // 9. Confirmed Store Receiving (permissions, missing/rejected, no double confirm)
    @Test
    fun test09_confirmedStoreReceiving_blocksUnauthorizedAndDuplicateConfirm_recordsMissingRejected() = runBlocking<Unit> {
        val qrs = listOf("CAGAS-RCV-01", "CAGAS-RCV-02", "CAGAS-RCV-03", "CAGAS-RCV-04")
        sivanCoordinator.submitSivanPurchaseBatchAtomic(
            actor = sivanStaff,
            brand = SivanPurchaseBrand.EMIRATES_GAS,
            cylinderSize = SivanCylinderSize.KG_22,
            qrCodeIds = qrs,
            vehicleId = sivanVehicle.id,
            vehicleName = sivanVehicle.name,
            businessDate = testDate,
            batchKey = "BATCH-RCV-SPLIT"
        )

        val ownerAttempt = sivanCoordinator.confirmSivanStoreReceivingAtomic(
            storeActor = ownerUser,
            batchKey = "BATCH-RCV-SPLIT",
            confirmedQrIds = qrs,
            businessDate = testDate
        )
        assertTrue("Owner view-only must be blocked from confirming Store Receiving", ownerAttempt is OperationResult.ValidationError)

        val unauthStaffAttempt = sivanCoordinator.confirmSivanStoreReceivingAtomic(
            storeActor = sixStaffUsers[0],
            batchKey = "BATCH-RCV-SPLIT",
            confirmedQrIds = qrs,
            businessDate = testDate,
            staffPermissions = setOf(StaffFeaturePermission.STAFF_QR_SCANNER)
        )
        assertTrue("Unauthorized staff must be blocked from Store Receiving", unauthStaffAttempt is OperationResult.ValidationError)

        val confirm = sivanCoordinator.confirmSivanStoreReceivingAtomic(
            storeActor = adminUser,
            batchKey = "BATCH-RCV-SPLIT",
            confirmedQrIds = listOf("CAGAS-RCV-01", "CAGAS-RCV-02"),
            missingQrIds = listOf("CAGAS-RCV-03"),
            rejectedQrIds = listOf("CAGAS-RCV-04"),
            rejectionNotes = "1 valve damaged, 1 short in truck",
            businessDate = testDate
        )
        assertTrue("Authorized Store Receiving must succeed: $confirm", confirm is OperationResult.Success)

        val batch = db.sivanPurchaseDao().getBatchByKey("BATCH-RCV-SPLIT")!!
        assertEquals(SivanPurchaseStatus.PARTIALLY_CONFIRMED, batch.parsedStatus)
        assertEquals(2, batch.acceptedCount)
        assertEquals(1, batch.missingCount)
        assertEquals(1, batch.rejectedCount)
        assertEquals(0, batch.pendingCount)
        assertEquals(listOf("CAGAS-RCV-01", "CAGAS-RCV-02"), batch.acceptedQrSerialList)
        assertEquals(listOf("CAGAS-RCV-03"), batch.missingQrSerialList)
        assertEquals(listOf("CAGAS-RCV-04"), batch.rejectedQrSerialList)

        val duplicateConfirm = sivanCoordinator.confirmSivanStoreReceivingAtomic(
            storeActor = adminUser,
            batchKey = "BATCH-RCV-SPLIT",
            confirmedQrIds = listOf("CAGAS-RCV-01", "CAGAS-RCV-02"),
            businessDate = testDate
        )
        assertTrue("Duplicate Store Receiving confirmation MUST be blocked", duplicateConfirm is OperationResult.ValidationError)
        assertTrue((duplicateConfirm as OperationResult.ValidationError).message.contains("Duplicate receiving confirmation", ignoreCase = true))
    }

    // 10. Main Store Stock update (ONLY accepted cylinders enter Main Store)
    @Test
    fun test10_mainStoreStockUpdate_onlyAcceptedEnterStoreAndQrSerialsPreserved() = runBlocking<Unit> {
        val accepted1 = "CAGAS-MS-101"
        val accepted2 = "CAGAS-MS-102"
        val rejected1 = "CAGAS-MS-103"

        registerCylinder(
            qr = accepted1,
            brand = "Arab Gas",
            product = lpg22,
            size = "22 KG",
            fill = CylinderFillStatus.EMPTY,
            location = CylinderLocationType.SUPPLIER,
            lifecycle = CylinderLifecycleStatus.AT_REFILL_PLANT
        )

        sivanCoordinator.submitSivanPurchaseBatchAtomic(
            actor = sivanStaff,
            brand = SivanPurchaseBrand.ARAB_GAS,
            cylinderSize = SivanCylinderSize.KG_22,
            qrCodeIds = listOf(accepted1, accepted2, rejected1),
            vehicleId = sivanVehicle.id,
            vehicleName = sivanVehicle.name,
            businessDate = testDate,
            batchKey = "BATCH-MAIN-STORE"
        )

        val confirm = sivanCoordinator.confirmSivanStoreReceivingAtomic(
            storeActor = adminUser,
            batchKey = "BATCH-MAIN-STORE",
            confirmedQrIds = listOf(accepted1, accepted2),
            rejectedQrIds = listOf(rejected1),
            businessDate = testDate
        )
        assertTrue(confirm is OperationResult.Success)

        val (storeFullAfter, _) = StockCalculator.currentStoreBalance(
            lpg22.id,
            db.openingStockDao().getAllOpeningsOnce(),
            db.transactionDao().getAllTransactionsOnce()
        )
        assertEquals("ONLY accepted cylinders (+2) may enter Main Store Full Stock", 2, storeFullAfter)

        val purchaseTxs = db.transactionDao().getAllTransactionsOnce()
            .filter { it.type == TransactionType.STORE_PURCHASE_FULL && it.productId == lpg22.id }
        assertEquals(1, purchaseTxs.size)
        assertEquals(2, purchaseTxs.first().quantity)
        assertEquals("Arab Gas", purchaseTxs.first().purchaseCompanyName)

        val cyl1 = db.qrCylinderDao().getByQrCodeId(accepted1)!!
        assertEquals(accepted1, cyl1.qrCodeId)
        assertEquals(accepted1, cyl1.physicalSerialNumber)
        assertEquals(CylinderFillStatus.FULL, cyl1.fillStatus)
        assertEquals(CylinderLocationType.MAIN_STORE, cyl1.locationType)

        val rejectedCyl = db.qrCylinderDao().getByQrCodeId(rejected1)
        assertTrue("Rejected cylinder must NOT enter Main Store Full stock", rejectedCyl == null)
    }

    // 11. Distribution from Main Store to ALL existing 6 Staff members
    @Test
    fun test11_adminDistributionToAllSixExistingStaffMembers_updatesMainStoreAndAllSixVehicles() = runBlocking<Unit> {
        val targets = SivanPurchaseCoordinator.resolveDistributionTargets(
            users = listOf(adminUser, ownerUser, sivanStaff) + sixStaffUsers,
            vehicles = listOf(sivanVehicle) + sixStaffVehicles
        )
        assertEquals("Must resolve all 6 distribution Staff members (excluding Sivan)", 6, targets.size)
        assertEquals(
            setOf("Nadeem", "Fazalamin", "Fawad", "Ragavan", "Jinu", "SAJAN"),
            targets.mapNotNull { it.first?.displayName }.toSet()
        )

        val sixQrs = (1..6).map { "CAGAS-DIST-6-$it" }
        val submitRes = sivanCoordinator.submitSivanPurchaseBatchAtomic(
            actor = sivanStaff,
            brand = SivanPurchaseBrand.ARAB_GAS,
            cylinderSize = SivanCylinderSize.KG_22,
            qrCodeIds = sixQrs,
            vehicleId = sivanVehicle.id,
            vehicleName = sivanVehicle.name,
            businessDate = testDate,
            batchKey = "BATCH-DIST-6STAFF"
        )
        assertTrue(submitRes is OperationResult.Success)

        val confirmRes = sivanCoordinator.confirmSivanStoreReceivingAtomic(
            storeActor = adminUser,
            batchKey = "BATCH-DIST-6STAFF",
            confirmedQrIds = sixQrs,
            businessDate = testDate
        )
        assertTrue(confirmRes is OperationResult.Success)
        val (storeFullAfterConfirm, _) = StockCalculator.currentStoreBalance(
            lpg22.id,
            db.openingStockDao().getAllOpeningsOnce(),
            db.transactionDao().getAllTransactionsOnce()
        )
        assertEquals(6, storeFullAfterConfirm)

        val staffAttempt = sivanCoordinator.distributeSivanStockToStaffAtomic(
            admin = sivanStaff,
            batchKey = "BATCH-DIST-6STAFF",
            targetVehicleId = sixStaffVehicles[0].id,
            qrCodeIds = listOf(sixQrs[0]),
            businessDate = testDate
        )
        assertTrue("Non-Admin must be blocked from Main Store distribution", staffAttempt is OperationResult.ValidationError)

        sixStaffVehicles.forEachIndexed { idx, vehicle ->
            val qr = sixQrs[idx]
            val distRes = sivanCoordinator.distributeSivanStockToStaffAtomic(
                admin = adminUser,
                batchKey = "BATCH-DIST-6STAFF",
                targetVehicleId = vehicle.id,
                qrCodeIds = listOf(qr),
                businessDate = testDate,
                notes = "Morning route stock for ${vehicle.name}"
            )
            assertTrue("Distribution to ${vehicle.name} must succeed: $distRes", distRes is OperationResult.Success)

            val (vehFull, _) = StockCalculator.currentVehicleBalance(
                vehicle.id,
                lpg22.id,
                db.openingStockDao().getAllOpeningsOnce(),
                db.transactionDao().getAllTransactionsOnce()
            )
            assertEquals("Vehicle ${vehicle.name} must hold +1 Full cylinder", 1, vehFull)

            val cyl = db.qrCylinderDao().getByQrCodeId(qr)!!
            assertEquals(CylinderLocationType.VEHICLE, cyl.locationType)
            assertEquals(vehicle.id, cyl.vehicleId)
            assertEquals(vehicle.name, cyl.vehicleName)
        }

        val (storeFullFinal, _) = StockCalculator.currentStoreBalance(
            lpg22.id,
            db.openingStockDao().getAllOpeningsOnce(),
            db.transactionDao().getAllTransactionsOnce()
        )
        assertEquals("Main Store Full Stock must be 0 after distributing all 6 cylinders", 0, storeFullFinal)

        val transferTxs = db.transactionDao().getAllTransactionsOnce()
            .filter { it.type == TransactionType.VEHICLE_FULL_RECEIVED && it.productId == lpg22.id }
        assertEquals(6, transferTxs.size)

        val distRecords = db.sivanPurchaseDao().getDistributionsForBatchOnce("BATCH-DIST-6STAFF")
        assertEquals(6, distRecords.size)
        assertEquals(
            setOf("Nadeem", "Fazalamin", "Fawad", "Ragavan", "Jinu", "SAJAN"),
            distRecords.map { it.targetStaffName }.toSet()
        )

        val doubleDist = sivanCoordinator.distributeSivanStockToStaffAtomic(
            admin = adminUser,
            batchKey = "BATCH-DIST-6STAFF",
            targetVehicleId = sixStaffVehicles[0].id,
            qrCodeIds = listOf(sixQrs[0]),
            businessDate = testDate
        )
        assertTrue("Re-distributing an already distributed QR must be blocked", doubleDist is OperationResult.ValidationError)

        val updatedBatch = db.sivanPurchaseDao().getBatchByKey("BATCH-DIST-6STAFF")!!
        assertEquals(6, updatedBatch.distributedCount)
        val items = db.sivanPurchaseDao().getItemsForBatchOnce("BATCH-DIST-6STAFF")
        assertTrue(items.all { it.parsedOutcome == SivanItemOutcome.DISTRIBUTED_TO_STAFF })
    }

    // 12. Purchase history, Admin verification, audit logs & Room v30 -> v31 migration
    @Test
    fun test12_purchaseHistory_adminVerification_auditLogs_adminDashboardAndMigration30To31() = runBlocking<Unit> {
        val qr = "CAGAS-HIST-22-01"
        sivanCoordinator.submitSivanPurchaseBatchAtomic(
            actor = sivanStaff,
            brand = SivanPurchaseBrand.EMIRATES_GAS,
            cylinderSize = SivanCylinderSize.KG_22,
            qrCodeIds = listOf(qr),
            vehicleId = sivanVehicle.id,
            vehicleName = sivanVehicle.name,
            businessDate = testDate,
            batchKey = "BATCH-HIST-01"
        )

        val earlyVerify = sivanCoordinator.verifySivanPurchaseByAdminAtomic(adminUser, "BATCH-HIST-01", businessDate = testDate)
        assertTrue("Admin verification must wait until Store Receiving confirmation", earlyVerify is OperationResult.ValidationError)

        val rcvRes = sivanCoordinator.confirmSivanStoreReceivingAtomic(
            storeActor = adminUser,
            batchKey = "BATCH-HIST-01",
            confirmedQrIds = listOf(qr),
            businessDate = testDate
        )
        assertTrue(rcvRes is OperationResult.Success)

        val verifyRes = sivanCoordinator.verifySivanPurchaseByAdminAtomic(
            admin = adminUser,
            batchKey = "BATCH-HIST-01",
            verificationNotes = "Audited invoice & physical cylinders",
            businessDate = testDate
        )
        assertTrue("Admin verification must succeed: $verifyRes", verifyRes is OperationResult.Success)

        val batch = db.sivanPurchaseDao().getBatchByKey("BATCH-HIST-01")!!
        assertEquals(SivanPurchaseStatus.ADMIN_VERIFIED, batch.parsedStatus)
        assertEquals(adminUser.displayName, batch.adminVerifiedByName)
        assertEquals(sivanStaff.displayName, batch.sivanStaffName)
        assertEquals(sivanVehicle.name, batch.vehicleName)
        assertTrue(batch.purchaseReference.startsWith("SIV-PUR-"))
        assertTrue(batch.receivedAtMs > 0L)
        assertTrue(batch.adminVerifiedAtMs > 0L)

        val scanLogs = db.qrScanLogDao().getHistoryForCylinderOnce(qr)
        assertTrue("Scan log must include SIVAN_PURCHASE_CONFIRMED", scanLogs.any { it.operationCode == "SIVAN_PURCHASE_CONFIRMED" })
        val permAudits = db.antiTheftDao().getAuditForQrOnce(qr)
        assertTrue("Permanent audit log must record SIVAN_PURCHASE_CONFIRMED", permAudits.any { it.operationType == "SIVAN_PURCHASE_CONFIRMED" })
        val smartAudits = db.qrSmartDao().getAllAuditEventsOnce()
        assertTrue(smartAudits.any { it.eventType == "SIVAN_PURCHASE_PENDING_RECEIVING" })
        assertTrue(smartAudits.any { it.eventType == "SIVAN_PURCHASE_STORE_CONFIRMED" })
        assertTrue(smartAudits.any { it.eventType == "SIVAN_PURCHASE_ADMIN_VERIFIED" })

        val dbName = "test_migration_30_31_${System.nanoTime()}.db"
        try {
            val helper = FrameworkSQLiteOpenHelperFactory().create(
                SupportSQLiteOpenHelper.Configuration.builder(context)
                    .name(dbName)
                    .callback(object : SupportSQLiteOpenHelper.Callback(30) {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            db.execSQL("CREATE TABLE IF NOT EXISTS legacy_marker (id INTEGER PRIMARY KEY, note TEXT NOT NULL)")
                            db.execSQL("INSERT INTO legacy_marker (id, note) VALUES (1, 'preserved_v30_data')")
                        }

                        override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                    })
                    .build()
            )
            val sqliteDb = helper.writableDatabase
            ConcordDatabase.MIGRATION_30_31.migrate(sqliteDb)

            sqliteDb.query("SELECT note FROM legacy_marker WHERE id = 1").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("preserved_v30_data", c.getString(0))
            }

            listOf(
                "sivan_purchase_batches",
                "sivan_purchase_items",
                "sivan_distribution_records"
            ).forEach { tableName ->
                sqliteDb.query("SELECT name FROM sqlite_master WHERE type='table' AND name='$tableName'").use { c ->
                    assertTrue("Migration 30->31 must create table $tableName", c.moveToFirst())
                }
            }
            helper.close()
        } finally {
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun test12b_adminDashboardExposesSivanPurchaseReceivingControl() {
        var openedSivanFromAdmin = false

        composeRule.setContent {
            ConcordGasTheme {
                AdminDashboardScreen(
                    adminName = "Admin",
                    selectedDate = testDate,
                    summary = null,
                    products = listOf(lpg11, lpg22, lpg44),
                    onDateSelected = {},
                    onOpenInventory = {},
                    onOpenStore = {},
                    onOpenVehicles = {},
                    onOpenVehicleDetail = {},
                    onOpenReports = {},
                    onOpenSivanPurchase = { openedSivanFromAdmin = true },
                    sivanPendingReceivingCount = 3,
                    onOpenSmartExchange = {},
                    onLogout = {}
                )
            }
        }

        composeRule.onNodeWithTag("admin_dashboard_lazy_list")
            .performScrollToNode(hasTestTag("admin_open_sivan_purchase"))
        composeRule.onNodeWithTag("admin_open_sivan_purchase").assertIsDisplayed().performClick()
        assertTrue("Admin Dashboard SIVAN Purchase control must open SIVAN Purchase screen", openedSivanFromAdmin)
    }
}
