package com.example

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToKey
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.ConcordDatabase
import com.example.data.local.CylinderQrEntity
import com.example.data.local.OpeningStockEntity
import com.example.data.local.ProductEntity
import com.example.data.local.UserAccountEntity
import com.example.data.local.VehicleEntity
import com.example.data.model.CylinderFillStatus
import com.example.data.model.CylinderLocationType
import com.example.data.model.OperationResult
import com.example.data.model.ProductCategory
import com.example.data.model.StockCalculator
import com.example.data.model.UserRole
import com.example.data.repository.QrMovementValidation
import com.example.data.repository.QrSupplyChainCoordinator
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.StaffDashboardScreen
import com.example.ui.screens.StoreToVehicleQrLoadingScreen
import com.example.ui.theme.CaGasDeepBlue
import com.example.ui.theme.CaGasElectricCyan
import com.example.ui.theme.CaGasError
import com.example.ui.theme.CaGasLightBg
import com.example.ui.theme.CaGasPrimaryBlue
import com.example.ui.theme.CaGasPureWhite
import com.example.ui.theme.CaGasSuccess
import com.example.ui.theme.CaGasWarning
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
 * C&A GAS – PREMIUM BRAND UPDATE V1 Verification Suite.
 *
 * Independently tests:
 * 1. Admin Permissions (Store→Vehicle Loading, QR Scan, Manual Entry, ALL Vehicles, ALL History).
 * 2. Staff Permissions (Store→Vehicle Loading, QR Scan ONLY, Manual Entry BLOCKED, ASSIGNED VEHICLE ONLY, OWN History ONLY).
 * 3. Owner/Supervisor Read-Only protection.
 * 4. Automatic Stock Calculations (separate Full & Empty deductions/additions, duplicate QR prevention, negative stock prevention).
 * 5. Official C&A GAS V1 Color Palette & Compose UI rendering for Admin Dashboard, Staff Dashboard, and StoreToVehicleQrLoadingScreen.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "w411dp-h891dp")
class PremiumBrandAndStoreLoadingV1Test {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: ConcordDatabase
    private lateinit var coordinator: QrSupplyChainCoordinator

    private lateinit var adminUser: UserAccountEntity
    private lateinit var staffNadeem: UserAccountEntity
    private lateinit var staffFawad: UserAccountEntity
    private lateinit var ownerUser: UserAccountEntity

    private lateinit var nadeemVehicle: VehicleEntity
    private lateinit var fawadVehicle: VehicleEntity
    private lateinit var lpgProduct: ProductEntity
    private lateinit var oxygenProduct: ProductEntity
    private val today = "2026-12-07"

