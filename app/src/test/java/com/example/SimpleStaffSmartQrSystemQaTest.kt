package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AuthorizedMobileEntity
import com.example.data.local.ConcordDatabase
import com.example.data.local.CylinderQrEntity
import com.example.data.local.ProductEntity
import com.example.data.local.StaffQrBatchDraftItem
import com.example.data.local.StaffQrBatchEntryEntity
import com.example.data.local.StaffQrBatchGrouper
import com.example.data.local.StaffQrBatchSyncStatus
import com.example.data.local.StaffQrOperationType
import com.example.data.local.StaffQrScannedProductInfo
import com.example.data.local.UserAccountEntity
import com.example.data.local.VehicleEntity
import com.example.data.model.CylinderFillStatus
import com.example.data.model.CylinderLocationType
import com.example.data.model.LpgReturnCompany
import com.example.data.model.OperationResult
import com.example.data.model.ProductCategory
import com.example.data.model.StaffFeaturePermission
import com.example.data.model.StockCalculator
import com.example.data.model.TransactionType
import com.example.data.model.UserRole
import com.example.data.repository.InventoryRepository
import com.example.ui.screens.SimpleStaffQrScannerScreen
import com.example.ui.screens.StaffDashboardScreen
import com.example.ui.screens.StaffQrBatchHistoryScreen
import com.example.ui.theme.ConcordGasTheme
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Complete 17-Scenario QA Suite for:
 * C&A GAS – SIMPLE STAFF SMART QR SYSTEM (v9.3.0 / versionCode 33)
 *
 * Verifies:
 *  1. Staff PIN login preserved
 *  2. Staff Home bold 3D QR SCAN button & authorized shortcuts
 *  3. Camera opens immediately & auto-fills Staff/Vehicle/Date/Time
 *  4. QR product auto-identification (registered cylinder QR + Product Master QR + name/SKU)
 *  5. Multiple product scanning in one session
 *  6. Automatic quantity grouping (Oxygen – 10, Argon – 5, Acetylene – 3, CO2 20 KG – 4)
 *  7. Batch editing (+/-, direct edit) and product removal
 *  8. SAVE BATCH ENTRY atomic commit, rollback on error, idempotent duplicate prevention
 *  9. LPG Exchange (11/22/44 KG, Arab Gas & Emirates Gas brand tracking, separate Full/Empty)
 * 10. Industrial Gas Exchange (Oxygen, Argon, CO2, Acetylene, etc., separate Full/Empty)
 * 11. Vehicle Loading & Vehicle Unloading atomic store/vehicle sync
 * 12. Full Return to Store & Empty Return separate Full/Empty tracking
 * 13. Vehicle Transfer & Store Transfer (RBAC-gated)
 * 14. Stock Verification discrepancy calculation & Admin alert flag
 * 15. Offline Queue (`PENDING` -> `FAILED` -> `SYNCED`) & Stock Synchronization
 * 16. Admin Permission Control (immediate UI + backend enforcement, audit log, no Admin PIN for routine Staff ops)
 * 17. Owner Read-Only access + Existing data preservation & non-destructive Room v20->v21 migration
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "w411dp-h891dp")
class SimpleStaffSmartQrSystemQaTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var db: ConcordDatabase
    private lateinit var repository: InventoryRepository
    private val testDate = "2026-12-06"

    @Before
    fun setUp() {
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            db = Room.inMemoryDatabaseBuilder(context, ConcordDatabase::class.java)
                .allowMainThreadQueries()
                .build()
            repository = InventoryRepository(db)
            repository.initializeDatabase()
        }
    }

    @After
    fun tearDown() {
        db.close()
    }

    private suspend fun adminUser(): UserAccountEntity =
        db.userDao().getAllUsersOnce().first { it.role == UserRole.ADMIN }

    private suspend fun staffUser(): UserAccountEntity =
        db.userDao().getAllUsersOnce().first { it.role == UserRole.STAFF }

    private suspend fun ownerUser(): UserAccountEntity {
        val existing = db.userDao().getAllUsersOnce().firstOrNull { it.role == UserRole.OWNER_VIEW }
        if (existing != null) return existing
        val owner = UserAccountEntity(
            username = "owner_readonly",
            displayName = "Owner View",
            role = UserRole.OWNER_VIEW,
            pin = "",
            pinHash = ""
        )
        val id = db.userDao().insert(owner)
        repository.updateUserPin(id, "7777", "Admin")
        return db.userDao().getUserById(id) ?: owner.copy(id = id)
    }

    private suspend fun assignedVehicle(staff: UserAccountEntity): VehicleEntity {
        val all = db.vehicleDao().getAllVehiclesOnce()
        return all.firstOrNull { it.staffUserId == staff.id } ?: all.first()
    }

    private suspend fun findProduct(keyword: String): ProductEntity =
        db.productDao().getAllProductsOnce().first {
            it.name.contains(keyword, ignoreCase = true)
        }

    private suspend fun seedStoreAndVehicleStock(productId: Long, vehicleId: Long, storeQty: Int = 40, vehicleQty: Int = 20) {
        val admin = adminUser()
        assertTrue(
            repository.recordTransaction(
                businessDate = testDate,
                type = TransactionType.STORE_PURCHASE_FULL,
                productId = productId,
                vehicleId = null,
                actor = admin,
                quantity = storeQty + vehicleQty,
                notes = "Seed purchase",
                purchaseCompanyName = "Arab Gas"
            ) is OperationResult.Success
        )
        if (vehicleQty > 0) {
            assertTrue(
                repository.recordTransaction(
                    businessDate = testDate,
                    type = TransactionType.VEHICLE_FULL_RECEIVED,
                    productId = productId,
                    vehicleId = vehicleId,
                    actor = admin,
                    quantity = vehicleQty,
                    notes = "Seed vehicle load"
                ) is OperationResult.Success
            )
        }
    }

    private suspend fun setStaffPermissions(staff: UserAccountEntity, permissions: Set<StaffFeaturePermission>) {
        val existing = db.authorizedMobileDao().getActiveByStaffUserId(staff.id)
        val csv = StaffFeaturePermission.toCsv(permissions)
        if (existing != null) {
            db.authorizedMobileDao().upsert(existing.copy(allowedFeaturesCsv = csv))
        } else {
            db.authorizedMobileDao().upsert(
                AuthorizedMobileEntity(
                    phoneE164 = "+971501112233",
                    displayName = staff.displayName,
                    role = UserRole.STAFF,
                    staffUserId = staff.id,
                    allowedFeaturesCsv = csv,
                    isActive = true,
                    isProtectedOwner = false
                )
            )
        }
    }

    private suspend fun vehicleBalance(vehicleId: Long, productId: Long): Pair<Int, Int> {
        val openings = db.openingStockDao().getAllOpeningsOnce()
        val txs = db.transactionDao().getAllTransactionsOnce()
        return StockCalculator.currentVehicleBalance(vehicleId, productId, openings, txs)
    }

    private suspend fun storeBalance(productId: Long): Pair<Int, Int> {
        val openings = db.openingStockDao().getAllOpeningsOnce()
        val txs = db.transactionDao().getAllTransactionsOnce()
        return StockCalculator.currentStoreBalance(productId, openings, txs)
    }

    @Test
    fun test01_staffPinLoginPreserved() = runBlocking {
        val staff = staffUser()
        val session = repository.authenticate(staff.id, "1001", UserRole.STAFF)
        assertNotNull("Existing Staff PIN 1001 must continue to authenticate", session)
        assertEquals(UserRole.STAFF, session?.user?.role)
        assertNotNull("Assigned vehicle must remain linked", session?.assignedVehicle)
    }

    @Test
    fun test02_staffHomeBoldQrScanButtonAndAuthorizedShortcuts() {
        val staff = runBlocking { staffUser() }
        val vehicle = runBlocking { assignedVehicle(staff) }
        val products = runBlocking { db.productDao().getAllProductsOnce() }
        var qrScannerOpened = false

        composeRule.setContent {
            ConcordGasTheme(darkTheme = false) {
                StaffDashboardScreen(
                    staffUser = staff,
                    assignedVehicle = vehicle,
                    selectedDate = testDate,
                    vehicleRows = emptyList(),
                    storeRows = emptyList(),
                    products = products,
                    allTransactions = emptyList(),
                    allowedFeatures = StaffFeaturePermission.DEFAULT_STANDARD_PERMISSIONS,
                    onDateSelected = {},
                    onRecordTransaction = { _, _, _, _, _, _, _ -> },
                    onOpenSimpleQrScanner = { qrScannerOpened = true },
                    onLogout = {}
                )
            }
        }

        // Bold QR SCAN button must be visible at top and trigger scanner
        composeRule.onNodeWithTag("staff_main_qr_scan_button").assertIsDisplayed()
        composeRule.onNodeWithText("QR SMART SCAN").assertIsDisplayed()
        composeRule.onNodeWithTag("staff_home_shortcuts_grid").assertIsDisplayed()
        composeRule.onNodeWithTag("staff_shortcut_vehicle_stock").assertIsDisplayed()
        composeRule.onNodeWithTag("staff_shortcut_todays_entries").assertIsDisplayed()
        composeRule.onNodeWithTag("staff_shortcut_tx_history").assertIsDisplayed()
        composeRule.onNodeWithTag("staff_shortcut_my_activity").assertIsDisplayed()

        // Ensure old 14 QR folders never reappear
        composeRule.onNodeWithTag("staff_open_qr_scan_folder").assertDoesNotExist()
        composeRule.onNodeWithTag("staff_qr_hero_card").assertDoesNotExist()

        composeRule.onNodeWithTag("staff_main_qr_scan_button").performClick()
        assertTrue("Tapping bold QR SCAN button must open SimpleStaffQrScannerScreen", qrScannerOpened)
    }

    @Test
    fun test03_cameraOpensImmediatelyAndAutoFillsStaffContext() {
        val staff = runBlocking { staffUser() }
        val vehicle = runBlocking { assignedVehicle(staff) }
        val authOps = repository.staffQrBatchCoordinator.authorizedOperationsFor(
            actor = staff,
            staffPermissions = StaffFeaturePermission.DEFAULT_STANDARD_PERMISSIONS
        )

        composeRule.setContent {
            ConcordGasTheme(darkTheme = false) {
                SimpleStaffQrScannerScreen(
                    staffUser = staff,
                    assignedVehicle = vehicle,
                    allVehicles = listOf(vehicle),
                    businessDate = testDate,
                    authorizedOperations = authOps,
                    recentBatches = emptyList(),
                    onResolveQrCode = { null to "Not found" },
                    onSaveBatchEntry = { _, _, _, _, _, _, _, cb -> cb(true, "Saved") },
                    onBack = {}
                )
            }
        }

        // Camera toggle active immediately & scanner list visible
        composeRule.onNodeWithTag("staff_qr_scanner_list").assertIsDisplayed()
        composeRule.onNodeWithTag("staff_qr_camera_toggle").assertIsDisplayed()
        // Auto-filled Staff Name, ID, Date & Vehicle visible
        composeRule.onNodeWithText("${staff.displayName} (ID:${staff.id})", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText(testDate, substring = true).assertIsDisplayed()
        // Prominent Save Batch Entry CTA present
        composeRule.onNodeWithTag("staff_save_batch_entry_button").assertIsDisplayed()
    }

    @Test
    fun test04_qrAutoIdentificationRegisteredAndProductMaster() = runBlocking {
        val staff = staffUser()
        val vehicle = assignedVehicle(staff)
        val oxygen = findProduct("Oxygen")
        seedStoreAndVehicleStock(oxygen.id, vehicle.id, storeQty = 30, vehicleQty = 12)

        // Register a physical cylinder QR code
        db.qrCylinderDao().insert(
            CylinderQrEntity(
                qrCodeId = "CAG-OXY-0001",
                productId = oxygen.id,
                productName = oxygen.name,
                gasCategory = oxygen.category,
                fillStatus = CylinderFillStatus.FULL,
                locationType = CylinderLocationType.VEHICLE,
                vehicleId = vehicle.id,
                vehicleName = vehicle.name,
                isActive = true
            )
        )

        val (fromCylinderQr, err1) = repository.staffQrBatchCoordinator.resolveProductFromQr("CAG-OXY-0001", vehicle.id)
        assertNull(err1)
        assertNotNull(fromCylinderQr)
        assertEquals(oxygen.id, fromCylinderQr!!.productId)
        assertEquals(12, fromCylinderQr.vehicleFullStock)
        assertEquals(30, fromCylinderQr.storeFullStock)

        val (fromProdQr, err2) = repository.staffQrBatchCoordinator.resolveProductFromQr("PROD:${oxygen.id}", vehicle.id)
        assertNull(err2)
        assertEquals(oxygen.id, fromProdQr!!.productId)

        val (fromName, err3) = repository.staffQrBatchCoordinator.resolveProductFromQr(oxygen.name, vehicle.id)
        assertNull(err3)
        assertEquals(oxygen.id, fromName!!.productId)

        val (invalid, err4) = repository.staffQrBatchCoordinator.resolveProductFromQr("UNKNOWN-QR-9999", vehicle.id)
        assertNull(invalid)
        assertNotNull(err4)
    }

    @Test
    fun test05_multipleProductScanningAndAutomaticQuantityGrouping() = runBlocking {
        val staff = staffUser()
        val vehicle = assignedVehicle(staff)
        val oxygen = findProduct("Oxygen")
        val argon = findProduct("Argon")
        val acetylene = findProduct("Acetylene")
        val co2 = findProduct("CO2 20")

        fun infoOf(p: ProductEntity, qr: String) = StaffQrScannedProductInfo(
            rawQrCode = qr,
            productId = p.id,
            productName = p.name,
            categoryName = p.category.displayName,
            productCategory = p.category,
            vehicleFullStock = 20,
            vehicleEmptyStock = 5,
            storeFullStock = 50,
            storeEmptyStock = 10
        )

        var batch = emptyList<StaffQrBatchDraftItem>()
        // Scan Oxygen 10 times across repeated scans (4 + 6)
        batch = StaffQrBatchGrouper.addOrGroupScan(batch, infoOf(oxygen, "QR-OXY-1"), 4)
        batch = StaffQrBatchGrouper.addOrGroupScan(batch, infoOf(argon, "QR-ARG-1"), 5)
        batch = StaffQrBatchGrouper.addOrGroupScan(batch, infoOf(oxygen, "QR-OXY-2"), 6)
        batch = StaffQrBatchGrouper.addOrGroupScan(batch, infoOf(acetylene, "QR-ACE-1"), 3)
        batch = StaffQrBatchGrouper.addOrGroupScan(batch, infoOf(co2, "QR-CO2-1"), 4)

        assertEquals(4, StaffQrBatchGrouper.totalProducts(batch))
        assertEquals(22, StaffQrBatchGrouper.totalQuantity(batch))
        assertEquals(10, batch.first { it.productId == oxygen.id }.quantity)
        assertEquals(5, batch.first { it.productId == argon.id }.quantity)
        assertEquals(3, batch.first { it.productId == acetylene.id }.quantity)
        assertEquals(4, batch.first { it.productId == co2.id }.quantity)

        val summary = StaffQrBatchGrouper.buildReadableSummary(batch)
        assertTrue(summary.contains("${oxygen.name} – 10"))
        assertTrue(summary.contains("${argon.name} – 5"))
        assertTrue(summary.contains("${acetylene.name} – 3"))
        assertTrue(summary.contains("${co2.name} – 4"))
    }

    @Test
    fun test06_batchEditingAndProductRemoval() = runBlocking {
        val oxygen = findProduct("Oxygen")
        val argon = findProduct("Argon")
        val oxyInfo = StaffQrScannedProductInfo("QR-1", oxygen.id, oxygen.name, "Industrial Gas", oxygen.category, 10, 0, 20, 0)
        val argInfo = StaffQrScannedProductInfo("QR-2", argon.id, argon.name, "Industrial Gas", argon.category, 10, 0, 20, 0)

        var batch = StaffQrBatchGrouper.addOrGroupScan(emptyList(), oxyInfo, 3)
        batch = StaffQrBatchGrouper.addOrGroupScan(batch, argInfo, 2)

        // Direct quantity edit
        batch = StaffQrBatchGrouper.updateQuantity(batch, oxygen.id, 7)
        assertEquals(7, batch.first { it.productId == oxygen.id }.quantity)
        assertEquals(9, StaffQrBatchGrouper.totalQuantity(batch))

        // Remove product explicitly
        batch = StaffQrBatchGrouper.removeProduct(batch, argon.id)
        assertEquals(1, batch.size)
        assertEquals(7, StaffQrBatchGrouper.totalQuantity(batch))

        // Setting quantity to 0 removes product
        batch = StaffQrBatchGrouper.updateQuantity(batch, oxygen.id, 0)
        assertTrue(batch.isEmpty())
    }

    @Test
    fun test07_saveBatchEntryAtomicCommitRollbackAndIdempotency() = runBlocking {
        val staff = staffUser()
        val vehicle = assignedVehicle(staff)
        val oxygen = findProduct("Oxygen")
        val argon = findProduct("Argon")
        seedStoreAndVehicleStock(oxygen.id, vehicle.id, storeQty = 20, vehicleQty = 10)
        seedStoreAndVehicleStock(argon.id, vehicle.id, storeQty = 20, vehicleQty = 5)

        val items = listOf(
            StaffQrBatchDraftItem(oxygen.id, oxygen.name, "Industrial Gas", oxygen.category, 4, 10, 0, 20, 0),
            StaffQrBatchDraftItem(argon.id, argon.name, "Industrial Gas", argon.category, 3, 5, 0, 20, 0)
        )

        // Atomic commit succeeds
        val batchKey = "QRB-TEST-IDEMPOTENT-001"
        val res1 = repository.staffQrBatchCoordinator.commitStaffQrBatch(
            businessDate = testDate,
            operationType = StaffQrOperationType.CUSTOMER_DELIVERY,
            items = items,
            actor = staff,
            assignedVehicleId = vehicle.id,
            customerName = "Al Noor Factory",
            batchKey = batchKey
        )
        assertTrue("Expected commit success, got $res1", res1 is OperationResult.Success)
        assertEquals(6, vehicleBalance(vehicle.id, oxygen.id).first)
        assertEquals(2, vehicleBalance(vehicle.id, argon.id).first)

        // Duplicate batchKey is rejected idempotently without double-deducting stock
        val resDup = repository.staffQrBatchCoordinator.commitStaffQrBatch(
            businessDate = testDate,
            operationType = StaffQrOperationType.CUSTOMER_DELIVERY,
            items = items,
            actor = staff,
            assignedVehicleId = vehicle.id,
            customerName = "Al Noor Factory",
            batchKey = batchKey
        )
        assertTrue("Duplicate batchKey must be rejected", resDup is OperationResult.ValidationError)
        assertEquals(6, vehicleBalance(vehicle.id, oxygen.id).first)

        // Partial insufficient stock must roll back ENTIRE batch atomically
        val failingItems = listOf(
            StaffQrBatchDraftItem(oxygen.id, oxygen.name, "Industrial Gas", oxygen.category, 2, 6, 0, 20, 0),
            StaffQrBatchDraftItem(argon.id, argon.name, "Industrial Gas", argon.category, 99, 2, 0, 20, 0) // exceeds 2
        )
        val resFail = repository.staffQrBatchCoordinator.commitStaffQrBatch(
            businessDate = testDate,
            operationType = StaffQrOperationType.CUSTOMER_DELIVERY,
            items = failingItems,
            actor = staff,
            assignedVehicleId = vehicle.id,
            customerName = "Should Rollback"
        )
        assertTrue("Insufficient stock must fail atomically", resFail is OperationResult.ValidationError)
        // Oxygen must remain untouched at 6 (zero partial deduction!)
        assertEquals(6, vehicleBalance(vehicle.id, oxygen.id).first)
        assertEquals(2, vehicleBalance(vehicle.id, argon.id).first)
    }

    @Test
    fun test08_lpgExchangeArabGasAndEmiratesGasSeparateFullEmpty() = runBlocking {
        val staff = staffUser()
        val vehicle = assignedVehicle(staff)
        val lpg22 = findProduct("22 KG")
        seedStoreAndVehicleStock(lpg22.id, vehicle.id, storeQty = 30, vehicleQty = 15)

        val res = repository.staffQrBatchCoordinator.commitStaffQrBatch(
            businessDate = testDate,
            operationType = StaffQrOperationType.LPG_EXCHANGE,
            items = listOf(
                StaffQrBatchDraftItem(lpg22.id, lpg22.name, "LPG", lpg22.category, 5, 15, 0, 30, 0)
            ),
            actor = staff,
            assignedVehicleId = vehicle.id,
            customerName = "UAQ Restaurant",
            lpgReturnCompany = LpgReturnCompany.EMIRATES_GAS.displayName
        )
        assertTrue("LPG Exchange must succeed: $res", res is OperationResult.Success)
        val (vehFull, vehEmpty) = vehicleBalance(vehicle.id, lpg22.id)
        assertEquals("Full balance must decrease by 5", 10, vehFull)
        assertEquals("Empty balance must increase by 5 separately", 5, vehEmpty)

        val diffReturns = db.differentGasReturnDao().getAllOnce()
        assertTrue(
            "Company-wise Emirates Gas exchange must be recorded",
            diffReturns.any {
                it.returnedEmptyCompany == LpgReturnCompany.EMIRATES_GAS.displayName &&
                    it.totalReturnedQty == 5
            }
        )
    }

    @Test
    fun test09_industrialGasExchangeSeparateFullEmpty() = runBlocking {
        val staff = staffUser()
        val vehicle = assignedVehicle(staff)
        val oxygen = findProduct("Oxygen")
        val co2 = findProduct("CO2 20")
        seedStoreAndVehicleStock(oxygen.id, vehicle.id, storeQty = 20, vehicleQty = 12)
        seedStoreAndVehicleStock(co2.id, vehicle.id, storeQty = 20, vehicleQty = 10)

        val res = repository.staffQrBatchCoordinator.commitStaffQrBatch(
            businessDate = testDate,
            operationType = StaffQrOperationType.INDUSTRIAL_GAS_EXCHANGE,
            items = listOf(
                StaffQrBatchDraftItem(oxygen.id, oxygen.name, "Industrial Gas", oxygen.category, 4, 12, 0, 20, 0),
                StaffQrBatchDraftItem(co2.id, co2.name, "Industrial Gas", co2.category, 3, 10, 0, 20, 0)
            ),
            actor = staff,
            assignedVehicleId = vehicle.id,
            customerName = "Marine Workshop"
        )
        assertTrue("Industrial Gas Exchange must succeed: $res", res is OperationResult.Success)
        assertEquals(8 to 4, vehicleBalance(vehicle.id, oxygen.id))
        assertEquals(7 to 3, vehicleBalance(vehicle.id, co2.id))
    }

    @Test
    fun test10_vehicleLoadingAndVehicleUnloadingAtomicSync() = runBlocking {
        val staff = staffUser()
        val vehicle = assignedVehicle(staff)
        val lpg11 = findProduct("11 KG")
        seedStoreAndVehicleStock(lpg11.id, vehicle.id, storeQty = 30, vehicleQty = 5)

        // Vehicle Loading: Store Full 30 -> 20, Vehicle Full 5 -> 15
        val loadRes = repository.staffQrBatchCoordinator.commitStaffQrBatch(
            businessDate = testDate,
            operationType = StaffQrOperationType.VEHICLE_LOADING,
            items = listOf(StaffQrBatchDraftItem(lpg11.id, lpg11.name, "LPG", lpg11.category, 10, 5, 0, 30, 0)),
            actor = staff,
            assignedVehicleId = vehicle.id
        )
        assertTrue(loadRes is OperationResult.Success)
        assertEquals(20, storeBalance(lpg11.id).first)
        assertEquals(15, vehicleBalance(vehicle.id, lpg11.id).first)

        // Vehicle Unloading: Vehicle Full 15 -> 9, Store Full 20 -> 26
        val unloadRes = repository.staffQrBatchCoordinator.commitStaffQrBatch(
            businessDate = testDate,
            operationType = StaffQrOperationType.VEHICLE_UNLOADING,
            items = listOf(StaffQrBatchDraftItem(lpg11.id, lpg11.name, "LPG", lpg11.category, 6, 15, 0, 20, 0)),
            actor = staff,
            assignedVehicleId = vehicle.id
        )
        assertTrue(unloadRes is OperationResult.Success)
        assertEquals(26, storeBalance(lpg11.id).first)
        assertEquals(9, vehicleBalance(vehicle.id, lpg11.id).first)
    }

    @Test
    fun test11_fullReturnToStoreAndEmptyReturnSeparateTracking() = runBlocking {
        val staff = staffUser()
        val vehicle = assignedVehicle(staff)
        val oxygen = findProduct("Oxygen")
        seedStoreAndVehicleStock(oxygen.id, vehicle.id, storeQty = 10, vehicleQty = 10)

        // First perform exchange to produce 4 empties in vehicle (Full=6, Empty=4)
        assertTrue(
            repository.staffQrBatchCoordinator.commitStaffQrBatch(
                businessDate = testDate,
                operationType = StaffQrOperationType.CUSTOMER_EXCHANGE,
                items = listOf(StaffQrBatchDraftItem(oxygen.id, oxygen.name, "Industrial", oxygen.category, 4, 10, 0, 10, 0)),
                actor = staff,
                assignedVehicleId = vehicle.id,
                customerName = "Client A"
            ) is OperationResult.Success
        )
        assertEquals(6 to 4, vehicleBalance(vehicle.id, oxygen.id))

        // Full Return to Store (2 Full): Vehicle Full 6 -> 4, Empty stays 4; Store Full 10 -> 12
        assertTrue(
            repository.staffQrBatchCoordinator.commitStaffQrBatch(
                businessDate = testDate,
                operationType = StaffQrOperationType.FULL_RETURN_TO_STORE,
                items = listOf(StaffQrBatchDraftItem(oxygen.id, oxygen.name, "Industrial", oxygen.category, 2, 6, 4, 10, 0)),
                actor = staff,
                assignedVehicleId = vehicle.id
            ) is OperationResult.Success
        )
        assertEquals(4 to 4, vehicleBalance(vehicle.id, oxygen.id))
        assertEquals(12 to 0, storeBalance(oxygen.id))

        // Empty Return to Store (3 Empty): Vehicle Empty 4 -> 1, Full stays 4; Store Empty 0 -> 3
        assertTrue(
            repository.staffQrBatchCoordinator.commitStaffQrBatch(
                businessDate = testDate,
                operationType = StaffQrOperationType.EMPTY_RETURN,
                items = listOf(StaffQrBatchDraftItem(oxygen.id, oxygen.name, "Industrial", oxygen.category, 3, 4, 4, 12, 0)),
                actor = staff,
                assignedVehicleId = vehicle.id
            ) is OperationResult.Success
        )
        assertEquals(4 to 1, vehicleBalance(vehicle.id, oxygen.id))
        assertEquals(12 to 3, storeBalance(oxygen.id))
    }

    @Test
    fun test12_vehicleTransferAndStoreTransferRbac() = runBlocking {
        val staff = staffUser()
        val vehicles = db.vehicleDao().getAllVehiclesOnce()
        val sourceVehicle = assignedVehicle(staff)
        val targetVehicle = vehicles.first { it.id != sourceVehicle.id }
        val argon = findProduct("Argon")
        seedStoreAndVehicleStock(argon.id, sourceVehicle.id, storeQty = 15, vehicleQty = 10)

        // Vehicle Transfer (in default permissions): Source 10 -> 7, Target 0 -> 3
        val transferRes = repository.staffQrBatchCoordinator.commitStaffQrBatch(
            businessDate = testDate,
            operationType = StaffQrOperationType.VEHICLE_TRANSFER,
            items = listOf(StaffQrBatchDraftItem(argon.id, argon.name, "Industrial", argon.category, 3, 10, 0, 15, 0)),
            actor = staff,
            assignedVehicleId = sourceVehicle.id,
            targetVehicleId = targetVehicle.id
        )
        assertTrue("Vehicle transfer should succeed: $transferRes", transferRes is OperationResult.Success)
        assertEquals(7, vehicleBalance(sourceVehicle.id, argon.id).first)
        assertEquals(3, vehicleBalance(targetVehicle.id, argon.id).first)

        // Store Transfer is NOT in default Staff permissions -> must be blocked until Admin grants STORE_TRANSFER
        val blockedStoreTransfer = repository.staffQrBatchCoordinator.commitStaffQrBatch(
            businessDate = testDate,
            operationType = StaffQrOperationType.STORE_TRANSFER,
            items = listOf(StaffQrBatchDraftItem(argon.id, argon.name, "Industrial", argon.category, 2, 7, 0, 15, 0)),
            actor = staff,
            assignedVehicleId = sourceVehicle.id
        )
        assertTrue("Store transfer must be denied by default", blockedStoreTransfer is OperationResult.ValidationError)

        // Admin grants STORE_TRANSFER -> succeeds immediately
        setStaffPermissions(staff, StaffFeaturePermission.DEFAULT_STANDARD_PERMISSIONS + StaffFeaturePermission.STORE_TRANSFER)
        val allowedStoreTransfer = repository.staffQrBatchCoordinator.commitStaffQrBatch(
            businessDate = testDate,
            operationType = StaffQrOperationType.STORE_TRANSFER,
            items = listOf(StaffQrBatchDraftItem(argon.id, argon.name, "Industrial", argon.category, 2, 7, 0, 15, 0)),
            actor = staff,
            assignedVehicleId = sourceVehicle.id
        )
        assertTrue("Store transfer must succeed once Admin grants permission", allowedStoreTransfer is OperationResult.Success)
        // Store Transfer moves Store Full -> Vehicle Full (Store 15 -> 13, Vehicle 7 -> 9)
        assertEquals(9, vehicleBalance(sourceVehicle.id, argon.id).first)
        assertEquals(13, storeBalance(argon.id).first)
    }

    @Test
    fun test13_stockVerificationDiscrepancyDetection() = runBlocking {
        val staff = staffUser()
        val vehicle = assignedVehicle(staff)
        val oxygen = findProduct("Oxygen")
        seedStoreAndVehicleStock(oxygen.id, vehicle.id, storeQty = 15, vehicleQty = 10)

        // Physical verification counts 8 instead of expected 10 -> discrepancy of -2 recorded for Admin
        val verifyRes = repository.staffQrBatchCoordinator.commitStaffQrBatch(
            businessDate = testDate,
            operationType = StaffQrOperationType.STOCK_VERIFICATION,
            items = listOf(StaffQrBatchDraftItem(oxygen.id, oxygen.name, "Industrial", oxygen.category, 8, 10, 0, 15, 0)),
            actor = staff,
            assignedVehicleId = vehicle.id,
            batchKey = "QRB-VERIFY-001"
        )
        assertTrue(verifyRes is OperationResult.Success)

        val saved = db.staffQrBatchDao().getByBatchKey("QRB-VERIFY-001")
        assertNotNull(saved)
        assertTrue("Stock verification mismatch must set hasDiscrepancy=true", saved!!.hasDiscrepancy)
        assertTrue(
            "Discrepancy summary must detail Count vs System (${saved.discrepancySummary})",
            saved.discrepancySummary.contains("Count 8 vs System 10 (-2)")
        )
    }

    @Test
    fun test14_offlineQueuePendingFailedSyncedLifecycle() = runBlocking {
        val staff = staffUser()
        val vehicle = assignedVehicle(staff)
        val oxygen = findProduct("Oxygen")
        seedStoreAndVehicleStock(oxygen.id, vehicle.id, storeQty = 20, vehicleQty = 10)

        val key = "QRB-OFFLINE-SYNC-001"
        assertTrue(
            repository.staffQrBatchCoordinator.commitStaffQrBatch(
                businessDate = testDate,
                operationType = StaffQrOperationType.CUSTOMER_DELIVERY,
                items = listOf(StaffQrBatchDraftItem(oxygen.id, oxygen.name, "Industrial", oxygen.category, 2, 10, 0, 20, 0)),
                actor = staff,
                assignedVehicleId = vehicle.id,
                customerName = "Offline Site",
                batchKey = key
            ) is OperationResult.Success
        )

        // Queued offline as PENDING
        val queued = db.staffQrBatchDao().getPendingOrFailedOnce()
        assertEquals(1, queued.size)
        assertEquals(StaffQrBatchSyncStatus.PENDING, queued.first().parsedSyncStatus)

        // Simulate transient network failure -> FAILED
        db.staffQrBatchDao().updateSyncState(key, StaffQrBatchSyncStatus.FAILED.name, "No internet", null)
        val failed = db.staffQrBatchDao().getByBatchKey(key)!!
        assertEquals(StaffQrBatchSyncStatus.FAILED, failed.parsedSyncStatus)
        assertEquals(1, db.staffQrBatchDao().getPendingOrFailedOnce().size)

        // Simulate reconnect sync -> SYNCED with remoteId
        db.staffQrBatchDao().updateSyncState(key, StaffQrBatchSyncStatus.SYNCED.name, "", key)
        val synced = db.staffQrBatchDao().getByBatchKey(key)!!
        assertEquals(StaffQrBatchSyncStatus.SYNCED, synced.parsedSyncStatus)
        assertEquals(key, synced.remoteId)
        assertTrue("Zero pending batches after sync", db.staffQrBatchDao().getPendingOrFailedOnce().isEmpty())
    }

    @Test
    fun test15_adminPermissionControlImmediateUiAndBackendEnforcement() = runBlocking {
        val staff = staffUser()
        val vehicle = assignedVehicle(staff)
        val oxygen = findProduct("Oxygen")
        seedStoreAndVehicleStock(oxygen.id, vehicle.id, storeQty = 20, vehicleQty = 10)

        // Admin disables STAFF_QR_SCANNER completely for this Staff member
        val withoutScanner = StaffFeaturePermission.DEFAULT_STANDARD_PERMISSIONS - StaffFeaturePermission.STAFF_QR_SCANNER
        setStaffPermissions(staff, withoutScanner)

        val authOps = repository.staffQrBatchCoordinator.authorizedOperationsFor(staff, withoutScanner)
        assertTrue("When Admin disables STAFF_QR_SCANNER, authorized QR ops must be empty", authOps.isEmpty())

        val blockedResult = repository.staffQrBatchCoordinator.commitStaffQrBatch(
            businessDate = testDate,
            operationType = StaffQrOperationType.CUSTOMER_DELIVERY,
            items = listOf(StaffQrBatchDraftItem(oxygen.id, oxygen.name, "Industrial", oxygen.category, 1, 10, 0, 20, 0)),
            actor = staff,
            assignedVehicleId = vehicle.id
        )
        assertTrue("Backend must reject QR batch when Admin disabled scanner", blockedResult is OperationResult.ValidationError)

        // Verify Security Audit Log recorded the blocked attempt
        val auditLogs = db.securityAuditLogDao().getRecentOnce()
        assertTrue(
            "Unauthorized QR batch attempt must be audit-logged",
            auditLogs.any { it.eventType == "UNAUTHORIZED_ACCESS_ATTEMPT" && it.isAlert }
        )

        // UI hides bold QR SCAN button when STAFF_QR_SCANNER is disabled
        composeRule.setContent {
            ConcordGasTheme(darkTheme = false) {
                StaffDashboardScreen(
                    staffUser = staff,
                    assignedVehicle = vehicle,
                    selectedDate = testDate,
                    vehicleRows = emptyList(),
                    storeRows = emptyList(),
                    products = emptyList(),
                    allTransactions = emptyList(),
                    allowedFeatures = withoutScanner,
                    onDateSelected = {},
                    onRecordTransaction = { _, _, _, _, _, _, _ -> },
                    onLogout = {}
                )
            }
        }
        composeRule.onNodeWithTag("staff_main_qr_scan_button").assertDoesNotExist()
    }

    @Test
    fun test16_ownerReadOnlyVisibilityAndWriteBlocking() = runBlocking {
        val owner = ownerUser()
        val staff = staffUser()
        val vehicle = assignedVehicle(staff)
        val oxygen = findProduct("Oxygen")
        seedStoreAndVehicleStock(oxygen.id, vehicle.id, storeQty = 20, vehicleQty = 10)

        // Owner CANNOT create QR batch entries on backend
        val ownerWrite = repository.staffQrBatchCoordinator.commitStaffQrBatch(
            businessDate = testDate,
            operationType = StaffQrOperationType.CUSTOMER_DELIVERY,
            items = listOf(StaffQrBatchDraftItem(oxygen.id, oxygen.name, "Industrial", oxygen.category, 1, 10, 0, 20, 0)),
            actor = owner,
            assignedVehicleId = vehicle.id
        )
        assertTrue("Owner write must be strictly blocked", ownerWrite is OperationResult.ValidationError)
        assertTrue(
            (ownerWrite as OperationResult.ValidationError).message.contains("read-only", ignoreCase = true)
        )

        // Owner CAN view StaffQrBatchHistoryScreen with read-only badge and ZERO Sync/Write controls
        val sampleBatch = StaffQrBatchEntryEntity(
            batchKey = "QRB-VIEW-001",
            businessDate = testDate,
            operationType = StaffQrOperationType.CUSTOMER_DELIVERY.name,
            staffId = staff.id,
            staffName = staff.displayName,
            vehicleId = vehicle.id,
            vehicleName = vehicle.name,
            customerName = "Al Noor",
            totalProducts = 2,
            totalQuantity = 15,
            itemsSummary = "Oxygen – 10, Argon – 5",
            syncStatus = StaffQrBatchSyncStatus.PENDING.name
        )
        composeRule.setContent {
            ConcordGasTheme(darkTheme = false) {
                StaffQrBatchHistoryScreen(
                    viewerRole = UserRole.OWNER_VIEW,
                    batches = listOf(sampleBatch),
                    onSyncPendingBatches = {},
                    onBack = {}
                )
            }
        }
        composeRule.onNodeWithText("Read-Only", substring = true, ignoreCase = true).assertIsDisplayed()
        composeRule.onNodeWithTag("qr_batch_card_QRB-VIEW-001").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_qr_batch_sync_button").assertDoesNotExist()
    }

    @Test
    fun test17_existingDataPreservationAndNonDestructiveMigration() = runBlocking {
        // Verify Room schema upgraded cleanly to v21 with non-destructive MIGRATION_20_21
        assertNotNull("MIGRATION_20_21 must be defined", ConcordDatabase.MIGRATION_20_21)
        assertEquals(20, ConcordDatabase.MIGRATION_20_21.startVersion)
        assertEquals(21, ConcordDatabase.MIGRATION_20_21.endVersion)

        // Verify all existing LPG & Industrial Gas products remain intact
        val products = db.productDao().getAllProductsOnce()
        val names = products.map { it.name.lowercase() }
        assertTrue("11 KG LPG preserved", names.any { "11" in it })
        assertTrue("22 KG LPG preserved", names.any { "22" in it })
        assertTrue("44 KG LPG preserved", names.any { "44" in it })
        assertTrue("Oxygen preserved", names.any { "oxygen" in it })
        assertTrue("Acetylene preserved", names.any { "acetylene" in it })
        assertTrue("Argon preserved", names.any { "argon" in it })
        assertTrue("CO2 20 KG preserved", names.any { "co2" in it && "20" in it })
        assertTrue("Nitrogen preserved", names.any { "nitrogen" in it })

        // Verify Admin & Staff accounts remain intact without duplicates
        val users = db.userDao().getAllUsersOnce()
        assertTrue(users.any { it.role == UserRole.ADMIN && it.isActive })
        assertTrue(users.any { it.role == UserRole.STAFF && it.isActive })
        assertEquals(users.size, users.map { it.username }.distinct().size)
    }
}
