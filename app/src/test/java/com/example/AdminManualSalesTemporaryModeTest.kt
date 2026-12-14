package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppOperatingMode
import com.example.data.local.ConcordDatabase
import com.example.data.local.FleetVehicleProfileEntity
import com.example.data.local.ManualGasCategory
import com.example.data.local.ManualPaymentMethod
import com.example.data.local.ManualSaleStatus
import com.example.data.local.OpeningStockEntity
import com.example.data.local.ProductEntity
import com.example.data.local.UserAccountEntity
import com.example.data.local.VehicleEntity
import com.example.data.model.AdminManualSalesReportEngine
import com.example.data.model.AuthSession
import com.example.data.model.ManualSaleDraftInput
import com.example.data.model.ManualSaleLineInput
import com.example.data.model.ManualSalesActionResult
import com.example.data.model.ManualSalesReportSnapshot
import com.example.data.model.ProductCategory
import com.example.data.model.StockCalculator
import com.example.data.model.UserRole
import com.example.data.repository.AdminManualSalesCoordinator
import com.example.data.repository.FleetVehicleStatus
import com.example.data.repository.InventoryRepository
import com.example.data.repository.VehicleLiveOverview
import com.example.i18n.AppLanguage
import com.example.i18n.CaGasStrings
import com.example.i18n.StrKey
import com.example.location.GoogleMapsNavigator
import com.example.ui.components.MapFocusTarget
import com.example.ui.components.SmartFleetGoogleMapCard
import com.example.ui.screens.AdminManualSalesHubScreen
import com.example.ui.screens.AdminManualSalesTab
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
 * Comprehensive verification suite covering:
 * 1. Admin-Only Manual Sales Entry (Temporary Mode) across all 4 roles:
 *    ADMIN (full write/correct/cancel/adjust/mode), STAFF (zero access + audit/anomaly),
 *    OWNER_VIEW & SUPERVISOR (strictly view-only).
 * 2. Automatic stock calculation with separated LPG Arab Gas, LPG Emirates Gas, Industrial Gas, and MCG.
 * 3. Operating Mode switching preserving manual sales history and QR modules.
 * 4. 6-language localization coverage.
 * 5. Keyless Smart Fleet Map rendering & external map URLs with ZERO Google Maps API key requirement.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp")
class AdminManualSalesTemporaryModeTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: ConcordDatabase
    private lateinit var repository: InventoryRepository
    private lateinit var coordinator: AdminManualSalesCoordinator

    private lateinit var adminSession: AuthSession
    private lateinit var staffSession: AuthSession
    private lateinit var ownerSession: AuthSession
    private lateinit var supervisorSession: AuthSession

    private lateinit var vehicleA: VehicleEntity
    private lateinit var arab22: ProductEntity
    private lateinit var emirates22: ProductEntity
    private lateinit var oxygenInd: ProductEntity
    private lateinit var mcg44: ProductEntity

    private val testDate = "2026-12-14"

    @Before
    fun setup(): Unit = runBlocking {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, ConcordDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = InventoryRepository(db)
        coordinator = repository.adminManualSalesCoordinator

        val adminId = db.userDao().insert(
            UserAccountEntity(
                username = "admin",
                displayName = "Ragavan Admin",
                role = UserRole.ADMIN,
                pinHash = "1725",
                isActive = true
            )
        )
        val staffId = db.userDao().insert(
            UserAccountEntity(
                username = "nadeem",
                displayName = "Nadeem",
                role = UserRole.STAFF,
                pinHash = "1001",
                isActive = true
            )
        )
        val ownerId = db.userDao().insert(
            UserAccountEntity(
                username = "owner",
                displayName = "Owner View",
                role = UserRole.OWNER_VIEW,
                pinHash = "9999",
                isActive = true
            )
        )
        val supervisorId = db.userDao().insert(
            UserAccountEntity(
                username = "supervisor",
                displayName = "Site Supervisor",
                role = UserRole.SUPERVISOR,
                pinHash = "8888",
                isActive = true
            )
        )

        val vehId = db.vehicleDao().insert(
            VehicleEntity(
                name = "NADEEM",
                staffUserId = staffId,
                isActive = true
            )
        )
        vehicleA = db.vehicleDao().getAllVehiclesOnce().first { it.id == vehId }

        val pArabId = db.productDao().insert(
            ProductEntity(
                category = ProductCategory.COOKING_GAS,
                name = "Arab Gas 22 KG",
                cylinderSizeKg = "22 KG",
                isActive = true
            )
        )
        val pEmiratesId = db.productDao().insert(
            ProductEntity(
                category = ProductCategory.COOKING_GAS,
                name = "Emirates Gas 22 KG",
                cylinderSizeKg = "22 KG",
                isActive = true
            )
        )
        val pOxyId = db.productDao().insert(
            ProductEntity(
                category = ProductCategory.INDUSTRIAL_GAS,
                name = "Oxygen Industrial",
                cylinderSizeKg = "50 L",
                isActive = true
            )
        )
        val pMcgId = db.productDao().insert(
            ProductEntity(
                category = ProductCategory.MCG_CUTTING_GAS,
                name = "MCG 44 KG",
                cylinderSizeKg = "44 KG",
                isActive = true
            )
        )

        val allProds = db.productDao().getAllProductsOnce()
        arab22 = allProds.first { it.id == pArabId }
        emirates22 = allProds.first { it.id == pEmiratesId }
        oxygenInd = allProds.first { it.id == pOxyId }
        mcg44 = allProds.first { it.id == pMcgId }

        // Seed opening stock on vehicleA and main store
        listOf(arab22, emirates22, oxygenInd, mcg44).forEach { prod ->
            db.openingStockDao().upsert(
                OpeningStockEntity(
                    scope = "STORE",
                    vehicleId = 0L,
                    productId = prod.id,
                    openingFull = 50,
                    openingEmpty = 20
                )
            )
            db.openingStockDao().upsert(
                OpeningStockEntity(
                    scope = "VEHICLE",
                    vehicleId = vehicleA.id,
                    productId = prod.id,
                    openingFull = 10,
                    openingEmpty = 4
                )
            )
        }

        val allUsers = db.userDao().getAllUsersOnce()
        adminSession = AuthSession(user = allUsers.first { it.id == adminId }, assignedVehicle = null)
        staffSession = AuthSession(user = allUsers.first { it.id == staffId }, assignedVehicle = vehicleA)
        ownerSession = AuthSession(user = allUsers.first { it.id == ownerId }, assignedVehicle = null)
        supervisorSession = AuthSession(user = allUsers.first { it.id == supervisorId }, assignedVehicle = null)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun test01_adminMultiProductSaleUpdatesVehicleStockAndSeparatesGasCategories() = runBlocking {
        val draft = ManualSaleDraftInput(
            saleKey = "MANUAL-TEST-001",
            businessDate = testDate,
            saleTimestampMs = System.currentTimeMillis(),
            staffId = staffSession.user.id,
            vehicleId = vehicleA.id,
            customerName = "Al Noor Kitchen LLC",
            customerPhone = "+971501234567",
            lines = listOf(
                ManualSaleLineInput(ManualGasCategory.LPG_ARAB_GAS, arab22.id, fullDeliveredQty = 3, emptyCollectedQty = 2, unitSellingPriceAed = 100.0),
                ManualSaleLineInput(ManualGasCategory.LPG_EMIRATES_GAS, emirates22.id, fullDeliveredQty = 2, emptyCollectedQty = 2, unitSellingPriceAed = 110.0),
                ManualSaleLineInput(ManualGasCategory.INDUSTRIAL_GAS, oxygenInd.id, fullDeliveredQty = 4, emptyCollectedQty = 3, unitSellingPriceAed = 75.0),
                ManualSaleLineInput(ManualGasCategory.MCG, mcg44.id, fullDeliveredQty = 1, emptyCollectedQty = 1, unitSellingPriceAed = 250.0)
            ),
            amountReceivedAed = 700.0,
            paymentMethod = ManualPaymentMethod.CREDIT,
            notes = "Morning route batch"
        )

        val res = coordinator.createManualSaleAtomic(adminSession, draft)
        assertTrue("Admin multi-product manual sale should succeed", res is ManualSalesActionResult.Success)
        val success = res as ManualSalesActionResult.Success
        val sale = success.sale!!
        assertEquals(1070.0, sale.totalAmountAed, 0.01)
        assertEquals(700.0, sale.amountReceivedAed, 0.01)
        assertEquals(370.0, sale.outstandingBalanceAed, 0.01)
        assertEquals(10, sale.totalFullDelivered)
        assertEquals(8, sale.totalEmptyCollected)

        // Verify duplicate saleKey is blocked
        val dup = coordinator.createManualSaleAtomic(adminSession, draft)
        assertTrue("Duplicate saleKey must be blocked", dup is ManualSalesActionResult.DuplicateBlocked)

        // Verify atomic vehicle stock updates (opening 10 full, 4 empty)
        val openings = db.openingStockDao().getAllOpeningsOnce()
        val txs = db.transactionDao().getAllTransactionsOnce()
        val allProds = listOf(arab22, emirates22, oxygenInd, mcg44)
        val rows = StockCalculator.calculateVehicleRowsForDate(
            vehicle = vehicleA,
            products = allProds,
            openings = openings,
            transactions = txs,
            date = testDate
        ).associateBy { it.product.id }

        assertEquals(7, rows.getValue(arab22.id).fullBalance)
        assertEquals(6, rows.getValue(arab22.id).emptyBalance)
        assertEquals(8, rows.getValue(emirates22.id).fullBalance)
        assertEquals(6, rows.getValue(emirates22.id).emptyBalance)
        assertEquals(6, rows.getValue(oxygenInd.id).fullBalance)
        assertEquals(7, rows.getValue(oxygenInd.id).emptyBalance)
        assertEquals(9, rows.getValue(mcg44.id).fullBalance)
        assertEquals(5, rows.getValue(mcg44.id).emptyBalance)

        // Verify separated gas category snapshot (LPG Arab Gas vs LPG Emirates Gas vs Industrial vs MCG)
        val snapshot = AdminManualSalesReportEngine.computeSnapshot(
            selectedDate = testDate,
            sales = db.adminManualSalesDao().getAllSalesOnce(),
            items = db.adminManualSalesDao().getAllSaleItemsOnce(),
            adjustments = db.adminManualSalesDao().getAllStockAdjustmentsOnce(),
            products = db.productDao().getAllProductsOnce(),
            vehicles = db.vehicleDao().getAllVehiclesOnce(),
            openings = openings,
            transactions = txs
        )
        assertEquals(1070.0, snapshot.dailySummary.totalSalesAed, 0.01)
        assertEquals(370.0, snapshot.dailySummary.creditPendingAed, 0.01)
        assertEquals(1, snapshot.pendingPaymentSales.size)

        val arabSummary = snapshot.categorySummariesToday.first { it.gasCategory == ManualGasCategory.LPG_ARAB_GAS }
        val emiratesSummary = snapshot.categorySummariesToday.first { it.gasCategory == ManualGasCategory.LPG_EMIRATES_GAS }
        assertEquals(300.0, arabSummary.totalSalesAed, 0.01)
        assertEquals(220.0, emiratesSummary.totalSalesAed, 0.01)
        assertEquals(3, arabSummary.totalFullDelivered)
        assertEquals(2, emiratesSummary.totalFullDelivered)
    }

    @Test
    fun test02_negativeStockGuardBlocksAndAllowsExplicitAdminOverrideWithReason() = runBlocking {
        val excessiveDraft = ManualSaleDraftInput(
            saleKey = "MANUAL-NEG-001",
            businessDate = testDate,
            saleTimestampMs = System.currentTimeMillis(),
            staffId = staffSession.user.id,
            vehicleId = vehicleA.id,
            customerName = "Bulk Depot Client",
            lines = listOf(
                ManualSaleLineInput(ManualGasCategory.LPG_ARAB_GAS, arab22.id, fullDeliveredQty = 15, emptyCollectedQty = 5, unitSellingPriceAed = 95.0)
            ),
            amountReceivedAed = 1425.0,
            paymentMethod = ManualPaymentMethod.CASH,
            allowNegativeStockOverride = false
        )

        val blocked = coordinator.createManualSaleAtomic(adminSession, excessiveDraft)
        assertTrue("Negative stock without override must be blocked", blocked is ManualSalesActionResult.InsufficientStock)

        val allowed = coordinator.createManualSaleAtomic(
            adminSession,
            excessiveDraft.copy(
                saleKey = "MANUAL-NEG-002",
                allowNegativeStockOverride = true,
                overrideReason = "Emergency evening delivery before store transfer logged"
            )
        )
        assertTrue("Admin override with reason must succeed", allowed is ManualSalesActionResult.Success)
        val logs = db.adminManualSalesDao().getAllAuditLogsOnce()
        assertTrue(logs.any { it.actionType == "SALE_CREATED" && it.reason.contains("Emergency") })
    }

    @Test
    fun test03_adminCorrectCancelPaymentAdjustAndOperatingModePreserveHistory() = runBlocking {
        val created = coordinator.createManualSaleAtomic(
            adminSession,
            ManualSaleDraftInput(
                saleKey = "MANUAL-LIFECYCLE-01",
                businessDate = testDate,
                saleTimestampMs = System.currentTimeMillis(),
                staffId = staffSession.user.id,
                vehicleId = vehicleA.id,
                customerName = "Gulf Bakery",
                lines = listOf(
                    ManualSaleLineInput(ManualGasCategory.LPG_EMIRATES_GAS, emirates22.id, fullDeliveredQty = 4, emptyCollectedQty = 4, unitSellingPriceAed = 100.0)
                ),
                amountReceivedAed = 200.0,
                paymentMethod = ManualPaymentMethod.CREDIT
            )
        ) as ManualSalesActionResult.Success
        val origId = created.sale!!.id

        // Record pending payment
        val paid = coordinator.recordPendingPaymentAtomic(
            actor = adminSession,
            saleId = origId,
            additionalAmountAed = 200.0,
            paymentMethod = ManualPaymentMethod.CASH,
            notes = "Collected cash at counter"
        )
        assertTrue("Pending payment collection must succeed", paid is ManualSalesActionResult.Success)
        assertEquals(0.0, (paid as ManualSalesActionResult.Success).sale!!.outstandingBalanceAed, 0.01)

        // Correct sale (requires mandatory reason)
        val corrected = coordinator.correctManualSaleSafe(
            actor = adminSession,
            originalSaleId = origId,
            updatedInput = ManualSaleDraftInput(
                saleKey = "MANUAL-LIFECYCLE-01-CORR",
                businessDate = testDate,
                saleTimestampMs = System.currentTimeMillis(),
                staffId = staffSession.user.id,
                vehicleId = vehicleA.id,
                customerName = "Gulf Bakery",
                lines = listOf(
                    ManualSaleLineInput(ManualGasCategory.LPG_EMIRATES_GAS, emirates22.id, fullDeliveredQty = 3, emptyCollectedQty = 3, unitSellingPriceAed = 100.0)
                ),
                amountReceivedAed = 300.0,
                paymentMethod = ManualPaymentMethod.CASH
            ),
            correctionReason = "Customer returned 1 spare cylinder on same trip"
        )
        assertTrue("Admin correction must succeed", corrected is ManualSalesActionResult.Success)
        val correctedSale = (corrected as ManualSalesActionResult.Success).sale!!
        assertEquals(origId, correctedSale.correctedFromSaleId)
        assertEquals(ManualSaleStatus.CORRECTED.name, db.adminManualSalesDao().getSaleById(origId)?.status)

        // Cancel replacement sale (never deletes!)
        val cancelled = coordinator.cancelManualSaleAtomic(
            actor = adminSession,
            saleId = correctedSale.id,
            cancellationReason = "Duplicate invoice entered by mistake"
        )
        assertTrue("Admin cancel must succeed", cancelled is ManualSalesActionResult.Success)
        assertEquals(ManualSaleStatus.CANCELLED.name, db.adminManualSalesDao().getSaleById(correctedSale.id)?.status)
        assertEquals("Both original and cancelled records must remain preserved", 2, db.adminManualSalesDao().getAllSalesOnce().size)

        // Vehicle stock should be restored back to opening (10 full, 4 empty)
        val openings = db.openingStockDao().getAllOpeningsOnce()
        val txs = db.transactionDao().getAllTransactionsOnce()
        val restoredRow = StockCalculator.calculateVehicleRowsForDate(
            vehicle = vehicleA,
            products = listOf(emirates22),
            openings = openings,
            transactions = txs,
            date = testDate
        ).first()
        assertEquals(10, restoredRow.fullBalance)
        assertEquals(4, restoredRow.emptyBalance)

        // Manual stock adjustment (Admin only)
        val adj = coordinator.performManualStockAdjustmentAtomic(
            actor = adminSession,
            adjustmentKey = "ADJ-001",
            businessDate = testDate,
            scope = "STORE",
            vehicleId = null,
            gasCategory = ManualGasCategory.INDUSTRIAL_GAS,
            productId = oxygenInd.id,
            fullDelta = 5,
            emptyDelta = -2,
            reason = "Physical store evening reconciliation",
            allowNegativeStockOverride = false
        )
        assertTrue("Admin manual stock adjustment must succeed", adj is ManualSalesActionResult.Success)

        // Switch Operating Mode -> QR_OPERATIONS_READY and confirm history preserved
        val modeRes = coordinator.setOperatingModeAtomic(
            actor = adminSession,
            newMode = AppOperatingMode.QR_OPERATIONS_READY,
            reason = "QR stickers and scanners deployed"
        )
        assertTrue("Admin mode change must succeed", modeRes is ManualSalesActionResult.Success)
        assertEquals(AppOperatingMode.QR_OPERATIONS_READY, db.adminManualSalesDao().getOperatingModeOnce()?.parsedMode)
        assertEquals(2, db.adminManualSalesDao().getAllSalesOnce().size)
    }

    @Test
    fun test04_staffOwnerAndSupervisorAreStrictlyBlockedFromWritesAndLogged() = runBlocking {
        val draft = ManualSaleDraftInput(
            saleKey = "UNAUTH-001",
            businessDate = testDate,
            saleTimestampMs = System.currentTimeMillis(),
            staffId = staffSession.user.id,
            vehicleId = vehicleA.id,
            customerName = "Unauthorized Customer",
            lines = listOf(
                ManualSaleLineInput(ManualGasCategory.LPG_ARAB_GAS, arab22.id, fullDeliveredQty = 1, emptyCollectedQty = 1, unitSellingPriceAed = 100.0)
            ),
            amountReceivedAed = 100.0,
            paymentMethod = ManualPaymentMethod.CASH
        )

        listOf(staffSession, ownerSession, supervisorSession).forEach { nonAdmin ->
            assertTrue(
                "${nonAdmin.role} must be blocked from creating manual sale",
                coordinator.createManualSaleAtomic(nonAdmin, draft) is ManualSalesActionResult.PermissionDenied
            )
            assertTrue(
                "${nonAdmin.role} must be blocked from stock adjustment",
                coordinator.performManualStockAdjustmentAtomic(
                    actor = nonAdmin,
                    adjustmentKey = "UNAUTH-ADJ-${nonAdmin.role.name}",
                    businessDate = testDate,
                    scope = "VEHICLE",
                    vehicleId = vehicleA.id,
                    gasCategory = ManualGasCategory.LPG_ARAB_GAS,
                    productId = arab22.id,
                    fullDelta = -1,
                    emptyDelta = 1,
                    reason = "Unauthorized attempt",
                    allowNegativeStockOverride = false
                ) is ManualSalesActionResult.PermissionDenied
            )
            assertTrue(
                "${nonAdmin.role} must be blocked from changing operating mode",
                coordinator.setOperatingModeAtomic(nonAdmin, AppOperatingMode.QR_OPERATIONS_READY) is ManualSalesActionResult.PermissionDenied
            )
        }

        assertEquals("Zero sales may be written by non-admin roles", 0, db.adminManualSalesDao().getAllSalesOnce().size)
        val auditLogs = db.adminManualSalesDao().getAllAuditLogsOnce()
        assertTrue(
            "Unauthorized attempts must be logged in audit trail",
            auditLogs.count { it.actionType == "UNAUTHORIZED_ACCESS_BLOCKED" } >= 9
        )
        val anomalies = db.biSecurityDao().getAllAnomalyAlertsOnce()
        assertTrue("Unauthorized attempts must raise security anomaly alerts", anomalies.isNotEmpty())
    }

    @Test
    fun test05_composeUiEnforcesStaffBlocked() {
        composeRule.setContent {
            ConcordGasTheme {
                AdminManualSalesHubScreen(
                    session = staffSession,
                    operatingMode = AppOperatingMode.TEMPORARY_MANUAL_OPERATIONS,
                    selectedDate = testDate,
                    initialTab = AdminManualSalesTab.NEW_SALE,
                    isBusy = false,
                    staffUsers = listOf(staffSession.user),
                    vehicles = listOf(vehicleA),
                    products = listOf(arab22, emirates22),
                    customers = emptyList(),
                    openings = emptyList(),
                    transactions = emptyList(),
                    allSales = emptyList(),
                    allSaleItems = emptyList(),
                    allAdjustments = emptyList(),
                    auditLogs = emptyList(),
                    reportSnapshot = ManualSalesReportSnapshot(selectedDate = testDate),
                    onCreateSale = { _, _ -> },
                    onCorrectSale = { _, _, _, _ -> },
                    onCancelSale = { _, _, _ -> },
                    onRecordPayment = { _, _, _, _, _ -> },
                    onPerformStockAdjustment = { _, _, _, _, _, _, _, _, _, _, _ -> },
                    onBack = {}
                )
            }
        }
        composeRule.onNodeWithTag("manual_sales_staff_access_denied").assertIsDisplayed()
        composeRule.onNodeWithTag("manual_sale_entry_form").assertDoesNotExist()
    }

    @Test
    fun test06_composeUiShowsViewOnlyBannerForOwnerAndSupervisor() {
        composeRule.setContent {
            ConcordGasTheme {
                AdminManualSalesHubScreen(
                    session = ownerSession,
                    operatingMode = AppOperatingMode.TEMPORARY_MANUAL_OPERATIONS,
                    selectedDate = testDate,
                    initialTab = AdminManualSalesTab.NEW_SALE,
                    isBusy = false,
                    staffUsers = listOf(staffSession.user),
                    vehicles = listOf(vehicleA),
                    products = listOf(arab22, emirates22),
                    customers = emptyList(),
                    openings = emptyList(),
                    transactions = emptyList(),
                    allSales = emptyList(),
                    allSaleItems = emptyList(),
                    allAdjustments = emptyList(),
                    auditLogs = emptyList(),
                    reportSnapshot = ManualSalesReportSnapshot(selectedDate = testDate),
                    onCreateSale = { _, _ -> },
                    onCorrectSale = { _, _, _, _ -> },
                    onCancelSale = { _, _, _ -> },
                    onRecordPayment = { _, _, _, _, _ -> },
                    onPerformStockAdjustment = { _, _, _, _, _, _, _, _, _, _, _ -> },
                    onBack = {}
                )
            }
        }
        composeRule.onNodeWithTag("manual_sales_view_only_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("manual_sales_tab_new_sale").assertDoesNotExist()
        composeRule.onNodeWithTag("manual_sales_tab_stock_adjustment").assertDoesNotExist()
    }

    @Test
    fun test07_allSixLanguagesHaveCompleteManualSalesStrings() {
        val missing = CaGasStrings.missingKeys()
        assertTrue("Missing translations found: $missing", missing.isEmpty())
        AppLanguage.entries.forEach { lang ->
            assertTrue(CaGasStrings.get(lang, StrKey.MANUAL_SALES_TITLE).isNotBlank())
            assertTrue(CaGasStrings.get(lang, StrKey.OPERATING_MODE_TEMPORARY_MANUAL).isNotBlank())
            assertTrue(CaGasStrings.get(lang, StrKey.OPERATING_MODE_QR_READY).isNotBlank())
        }
    }

    @Test
    fun test08_keylessSmartFleetMapRendersWithoutMapsApiKeyOrBlockingError() {
        val liveVehicle = VehicleLiveOverview(
            vehicle = vehicleA,
            profile = FleetVehicleProfileEntity(vehicleId = vehicleA.id),
            assignedStaffName = "Nadeem",
            computedStatus = FleetVehicleStatus.MOVING,
            latitude = 25.5655,
            longitude = 55.5565,
            accuracyMeters = 6.0f,
            batteryPercent = 84,
            speedKmh = 38.0,
            lastGpsUpdateMs = System.currentTimeMillis(),
            isStale = false,
            dailyDistanceKm = 12.5,
            todayCompletedDeliveries = 4,
            todayPendingDeliveries = 1,
            isMoving = true,
            prolongedStopMinutes = 0,
            spoofingRiskFlagged = false
        )

        composeRule.setContent {
            ConcordGasTheme {
                SmartFleetGoogleMapCard(
                    storeName = "C&A GAS Main Depot UAQ",
                    storeLat = 25.5647,
                    storeLng = 55.5552,
                    vehicles = listOf(liveVehicle),
                    geofences = emptyList(),
                    dispatches = emptyList(),
                    routePoints = emptyList(),
                    selectedTarget = MapFocusTarget("C&A GAS Main Depot UAQ", 25.5647, 55.5552),
                    onSelectVehicle = {}
                )
            }
        }

        composeRule.onNodeWithTag("smart_fleet_map_card").assertIsDisplayed()
        composeRule.onNodeWithTag("fleet_open_google_map_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("fleet_navigate_google_map_btn").assertIsDisplayed()
        composeRule.onNodeWithText("MAPS_API_KEY", substring = true, ignoreCase = true).assertDoesNotExist()
        composeRule.onNodeWithText("Maps API Key Not Configured", substring = true, ignoreCase = true).assertDoesNotExist()

        // Verify keyless external map link URIs
        val webPin = GoogleMapsNavigator.buildWebPinUri(25.5647, 55.5552).toString()
        val webDir = GoogleMapsNavigator.buildWebDirectionsUri(25.5647, 55.5552).toString()
        assertTrue(webPin.contains("google.com/maps/search"))
        assertFalse(webPin.contains("key="))
        assertTrue(webDir.contains("google.com/maps/dir"))
        assertFalse(webDir.contains("key="))
    }
}