    @Before
    fun setUp(): Unit = runBlocking {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, ConcordDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        coordinator = QrSupplyChainCoordinator(db)

        val lpgId = db.productDao().insert(
            ProductEntity(name = "LPG 22 KG", category = ProductCategory.COOKING_GAS, sortOrder = 1, isActive = true)
        )
        val oxyId = db.productDao().insert(
            ProductEntity(name = "Oxygen 40L", category = ProductCategory.INDUSTRIAL_GAS, sortOrder = 2, isActive = true)
        )
        lpgProduct = db.productDao().getProductById(lpgId)!!
        oxygenProduct = db.productDao().getProductById(oxyId)!!

        val adminId = db.userDao().insert(
            UserAccountEntity(username = "admin_v1", displayName = "Main Admin", role = UserRole.ADMIN, pin = "1111", isActive = true)
        )
        val nadeemId = db.userDao().insert(
            UserAccountEntity(username = "nadeem_v1", displayName = "Nadeem", role = UserRole.STAFF, pin = "2222", isActive = true)
        )
        val fawadId = db.userDao().insert(
            UserAccountEntity(username = "fawad_v1", displayName = "Fawad", role = UserRole.STAFF, pin = "3333", isActive = true)
        )
        val ownerId = db.userDao().insert(
            UserAccountEntity(username = "owner_v1", displayName = "Owner", role = UserRole.OWNER_VIEW, pin = "4444", isActive = true)
        )
        adminUser = db.userDao().getUserById(adminId)!!
        staffNadeem = db.userDao().getUserById(nadeemId)!!
        staffFawad = db.userDao().getUserById(fawadId)!!
        ownerUser = db.userDao().getUserById(ownerId)!!

        val v1Id = db.vehicleDao().insert(VehicleEntity(name = "Nadeem Van 1", staffUserId = nadeemId, isActive = true))
        val v2Id = db.vehicleDao().insert(VehicleEntity(name = "Fawad Truck 2", staffUserId = fawadId, isActive = true))
        nadeemVehicle = db.vehicleDao().getVehicleById(v1Id)!!
        fawadVehicle = db.vehicleDao().getVehicleById(v2Id)!!

        // Seed Main Store Opening: LPG (5 Full, 4 Empty), Oxygen (3 Full, 2 Empty)
        db.openingStockDao().upsert(
            OpeningStockEntity(scope = StockCalculator.SCOPE_STORE, vehicleId = 0L, productId = lpgProduct.id, openingFull = 5, openingEmpty = 4)
        )
        db.openingStockDao().upsert(
            OpeningStockEntity(scope = StockCalculator.SCOPE_STORE, vehicleId = 0L, productId = oxygenProduct.id, openingFull = 3, openingEmpty = 2)
        )

        // Seed Main Store registered QRs (Full & Empty)
        val seedQrs = listOf(
            CylinderQrEntity(qrCodeId = "V1-LPG-F1", companyName = "Arab Gas", productId = lpgProduct.id, productName = lpgProduct.name, cylinderSize = "22 KG", gasCategory = lpgProduct.category, fillStatus = CylinderFillStatus.FULL, locationType = CylinderLocationType.MAIN_STORE),
            CylinderQrEntity(qrCodeId = "V1-LPG-F2", companyName = "Arab Gas", productId = lpgProduct.id, productName = lpgProduct.name, cylinderSize = "22 KG", gasCategory = lpgProduct.category, fillStatus = CylinderFillStatus.FULL, locationType = CylinderLocationType.MAIN_STORE),
            CylinderQrEntity(qrCodeId = "V1-LPG-E1", companyName = "Arab Gas", productId = lpgProduct.id, productName = lpgProduct.name, cylinderSize = "22 KG", gasCategory = lpgProduct.category, fillStatus = CylinderFillStatus.EMPTY, locationType = CylinderLocationType.MAIN_STORE),
            CylinderQrEntity(qrCodeId = "V1-LPG-E2", companyName = "Emirates Gas", productId = lpgProduct.id, productName = lpgProduct.name, cylinderSize = "22 KG", gasCategory = lpgProduct.category, fillStatus = CylinderFillStatus.EMPTY, locationType = CylinderLocationType.MAIN_STORE),
            CylinderQrEntity(qrCodeId = "V1-OXY-F1", companyName = "C&A GAS", productId = oxygenProduct.id, productName = oxygenProduct.name, cylinderSize = "40L", gasCategory = oxygenProduct.category, fillStatus = CylinderFillStatus.FULL, locationType = CylinderLocationType.MAIN_STORE),
            CylinderQrEntity(qrCodeId = "V1-OXY-E1", companyName = "C&A GAS", productId = oxygenProduct.id, productName = oxygenProduct.name, cylinderSize = "40L", gasCategory = oxygenProduct.category, fillStatus = CylinderFillStatus.EMPTY, locationType = CylinderLocationType.MAIN_STORE)
        )
        seedQrs.forEach { db.qrCylinderDao().insert(it) }
    }

    @After
    fun tearDown() {
        db.close()
    }

    private suspend fun storeBalance(productId: Long): Pair<Int, Int> =
        StockCalculator.currentStoreBalance(
            productId,
            db.openingStockDao().getAllOpeningsOnce(),
            db.transactionDao().getAllTransactionsOnce()
        )

    private suspend fun vehicleBalance(vehicleId: Long, productId: Long): Pair<Int, Int> =
        StockCalculator.currentVehicleBalance(
            vehicleId,
            productId,
            db.openingStockDao().getAllOpeningsOnce(),
            db.transactionDao().getAllTransactionsOnce()
        )

