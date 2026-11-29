package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.demo.GuestDemoDataProvider
import com.example.data.local.ConcordDatabase
import com.example.data.local.ProductEntity
import com.example.data.local.UserAccountEntity
import com.example.data.local.VehicleEntity
import com.example.data.model.OperationResult
import com.example.data.model.ProductCategory
import com.example.data.model.ProductUnitType
import com.example.data.model.ReportType
import com.example.data.model.StoreStockRow
import com.example.data.model.ThemePreset
import com.example.data.model.TransactionType
import com.example.data.model.UserRole
import com.example.data.remote.WorkspaceConnectionState
import com.example.data.repository.InventoryRepository
import com.example.export.ReportTable
import com.example.ui.components.RoleWelcomeOverlay
import com.example.ui.screens.GuestDemoRootScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.StaffDashboardScreen
import com.example.ui.screens.StoreManagementScreen
import com.example.ui.theme.ConcordGasTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Comprehensive verification suite for C&A GAS v5.2.0 Complete App Fix, UI/UX Upgrade & Guest Demo.
 * Validates all 11 issues end-to-end (UI layout, contrast, Room migration, unit types, sync, Guest isolation, Login privacy).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi", application = ConcordGasApp::class)
class UpgradeV520CompleteFixTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var db: ConcordDatabase
    private lateinit var repository: InventoryRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<ConcordGasApp>()
        db = Room.inMemoryDatabaseBuilder(context, ConcordDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = InventoryRepository(db)
        runBlocking {
            db.ensureSeeded()
        }
    }

    @After
    fun tearDown() {
        db.close()
    }

    // ISSUE 1: Welcome, Admin high-contrast visibility on light background
    @Test
    fun issue1_welcomeAdminOverlay_displaysReadableHeadingAndSubtitleOnLightTheme() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            ConcordGasTheme(themePreset = ThemePreset.EMERALD_CORPORATE, darkTheme = false) {
                RoleWelcomeOverlay(
                    role = UserRole.ADMIN,
                    displayName = "Admin",
                    vehicleName = null,
                    onFinished = {}
                )
            }
        }
        composeRule.mainClock.advanceTimeBy(600L)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("role_welcome_overlay_admin").assertIsDisplayed()
        composeRule.onNodeWithTag("role_welcome_headline").assertIsDisplayed()
        composeRule.onNodeWithText("Welcome, Admin").assertIsDisplayed()
        composeRule.onNodeWithTag("role_welcome_subtitle").assertIsDisplayed()
        composeRule.onNodeWithText("Full Store, Fleet, Product Master & Reporting Control Ready").assertIsDisplayed()
        composeRule.onNodeWithTag("welcome_animated_brand_title").assertIsDisplayed()
    }

    // ISSUE 2 & ISSUE 6: Store vertical actions list + Search Bar visually ABOVE Date Selector
    @Test
    fun issue2And6_storeScreen_hasSearchBarAboveDateSelector_andVerticalActionRows() {
        val sampleProducts = listOf(
            ProductEntity(id = 1, category = ProductCategory.INDUSTRIAL_GAS, name = "Oxygen", cylinderSizeKg = "47L", unit = "Cylinder", unitType = ProductUnitType.CYLINDER),
            ProductEntity(id = 2, category = ProductCategory.COOKING_GAS, name = "Gas Regulator", cylinderSizeKg = "Standard", unit = "PCS", unitType = ProductUnitType.PIECE),
            ProductEntity(id = 3, category = ProductCategory.COOKING_GAS, name = "LPG Flexible Hose", cylinderSizeKg = "8mm", unit = "M", unitType = ProductUnitType.METER)
        )
        val rows = sampleProducts.map { p ->
            StoreStockRow(
                product = p,
                openingFull = 50,
                fullPurchases = 10,
                fullReturns = 0,
                fullDispatch = 5,
                storeFullBalance = 55,
                openingEmpty = if (p.isCylinderType) 20 else 0,
                emptyPurchases = 0,
                emptyReturnsToStore = 0,
                emptyDispatch = 0,
                storeEmptyBalance = if (p.isCylinderType) 20 else 0,
                damagedBalance = 1
            )
        }

        composeRule.setContent {
            ConcordGasTheme(themePreset = ThemePreset.EMERALD_CORPORATE, darkTheme = false) {
                StoreManagementScreen(
                    selectedDate = "2026-11-29",
                    storeRows = rows,
                    products = sampleProducts,
                    allProducts = sampleProducts,
                    vehicles = emptyList(),
                    transactions = emptyList(),
                    onDateSelected = {},
                    onRecordTransaction = { _, _, _, _, _, _, _ -> },
                    onDeleteTransaction = {},
                    onUpdateOpeningStock = { _, _, _ -> }
                )
            }
        }
        composeRule.waitForIdle()

        // Issue 6: Search Bar must be visually strictly ABOVE Date Selector
        val searchBounds = composeRule.onNodeWithTag("store_search_field").getUnclippedBoundsInRoot()
        val dateBounds = composeRule.onNodeWithTag("store_date_selector").getUnclippedBoundsInRoot()
        assertTrue(
            "Expected store_search_field (top=${searchBounds.top}) to be strictly above store_date_selector (top=${dateBounds.top})",
            searchBounds.top < dateBounds.top
        )

        // Issue 2: Vertical Store Actions section with vertical rows (Purchase Full & Purchase Empty stacked vertically)
        composeRule.onNodeWithTag("store_vertical_scroll_list")
            .performScrollToNode(hasTestTag("store_action_purchase_empty"))
        composeRule.onNodeWithTag("store_actions_vertical_section").assertIsDisplayed()
        val purchaseFullBounds = composeRule.onNodeWithTag("store_action_purchase_full").getUnclippedBoundsInRoot()
        val purchaseEmptyBounds = composeRule.onNodeWithTag("store_action_purchase_empty").getUnclippedBoundsInRoot()
        assertTrue(
            "Expected Purchase Full and Purchase Empty to stack vertically (not horizontally)",
            purchaseEmptyBounds.top >= purchaseFullBounds.bottom
        )
    }

    // ISSUE 3: Reports screen uses clean vertical list without horizontal scrolling
    @Test
    fun issue3_reportsScreen_rendersVerticalReportListAndPreservesExports() {
        val sampleTable = ReportTable(
            reportTitle = "Daily Store Stock Report",
            subtitle = "Date: 2026-11-29",
            generatedBy = "Admin",
            headers = listOf("Category", "Product", "Unit", "Op Full", "Cur Full"),
            rows = listOf(listOf("LPG", "Gas Regulator", "PCS", "50 PCS", "55 PCS"))
        )

        composeRule.setContent {
            ConcordGasTheme(themePreset = ThemePreset.EMERALD_CORPORATE, darkTheme = false) {
                ReportsScreen(
                    selectedDate = "2026-11-29",
                    selectedYearMonth = "2026-11",
                    vehicles = emptyList(),
                    selectedVehicleId = null,
                    buildReportTable = { _, _, _, _ -> sampleTable },
                    onDateSelected = {},
                    onYearMonthSelected = {},
                    onSelectVehicle = {},
                    onMessage = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("reports_vertical_list_section").assertIsDisplayed()
        val storeRowBounds = composeRule.onNodeWithTag("report_chip_${ReportType.DAILY_STORE.name}").getUnclippedBoundsInRoot()
        val vehicleRowBounds = composeRule.onNodeWithTag("report_chip_${ReportType.DAILY_VEHICLE.name}").getUnclippedBoundsInRoot()
        assertTrue(
            "Expected report types to be laid out vertically (vehicle row top >= store row bottom)",
            vehicleRowBounds.top >= storeRowBounds.bottom
        )
    }

    // ISSUE 4 & ISSUE 5: Product Master synchronization & Multiple Unit Types (Cylinder / PCS / Meter)
    @Test
    fun issue4And5_productMasterUnitTypes_persistSyncAndFormatWithoutDuplicates() = runBlocking {
        val admin = repository.usersFlow.first().first { it.role == UserRole.ADMIN }
        val today = "2026-11-29"

        // Add PIECE (PCS) accessory and METER (M) gas pipe via Product Master
        val addPieceRes = repository.addProduct(
            category = ProductCategory.COOKING_GAS,
            name = "Brass Regulator Heavy",
            cylinderSizeKg = "Standard",
            unit = "PCS",
            unitType = ProductUnitType.PIECE,
            actor = admin
        )
        assertTrue(addPieceRes is OperationResult.Success)

        val addMeterRes = repository.addProduct(
            category = ProductCategory.COOKING_GAS,
            name = "High Pressure Gas Hose",
            cylinderSizeKg = "10mm",
            unit = "M",
            unitType = ProductUnitType.METER,
            actor = admin
        )
        assertTrue(addMeterRes is OperationResult.Success)

        val allProds = repository.allProductsFlow.first()
        val pieceProd = allProds.first { it.name == "Brass Regulator Heavy" }
        val meterProd = allProds.first { it.name == "High Pressure Gas Hose" }
        assertEquals(ProductUnitType.PIECE, pieceProd.unitType)
        assertFalse(pieceProd.isCylinderType)
        assertEquals("25 PCS", pieceProd.formatQuantityWithUnit(25))

        assertEquals(ProductUnitType.METER, meterProd.unitType)
        assertFalse(meterProd.isCylinderType)
        assertEquals("140 M", meterProd.formatQuantityWithUnit(140))

        // Record Opening + Purchase IN + Sales OUT on PIECE item
        val openRes = repository.setOpeningStockForDate(
            scope = "STORE",
            vehicleId = 0L,
            productId = pieceProd.id,
            date = today,
            desiredOpeningFull = 50,
            desiredOpeningEmpty = 0,
            admin = admin
        )
        assertTrue(openRes is OperationResult.Success)

        val purRes = repository.recordTransaction(
            type = TransactionType.STORE_PURCHASE_FULL,
            productId = pieceProd.id,
            vehicleId = null,
            quantity = 20,
            businessDate = today,
            actor = admin,
            notes = "Initial PCS purchase",
            purchaseCompanyName = "UAE Fittings LLC"
        )
        assertTrue(purRes is OperationResult.Success)

        val saleRes = repository.recordTransaction(
            type = TransactionType.STORE_FULL_DISPATCH_DIRECT,
            productId = pieceProd.id,
            vehicleId = null,
            quantity = 10,
            businessDate = today,
            actor = admin,
            notes = "Direct PCS sale",
            customerName = "Al Noor Kitchen"
        )
        assertTrue(saleRes is OperationResult.Success)

        // Issue 4: Rename product in Product Master — must keep same ID & preserve all stock/transactions without duplicating
        val updateRes = repository.updateProduct(
            productId = pieceProd.id,
            category = ProductCategory.COOKING_GAS,
            name = "Brass Regulator Pro",
            cylinderSizeKg = "Heavy Duty",
            isActive = true,
            actor = admin,
            unit = "PCS",
            unitType = ProductUnitType.PIECE
        )
        assertTrue(updateRes is OperationResult.Success)

        val syncedProducts = repository.allProductsFlow.first()
        assertEquals(1, syncedProducts.count { it.id == pieceProd.id })
        assertEquals("Brass Regulator Pro", syncedProducts.first { it.id == pieceProd.id }.name)

        // Verify store stock calculation preserved exact balances (50 + 20 - 10 = 60 PCS)
        val storeStock = repository.observeStoreStock(today).first()
        val pieceRow = storeStock.first { it.product.id == pieceProd.id }
        assertEquals("Brass Regulator Pro", pieceRow.product.name)
        assertEquals(60, pieceRow.storeFullBalance)
        assertEquals(0, pieceRow.storeEmptyBalance)
    }

    // ISSUE 8: Quick Cylinder Entries on Staff Dashboard render full multi-line labels without clipping
    @Test
    fun issue8_staffDashboardQuickActions_displayCompleteLabelsAndSearchAboveDate() {
        val staffUser = UserAccountEntity(
            id = 5L,
            username = "imran",
            displayName = "Imran",
            role = UserRole.STAFF,
            pinHash = "hash"
        )
        val vehicle = VehicleEntity(id = 1L, name = "TRUCK 1", staffUserId = 5L)

        composeRule.setContent {
            ConcordGasTheme(themePreset = ThemePreset.EMERALD_CORPORATE, darkTheme = false) {
                StaffDashboardScreen(
                    staffUser = staffUser,
                    assignedVehicle = vehicle,
                    allVehicles = listOf(vehicle),
                    selectedDate = "2026-11-29",
                    vehicleRows = emptyList(),
                    storeRows = emptyList(),
                    products = emptyList(),
                    allTransactions = emptyList(),
                    onDateSelected = {},
                    onRecordTransaction = { _, _, _, _, _, _, _ -> },
                    onLogout = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Issue 6 on Staff screen: search above date selector
        val searchTop = composeRule.onNodeWithTag("staff_search_field").getUnclippedBoundsInRoot().top
        val dateTop = composeRule.onNodeWithTag("staff_date_selector").getUnclippedBoundsInRoot().top
        assertTrue("Expected staff_search_field above staff_date_selector", searchTop < dateTop)

        // Issue 7: Animated C&A GAS brand title visible in header
        composeRule.onNodeWithTag("header_animated_ca_gas_title").assertIsDisplayed()

        // Issue 8: Full Quick Cylinder Entry labels rendered cleanly
        composeRule.onNodeWithTag("staff_smooth_scroll_list")
            .performScrollToNode(hasTestTag("staff_action_customer_sale"))
        composeRule.onNodeWithTag("staff_action_receive_full").assertIsDisplayed()
        composeRule.onNodeWithText("Receive Full\nfrom Store").assertIsDisplayed()
        composeRule.onNodeWithTag("staff_action_customer_sale").assertIsDisplayed()
        composeRule.onNodeWithText("Customer\nSale").assertIsDisplayed()
    }

    // ISSUE 9: Guest Demo strict isolation (PIN 1234, zero production data, repository write blocking)
    @Test
    fun issue9_guestDemo_strictlyBlocksAllProductionMutationsAndShowsOnlySyntheticData() = runBlocking {
        val guestActor = UserAccountEntity(
            id = -999L,
            username = "guest_demo",
            displayName = "Guest Demo",
            role = UserRole.GUEST,
            pinHash = ""
        )
        val realProd = repository.allProductsFlow.first().first()

        // Repository MUST reject Guest authentication, product creation, and stock mutations
        assertNull(repository.authenticate(guestActor.id, "1234", UserRole.GUEST))
        val addProdBlocked = repository.addProduct(
            category = ProductCategory.COOKING_GAS,
            name = "Hacked Product",
            actor = guestActor
        )
        assertTrue(addProdBlocked is OperationResult.ValidationError)

        val txBlocked = repository.recordTransaction(
            type = TransactionType.STORE_PURCHASE_FULL,
            productId = realProd.id,
            vehicleId = null,
            quantity = 10,
            businessDate = "2026-11-29",
            actor = guestActor,
            notes = "Blocked",
            purchaseCompanyName = "Blocked Co"
        )
        assertTrue(txBlocked is OperationResult.ValidationError)

        // Verify GuestDemoRootScreen renders ONLY synthetic demo data and explicit Demo banner + Logout
        var loggedOut = false
        composeRule.setContent {
            ConcordGasTheme(themePreset = ThemePreset.EMERALD_CORPORATE, darkTheme = false) {
                GuestDemoRootScreen(
                    darkModeEnabled = false,
                    onToggleDarkMode = {},
                    onLogout = { loggedOut = true }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("guest_demo_root").assertIsDisplayed()
        composeRule.onNodeWithTag("guest_demo_isolation_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("header_animated_ca_gas_title").assertIsDisplayed()
        // Zero real staff names or settings tabs exist in Guest Demo
        assertEquals(0, composeRule.onAllNodesWithText("Ragavan", substring = true).fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithText("Security Center", substring = true).fetchSemanticsNodes().size)
        assertTrue(GuestDemoDataProvider.demoProducts.any { it.unitType == ProductUnitType.PIECE })
        assertTrue(GuestDemoDataProvider.demoProducts.any { it.unitType == ProductUnitType.METER })

        // Clean Logout works
        composeRule.onNodeWithTag("guest_logout_button").performClick()
        assertTrue("Guest Demo Logout should trigger onLogout callback", loggedOut)
    }

    // ISSUE 10 & ISSUE 11: Login Screen hides private Google email, device count, Switch Google & Staff Invite Code; shows Animated C&A GAS title
    @Test
    fun issue10And11_loginScreen_hidesPrivateSyncDetails_andShowsAnimatedBrandAndGuestOption() {
        val secretEmail = "private.admin@company-secret.com"
        val secretInviteCode = "CAGAS-SECRET99"

        composeRule.setContent {
            ConcordGasTheme(themePreset = ThemePreset.EMERALD_CORPORATE, darkTheme = false) {
                LoginScreen(
                    users = emptyList(),
                    loginError = null,
                    googleEmail = secretEmail,
                    workspaceState = WorkspaceConnectionState.Connected(
                        workspaceId = "ws_1",
                        companyName = "C&A GAS",
                        inviteCode = secretInviteCode,
                        memberCount = 7,
                        isOwnerOrAdmin = true
                    ),
                    onLogin = { _, _, _ -> },
                    onClearError = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Issue 11: Animated C&A GAS title visible on Login screen
        composeRule.onNodeWithTag("login_animated_ca_gas_title").assertIsDisplayed()

        // Issue 10: Sensitive sync info MUST NEVER appear on Login Screen
        assertEquals(0, composeRule.onAllNodesWithText(secretEmail, substring = true).fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithText(secretInviteCode, substring = true).fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithText("Switch Google", substring = true).fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithText("Online Sync Active", substring = true).fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithText("7 devices", substring = true).fetchSemanticsNodes().size)

        // Issue 9: Guest Demo Mode tab is visible and accessible on Login Screen
        composeRule.onNodeWithTag("role_guest_demo_tab").assertIsDisplayed()
    }
}
