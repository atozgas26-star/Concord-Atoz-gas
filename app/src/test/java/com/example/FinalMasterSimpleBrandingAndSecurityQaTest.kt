package com.example

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasTestTag
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.ConcordDatabase
import com.example.data.local.CylinderQrEntity
import com.example.data.local.OpeningStockEntity
import com.example.data.local.ProductEntity
import com.example.data.local.UserAccountEntity
import com.example.data.local.VehicleEmptyReturnBatchEntity
import com.example.data.local.VehicleEmptyReturnItemDecision
import com.example.data.local.VehicleEmptyReturnStatus
import com.example.data.local.VehicleEntity
import com.example.data.local.VehicleReturnKind
import com.example.data.model.CylinderFillStatus
import com.example.data.model.CylinderLocationType
import com.example.data.model.DashboardSummary
import com.example.data.model.LpgReturnCompany
import com.example.data.model.OperationResult
import com.example.data.model.ProductCategory
import com.example.i18n.AppLanguage
import com.example.data.model.StaffFeaturePermission
import com.example.data.model.StockCalculator
import com.example.data.model.TransactionType
import com.example.data.model.UserRole
import com.example.data.remote.CloudVehicleEmptyReturnBatch
import com.example.data.repository.InventoryRepository
import com.example.data.repository.VehicleEmptyReturnCoordinator
import com.example.ui.components.CaGasIcons
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.SimpleStaffQrScannerScreen
import com.example.ui.screens.StaffDashboardScreen
import com.example.ui.screens.VehicleEmptyReturnScreen
import com.example.ui.theme.CaGasDeepBlue
import com.example.ui.theme.CaGasError
import com.example.ui.theme.CaGasLightBg
import com.example.ui.theme.CaGasPrimaryBlue
import com.example.ui.theme.CaGasPureWhite
import com.example.ui.theme.CaGasSuccess
import com.example.ui.theme.CaGasTextPrimary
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
 * C&A GAS v9.7.0 Final Master QA Suite:
 * - Exact Blue & White visual palette & unified CaGasIcons
 * - Safe Room v25 MIGRATION_24_25 + Two-Phase FULL & EMPTY Vehicle→Store Returns
 * - Strict 4-Role RBAC (Admin full, Staff QR-only, Owner & Supervisor strictly View-Only)
 * - Deduplicated Admin Dashboard (8 KPIs + 6 Quick Actions) & Staff Dashboard (1 Smart QR Hero, 0 manual stock entry)
 * - Canonical 4-tab Store Receiving UI + 4 gas categories + Arab/Emirates brand tracking + 6 languages
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "w411dp-h891dp")
class FinalMasterSimpleBrandingAndSecurityQaTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var db: ConcordDatabase
    private lateinit var repository: InventoryRepository
    private lateinit var returnCoordinator: VehicleEmptyReturnCoordinator

    private lateinit var adminUser: UserAccountEntity
    private lateinit var staffUser: UserAccountEntity
    private lateinit var ownerUser: UserAccountEntity
    private lateinit var supervisorUser: UserAccountEntity
    private lateinit var staffVehicle: VehicleEntity
    private lateinit var oxygenProduct: ProductEntity
    private lateinit var lpg22Product: ProductEntity

    private val today = "2026-12-07"

    @Before
    fun setUp(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, ConcordDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = InventoryRepository(db)
        repository.initializeDatabase()
        returnCoordinator = VehicleEmptyReturnCoordinator(db)

        val users = db.userDao().getAllUsersOnce()
        adminUser = users.first { it.role == UserRole.ADMIN }
        staffUser = users.first { it.role == UserRole.STAFF }

        ownerUser = users.firstOrNull { it.role == UserRole.OWNER_VIEW } ?: run {
            val id = db.userDao().insert(
                UserAccountEntity(
                    username = "owner_v97_qa",
                    displayName = "Owner Monitor",
                    role = UserRole.OWNER_VIEW,
                    pin = "9001",
                    isActive = true
                )
            )
            db.userDao().getUserById(id)!!
        }
        supervisorUser = users.firstOrNull { it.role == UserRole.SUPERVISOR } ?: run {
            val id = db.userDao().insert(
                UserAccountEntity(
                    username = "supervisor_v97_qa",
                    displayName = "Supervisor View",
                    role = UserRole.SUPERVISOR,
                    pin = "9002",
                    isActive = true
                )
            )
            db.userDao().getUserById(id)!!
        }

        val vehicles = db.vehicleDao().getAllVehiclesOnce()
        staffVehicle = vehicles.firstOrNull { it.staffUserId == staffUser.id } ?: vehicles.first()

        val products = db.productDao().getAllProductsOnce()
        oxygenProduct = products.first { it.name.contains("Oxygen", ignoreCase = true) }
        lpg22Product = products.first { it.name.contains("22", ignoreCase = true) }

        db.openingStockDao().upsert(
            OpeningStockEntity(
                scope = "STORE",
                vehicleId = 0L,
                productId = oxygenProduct.id,
                openingFull = 80,
                openingEmpty = 25,
                updatedBy = adminUser.displayName
            )
        )
        db.openingStockDao().upsert(
            OpeningStockEntity(
                scope = "VEHICLE",
                vehicleId = staffVehicle.id,
                productId = oxygenProduct.id,
                openingFull = 15,
                openingEmpty = 12,
                updatedBy = adminUser.displayName
            )
        )

        listOf(
            CylinderQrEntity(
                qrCodeId = "CA-FULL-OXY-01",
                companyName = "C&A GAS",
                productId = oxygenProduct.id,
                productName = oxygenProduct.name,
                cylinderSize = "47L",
                gasCategory = ProductCategory.INDUSTRIAL_GAS,
                fillStatus = CylinderFillStatus.FULL,
                locationType = CylinderLocationType.VEHICLE,
                vehicleId = staffVehicle.id,
                vehicleName = staffVehicle.name
            ),
            CylinderQrEntity(
                qrCodeId = "CA-FULL-OXY-02",
                companyName = "C&A GAS",
                productId = oxygenProduct.id,
                productName = oxygenProduct.name,
                cylinderSize = "47L",
                gasCategory = ProductCategory.INDUSTRIAL_GAS,
                fillStatus = CylinderFillStatus.FULL,
                locationType = CylinderLocationType.VEHICLE,
                vehicleId = staffVehicle.id,
                vehicleName = staffVehicle.name
            ),
            CylinderQrEntity(
                qrCodeId = "CA-FULL-OXY-03",
                companyName = "C&A GAS",
                productId = oxygenProduct.id,
                productName = oxygenProduct.name,
                cylinderSize = "47L",
                gasCategory = ProductCategory.INDUSTRIAL_GAS,
                fillStatus = CylinderFillStatus.FULL,
                locationType = CylinderLocationType.VEHICLE,
                vehicleId = staffVehicle.id,
                vehicleName = staffVehicle.name
            ),
            CylinderQrEntity(
                qrCodeId = "CA-EMPTY-OXY-01",
                companyName = "C&A GAS",
                productId = oxygenProduct.id,
                productName = oxygenProduct.name,
                cylinderSize = "47L",
                gasCategory = ProductCategory.INDUSTRIAL_GAS,
                fillStatus = CylinderFillStatus.EMPTY,
                locationType = CylinderLocationType.VEHICLE,
                vehicleId = staffVehicle.id,
                vehicleName = staffVehicle.name
            )
        ).forEach { db.qrCylinderDao().insert(it) }
    }

    @After
    fun tearDown() {
        db.close()
    }

    private suspend fun storeFullBalance(productId: Long): Int =
        StockCalculator.currentStoreBalance(
            productId = productId,
            openings = db.openingStockDao().getAllOpeningsOnce(),
            transactions = db.transactionDao().getAllTransactionsOnce()
        ).first

    private suspend fun vehicleFullBalance(vehicleId: Long, productId: Long): Int =
        StockCalculator.currentVehicleBalance(
            vehicleId = vehicleId,
            productId = productId,
            openings = db.openingStockDao().getAllOpeningsOnce(),
            transactions = db.transactionDao().getAllTransactionsOnce()
        ).first

    @Test
    fun t1_exactBlueWhitePaletteTokensAndUnifiedCaGasIconFamily() {
        assertEquals(Color(0xFF1769D2), CaGasPrimaryBlue)
        assertEquals(Color(0xFF172B45), CaGasDeepBlue)
        assertEquals(Color(0xFFFFFFFF), CaGasPureWhite)
        assertEquals(Color(0xFFF1F7FC), CaGasLightBg)
        assertEquals(Color(0xFF172B45), CaGasTextPrimary)
        assertEquals(Color(0xFF16A36A), CaGasSuccess)
        assertEquals(Color(0xFFF59E0B), CaGasWarning)
        assertEquals(Color(0xFFE54848), CaGasError)

        // Verify unified outlined CaGasIcons are non-null
        assertNotNull(CaGasIcons.Dashboard)
        assertNotNull(CaGasIcons.Store)
        assertNotNull(CaGasIcons.Vehicles)
        assertNotNull(CaGasIcons.Reports)
        assertNotNull(CaGasIcons.Settings)
        assertNotNull(CaGasIcons.QrScan)
        assertNotNull(CaGasIcons.StoreReceiving)
        assertNotNull(CaGasIcons.Transfer)
    }

    @Test
    fun t2_roomV25MigrationAndTwoPhaseFullCylinderVehicleToStoreReturn() = runBlocking {
        assertEquals(24, ConcordDatabase.MIGRATION_24_25.startVersion)
        assertEquals(25, ConcordDatabase.MIGRATION_24_25.endVersion)

        // EMPTY cylinder must be blocked when scanning in FULL Return mode
        val (wrongEmpty, wrongErr) = returnCoordinator.resolveCylinderQrForReturn(
            rawQrInput = "CA-EMPTY-OXY-01",
            vehicleId = staffVehicle.id,
            existingScans = emptyList(),
            actor = staffUser,
            returnKind = VehicleReturnKind.FULL
        )
        assertNull(wrongEmpty)
        assertTrue(wrongErr!!.contains("EMPTY", ignoreCase = true))

        // Scan 3 FULL cylinders on Staff's assigned vehicle
        val d1 = returnCoordinator.resolveCylinderQrForReturn("CA-FULL-OXY-01", staffVehicle.id, emptyList(), staffUser, VehicleReturnKind.FULL).first!!
        val d2 = returnCoordinator.resolveCylinderQrForReturn("CA-FULL-OXY-02", staffVehicle.id, listOf(d1), staffUser, VehicleReturnKind.FULL).first!!
        val d3 = returnCoordinator.resolveCylinderQrForReturn("CA-FULL-OXY-03", staffVehicle.id, listOf(d1, d2), staffUser, VehicleReturnKind.FULL).first!!

        // Phase 1: Staff submits FULL return batch -> Vehicle Full drops 15 -> 12, Store Full stays 80
        val returnKey = "VERK-FULL-V97-001"
        val submitRes = returnCoordinator.submitVehicleReturn(
            actor = staffUser,
            vehicleId = staffVehicle.id,
            assignedVehicleIdForStaff = staffVehicle.id,
            scannedItems = listOf(d1, d2, d3),
            businessDate = today,
            notes = "Unsold full cylinders back to store",
            returnKey = returnKey,
            returnKind = VehicleReturnKind.FULL
        )
        assertTrue("Expected FULL return submit success, got $submitRes", submitRes is OperationResult.Success)
        assertEquals(12, vehicleFullBalance(staffVehicle.id, oxygenProduct.id))
        assertEquals(80, storeFullBalance(oxygenProduct.id))

        val savedBatch = returnCoordinator.getBatchByKeyOnce(returnKey)!!
        assertEquals(VehicleReturnKind.FULL, savedBatch.parsedReturnKind)
        assertEquals(VehicleEmptyReturnStatus.PENDING, savedBatch.parsedStatus)

        // Verify Cloud DTO carries returnKind = FULL
        val items = returnCoordinator.getItemsForBatchOnce(returnKey)
        assertEquals(3, items.size)
        val cloudMap = CloudVehicleEmptyReturnBatch.toCreateMap(savedBatch, "[]", listOf("u1"), "u1")
        assertEquals("FULL", cloudMap["returnKind"])

        // Phase 2: Admin accepts 1, rejects 1 incorrect (restores vehicle full), rejects 1 damaged
        val confirmRes = returnCoordinator.confirmStoreReceive(
            actor = adminUser,
            returnKey = returnKey,
            acceptedItemIds = setOf(items[0].id),
            rejectedIncorrectItemIds = setOf(items[1].id),
            rejectedDamagedItemIds = setOf(items[2].id),
            rejectionReason = "1 wrong serial, 1 dented collar",
            businessDate = today
        )
        assertTrue("Expected Admin confirm success, got $confirmRes", confirmRes is OperationResult.Success)

        // Store Full: 80 + 1 accepted = 81; Vehicle Full: 15 - 3 dispatched + 1 incorrect restored = 13
        assertEquals(81, storeFullBalance(oxygenProduct.id))
        assertEquals(13, vehicleFullBalance(staffVehicle.id, oxygenProduct.id))

        // Historical transactions are immutable and include VEHICLE_FULL_RETURN_DISPATCH & STORE_FULL_INWARD
        val txs = db.transactionDao().getAllTransactionsOnce()
        assertTrue(txs.any { it.type == TransactionType.VEHICLE_FULL_RETURN_DISPATCH && it.quantity == 3 })
        assertTrue(txs.any { it.type == TransactionType.STORE_FULL_INWARD && it.quantity == 1 })
        assertTrue(txs.any { it.type == TransactionType.VEHICLE_ADJUST_FULL_IN && it.quantity == 1 })
        assertTrue(txs.any { it.type == TransactionType.VEHICLE_DAMAGED_ADD && it.quantity == 1 })

        val updatedItems = returnCoordinator.getItemsForBatchOnce(returnKey)
        assertEquals(VehicleEmptyReturnItemDecision.ACCEPTED, updatedItems.first { it.id == items[0].id }.parsedDecision)
        assertEquals(VehicleEmptyReturnItemDecision.REJECTED_INCORRECT, updatedItems.first { it.id == items[1].id }.parsedDecision)
        assertEquals(VehicleEmptyReturnItemDecision.REJECTED_DAMAGED, updatedItems.first { it.id == items[2].id }.parsedDecision)

        // Duplicate confirmation is blocked
        val dupConfirm = returnCoordinator.confirmStoreReceive(
            actor = adminUser,
            returnKey = returnKey,
            acceptedItemIds = setOf(items[0].id),
            businessDate = today
        )
        assertTrue(dupConfirm is OperationResult.ValidationError)
    }

    @Test
    fun t3_supervisorAndOwnerAreIdenticallyReadOnlyAcrossBackend() = runBlocking {
        assertTrue(UserRole.OWNER_VIEW.isReadOnlyRole)
        assertTrue(UserRole.SUPERVISOR.isReadOnlyRole)
        assertFalse(UserRole.ADMIN.isReadOnlyRole)
        assertFalse(UserRole.STAFF.isReadOnlyRole)

        // Both Owner and Supervisor are strictly blocked from writing transactions
        val ownerTx = repository.recordTransaction(
            businessDate = today,
            type = TransactionType.STORE_PURCHASE_FULL,
            productId = oxygenProduct.id,
            vehicleId = null,
            actor = ownerUser,
            quantity = 1,
            notes = "Owner write attempt"
        )
        val supervisorTx = repository.recordTransaction(
            businessDate = today,
            type = TransactionType.STORE_PURCHASE_FULL,
            productId = oxygenProduct.id,
            vehicleId = null,
            actor = supervisorUser,
            quantity = 1,
            notes = "Supervisor write attempt"
        )
        assertTrue(ownerTx is OperationResult.ValidationError)
        assertTrue(supervisorTx is OperationResult.ValidationError)

        // Supervisor cannot scan/submit/confirm Vehicle->Store returns
        assertNull(returnCoordinator.resolveCylinderQrForReturn("CA-FULL-OXY-01", staffVehicle.id, emptyList(), supervisorUser, VehicleReturnKind.FULL).first)
        assertTrue(
            returnCoordinator.submitAdminManualEmptyReturn(
                actor = supervisorUser,
                vehicleId = staffVehicle.id,
                productId = oxygenProduct.id,
                brandName = "C&A GAS",
                quantity = 1,
                businessDate = today
            ) is OperationResult.ValidationError
        )
    }

    @Test
    fun t4_deduplicatedAdminDashboardShows8KpisAnd6ActionsAndHidesDuplicates() {
        val summary = DashboardSummary(
            selectedDate = today,
            totalFullCylinders = 200,
            totalEmptyCylinders = 80,
            storeFullBalance = 140,
            storeEmptyBalance = 45,
            allVehiclesFullBalance = 60,
            allVehiclesEmptyBalance = 35,
            todayFullPurchases = 20,
            todayEmptyPurchases = 5,
            todayFullDispatch = 15,
            todayEmptyDispatch = 4,
            todaySales = 12,
            vehicleOverviews = emptyList(),
            recentTransactions = emptyList()
        )
        composeRule.setContent {
            ConcordGasTheme(darkTheme = false) {
                AdminDashboardScreen(
                    adminName = adminUser.displayName,
                    selectedDate = today,
                    summary = summary,
                    isReadOnly = false,
                    viewerRole = UserRole.ADMIN,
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

        // ONE 8-KPI Summary card + all 8 canonical KPI tiles
        composeRule.onNodeWithTag("dashboard_executive_overview_grid").assertExists()
        composeRule.onNodeWithTag("cagas_admin_summary_title").assertIsDisplayed()
        composeRule.onNodeWithTag("kpi_total_full").assertIsDisplayed()
        composeRule.onNodeWithTag("kpi_total_empty").assertIsDisplayed()
        composeRule.onNodeWithTag("exec_kpi_store").assertIsDisplayed()
        composeRule.onNodeWithTag("exec_kpi_vehicles").assertIsDisplayed()
        composeRule.onNodeWithTag("kpi_pending_full_returns").assertExists()
        composeRule.onNodeWithTag("kpi_pending_empty_returns").assertExists()
        composeRule.onNodeWithTag("kpi_todays_transactions").assertExists()
        composeRule.onNodeWithTag("kpi_low_stock_alerts").assertExists()

        // Scroll to ONE 6-Action Admin Quick Actions Grid
        composeRule.onNodeWithTag("admin_dashboard_lazy_list")
            .performScrollToNode(hasTestTag("dashboard_premium_quick_actions"))
        composeRule.onNodeWithTag("dashboard_premium_quick_actions").assertIsDisplayed()
        composeRule.onNodeWithTag("quick_action_purchase_entry").assertExists()
        composeRule.onNodeWithTag("quick_action_smart_qr_scan").assertExists()
        composeRule.onNodeWithTag("quick_action_store_receiving").assertExists()
        composeRule.onNodeWithTag("quick_action_vehicle_loading").assertExists()
        composeRule.onNodeWithTag("quick_action_reports_admin").assertExists()
        composeRule.onNodeWithTag("quick_action_manual_adjustment").assertExists()

        // Removed duplicate cards and separate Dashboard Vehicle Transfer button must NOT exist
        composeRule.onNodeWithTag("quick_action_vehicle_qr_transfer").assertDoesNotExist()
        composeRule.onNodeWithTag("v95_hero_qr_smart_scan").assertDoesNotExist()
        composeRule.onNodeWithTag("v96_simple_inventory_overview").assertDoesNotExist()
        composeRule.onNodeWithTag("executive_overview_6cards").assertDoesNotExist()
    }

    @Test
    fun t5_supervisorViewOnlyDashboardHidesAdminWriteActions() {
        composeRule.setContent {
            ConcordGasTheme(darkTheme = false) {
                AdminDashboardScreen(
                    adminName = supervisorUser.displayName,
                    selectedDate = today,
                    summary = null,
                    isReadOnly = true,
                    viewerRole = UserRole.SUPERVISOR,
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

        composeRule.onNodeWithTag("supervisor_role_permissions_banner").assertIsDisplayed()
        composeRule.onNodeWithText("SUPERVISOR VIEW • STRICTLY READ ONLY", substring = true).assertIsDisplayed()
        composeRule.onNodeWithTag("dashboard_premium_quick_actions").assertDoesNotExist()
        composeRule.onNodeWithTag("quick_action_manual_adjustment").assertDoesNotExist()
    }

    @Test
    fun t6_staffDashboardAndScannerEnforceQrScanOnlyWithZeroManualEntry() {
        val products = runBlocking { db.productDao().getAllProductsOnce() }
        composeRule.setContent {
            ConcordGasTheme(darkTheme = false) {
                StaffDashboardScreen(
                    staffUser = staffUser,
                    assignedVehicle = staffVehicle,
                    selectedDate = today,
                    vehicleRows = emptyList(),
                    storeRows = emptyList(),
                    products = products,
                    allTransactions = emptyList(),
                    allowedFeatures = StaffFeaturePermission.DEFAULT_STANDARD_PERMISSIONS,
                    onDateSelected = {},
                    onRecordTransaction = { _, _, _, _, _, _, _ -> },
                    onLogout = {}
                )
            }
        }
        composeRule.waitForIdle()

        // ONE bold SMART QR SCAN hero button visible
        composeRule.onNodeWithTag("staff_main_qr_scan_button").assertIsDisplayed()
        // Zero duplicate grids or manual stock entry buttons
        composeRule.onNodeWithTag("staff_home_shortcuts_grid").assertDoesNotExist()
        composeRule.onNodeWithTag("staff_quick_customer_sale").assertDoesNotExist()
        composeRule.onNodeWithTag("staff_action_receive_full").assertDoesNotExist()
        composeRule.onNodeWithTag("staff_action_return_empty").assertDoesNotExist()
        composeRule.onNodeWithTag("staff_enterprise_4_hub_entry").assertDoesNotExist()
    }

    @Test
    fun t7_staffQrScannerHidesManualQuantityControls() {
        val authOps = repository.staffQrBatchCoordinator.authorizedOperationsFor(
            actor = staffUser,
            staffPermissions = StaffFeaturePermission.DEFAULT_STANDARD_PERMISSIONS
        )
        composeRule.setContent {
            ConcordGasTheme(darkTheme = false) {
                SimpleStaffQrScannerScreen(
                    staffUser = staffUser,
                    assignedVehicle = staffVehicle,
                    allVehicles = listOf(staffVehicle),
                    businessDate = today,
                    authorizedOperations = authOps,
                    recentBatches = emptyList(),
                    onResolveQrCode = { null to "Not found" },
                    onSaveBatchEntry = { _, _, _, _, _, _, _, cb -> cb(true, "Saved") },
                    onBack = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Camera QR scanner opens directly; ZERO manual quantity typing or +/- adjustment controls for Staff
        composeRule.onNodeWithTag("staff_qr_scanner_list").assertIsDisplayed()
        composeRule.onNodeWithTag("staff_qr_camera_toggle").assertIsDisplayed()
        composeRule.onNodeWithTag("staff_save_batch_entry_button").assertIsDisplayed()
        composeRule.onNodeWithTag("staff_scanned_qty_input").assertDoesNotExist()
        composeRule.onNodeWithTag("staff_add_scanned_to_batch_button").assertDoesNotExist()
        composeRule.onNodeWithTag("staff_batch_inc_${oxygenProduct.id}").assertDoesNotExist()
        composeRule.onNodeWithTag("staff_batch_dec_${oxygenProduct.id}").assertDoesNotExist()
        composeRule.onNodeWithTag("staff_batch_edit_qty_${oxygenProduct.id}").assertDoesNotExist()
    }

    @Test
    fun t8_canonicalStoreReceivingHasFourQueuesAndPreservesGasCategoriesAndSixLanguages() {
        val sampleFullBatch = VehicleEmptyReturnBatchEntity(
            id = 1L,
            returnKey = "VERK-FULL-UI-1",
            referenceNumber = "VFR-20261207-UI01",
            businessDate = today,
            vehicleId = staffVehicle.id,
            vehicleName = staffVehicle.name,
            staffId = staffUser.id,
            staffName = staffUser.displayName,
            staffRole = "STAFF",
            entryMode = "QR_SCAN",
            returnKind = VehicleReturnKind.FULL.name,
            totalScannedQty = 2,
            acceptedQty = 0,
            rejectedQty = 0,
            pendingQty = 2,
            productSummary = "Oxygen x2",
            brandSummary = "C&A GAS",
            status = VehicleEmptyReturnStatus.PENDING.name
        )

        composeRule.setContent {
            ConcordGasTheme(darkTheme = false) {
                VehicleEmptyReturnScreen(
                    viewerRole = UserRole.ADMIN,
                    currentUserId = adminUser.id,
                    selectedDate = today,
                    assignedVehicle = null,
                    vehicles = listOf(staffVehicle),
                    products = listOf(oxygenProduct, lpg22Product),
                    batches = listOf(sampleFullBatch),
                    allItems = emptyList(),
                    vehicleEmptyStockTotal = 12,
                    storeEmptyStockTotal = 25,
                    onResolveQrForReturn = { _, _, _ -> null to "NA" },
                    onSubmitReturn = { _, _, _ -> OperationResult.ValidationError("NA") },
                    onSubmitAdminManualReturn = { _, _, _, _, _ -> OperationResult.ValidationError("NA") },
                    onVerifyItemByAdminQr = { _, _ -> false to "NA" },
                    onConfirmStoreReceive = { _, _, _, _, _ -> OperationResult.ValidationError("NA") },
                    onBack = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("ver_tab_pending_full").assertIsDisplayed()
        composeRule.onNodeWithTag("ver_tab_pending_empty").assertIsDisplayed()
        composeRule.onNodeWithTag("ver_tab_completed_receipts").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("ver_tab_rejected_returns").performScrollTo().assertIsDisplayed()

        // Verify all 4 gas categories + Arab Gas & Emirates Gas brand tracking + 6 languages preserved
        assertEquals(4, ProductCategory.entries.size)
        assertTrue(ProductCategory.entries.contains(ProductCategory.INDUSTRIAL_GAS))
        assertTrue(ProductCategory.entries.contains(ProductCategory.MCG_CUTTING_GAS))
        assertTrue(ProductCategory.entries.contains(ProductCategory.COOKING_GAS))
        assertTrue(ProductCategory.entries.contains(ProductCategory.SMALL_48_CFT))
        assertTrue(LpgReturnCompany.entries.contains(LpgReturnCompany.ARAB_GAS))
        assertTrue(LpgReturnCompany.entries.contains(LpgReturnCompany.EMIRATES_GAS))
        assertEquals(6, AppLanguage.entries.size)
    }
}