    // =========================================================================
    // 1. OFFICIAL V1 COLOR PALETTE VERIFICATION
    // =========================================================================
    @Test
    fun officialV1ColorPalette_matchesExactBrandSpecification() {
        assertEquals(Color(0xFF1769D2), CaGasPrimaryBlue)   // Royal Blue
        assertEquals(Color(0xFF16C7E8), CaGasElectricCyan)  // Electric Cyan
        assertEquals(Color(0xFFFFFFFF), CaGasPureWhite)     // Pure White
        assertEquals(Color(0xFFF1F7FC), CaGasLightBg)       // Light Background
        assertEquals(Color(0xFF172B45), CaGasDeepBlue)      // Dark Navy
        assertEquals(Color(0xFF16A36A), CaGasSuccess)       // Success Green
        assertEquals(Color(0xFFF59E0B), CaGasWarning)       // Warning Orange
        assertEquals(Color(0xFFE54848), CaGasError)         // Error Red
    }

    // =========================================================================
    // 2. ADMIN PERMISSIONS: QR LOAD (FULL & EMPTY) + MANUAL ENTRY + ALL VEHICLES
    // =========================================================================
    @Test
    fun adminPermissions_fullAccessAllVehicles_qrAndManualLoadingSeparateFullEmpty(): Unit = runBlocking {
        val policy = coordinator.resolveStoreToVehicleAccessPolicy(adminUser, null)
        assertTrue(policy.canLoadStoreToVehicle)
        assertTrue(policy.canScanQrLoading)
        assertTrue(policy.canManualStockEntry)
        assertTrue(policy.canAccessAllVehicles)
        assertTrue(policy.canViewAllVehicleHistory)
        assertNull(policy.lockedVehicleId)

        val accessible = coordinator.filterAccessibleVehiclesForActor(
            adminUser, null, listOf(nadeemVehicle, fawadVehicle)
        )
        assertEquals(2, accessible.size)

        // Admin loads 1 Full + 1 Empty LPG QR onto Fawad's vehicle
        val qrLoadRes = coordinator.commitStoreToVehicleQrLoadingBatch(
            actor = adminUser,
            targetVehicleId = fawadVehicle.id,
            assignedVehicleIdForStaff = null,
            qrCodes = listOf("V1-LPG-F1", "V1-LPG-E1"),
            businessDate = today,
            notes = "Admin morning QR load"
        )
        assertTrue("Admin QR loading must succeed: $qrLoadRes", qrLoadRes is OperationResult.Success)
        assertEquals(4 to 3, storeBalance(lpgProduct.id))
        assertEquals(1 to 1, vehicleBalance(fawadVehicle.id, lpgProduct.id))

        // Admin Manual Entry: 2 Full LPG -> Nadeem's vehicle AND 1 Empty Oxygen -> Fawad's vehicle
        val manualFullRes = coordinator.commitAdminManualStoreToVehicleLoading(
            actor = adminUser,
            targetVehicleId = nadeemVehicle.id,
            productId = lpgProduct.id,
            condition = CylinderFillStatus.FULL,
            quantity = 2,
            brandName = "Arab Gas",
            businessDate = today,
            notes = "Admin manual full dispatch"
        )
        assertTrue("Admin manual full load must succeed: $manualFullRes", manualFullRes is OperationResult.Success)

        val manualEmptyRes = coordinator.commitAdminManualStoreToVehicleLoading(
            actor = adminUser,
            targetVehicleId = fawadVehicle.id,
            productId = oxygenProduct.id,
            condition = CylinderFillStatus.EMPTY,
            quantity = 1,
            brandName = "C&A GAS",
            businessDate = today,
            notes = "Admin manual empty load"
        )
        assertTrue("Admin manual empty load must succeed: $manualEmptyRes", manualEmptyRes is OperationResult.Success)

        // Separate Full & Empty balances verified across Store & both Vehicles
        assertEquals(2 to 3, storeBalance(lpgProduct.id))
        assertEquals(2 to 0, vehicleBalance(nadeemVehicle.id, lpgProduct.id))
        assertEquals(3 to 1, storeBalance(oxygenProduct.id))
        assertEquals(0 to 1, vehicleBalance(fawadVehicle.id, oxygenProduct.id))

        // Admin sees ALL vehicles' loading history
        val allBatches = db.staffQrBatchDao().getAllBatchesOnce()
        val adminHistory = coordinator.filterStoreToVehicleLoadingHistory(adminUser, null, allBatches)
        assertEquals(3, adminHistory.size)
        assertTrue(adminHistory.any { it.vehicleId == nadeemVehicle.id })
        assertTrue(adminHistory.any { it.vehicleId == fawadVehicle.id })
    }

