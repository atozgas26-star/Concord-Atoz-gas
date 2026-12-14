package com.example

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.core.content.ContextCompat
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.ConcordDatabase
import com.example.data.local.OpeningStockEntity
import com.example.data.local.ProductEntity
import com.example.data.local.StockTransactionEntity
import com.example.data.local.VehicleEntity
import com.example.data.model.IndustrialGasAnalyticsEngine
import com.example.data.model.IndustrialProductGroup
import com.example.data.model.IndustrialSalesPeriod
import com.example.data.model.ProductCategory
import com.example.data.model.StaffFeaturePermission
import com.example.data.model.TransactionType
import com.example.data.model.UserRole
import com.example.data.remote.WorkspaceConnectionState
import com.example.ui.components.IndustrialGasSalesTrendsSection
import com.example.ui.components.LiveIndustrialGasInventorySection
import com.example.ui.theme.ConcordGasTheme
import kotlinx.coroutines.test.runTest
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class IndustrialGasAndLogoUpdateTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: ConcordDatabase

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, ConcordDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun seedIndustrialCatalog(): List<ProductEntity> = listOf(
        ProductEntity(id = 1L, category = ProductCategory.INDUSTRIAL_GAS, name = "Oxygen", sortOrder = 1),
        ProductEntity(id = 2L, category = ProductCategory.INDUSTRIAL_GAS, name = "Acetylene", sortOrder = 2),
        ProductEntity(id = 3L, category = ProductCategory.INDUSTRIAL_GAS, name = "Argon", sortOrder = 3),
        ProductEntity(id = 4L, category = ProductCategory.INDUSTRIAL_GAS, name = "Argon Mix", sortOrder = 4),
        ProductEntity(id = 5L, category = ProductCategory.INDUSTRIAL_GAS, name = "CO2 20 KG", sortOrder = 5),
        ProductEntity(id = 6L, category = ProductCategory.INDUSTRIAL_GAS, name = "CO2 30 KG", sortOrder = 6),
        ProductEntity(id = 7L, category = ProductCategory.INDUSTRIAL_GAS, name = "Nitrogen", sortOrder = 7),
        ProductEntity(id = 8L, category = ProductCategory.SMALL_48_CFT, name = "Oxygen 48 CFT Small", sortOrder = 1),
        ProductEntity(id = 9L, category = ProductCategory.SMALL_48_CFT, name = "Argon 48 CFT Small", sortOrder = 2),
        ProductEntity(id = 10L, category = ProductCategory.MCG_CUTTING_GAS, name = "MCG 22 KG", sortOrder = 1),
        ProductEntity(id = 11L, category = ProductCategory.MCG_CUTTING_GAS, name = "MCG 44 KG", sortOrder = 2),
        // Non-industrial product must NEVER leak into Live Industrial Gas Inventory or Trends
        ProductEntity(id = 99L, category = ProductCategory.COOKING_GAS, name = "LPG 22 KG", sortOrder = 1)
    )

    private fun seedVehicles(): List<VehicleEntity> = listOf(
        VehicleEntity(id = 101L, name = "Vehicle 1", staffUserId = 10L, isActive = true),
        VehicleEntity(id = 102L, name = "Vehicle 2", staffUserId = 11L, isActive = true)
    )

    @Test
    fun `part1 approved 3d logo and adaptive launcher icons resolve cleanly with no legacy logos`() {
        // Verify official transparent C&A GAS logo drawable resolves & decodes with transparent background
        val emblemDrawable = ContextCompat.getDrawable(context, R.drawable.ic_ca_gas_logo)
        assertNotNull("Official C&A GAS logo drawable must exist", emblemDrawable)

        val launcherFg = ContextCompat.getDrawable(context, R.drawable.ic_launcher_foreground)
        val launcherBg = ContextCompat.getDrawable(context, R.drawable.ic_launcher_background)
        assertNotNull("Adaptive launcher foreground must resolve", launcherFg)
        assertNotNull("Adaptive launcher background must resolve", launcherBg)

        val launcherIcon = ContextCompat.getDrawable(context, R.mipmap.ic_launcher)
        val launcherRound = ContextCompat.getDrawable(context, R.mipmap.ic_launcher_round)
        assertNotNull("Square mipmap launcher icon must resolve", launcherIcon)
        assertNotNull("Round mipmap launcher icon must resolve", launcherRound)

        val decodedEmblem = BitmapFactory.decodeResource(context.resources, R.drawable.ic_ca_gas_logo)
        assertNotNull("Official C&A GAS logo bitmap must decode cleanly", decodedEmblem)
        assertTrue("Official C&A GAS logo must be high-res", decodedEmblem.width >= 512 && decodedEmblem.height >= 512)
        assertEquals(
            "Official C&A GAS logo corner must be transparent",
            0,
            android.graphics.Color.alpha(decodedEmblem.getPixel(0, 0))
        )

        // Confirm official brand string is exact "C&A GAS"
        assertEquals("C&A GAS", context.getString(R.string.app_name))
        assertEquals("C&A GAS", context.getString(R.string.company_full_name))

        // Confirm ALL outdated legacy logos were removed from drawable resources
        val outdatedNames = listOf(
            "img_ca_gas_monogram_1796631840829",
            "img_ca_3d_emblem",
            "img_ca_gas_3d_logo_approved_1795953371752",
            "ic_ca_red_logo",
            "ic_concord_logo_v2",
            "img_concord_logo",
            "ic_concord_foreground_img",
            "ic_ca_gas_3d_official_1795866910149"
        )
        outdatedNames.forEach { legacy ->
            val resId = context.resources.getIdentifier(legacy, "drawable", context.packageName)
            assertEquals("Outdated drawable $legacy must be removed", 0, resId)
        }
    }

    @Test
    fun `part2 live industrial inventory tracks each gas separately across store vehicles and company with real time edit and delete sync`() = runTest {
        val products = seedIndustrialCatalog()
        val vehicles = seedVehicles()
        val anchorDate = "2026-05-15"

        val openings = listOf(
            // Oxygen: Store opens 40F/10E, Vehicle 1 opens 8F/2E, Vehicle 2 opens 4F/1E
            OpeningStockEntity(id = 1L, scope = "STORE", vehicleId = 0L, productId = 1L, openingFull = 40, openingEmpty = 10),
            OpeningStockEntity(id = 2L, scope = "VEHICLE", vehicleId = 101L, productId = 1L, openingFull = 8, openingEmpty = 2),
            OpeningStockEntity(id = 3L, scope = "VEHICLE", vehicleId = 102L, productId = 1L, openingFull = 4, openingEmpty = 1),
            // CO2 20 KG vs CO2 30 KG must stay strictly separated
            OpeningStockEntity(id = 4L, scope = "STORE", vehicleId = 0L, productId = 5L, openingFull = 15, openingEmpty = 3),
            OpeningStockEntity(id = 5L, scope = "STORE", vehicleId = 0L, productId = 6L, openingFull = 25, openingEmpty = 5),
            // MCG 22 KG vs MCG 44 KG strictly separated
            OpeningStockEntity(id = 6L, scope = "STORE", vehicleId = 0L, productId = 10L, openingFull = 12, openingEmpty = 0),
            OpeningStockEntity(id = 7L, scope = "STORE", vehicleId = 0L, productId = 11L, openingFull = 6, openingEmpty = 2)
        )

        val txs = mutableListOf(
            // Purchase 20 Full Oxygen to Store
            StockTransactionEntity(
                id = 10L, businessDate = anchorDate, timestamp = 1000L,
                type = TransactionType.STORE_PURCHASE_FULL, productId = 1L,
                staffId = 1L, staffName = "Admin", quantity = 20
            ),
            // Load 10 Full Oxygen from Store -> Vehicle 1
            StockTransactionEntity(
                id = 11L, businessDate = anchorDate, timestamp = 2000L,
                type = TransactionType.VEHICLE_FULL_RECEIVED, productId = 1L,
                vehicleId = 101L, vehicleName = "Vehicle 1",
                staffId = 10L, staffName = "Driver 1", quantity = 10
            ),
            // Vehicle 1 sells 6 Full Oxygen to Customer
            StockTransactionEntity(
                id = 12L, businessDate = anchorDate, timestamp = 3000L,
                type = TransactionType.VEHICLE_CUSTOMER_SALE, productId = 1L,
                vehicleId = 101L, vehicleName = "Vehicle 1",
                staffId = 10L, staffName = "Driver 1", quantity = 6
            ),
            // Customer returns 5 Empty Oxygen to Vehicle 1
            StockTransactionEntity(
                id = 13L, businessDate = anchorDate, timestamp = 4000L,
                type = TransactionType.VEHICLE_EMPTY_FROM_CUSTOMER, productId = 1L,
                vehicleId = 101L, vehicleName = "Vehicle 1",
                staffId = 10L, staffName = "Driver 1", quantity = 5
            ),
            // Direct store sale of 3 Full CO2 20 KG (must NOT touch CO2 30 KG)
            StockTransactionEntity(
                id = 14L, businessDate = anchorDate, timestamp = 5000L,
                type = TransactionType.STORE_FULL_DISPATCH_DIRECT, productId = 5L,
                staffId = 1L, staffName = "Admin", quantity = 3
            ),
            // Duplicate record of tx id=12 — engine MUST deduplicate so zero double counting occurs
            StockTransactionEntity(
                id = 12L, businessDate = anchorDate, timestamp = 3000L,
                type = TransactionType.VEHICLE_CUSTOMER_SALE, productId = 1L,
                vehicleId = 101L, vehicleName = "Vehicle 1",
                staffId = 10L, staffName = "Driver 1", quantity = 6
            )
        )

        val snapshot = IndustrialGasAnalyticsEngine.computeSnapshot(
            anchorDateIso = anchorDate,
            selectedPeriod = IndustrialSalesPeriod.DAILY,
            products = products,
            vehicles = vehicles,
            openings = openings,
            transactions = txs,
            userRole = UserRole.ADMIN
        )

        // All 11 industrial products present; LPG 22 KG excluded
        assertEquals(11, snapshot.inventoryItems.size)
        assertFalse(snapshot.inventoryItems.any { it.product.id == 99L })

        // Verify Oxygen math:
        // Store: Open 40F+10E=50, Purchase +20F, Transfer to V1 -10F -> Store Full=50, Empty=10, Closing=60
        // V1: Open 8F+2E=10, Recv +10F, Sold -6F, Cust Empty +5E -> V1 Full=12, Empty=7, Closing=19
        // V2: Open 4F+1E=5 -> V2 Full=4, Empty=1, Closing=5
        // Company Total: Open=65, Purchased=20, Full=66, Empty=18, Sold=6, Returned=5, Closing=84
        val oxygen = snapshot.inventoryItems.first { it.product.name == "Oxygen" }
        assertEquals(50, oxygen.storeOpeningStock)
        assertEquals(20, oxygen.storePurchasedQty)
        assertEquals(50, oxygen.storeFullAvailable)
        assertEquals(10, oxygen.storeEmptyAvailable)
        assertEquals(60, oxygen.storeClosingStock)

        val v1 = oxygen.vehicleBreakdown.first { it.vehicleId == 101L }
        assertEquals(10, v1.openingTotal)
        assertEquals(12, v1.fullAvailable)
        assertEquals(7, v1.emptyAvailable)
        assertEquals(6, v1.soldDeliveredQty)
        assertEquals(5, v1.returnedQty)
        assertEquals(19, v1.closingStock)

        val v2 = oxygen.vehicleBreakdown.first { it.vehicleId == 102L }
        assertEquals(4, v2.fullAvailable)
        assertEquals(1, v2.emptyAvailable)
        assertEquals(5, v2.closingStock)

        assertEquals(65, oxygen.companyOpeningStock)
        assertEquals(20, oxygen.companyPurchasedQty)
        assertEquals(66, oxygen.companyFullAvailable)
        assertEquals(18, oxygen.companyEmptyAvailable)
        assertEquals(6, oxygen.companySoldDeliveredQty)
        assertEquals(5, oxygen.companyReturnedQty)
        assertEquals(84, oxygen.companyClosingStock)

        // Verify CO2 20 KG vs CO2 30 KG remain strictly separate
        val co220 = snapshot.inventoryItems.first { it.product.name == "CO2 20 KG" }
        val co230 = snapshot.inventoryItems.first { it.product.name == "CO2 30 KG" }
        assertEquals(12, co220.storeFullAvailable)
        assertEquals(3, co220.companySoldDeliveredQty)
        assertEquals(25, co230.storeFullAvailable)
        assertEquals(0, co230.companySoldDeliveredQty)

        // Verify MCG 22 KG vs MCG 44 KG & 48 CFT Small product groups
        assertEquals(IndustrialProductGroup.SMALL_48_CFT, snapshot.inventoryItems.first { it.product.id == 8L }.group)
        assertEquals(IndustrialProductGroup.MCG_CUTTING, snapshot.inventoryItems.first { it.product.id == 10L }.group)
        assertEquals(12, snapshot.inventoryItems.first { it.product.name == "MCG 22 KG" }.storeFullAvailable)
        assertEquals(6, snapshot.inventoryItems.first { it.product.name == "MCG 44 KG" }.storeFullAvailable)

        // Verify real-time recalculation after EDITING sale (6 -> 9) and DELETING purchase
        val updatedTxs = txs
            .filterNot { it.id == 10L } // delete purchase of 20
            .distinctBy { it.id }
            .map { if (it.id == 12L) it.copy(quantity = 9) else it }

        val updatedSnapshot = IndustrialGasAnalyticsEngine.computeSnapshot(
            anchorDateIso = anchorDate,
            selectedPeriod = IndustrialSalesPeriod.DAILY,
            products = products,
            vehicles = vehicles,
            openings = openings,
            transactions = updatedTxs,
            userRole = UserRole.ADMIN
        )
        val updatedOxygen = updatedSnapshot.inventoryItems.first { it.product.name == "Oxygen" }
        assertEquals(0, updatedOxygen.companyPurchasedQty)
        assertEquals(30, updatedOxygen.storeFullAvailable) // 40 - 10
        assertEquals(9, updatedOxygen.companySoldDeliveredQty)
        assertEquals(9, updatedOxygen.vehicleBreakdown.first { it.vehicleId == 101L }.fullAvailable) // 8 + 10 - 9
        assertEquals(43, updatedOxygen.companyFullAvailable) // 30 + 9 + 4
    }

    @Test
    fun `part3 industrial sales trends computes today yesterday week month growth best lowest and all chart periods`() {
        val products = seedIndustrialCatalog()
        val vehicles = seedVehicles()
        val anchorDate = "2026-05-15"

        val txs = listOf(
            // Today (2026-05-15): Oxygen 12, Argon 4 => Today = 16
            StockTransactionEntity(
                id = 1L, businessDate = "2026-05-15", timestamp = 10_000L,
                type = TransactionType.VEHICLE_CUSTOMER_SALE, productId = 1L,
                vehicleId = 101L, staffId = 10L, staffName = "Driver 1", quantity = 12
            ),
            StockTransactionEntity(
                id = 2L, businessDate = "2026-05-15", timestamp = 11_000L,
                type = TransactionType.STORE_FULL_DISPATCH_DIRECT, productId = 3L,
                staffId = 1L, staffName = "Admin", quantity = 4
            ),
            // Yesterday (2026-05-14): Oxygen 8 => Yesterday = 8 (Daily Growth: (16-8)/8 = +100.0%)
            StockTransactionEntity(
                id = 3L, businessDate = "2026-05-14", timestamp = 9_000L,
                type = TransactionType.VEHICLE_CUSTOMER_SALE, productId = 1L,
                vehicleId = 101L, staffId = 10L, staffName = "Driver 1", quantity = 8
            ),
            // Earlier this week (2026-05-11): Acetylene 6 => This Week = 16 + 8 + 6 = 30
            StockTransactionEntity(
                id = 4L, businessDate = "2026-05-11", timestamp = 8_000L,
                type = TransactionType.VEHICLE_NEW_CUSTOMER_SALE, productId = 2L,
                vehicleId = 102L, staffId = 11L, staffName = "Driver 2", quantity = 6
            ),
            // Previous month (2026-04-20): MCG 22 KG 10 => Prev Month = 10
            StockTransactionEntity(
                id = 5L, businessDate = "2026-04-20", timestamp = 7_000L,
                type = TransactionType.VEHICLE_CUSTOMER_SALE, productId = 10L,
                vehicleId = 101L, staffId = 10L, staffName = "Driver 1", quantity = 10
            ),
            // LPG sale on today — must be EXCLUDED from Industrial Gas Sales Trends
            StockTransactionEntity(
                id = 6L, businessDate = "2026-05-15", timestamp = 12_000L,
                type = TransactionType.VEHICLE_CUSTOMER_SALE, productId = 99L,
                vehicleId = 101L, staffId = 10L, staffName = "Driver 1", quantity = 50
            )
        )

        val dailySnap = IndustrialGasAnalyticsEngine.computeSnapshot(
            anchorDateIso = anchorDate,
            selectedPeriod = IndustrialSalesPeriod.DAILY,
            products = products,
            vehicles = vehicles,
            openings = emptyList(),
            transactions = txs,
            userRole = UserRole.ADMIN
        )
        val daily = dailySnap.salesTrends!!
        assertEquals(16, daily.todaySales)
        assertEquals(8, daily.yesterdaySales)
        assertEquals(30, daily.thisWeekSales)
        assertEquals(30, daily.thisMonthSales)
        assertEquals(40, daily.allTimeTotalQuantitySold)
        assertEquals(100.0, daily.salesGrowthPercent, 0.01)
        assertEquals(7, daily.chartPoints.size)
        assertEquals("Oxygen", daily.bestSellingProduct?.productName)
        assertEquals(20, daily.bestSellingProduct?.quantitySold)
        assertNotNull(daily.lowestSellingProduct)
        assertEquals(0, daily.lowestSellingProduct?.quantitySold)

        // Weekly, Monthly, Yearly chart bucket counts & monthly growth ((30-10)/10 = +200.0%)
        val weekly = IndustrialGasAnalyticsEngine.computeSnapshot(
            anchorDateIso = anchorDate,
            selectedPeriod = IndustrialSalesPeriod.WEEKLY,
            products = products,
            vehicles = vehicles,
            openings = emptyList(),
            transactions = txs,
            userRole = UserRole.ADMIN
        ).salesTrends!!
        assertEquals(8, weekly.chartPoints.size)

        val monthly = IndustrialGasAnalyticsEngine.computeSnapshot(
            anchorDateIso = anchorDate,
            selectedPeriod = IndustrialSalesPeriod.MONTHLY,
            products = products,
            vehicles = vehicles,
            openings = emptyList(),
            transactions = txs,
            userRole = UserRole.ADMIN
        ).salesTrends!!
        assertEquals(6, monthly.chartPoints.size)
        assertEquals(200.0, monthly.salesGrowthPercent, 0.01)

        val yearly = IndustrialGasAnalyticsEngine.computeSnapshot(
            anchorDateIso = anchorDate,
            selectedPeriod = IndustrialSalesPeriod.YEARLY,
            products = products,
            vehicles = vehicles,
            openings = emptyList(),
            transactions = txs,
            userRole = UserRole.ADMIN
        ).salesTrends!!
        assertEquals(4, yearly.chartPoints.size)
        assertEquals(40, yearly.periodTotalSales)

        // Empty DB state produces honest zeros with no dummy values
        val emptyTrends = IndustrialGasAnalyticsEngine.computeSnapshot(
            anchorDateIso = anchorDate,
            selectedPeriod = IndustrialSalesPeriod.DAILY,
            products = products,
            vehicles = vehicles,
            openings = emptyList(),
            transactions = emptyList(),
            userRole = UserRole.ADMIN
        ).salesTrends!!
        assertEquals(0, emptyTrends.todaySales)
        assertEquals(0, emptyTrends.periodTotalSales)
        assertEquals(0.0, emptyTrends.salesGrowthPercent, 0.01)
        assertNull(emptyTrends.bestSellingProduct)
        assertNull(emptyTrends.lowestSellingProduct)
    }

    @Test
    fun `part6 strict rbac enforces admin full access owner view only and staff scoped visibility`() {
        val products = seedIndustrialCatalog()
        val vehicles = seedVehicles()
        val openings = listOf(
            OpeningStockEntity(id = 1L, scope = "STORE", vehicleId = 0L, productId = 1L, openingFull = 50, openingEmpty = 5),
            OpeningStockEntity(id = 2L, scope = "VEHICLE", vehicleId = 101L, productId = 1L, openingFull = 9, openingEmpty = 1),
            OpeningStockEntity(id = 3L, scope = "VEHICLE", vehicleId = 102L, productId = 1L, openingFull = 7, openingEmpty = 2)
        )

        // Admin: full access, writable
        val adminSnap = IndustrialGasAnalyticsEngine.computeSnapshot(
            anchorDateIso = "2026-05-15",
            selectedPeriod = IndustrialSalesPeriod.DAILY,
            products = products,
            vehicles = vehicles,
            openings = openings,
            transactions = emptyList(),
            userRole = UserRole.ADMIN
        )
        assertTrue(adminSnap.canViewCompanyInventory)
        assertTrue(adminSnap.canViewSalesTrends)
        assertFalse(adminSnap.isReadOnly)
        assertNotNull(adminSnap.salesTrends)

        // Owner: full view-only access
        val ownerSnap = IndustrialGasAnalyticsEngine.computeSnapshot(
            anchorDateIso = "2026-05-15",
            selectedPeriod = IndustrialSalesPeriod.DAILY,
            products = products,
            vehicles = vehicles,
            openings = openings,
            transactions = emptyList(),
            userRole = UserRole.OWNER_VIEW
        )
        assertTrue(ownerSnap.canViewCompanyInventory)
        assertTrue(ownerSnap.canViewSalesTrends)
        assertTrue(ownerSnap.isReadOnly)
        assertNotNull(ownerSnap.salesTrends)

        // Staff WITHOUT permissions: zero inventory, zero trends
        val staffNoPerm = IndustrialGasAnalyticsEngine.computeSnapshot(
            anchorDateIso = "2026-05-15",
            selectedPeriod = IndustrialSalesPeriod.DAILY,
            products = products,
            vehicles = vehicles,
            openings = openings,
            transactions = emptyList(),
            userRole = UserRole.STAFF,
            assignedVehicleId = 101L,
            staffPermissions = emptySet()
        )
        assertFalse(staffNoPerm.canViewCompanyInventory)
        assertFalse(staffNoPerm.canViewSalesTrends)
        assertTrue(staffNoPerm.inventoryItems.isEmpty())
        assertNull(staffNoPerm.salesTrends)

        // Staff WITH MY_VEHICLE_STOCK: sees ONLY assigned Vehicle 101, NEVER store stock or Vehicle 102 or company sales trends
        val staffScoped = IndustrialGasAnalyticsEngine.computeSnapshot(
            anchorDateIso = "2026-05-15",
            selectedPeriod = IndustrialSalesPeriod.DAILY,
            products = products,
            vehicles = vehicles,
            openings = openings,
            transactions = emptyList(),
            userRole = UserRole.STAFF,
            assignedVehicleId = 101L,
            staffPermissions = setOf(StaffFeaturePermission.MY_VEHICLE_STOCK)
        )
        assertFalse(staffScoped.canViewCompanyInventory)
        assertFalse(staffScoped.canViewSalesTrends)
        assertNull(staffScoped.salesTrends)
        val oxygen = staffScoped.inventoryItems.first { it.product.id == 1L }
        assertEquals(0, oxygen.storeFullAvailable) // Store hidden from staff
        assertEquals(1, oxygen.vehicleBreakdown.size)
        assertEquals(101L, oxygen.vehicleBreakdown.first().vehicleId)
        assertEquals(9, oxygen.companyFullAvailable) // Only own assigned vehicle
    }

    @Test
    fun `compose ui renders live industrial gas inventory section with location filters and expandable cards`() {
        val products = seedIndustrialCatalog()
        val vehicles = seedVehicles()
        val openings = listOf(
            OpeningStockEntity(id = 1L, scope = "STORE", vehicleId = 0L, productId = 1L, openingFull = 30, openingEmpty = 5),
            OpeningStockEntity(id = 2L, scope = "VEHICLE", vehicleId = 101L, productId = 1L, openingFull = 8, openingEmpty = 2)
        )
        val txs = listOf(
            StockTransactionEntity(
                id = 1L, businessDate = "2026-05-15", timestamp = 1_715_760_000_000L,
                type = TransactionType.VEHICLE_CUSTOMER_SALE, productId = 1L,
                vehicleId = 101L, vehicleName = "Vehicle 1", staffId = 10L, staffName = "Driver 1", quantity = 5
            )
        )
        val ownerSnap = IndustrialGasAnalyticsEngine.computeSnapshot(
            anchorDateIso = "2026-05-15",
            selectedPeriod = IndustrialSalesPeriod.DAILY,
            products = products,
            vehicles = vehicles,
            openings = openings,
            transactions = txs,
            userRole = UserRole.OWNER_VIEW
        )

        composeTestRule.setContent {
            ConcordGasTheme {
                androidx.compose.foundation.layout.Column(
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
                    LiveIndustrialGasInventorySection(
                        snapshot = ownerSnap,
                        vehicles = vehicles,
                        workspaceState = WorkspaceConnectionState.Connected(
                            workspaceId = "ws-1",
                            companyName = "C&A GAS",
                            inviteCode = "CAGAS1",
                            memberCount = 5,
                            isOwnerOrAdmin = true
                        )
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("live_industrial_gas_inventory_section").assertIsDisplayed()
        composeTestRule.onNodeWithText("LIVE INDUSTRIAL GAS INVENTORY").assertIsDisplayed()
        composeTestRule.onNodeWithTag("industrial_loc_company").assertIsDisplayed()
        composeTestRule.onNodeWithTag("industrial_loc_store").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("industrial_product_card_1").performScrollTo().performClick()
        composeTestRule.waitForIdle()
    }

    @Test
    fun `compose ui renders interactive industrial gas sales trends section with period and chart switches`() {
        val products = seedIndustrialCatalog()
        val vehicles = seedVehicles()
        val txs = listOf(
            StockTransactionEntity(
                id = 1L, businessDate = "2026-05-15", timestamp = 1_715_760_000_000L,
                type = TransactionType.VEHICLE_CUSTOMER_SALE, productId = 1L,
                vehicleId = 101L, vehicleName = "Vehicle 1", staffId = 10L, staffName = "Driver 1", quantity = 5
            )
        )
        var selectedPeriod = IndustrialSalesPeriod.DAILY
        val ownerSnap = IndustrialGasAnalyticsEngine.computeSnapshot(
            anchorDateIso = "2026-05-15",
            selectedPeriod = selectedPeriod,
            products = products,
            vehicles = vehicles,
            openings = emptyList(),
            transactions = txs,
            userRole = UserRole.OWNER_VIEW
        )

        composeTestRule.setContent {
            ConcordGasTheme {
                androidx.compose.foundation.layout.Column(
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
                    IndustrialGasSalesTrendsSection(
                        snapshot = ownerSnap,
                        selectedPeriod = selectedPeriod,
                        onPeriodSelected = { selectedPeriod = it },
                        workspaceState = WorkspaceConnectionState.Error("Offline cache")
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("industrial_gas_sales_trends_section").assertIsDisplayed()
        composeTestRule.onNodeWithText("INDUSTRIAL GAS SALES TRENDS").assertIsDisplayed()
        composeTestRule.onNodeWithTag("industrial_sales_period_MONTHLY").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals(IndustrialSalesPeriod.MONTHLY, selectedPeriod)

        composeTestRule.onNodeWithTag("industrial_chart_type_line").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("industrial_sales_chart_card").assertExists()
    }
}
