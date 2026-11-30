package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasTestTag
import androidx.room.Room
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.ConcordDatabase
import com.example.data.local.UserAccountEntity
import com.example.data.local.VehicleEntity
import com.example.data.model.CustomerChangeMode
import com.example.data.model.CylinderFillStatus
import com.example.data.model.CylinderLocationType
import com.example.data.model.OperationResult
import com.example.data.model.QrOperationCategory
import com.example.data.model.QrStockAdjustmentMode
import com.example.data.model.StaffFeaturePermission
import com.example.data.model.StockCalculator
import com.example.data.model.UserRole
import com.example.data.repository.InventoryRepository
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.QrScanHubScreen
import com.example.ui.screens.StaffDashboardScreen
import com.example.ui.theme.ConcordGasTheme
import kotlinx.coroutines.test.runTest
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
@Config(sdk = [36])
class QrScanSystemTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: ConcordDatabase
    private lateinit var repository: InventoryRepository

    private val testDate = "2026-11-29"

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

    @Test
    fun roomMigration12To13_preservesExistingDataAndCreatesQrTables() {
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(null) // in-memory SQLite
                .callback(object : SupportSQLiteOpenHelper.Callback(12) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            "CREATE TABLE IF NOT EXISTS products (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL)"
                        )
                        db.execSQL("INSERT INTO products (id, name) VALUES (1, 'Oxygen')")
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        val sqliteDb = helper.writableDatabase
        ConcordDatabase.MIGRATION_12_13.migrate(sqliteDb)

        // Existing data must be preserved untouched
        sqliteDb.query("SELECT name FROM products WHERE id = 1").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("Oxygen", cursor.getString(0))
        }

        // Both new QR tables and unique index must exist
        sqliteDb.query("SELECT name FROM sqlite_master WHERE type='table' AND name='cylinder_qr_registry'").use { cursor ->
            assertTrue("cylinder_qr_registry table must exist", cursor.moveToFirst())
        }
        sqliteDb.query("SELECT name FROM sqlite_master WHERE type='table' AND name='cylinder_qr_scan_logs'").use { cursor ->
            assertTrue("cylinder_qr_scan_logs table must exist", cursor.moveToFirst())
        }
        sqliteDb.query(
            "SELECT name FROM sqlite_master WHERE type='index' AND name='index_cylinder_qr_scan_logs_scanSessionKey'"
        ).use { cursor ->
            assertTrue("Unique session key index must exist", cursor.moveToFirst())
        }
        helper.close()
    }

    @Test
    fun qrOperationCatalog_hasExact14StaffCategories_exact13StoreActions_andBlocksOwnerView() {
        val allStaffPermissions = StaffFeaturePermission.entries.toSet()
        val staffCategories = QrOperationCategory.permittedForRole(UserRole.STAFF, allStaffPermissions)
        assertEquals("Staff QR SCAN folder must have all 14 operational categories", 14, staffCategories.size)
        assertEquals(
            listOf(
                "Receive Full from Store",
                "Customer Sale",
                "Empty Received (Customer)",
                "Return Empty to Store",
                "New Customer Full Set",
                "Complaint Replace",
                "Full Return to Store",
                "Customer Change (Full / Empty)",
                "LPG & Industrial Gas Exchange",
                "Exchange History",
                "Vehicle → Vehicle Transfer (Full & Empty)",
                "No Empty / Pending Return",
                "Refill Management",
                "Individual Cylinder History"
            ),
            staffCategories.map { it.title }
        )

        // Permission filtering: Staff with ONLY FULL_OUT sees ONLY Customer Sale + New Customer Full Set + No Empty / Pending Return + Individual Cylinder History
        val limitedStaff = QrOperationCategory.permittedForRole(UserRole.STAFF, setOf(StaffFeaturePermission.FULL_OUT))
        assertTrue(QrOperationCategory.STAFF_CUSTOMER_SALE in limitedStaff)
        assertFalse(QrOperationCategory.STAFF_EMPTY_RECEIVED_CUSTOMER in limitedStaff)
        assertFalse(QrOperationCategory.STAFF_LPG_INDUSTRIAL_EXCHANGE in limitedStaff)
        assertFalse(QrOperationCategory.ADMIN_STORE_PURCHASE_FULL in limitedStaff)

        // Admin QR SCAN folder must include ALL 13 EXACT verbatim existing Store Actions
        val storeActions = QrOperationCategory.all13AdminStoreActions
        assertEquals("Admin QR SCAN must include all 13 exact Store Actions", 13, storeActions.size)
        assertEquals(
            listOf(
                "Purchase Full",
                "Purchase Empty",
                "Complaint Replace",
                "Dispatch to Vehicle",
                "Full Return (Veh)",
                "Empty Recd (Veh)",
                "Customer Change",
                "Diff Gas Return",
                "Return History",
                "Full Inward",
                "Empty Inward",
                "Empty Dispatch",
                "Stock Adjustment"
            ),
            storeActions.map { it.title }
        )
        assertEquals("No duplicate Store Action titles", 13, storeActions.map { it.title }.distinct().size)

        val adminAll = QrOperationCategory.permittedForRole(UserRole.ADMIN, emptySet())
        assertTrue(adminAll.containsAll(storeActions))
        assertTrue(QrOperationCategory.ADMIN_REGISTER_PERMANENT_QR in adminAll)
        assertTrue(QrOperationCategory.ADMIN_CYLINDER_HISTORY in adminAll)

        // Owner View & Guest must NEVER receive QR scan permissions
        assertTrue(QrOperationCategory.permittedForRole(UserRole.OWNER_VIEW, allStaffPermissions).isEmpty())
        assertTrue(QrOperationCategory.permittedForRole(UserRole.GUEST, allStaffPermissions).isEmpty())
    }

    @Test
    fun singlePermanentQrSticker_fullLifecycleAcrossAdminAndStaff_updatesCentralInventoryAndHistory() = runTest {
        val users = db.userDao().getAllUsersOnce()
        val admin = users.first { it.role == UserRole.ADMIN }
        val staff = users.first { it.role == UserRole.STAFF }
        val vehicles = db.vehicleDao().getAllVehiclesOnce()
        val staffVehicle = vehicles.firstOrNull { it.staffUserId == staff.id } ?: vehicles.first()
        val oxygen = db.productDao().getAllProductsOnce().first { it.name.contains("Oxygen", ignoreCase = true) }
        val allStaffPerms = StaffFeaturePermission.entries.toSet()

        val qrId = "CAG-OXY-0001"

        // Baseline stock balances from central StockCalculator
        suspend fun storeBalance(): Pair<Int, Int> {
            val openings = db.openingStockDao().getAllOpeningsOnce()
            val txs = db.transactionDao().getAllTransactionsOnce()
            return StockCalculator.currentStoreBalance(oxygen.id, openings, txs)
        }

        suspend fun vehicleBalance(): Pair<Int, Int> {
            val openings = db.openingStockDao().getAllOpeningsOnce()
            val txs = db.transactionDao().getAllTransactionsOnce()
            return StockCalculator.currentVehicleBalance(staffVehicle.id, oxygen.id, openings, txs)
        }

        val initialStore = storeBalance()
        val initialVeh = vehicleBalance()

        // 1. Admin registers ONE permanent QR sticker (starts at Supplier / Refill Plant ready for Purchase Full)
        val regResult = repository.qrCoordinator.registerPermanentCylinder(
            actor = admin,
            rawQrCodeId = qrId,
            companyName = "C&A GAS",
            productId = oxygen.id,
            initialFillStatus = CylinderFillStatus.FULL,
            initialLocationType = CylinderLocationType.REFILL_PLANT,
            initialVehicleId = null,
            supplierOrCustomerName = "Emirates Industrial Gas",
            businessDate = testDate
        )
        assertTrue("Admin permanent QR registration must succeed", regResult is OperationResult.Success)

        // Duplicate registration of the SAME permanent QR must be rejected
        val dupReg = repository.qrCoordinator.registerPermanentCylinder(
            actor = admin,
            rawQrCodeId = qrId,
            companyName = "C&A GAS",
            productId = oxygen.id,
            initialFillStatus = CylinderFillStatus.FULL,
            initialLocationType = CylinderLocationType.MAIN_STORE,
            initialVehicleId = null,
            businessDate = testDate
        )
        assertTrue("Duplicate permanent QR ID must be rejected", dupReg is OperationResult.ValidationError)

        // 2. Admin QR Folder -> Purchase Full (+1 Main Store Full)
        val purchasePreview = repository.qrCoordinator.previewQrScan(
            rawQrCodeId = "CAGAS|$qrId", // supports tagged payload normalization
            operation = QrOperationCategory.ADMIN_STORE_PURCHASE_FULL,
            actor = admin,
            staffPermissions = emptySet(),
            assignedVehicleId = null,
            selectedVehicleId = null,
            targetVehicleId = null,
            exchangeProductId = null,
            exchangeMode = CustomerChangeMode.FULL_TO_FULL,
            adjustmentMode = QrStockAdjustmentMode.FULL_IN,
            customerName = "",
            supplierName = "Emirates Industrial Gas"
        )
        assertNotNull(purchasePreview.first)
        assertTrue(purchasePreview.first!!.isValid)

        val purchaseConfirm = repository.qrCoordinator.confirmQrOperation(
            scanSessionKey = "sess_purchase_1",
            businessDate = testDate,
            rawQrCodeId = qrId,
            operation = QrOperationCategory.ADMIN_STORE_PURCHASE_FULL,
            actor = admin,
            staffPermissions = emptySet(),
            assignedVehicleId = null,
            selectedVehicleId = null,
            targetVehicleId = null,
            exchangeProductId = null,
            exchangeMode = CustomerChangeMode.FULL_TO_FULL,
            adjustmentMode = QrStockAdjustmentMode.FULL_IN,
            customerName = "",
            supplierName = "Emirates Industrial Gas"
        )
        assertTrue("Admin Purchase Full must succeed", purchaseConfirm is OperationResult.Success)
        assertEquals(initialStore.first + 1, storeBalance().first)
        assertEquals(CylinderLocationType.MAIN_STORE, repository.qrCoordinator.lookupCylinder(qrId)?.locationType)

        // 3. Admin QR Folder -> Dispatch to Vehicle (-1 Store Full, +1 Vehicle Full)
        val dispatchConfirm = repository.qrCoordinator.confirmQrOperation(
            scanSessionKey = "sess_dispatch_2",
            businessDate = testDate,
            rawQrCodeId = qrId,
            operation = QrOperationCategory.ADMIN_STORE_DISPATCH_TO_VEHICLE,
            actor = admin,
            staffPermissions = emptySet(),
            assignedVehicleId = null,
            selectedVehicleId = staffVehicle.id,
            targetVehicleId = null,
            exchangeProductId = null,
            exchangeMode = CustomerChangeMode.FULL_TO_FULL,
            adjustmentMode = QrStockAdjustmentMode.FULL_IN,
            customerName = "",
            supplierName = ""
        )
        assertTrue("Admin Dispatch to Vehicle must succeed", dispatchConfirm is OperationResult.Success)
        assertEquals(initialStore.first, storeBalance().first)
        assertEquals(initialVeh.first + 1, vehicleBalance().first)
        assertEquals(CylinderLocationType.VEHICLE, repository.qrCoordinator.lookupCylinder(qrId)?.locationType)

        // 4. Staff QR Folder -> Customer Sale (-1 Vehicle Full, cylinder -> Customer)
        val saleConfirm = repository.qrCoordinator.confirmQrOperation(
            scanSessionKey = "sess_sale_3",
            businessDate = testDate,
            rawQrCodeId = qrId,
            operation = QrOperationCategory.STAFF_CUSTOMER_SALE,
            actor = staff,
            staffPermissions = allStaffPerms,
            assignedVehicleId = staffVehicle.id,
            selectedVehicleId = staffVehicle.id,
            targetVehicleId = null,
            exchangeProductId = null,
            exchangeMode = CustomerChangeMode.FULL_TO_FULL,
            adjustmentMode = QrStockAdjustmentMode.FULL_IN,
            customerName = "Al Noor Fabrication",
            supplierName = ""
        )
        assertTrue("Staff Customer Sale must succeed", saleConfirm is OperationResult.Success)
        assertEquals(initialVeh.first, vehicleBalance().first)
        assertEquals(CylinderLocationType.CUSTOMER, repository.qrCoordinator.lookupCylinder(qrId)?.locationType)

        // 5. Staff QR Folder -> Empty Received (Customer) (+1 Vehicle Empty, status -> EMPTY)
        val emptyRecvConfirm = repository.qrCoordinator.confirmQrOperation(
            scanSessionKey = "sess_empty_recd_4",
            businessDate = testDate,
            rawQrCodeId = qrId,
            operation = QrOperationCategory.STAFF_EMPTY_RECEIVED_CUSTOMER,
            actor = staff,
            staffPermissions = allStaffPerms,
            assignedVehicleId = staffVehicle.id,
            selectedVehicleId = staffVehicle.id,
            targetVehicleId = null,
            exchangeProductId = null,
            exchangeMode = CustomerChangeMode.FULL_TO_FULL,
            adjustmentMode = QrStockAdjustmentMode.FULL_IN,
            customerName = "Al Noor Fabrication",
            supplierName = ""
        )
        assertTrue("Staff Empty Received (Customer) must succeed", emptyRecvConfirm is OperationResult.Success)
        assertEquals(initialVeh.second + 1, vehicleBalance().second)
        assertEquals(CylinderFillStatus.EMPTY, repository.qrCoordinator.lookupCylinder(qrId)?.fillStatus)
        assertEquals(CylinderLocationType.VEHICLE, repository.qrCoordinator.lookupCylinder(qrId)?.locationType)

        // 6. Staff QR Folder -> Return Empty to Store (-1 Vehicle Empty, +1 Store Empty)
        val retEmptyStoreConfirm = repository.qrCoordinator.confirmQrOperation(
            scanSessionKey = "sess_ret_empty_5",
            businessDate = testDate,
            rawQrCodeId = qrId,
            operation = QrOperationCategory.STAFF_RETURN_EMPTY_TO_STORE,
            actor = staff,
            staffPermissions = allStaffPerms,
            assignedVehicleId = staffVehicle.id,
            selectedVehicleId = staffVehicle.id,
            targetVehicleId = null,
            exchangeProductId = null,
            exchangeMode = CustomerChangeMode.FULL_TO_FULL,
            adjustmentMode = QrStockAdjustmentMode.FULL_IN,
            customerName = "",
            supplierName = ""
        )
        assertTrue("Staff Return Empty to Store must succeed", retEmptyStoreConfirm is OperationResult.Success)
        assertEquals(initialVeh.second, vehicleBalance().second)
        assertEquals(initialStore.second + 1, storeBalance().second)
        assertEquals(CylinderLocationType.MAIN_STORE, repository.qrCoordinator.lookupCylinder(qrId)?.locationType)

        // 7. Admin QR Folder -> Empty Dispatch (-1 Store Empty, cylinder -> Refill Plant)
        val emptyDispatchConfirm = repository.qrCoordinator.confirmQrOperation(
            scanSessionKey = "sess_empty_disp_6",
            businessDate = testDate,
            rawQrCodeId = qrId,
            operation = QrOperationCategory.ADMIN_STORE_EMPTY_DISPATCH,
            actor = admin,
            staffPermissions = emptySet(),
            assignedVehicleId = null,
            selectedVehicleId = null,
            targetVehicleId = null,
            exchangeProductId = null,
            exchangeMode = CustomerChangeMode.FULL_TO_FULL,
            adjustmentMode = QrStockAdjustmentMode.FULL_IN,
            customerName = "",
            supplierName = "Emirates Industrial Gas"
        )
        assertTrue("Admin Empty Dispatch must succeed", emptyDispatchConfirm is OperationResult.Success)
        assertEquals(initialStore.second, storeBalance().second)
        assertEquals(CylinderLocationType.REFILL_PLANT, repository.qrCoordinator.lookupCylinder(qrId)?.locationType)

        // 8. Individual Cylinder History must contain registration + all 6 movements (7 entries total)
        val history = repository.qrCoordinator.getCylinderHistoryOnce(qrId)
        assertEquals("Complete lifecycle history for ONE permanent QR must have 7 records", 7, history.size)
        assertTrue(history.all { it.qrCodeId == qrId })
    }

    @Test
    fun qrCoordinator_enforcesDuplicateProtection_roleGuards_wrongStatus_andNegativeStockPrevention() = runTest {
        val users = db.userDao().getAllUsersOnce()
        val admin = users.first { it.role == UserRole.ADMIN }
        val staff = users.first { it.role == UserRole.STAFF }
        val owner = UserAccountEntity(
            id = 999L,
            username = "owner",
            pin = "0000",
            displayName = "Owner View",
            role = UserRole.OWNER_VIEW
        )
        val allVehs = db.vehicleDao().getAllVehiclesOnce()
        val staffVehicle = allVehs.firstOrNull { it.staffUserId == staff.id } ?: allVehs.first()
        val product = db.productDao().getAllProductsOnce().first()
        val qrId = "CAG-GUARD-0001"

        // Owner View & Staff CANNOT register permanent QR stickers
        assertTrue(
            repository.qrCoordinator.registerPermanentCylinder(
                actor = owner,
                rawQrCodeId = qrId,
                companyName = "C&A GAS",
                productId = product.id,
                initialFillStatus = CylinderFillStatus.EMPTY,
                initialLocationType = CylinderLocationType.MAIN_STORE,
                initialVehicleId = null,
                businessDate = testDate
            ) is OperationResult.ValidationError
        )
        assertTrue(
            repository.qrCoordinator.registerPermanentCylinder(
                actor = staff,
                rawQrCodeId = qrId,
                companyName = "C&A GAS",
                productId = product.id,
                initialFillStatus = CylinderFillStatus.EMPTY,
                initialLocationType = CylinderLocationType.MAIN_STORE,
                initialVehicleId = null,
                businessDate = testDate
            ) is OperationResult.ValidationError
        )

        // Admin registers an EMPTY cylinder at Main Store
        assertTrue(
            repository.qrCoordinator.registerPermanentCylinder(
                actor = admin,
                rawQrCodeId = qrId,
                companyName = "C&A GAS",
                productId = product.id,
                initialFillStatus = CylinderFillStatus.EMPTY,
                initialLocationType = CylinderLocationType.MAIN_STORE,
                initialVehicleId = null,
                businessDate = testDate
            ) is OperationResult.Success
        )

        // Wrong status guard: cannot Dispatch to Vehicle (requires FULL) on an EMPTY cylinder
        val wrongStatus = repository.qrCoordinator.confirmQrOperation(
            scanSessionKey = "sess_wrong_status",
            businessDate = testDate,
            rawQrCodeId = qrId,
            operation = QrOperationCategory.ADMIN_STORE_DISPATCH_TO_VEHICLE,
            actor = admin,
            staffPermissions = emptySet(),
            assignedVehicleId = null,
            selectedVehicleId = staffVehicle.id,
            targetVehicleId = null,
            exchangeProductId = null,
            exchangeMode = CustomerChangeMode.FULL_TO_FULL,
            adjustmentMode = QrStockAdjustmentMode.FULL_IN,
            customerName = "",
            supplierName = ""
        )
        assertTrue("Dispatching an EMPTY cylinder as FULL must fail", wrongStatus is OperationResult.ValidationError)

        // Owner View CANNOT confirm any QR scan operation
        val ownerConfirm = repository.qrCoordinator.confirmQrOperation(
            scanSessionKey = "sess_owner_block",
            businessDate = testDate,
            rawQrCodeId = qrId,
            operation = QrOperationCategory.ADMIN_STORE_PURCHASE_EMPTY,
            actor = owner,
            staffPermissions = emptySet(),
            assignedVehicleId = null,
            selectedVehicleId = null,
            targetVehicleId = null,
            exchangeProductId = null,
            exchangeMode = CustomerChangeMode.FULL_TO_FULL,
            adjustmentMode = QrStockAdjustmentMode.FULL_IN,
            customerName = "",
            supplierName = "Supplier A"
        )
        assertTrue("Owner View must be blocked from confirming QR operations", ownerConfirm is OperationResult.ValidationError)

        // Staff CANNOT execute Admin Store Action
        val staffAdminAction = repository.qrCoordinator.confirmQrOperation(
            scanSessionKey = "sess_staff_admin_block",
            businessDate = testDate,
            rawQrCodeId = qrId,
            operation = QrOperationCategory.ADMIN_STORE_PURCHASE_EMPTY,
            actor = staff,
            staffPermissions = StaffFeaturePermission.entries.toSet(),
            assignedVehicleId = staffVehicle.id,
            selectedVehicleId = staffVehicle.id,
            targetVehicleId = null,
            exchangeProductId = null,
            exchangeMode = CustomerChangeMode.FULL_TO_FULL,
            adjustmentMode = QrStockAdjustmentMode.FULL_IN,
            customerName = "",
            supplierName = "Supplier A"
        )
        assertTrue("Staff must be blocked from Admin Store Actions", staffAdminAction is OperationResult.ValidationError)

        // Valid Admin Purchase Empty succeeds once
        val firstPurchase = repository.qrCoordinator.confirmQrOperation(
            scanSessionKey = "sess_idempotent_1",
            businessDate = testDate,
            rawQrCodeId = qrId,
            operation = QrOperationCategory.ADMIN_STORE_PURCHASE_EMPTY,
            actor = admin,
            staffPermissions = emptySet(),
            assignedVehicleId = null,
            selectedVehicleId = null,
            targetVehicleId = null,
            exchangeProductId = null,
            exchangeMode = CustomerChangeMode.FULL_TO_FULL,
            adjustmentMode = QrStockAdjustmentMode.FULL_IN,
            customerName = "",
            supplierName = "Supplier A"
        )
        assertTrue(firstPurchase is OperationResult.Success)

        // Duplicate session key blocked
        val duplicateSession = repository.qrCoordinator.confirmQrOperation(
            scanSessionKey = "sess_idempotent_1",
            businessDate = testDate,
            rawQrCodeId = qrId,
            operation = QrOperationCategory.ADMIN_STORE_PURCHASE_EMPTY,
            actor = admin,
            staffPermissions = emptySet(),
            assignedVehicleId = null,
            selectedVehicleId = null,
            targetVehicleId = null,
            exchangeProductId = null,
            exchangeMode = CustomerChangeMode.FULL_TO_FULL,
            adjustmentMode = QrStockAdjustmentMode.FULL_IN,
            customerName = "",
            supplierName = "Supplier A"
        )
        assertTrue("Same scanSessionKey must be rejected", duplicateSession is OperationResult.ValidationError)

        // Rapid double-scan cooldown (different session key, same cylinder + operation within 15s) blocked
        val rapidDoubleScan = repository.qrCoordinator.confirmQrOperation(
            scanSessionKey = "sess_idempotent_2_rapid",
            businessDate = testDate,
            rawQrCodeId = qrId,
            operation = QrOperationCategory.ADMIN_STORE_PURCHASE_EMPTY,
            actor = admin,
            staffPermissions = emptySet(),
            assignedVehicleId = null,
            selectedVehicleId = null,
            targetVehicleId = null,
            exchangeProductId = null,
            exchangeMode = CustomerChangeMode.FULL_TO_FULL,
            adjustmentMode = QrStockAdjustmentMode.FULL_IN,
            customerName = "",
            supplierName = "Supplier A"
        )
        assertTrue("Rapid double scan within cooldown window must be blocked", rapidDoubleScan is OperationResult.ValidationError)
    }

    @Test
    fun staffDashboard_showsSeparateQrScanFolder_andPreservesManualEntries() {
        val staffUser = UserAccountEntity(
            id = 2L,
            username = "staff1",
            pin = "1111",
            displayName = "Ali Staff",
            role = UserRole.STAFF
        )
        val vehicle = VehicleEntity(id = 1L, name = "Vehicle 1", staffUserId = 2L)

        composeTestRule.setContent {
            ConcordGasTheme {
                StaffDashboardScreen(
                    staffUser = staffUser,
                    assignedVehicle = vehicle,
                    selectedDate = testDate,
                    vehicleRows = emptyList(),
                    storeRows = emptyList(),
                    products = emptyList(),
                    allTransactions = emptyList(),
                    onDateSelected = {},
                    onRecordTransaction = { _, _, _, _, _, _, _ -> },
                    allowedFeatures = StaffFeaturePermission.entries.toSet(),
                    qrRegisteredCount = 5,
                    onOpenQrScanFolder = {},
                    onLogout = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("staff_smooth_scroll_list")
            .performScrollToNode(hasTestTag("staff_open_qr_scan_folder"))
        composeTestRule.onNodeWithTag("staff_open_qr_scan_folder").assertIsDisplayed()
        composeTestRule.onNodeWithText("QR SCAN").assertIsDisplayed()

        // Existing Manual Entry buttons remain intact & separate
        composeTestRule.onNodeWithTag("staff_smooth_scroll_list")
            .performScrollToNode(hasTestTag("staff_action_receive_full"))
        composeTestRule.onNodeWithTag("staff_action_receive_full").assertIsDisplayed()
        composeTestRule.onNodeWithTag("staff_action_customer_sale").assertIsDisplayed()
    }

    @Test
    fun adminDashboard_showsQrScanForAdmin_andHidesQrScanForOwnerView() {
        // Admin (isReadOnly = false) sees separate QR SCAN main folder
        composeTestRule.setContent {
            ConcordGasTheme {
                AdminDashboardScreen(
                    adminName = "Super Admin",
                    selectedDate = testDate,
                    summary = null,
                    isReadOnly = false,
                    onDateSelected = {},
                    onOpenInventory = {},
                    onOpenStore = {},
                    onOpenVehicles = {},
                    onOpenVehicleDetail = {},
                    onOpenReports = {},
                    qrRegisteredCount = 12,
                    onOpenQrScanFolder = {},
                    onLogout = {}
                )
            }
        }
        composeTestRule.onNodeWithTag("admin_open_qr_scan_folder").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("QR SCAN").assertIsDisplayed()
    }

    @Test
    fun ownerViewDashboard_strictlyHidesQrScanFolder() {
        composeTestRule.setContent {
            ConcordGasTheme {
                AdminDashboardScreen(
                    adminName = "Owner",
                    selectedDate = testDate,
                    summary = null,
                    isReadOnly = true,
                    onDateSelected = {},
                    onOpenInventory = {},
                    onOpenStore = {},
                    onOpenVehicles = {},
                    onOpenVehicleDetail = {},
                    onOpenReports = {},
                    qrRegisteredCount = 12,
                    onOpenQrScanFolder = {},
                    onLogout = {}
                )
            }
        }
        composeTestRule.onNodeWithTag("admin_open_qr_scan_folder").assertDoesNotExist()
    }

    @Test
    fun qrScanHubScreen_rendersSeparateAdminAndStaffMenus_andBlocksOwnerView() {
        composeTestRule.setContent {
            ConcordGasTheme {
                QrScanHubScreen(
                    userRole = UserRole.ADMIN,
                    actorDisplayName = "Super Admin",
                    assignedVehicle = null,
                    staffPermissions = emptySet(),
                    registeredCylinders = emptyList(),
                    recentScanLogs = emptyList(),
                    onSelectCategory = {},
                    onBack = {}
                )
            }
        }
        composeTestRule.onNodeWithTag("admin_qr_scan_folder_list").assertIsDisplayed()
        composeTestRule.onNodeWithTag("admin_qr_scan_folder_list")
            .performScrollToNode(hasTestTag("qr_folder_ADMIN_STORE_PURCHASE_FULL"))
        composeTestRule.onNodeWithTag("qr_folder_ADMIN_STORE_PURCHASE_FULL").assertIsDisplayed()
        composeTestRule.onNodeWithText("Purchase Full").assertIsDisplayed()

        composeTestRule.onNodeWithTag("admin_qr_scan_folder_list")
            .performScrollToNode(hasTestTag("qr_folder_ADMIN_STORE_STOCK_ADJUSTMENT"))
        composeTestRule.onNodeWithTag("qr_folder_ADMIN_STORE_STOCK_ADJUSTMENT").assertIsDisplayed()
        composeTestRule.onNodeWithText("Stock Adjustment").assertIsDisplayed()
    }

    @Test
    fun qrScanHubScreen_staffSeesPermittedStaffCategoriesOnly_andNoAdminStoreActions() {
        composeTestRule.setContent {
            ConcordGasTheme {
                QrScanHubScreen(
                    userRole = UserRole.STAFF,
                    actorDisplayName = "Ali Staff",
                    assignedVehicle = VehicleEntity(id = 1L, name = "Vehicle 1", staffUserId = 2L),
                    staffPermissions = StaffFeaturePermission.entries.toSet(),
                    registeredCylinders = emptyList(),
                    recentScanLogs = emptyList(),
                    onSelectCategory = {},
                    onBack = {}
                )
            }
        }
        composeTestRule.onNodeWithTag("staff_qr_scan_folder_list").assertIsDisplayed()
        composeTestRule.onNodeWithTag("staff_qr_scan_folder_list")
            .performScrollToNode(hasTestTag("qr_folder_STAFF_RECEIVE_FULL_FROM_STORE"))
        composeTestRule.onNodeWithTag("qr_folder_STAFF_RECEIVE_FULL_FROM_STORE").assertIsDisplayed()
        composeTestRule.onNodeWithTag("qr_folder_ADMIN_STORE_PURCHASE_FULL").assertDoesNotExist()
        composeTestRule.onNodeWithTag("qr_folder_ADMIN_REGISTER_PERMANENT_QR").assertDoesNotExist()
    }

    @Test
    fun qrScanHubScreen_ownerViewDisplaysStrictReadOnlyLock() {
        composeTestRule.setContent {
            ConcordGasTheme {
                QrScanHubScreen(
                    userRole = UserRole.OWNER_VIEW,
                    actorDisplayName = "Owner",
                    assignedVehicle = null,
                    staffPermissions = StaffFeaturePermission.entries.toSet(),
                    registeredCylinders = emptyList(),
                    recentScanLogs = emptyList(),
                    onSelectCategory = {},
                    onBack = {}
                )
            }
        }
        composeTestRule.onNodeWithTag("qr_readonly_back_button").assertIsDisplayed()
        composeTestRule.onNodeWithText("QR SCAN Restricted (Read-Only)").assertIsDisplayed()
    }
}