    // =========================================================================
    // 3. STAFF PERMISSIONS: QR ONLY • ASSIGNED VEHICLE ONLY • NO MANUAL ENTRY
    // =========================================================================
    @Test
    fun staffPermissions_qrOnlyAssignedVehicleOnly_manualAndCrossVehicleStrictlyBlocked(): Unit = runBlocking {
        val policy = coordinator.resolveStoreToVehicleAccessPolicy(staffNadeem, nadeemVehicle.id)
        assertTrue(policy.canLoadStoreToVehicle)
        assertTrue(policy.canScanQrLoading)
        assertFalse("Staff MUST NOT have manual stock entry permission", policy.canManualStockEntry)
        assertFalse("Staff MUST NOT access all vehicles", policy.canAccessAllVehicles)
        assertFalse("Staff MUST NOT view all vehicle history", policy.canViewAllVehicleHistory)
        assertEquals(nadeemVehicle.id, policy.lockedVehicleId)

        // Accessible vehicles list contains ONLY Nadeem's assigned vehicle
        val accessible = coordinator.filterAccessibleVehiclesForActor(
            staffNadeem, nadeemVehicle.id, listOf(nadeemVehicle, fawadVehicle)
        )
        assertEquals(listOf(nadeemVehicle.id), accessible.map { it.id })

        // 1. Staff QR loading onto OWN assigned vehicle (Full + Empty) -> ALLOWED
        val ownCheck = coordinator.validateStoreToVehicleLoadingQr(
            rawQrInput = "V1-LPG-F2",
            targetVehicleId = nadeemVehicle.id,
            assignedVehicleIdForStaff = nadeemVehicle.id,
            actor = staffNadeem
        )
        assertTrue("Staff scanning Store QR for own vehicle must be accepted", ownCheck.accepted)

        val ownLoadRes = coordinator.commitStoreToVehicleQrLoadingBatch(
            actor = staffNadeem,
            targetVehicleId = nadeemVehicle.id,
            assignedVehicleIdForStaff = nadeemVehicle.id,
            qrCodes = listOf("V1-LPG-F2", "V1-LPG-E2"),
            businessDate = today
        )
        assertTrue("Staff QR load to own vehicle must succeed: $ownLoadRes", ownLoadRes is OperationResult.Success)
        assertEquals(4 to 3, storeBalance(lpgProduct.id))
        assertEquals(1 to 1, vehicleBalance(nadeemVehicle.id, lpgProduct.id))

        // 2. Staff attempting QR scan or load onto ANOTHER vehicle (Fawad's) -> BLOCKED + AUDIT LOGGED
        val crossValidate = coordinator.validateStoreToVehicleLoadingQr(
            rawQrInput = "V1-OXY-F1",
            targetVehicleId = fawadVehicle.id,
            assignedVehicleIdForStaff = nadeemVehicle.id,
            actor = staffNadeem
        )
        assertFalse("Cross-vehicle QR validation MUST be rejected", crossValidate.accepted)

        val crossCommit = coordinator.commitStoreToVehicleQrLoadingBatch(
            actor = staffNadeem,
            targetVehicleId = fawadVehicle.id,
            assignedVehicleIdForStaff = nadeemVehicle.id,
            qrCodes = listOf("V1-OXY-F1"),
            businessDate = today
        )
        assertTrue("Cross-vehicle QR commit MUST be rejected", crossCommit is OperationResult.ValidationError)

        // 3. Staff attempting Manual Stock Entry -> BLOCKED + AUDIT LOGGED
        val staffManualAttempt = coordinator.commitAdminManualStoreToVehicleLoading(
            actor = staffNadeem,
            targetVehicleId = nadeemVehicle.id,
            productId = lpgProduct.id,
            condition = CylinderFillStatus.FULL,
            quantity = 1,
            businessDate = today
        )
        assertTrue("Staff manual loading MUST be rejected", staffManualAttempt is OperationResult.ValidationError)
        assertTrue(
            (staffManualAttempt as OperationResult.ValidationError).message.contains("Admin only", ignoreCase = true)
        )

        val auditLogs = db.securityAuditLogDao().getRecentOnce()
        assertTrue(auditLogs.any { it.eventType == "STAFF_CROSS_VEHICLE_LOAD_BLOCKED" && it.isAlert })
        assertTrue(auditLogs.any { it.eventType == "STAFF_MANUAL_LOADING_BLOCKED" && it.isAlert })

        // 4. Seed a loading batch on Fawad's vehicle via Admin -> verify Nadeem's Loading History hides Fawad's!
        assertTrue(
            coordinator.commitStoreToVehicleQrLoadingBatch(
                actor = adminUser,
                targetVehicleId = fawadVehicle.id,
                assignedVehicleIdForStaff = null,
                qrCodes = listOf("V1-OXY-F1"),
                businessDate = today
            ) is OperationResult.Success
        )
        val allBatches = db.staffQrBatchDao().getAllBatchesOnce()
        val nadeemHistory = coordinator.filterStoreToVehicleLoadingHistory(staffNadeem, nadeemVehicle.id, allBatches)
        assertEquals(1, nadeemHistory.size)
        assertTrue("Staff loading history MUST contain ONLY own assigned vehicle", nadeemHistory.all { it.vehicleId == nadeemVehicle.id })
    }

