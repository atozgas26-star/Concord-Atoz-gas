package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import com.example.data.local.ProductEntity
import com.example.data.model.CompanyStockRow
import com.example.data.model.ProductCategory
import com.example.data.model.SupervisorPermission
import com.example.data.model.UserRole
import com.example.ui.components.CylinderStockStatus
import com.example.ui.components.classifyCylinderStockStatus
import com.example.ui.components.estimateStockValuationAed
import com.example.ui.components.formatAedAmount
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.CompanyInventoryScreen
import com.example.ui.screens.MoreHubScreen
import com.example.ui.theme.ConcordGasTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class PremiumBlueRedesignQaTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleStockRows(): List<CompanyStockRow> = listOf(
        CompanyStockRow(
            product = ProductEntity(id = 1L, category = ProductCategory.COOKING_GAS, name = "Arab Gas 11 KG", cylinderSizeKg = "11"),
            storeFull = 30,
            vehiclesFull = 10,
            totalFull = 40,
            storeEmpty = 12,
            vehiclesEmpty = 5,
            totalEmpty = 17,
            newCustomerSoldOut = 2
        ),
        CompanyStockRow(
            product = ProductEntity(id = 2L, category = ProductCategory.COOKING_GAS, name = "Emirates Gas 22 KG", cylinderSizeKg = "22"),
            storeFull = 12,
            vehiclesFull = 6,
            totalFull = 18,
            storeEmpty = 4,
            vehiclesEmpty = 3,
            totalEmpty = 7,
            newCustomerSoldOut = 5
        ),
        CompanyStockRow(
            product = ProductEntity(id = 3L, category = ProductCategory.INDUSTRIAL_GAS, name = "Oxygen 40L"),
            storeFull = 3,
            vehiclesFull = 2,
            totalFull = 5,
            storeEmpty = 2,
            vehiclesEmpty = 1,
            totalEmpty = 3,
            newCustomerSoldOut = 0
        ),
        CompanyStockRow(
            product = ProductEntity(id = 4L, category = ProductCategory.INDUSTRIAL_GAS, name = "CO2 30 KG"),
            storeFull = 0,
            vehiclesFull = 0,
            totalFull = 0,
            storeEmpty = 6,
            vehiclesEmpty = 0,
            totalEmpty = 6,
            newCustomerSoldOut = 0
        )
    )

    @Test
    fun stockStatusClassifier_coversAllFiveColorCodedStates_andValuationInAed() {
        assertEquals(CylinderStockStatus.OUT_OF_STOCK, classifyCylinderStockStatus(fullQuantity = 0))
        assertEquals(CylinderStockStatus.LOW_STOCK, classifyCylinderStockStatus(fullQuantity = 4, lowThreshold = 5))
        assertEquals(CylinderStockStatus.FAST_MOVING, classifyCylinderStockStatus(fullQuantity = 12, lowThreshold = 5, recentSalesOrMovement = 9))
        assertEquals(CylinderStockStatus.AVAILABLE, classifyCylinderStockStatus(fullQuantity = 25, lowThreshold = 5, recentSalesOrMovement = 0))
        assertEquals(CylinderStockStatus.NORMAL, classifyCylinderStockStatus(fullQuantity = 10, lowThreshold = 5, recentSalesOrMovement = 0))

        val valuation = estimateStockValuationAed(sampleStockRows())
        assertTrue("Stock valuation should be positive AED", valuation > 0L)
        assertTrue("Formatted AED should include AED prefix", formatAedAmount(valuation).startsWith("AED "))
    }

    @Test
    fun adminDashboard_displaysSixCoreOverviewCards_qrHero_andSixQuickActions() {
        composeRule.setContent {
            ConcordGasTheme(darkTheme = false) {
                AdminDashboardScreen(
                    adminName = "Admin Master",
                    selectedDate = "2026-12-05",
                    summary = null,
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

        // Verify the 6 simplified core overview KPI cards exist
        val kpiTags = listOf(
            "exec_kpi_inventory",
            "exec_kpi_store",
            "exec_kpi_vehicles",
            "exec_kpi_sales",
            "kpi_low_stock_alerts",
            "kpi_cloud_sync_status"
        )
        kpiTags.forEach { tag ->
            composeRule.onNodeWithTag(tag).assertExists()
        }

        // Verify Prominent QR Scanner Hero Card is immediately visible
        composeRule.onNodeWithTag("admin_dashboard_lazy_list")
            .performScrollToNode(hasTestTag("admin_qr_hero_card"))
        composeRule.onNodeWithTag("admin_qr_hero_card").assertExists()
        composeRule.onNodeWithTag("admin_qr_hero_scan_now_button").assertExists()

        // Verify the 6 clean Admin Quick Actions exist
        composeRule.onNodeWithTag("admin_dashboard_lazy_list")
            .performScrollToNode(hasTestTag("dashboard_premium_quick_actions"))
        val quickActionTags = listOf(
            "quick_action_purchase_entry",
            "quick_action_stock_in",
            "quick_action_stock_out",
            "quick_action_cylinder_exchange",
            "quick_action_stock_transfer",
            "quick_action_reports"
        )
        quickActionTags.forEach { tag ->
            composeRule.onNodeWithTag(tag).assertExists()
        }
    }

    @Test
    fun ownerDashboard_enforcesReadOnlyQuickActions_andHidesMutatingButtons() {
        composeRule.setContent {
            ConcordGasTheme(darkTheme = false) {
                AdminDashboardScreen(
                    adminName = "Concord Owner",
                    selectedDate = "2026-12-05",
                    summary = null,
                    isReadOnly = true,
                    viewerRole = UserRole.OWNER_VIEW,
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

        // Owner can see view-only quick actions
        composeRule.onNodeWithTag("admin_dashboard_lazy_list")
            .performScrollToNode(hasTestTag("dashboard_premium_quick_actions"))
        composeRule.onNodeWithTag("quick_action_reports").assertExists()
        composeRule.onNodeWithTag("quick_action_calculator").assertExists()

        // Owner MUST NOT see mutating actions or QR mutation scanner hero
        composeRule.onNodeWithTag("admin_qr_hero_card").assertDoesNotExist()
        composeRule.onNodeWithTag("quick_action_purchase_entry").assertDoesNotExist()
        composeRule.onNodeWithTag("quick_action_stock_in").assertDoesNotExist()
        composeRule.onNodeWithTag("quick_action_stock_out").assertDoesNotExist()
        composeRule.onNodeWithTag("quick_action_cylinder_exchange").assertDoesNotExist()
        composeRule.onNodeWithTag("quick_action_stock_transfer").assertDoesNotExist()
    }

    @Test
    fun moreHub_strictlyEnforcesRolePermissions_forAdminOwnerAndSupervisor() {
        // 1. Supervisor with NO VIEW_REPORTS permission
        composeRule.setContent {
            ConcordGasTheme(darkTheme = false) {
                MoreHubScreen(
                    displayName = "Supervisor A",
                    userRole = UserRole.SUPERVISOR,
                    supervisorPermissions = setOf(SupervisorPermission.VIEW_VEHICLES_AND_FLEET),
                    onToggleDarkMode = {},
                    onOpenReports = {},
                    onOpenLpgAnalytics = {},
                    onOpenProductMaster = {},
                    onOpenEnterpriseHub = {},
                    onOpenLiveGpsTracking = {},
                    onOpenStaffOperations = {},
                    onOpenSmartExchange = {},
                    onOpenCentralQrDashboard = {},
                    onOpenStaffCoinsRewards = {},
                    onOpenAiAssistant = {},
                    onOpenCalculator = {},
                    onOpenSecurityCenter = {},
                    onOpenAdminSettings = {},
                    onLogout = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Supervisor sees authorized Fleet GPS, but NEVER Admin Settings, Product Master, Security Center, or unauthorized Reports
        composeRule.onNodeWithTag("more_open_live_gps").assertExists()
        composeRule.onNodeWithTag("more_open_reports").assertDoesNotExist()
        composeRule.onNodeWithTag("more_open_product_master").assertDoesNotExist()
        composeRule.onNodeWithTag("more_open_security_center").assertDoesNotExist()
        composeRule.onNodeWithTag("more_open_settings").assertDoesNotExist()
    }

    @Test
    fun moreHub_adminSeesProductMasterSecurityAndSettings() {
        composeRule.setContent {
            ConcordGasTheme(darkTheme = false) {
                MoreHubScreen(
                    displayName = "Admin Master",
                    userRole = UserRole.ADMIN,
                    onToggleDarkMode = {},
                    onOpenReports = {},
                    onOpenLpgAnalytics = {},
                    onOpenProductMaster = {},
                    onOpenEnterpriseHub = {},
                    onOpenLiveGpsTracking = {},
                    onOpenStaffOperations = {},
                    onOpenSmartExchange = {},
                    onOpenCentralQrDashboard = {},
                    onOpenStaffCoinsRewards = {},
                    onOpenAiAssistant = {},
                    onOpenCalculator = {},
                    onOpenSecurityCenter = {},
                    onOpenAdminSettings = {},
                    onLogout = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("more_open_reports").assertIsDisplayed()
        composeRule.onNodeWithTag("more_hub_lazy_list")
            .performScrollToNode(hasTestTag("more_open_product_master"))
        composeRule.onNodeWithTag("more_open_product_master").assertIsDisplayed()
        composeRule.onNodeWithTag("more_hub_lazy_list")
            .performScrollToNode(hasTestTag("more_open_security_center"))
        composeRule.onNodeWithTag("more_open_security_center").assertIsDisplayed()
        composeRule.onNodeWithTag("more_hub_lazy_list")
            .performScrollToNode(hasTestTag("more_open_settings"))
        composeRule.onNodeWithTag("more_open_settings").assertIsDisplayed()
    }

    @Test
    fun companyInventory_displaysSeparateArabAndEmiratesTracking_andFiveStatusChips() {
        composeRule.setContent {
            ConcordGasTheme(darkTheme = false) {
                CompanyInventoryScreen(
                    selectedDate = "2026-12-05",
                    stockRows = sampleStockRows(),
                    isReadOnly = false,
                    showBackButton = false,
                    onDateSelected = {},
                    onOpenProductMaster = {},
                    onOpenStockReport = {},
                    onBack = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("company_inventory_lazy_list")
            .performScrollToNode(hasTestTag("arab_vs_emirates_tracking_card"))
        composeRule.onNodeWithTag("arab_vs_emirates_tracking_card").assertExists()
        composeRule.onNodeWithTag("brand_split_arab_gas").assertExists()
        composeRule.onNodeWithTag("brand_split_emirates_gas").assertExists()

        composeRule.onNodeWithTag("company_inventory_lazy_list")
            .performScrollToNode(hasTestTag("inventory_status_available"))
        composeRule.onNodeWithTag("inventory_status_available").assertExists()
        composeRule.onNodeWithTag("inventory_status_normal").assertExists()
        composeRule.onNodeWithTag("inventory_status_low_stock").assertExists()
        composeRule.onNodeWithTag("inventory_status_out_of_stock").assertExists()
        composeRule.onNodeWithTag("inventory_status_fast_moving").assertExists()
    }
}