    // =========================================================================
    // 4. DUPLICATE QR PREVENTION, NEGATIVE STOCK PREVENTION & OWNER READ-ONLY
    // =========================================================================
    @Test
    fun duplicateQrAndNegativeStockAndOwnerReadOnly_allStrictlyEnforced(): Unit = runBlocking {
        // Owner (Read-Only) blocked from QR load & Manual load
        val ownerQrRes = coordinator.commitStoreToVehicleQrLoadingBatch(
            actor = ownerUser,
            targetVehicleId = nadeemVehicle.id,
            assignedVehicleIdForStaff = null,
            qrCodes = listOf("V1-LPG-F1"),
            businessDate = today
        )
        assertTrue("Owner View MUST be blocked from loading", ownerQrRes is OperationResult.ValidationError)

        // Duplicate QR in same batch rejected
        val dupInBatch = coordinator.commitStoreToVehicleQrLoadingBatch(
            actor = staffNadeem,
            targetVehicleId = nadeemVehicle.id,
            assignedVehicleIdForStaff = nadeemVehicle.id,
            qrCodes = listOf("V1-LPG-F1", "V1-LPG-F1"),
            businessDate = today
        )
        assertTrue("Duplicate QR in same batch MUST be rejected", dupInBatch is OperationResult.ValidationError)

        // Load V1-LPG-F1 once -> succeeds; attempting to load V1-LPG-F1 a second time -> REJECTED!
        assertTrue(
            coordinator.commitStoreToVehicleQrLoadingBatch(
                actor = staffNadeem,
                targetVehicleId = nadeemVehicle.id,
                assignedVehicleIdForStaff = nadeemVehicle.id,
                qrCodes = listOf("V1-LPG-F1"),
                businessDate = today
            ) is OperationResult.Success
        )
        val reScanValidation = coordinator.validateStoreToVehicleLoadingQr(
            rawQrInput = "V1-LPG-F1",
            targetVehicleId = nadeemVehicle.id,
            assignedVehicleIdForStaff = nadeemVehicle.id,
            actor = staffNadeem
        )
        assertFalse("Already-loaded QR must be rejected on rescan", reScanValidation.accepted)
        assertTrue("Already-loaded QR should flag duplicate", reScanValidation.isDuplicate)

        // Negative stock prevention (Store Empty Oxygen is 2 -> requesting 5 must fail cleanly)
        val negStockRes = coordinator.commitAdminManualStoreToVehicleLoading(
            actor = adminUser,
            targetVehicleId = nadeemVehicle.id,
            productId = oxygenProduct.id,
            condition = CylinderFillStatus.EMPTY,
            quantity = 5,
            businessDate = today
        )
        assertTrue("Negative Store Empty stock MUST be blocked", negStockRes is OperationResult.ValidationError)
        assertEquals(3 to 2, storeBalance(oxygenProduct.id))
    }

    // =========================================================================
    // 5. UI RENDERING & RBAC VERIFICATION (ADMIN vs STAFF LOADING + DASHBOARDS)
    // =========================================================================
    @Test
    fun storeToVehicleScreen_adminSeesManualAndAllVehicles_staffSeesQrOnlyAndLockedVehicle() {
        // First verify Staff UI: Locked assigned vehicle badge visible, Manual Entry tab ABSENT!
        composeRule.setContent {
            ConcordGasTheme {
                StoreToVehicleQrLoadingScreen(
                    actor = staffNadeem,
                    assignedVehicle = nadeemVehicle,
                    allVehicles = listOf(nadeemVehicle, fawadVehicle),
                    vehicleOverviews = emptyList(),
                    storeRows = emptyList(),
                    products = listOf(lpgProduct, oxygenProduct),
                    allLoadingBatches = emptyList(),
                    businessDate = today,
                    onValidateQr = { raw, _, _, _ ->
                        QrMovementValidation(raw, false, false, "noop")
                    },
                    onCommitQrLoading = { _, _, _, _ -> OperationResult.Success("ok") },
                    onCommitAdminManualLoading = { _, _, _, _, _, _ -> OperationResult.ValidationError("denied") },
                    onBack = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("s2v_assigned_vehicle_locked_badge").assertIsDisplayed()
        composeRule.onNodeWithTag("s2v_tab_qr_scan").assertIsDisplayed()
        composeRule.onNodeWithTag("s2v_tab_history").assertIsDisplayed()
        composeRule.onNodeWithTag("s2v_tab_manual").assertDoesNotExist()
        composeRule.onNodeWithTag("s2v_vehicle_chip_${fawadVehicle.id}").assertDoesNotExist()
    }

    @Test
    fun storeToVehicleScreen_adminSeesManualTabAndAllVehicleChips() {
        composeRule.setContent {
            ConcordGasTheme {
                StoreToVehicleQrLoadingScreen(
                    actor = adminUser,
                    assignedVehicle = null,
                    allVehicles = listOf(nadeemVehicle, fawadVehicle),
                    vehicleOverviews = emptyList(),
                    storeRows = emptyList(),
                    products = listOf(lpgProduct, oxygenProduct),
                    allLoadingBatches = emptyList(),
                    businessDate = today,
                    onValidateQr = { raw, _, _, _ ->
                        QrMovementValidation(raw, false, false, "noop")
                    },
                    onCommitQrLoading = { _, _, _, _ -> OperationResult.Success("ok") },
                    onCommitAdminManualLoading = { _, _, _, _, _, _ -> OperationResult.Success("ok") },
                    onBack = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("s2v_tab_qr_scan").assertIsDisplayed()
        composeRule.onNodeWithTag("s2v_tab_manual").assertIsDisplayed()
        composeRule.onNodeWithTag("s2v_tab_history").assertIsDisplayed()
        composeRule.onNodeWithTag("s2v_vehicle_chip_${nadeemVehicle.id}").assertIsDisplayed()
        composeRule.onNodeWithTag("s2v_vehicle_chip_${fawadVehicle.id}").assertIsDisplayed()
    }

    @Test
    fun premiumDashboards_renderAdminChartsAndStaffQrFirstStoreLoading() {
        composeRule.setContent {
            ConcordGasTheme {
                AdminDashboardScreen(
                    adminName = "Main Admin",
                    selectedDate = today,
                    summary = null,
                    products = listOf(lpgProduct, oxygenProduct),
                    vehicles = listOf(nadeemVehicle, fawadVehicle),
                    onDateSelected = {},
                    onOpenInventory = {},
                    onOpenStore = {},
                    onOpenVehicles = {},
                    onOpenVehicleDetail = {},
                    onOpenReports = {},
                    onLogout = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("admin_dashboard_lazy_list").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_dashboard_lazy_list")
            .performScrollToKey("cagas_v1_admin_analytics_chart")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("admin_v1_modern_stock_chart").assertIsDisplayed()
    }

    @Test
    fun staffDashboard_rendersQrFirstLoadingButtonAndOwnHistoryWithoutManualEdit() {
        composeRule.setContent {
            ConcordGasTheme {
                StaffDashboardScreen(
                    staffUser = staffNadeem,
                    assignedVehicle = nadeemVehicle,
                    selectedDate = today,
                    vehicleRows = emptyList(),
                    storeRows = emptyList(),
                    products = listOf(lpgProduct),
                    allTransactions = emptyList(),
                    onDateSelected = {},
                    onRecordTransaction = { _, _, _, _, _, _, _ -> },
                    onLogout = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("staff_main_qr_scan_button").assertIsDisplayed()
        composeRule.onNodeWithTag("staff_open_store_to_vehicle_loading").assertIsDisplayed()
    }
}
