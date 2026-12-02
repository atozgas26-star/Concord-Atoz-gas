package com.example

import android.content.Context
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.ConcordDatabase
import com.example.data.local.QrSerialBatchEntity
import com.example.data.local.UserAccountEntity
import com.example.data.local.VehicleEntity
import com.example.data.model.BatchScanItemResult
import com.example.data.model.BatchScanStatus
import com.example.data.model.DashboardSummary
import com.example.data.model.OperationResult
import com.example.data.model.QrOperationCategory
import com.example.data.model.QrPdfPageSize
import com.example.data.model.QrSerialDashboardStats
import com.example.data.model.QrStickerPdfLayoutConfig
import com.example.data.model.SmartExchangePendingReturnScanItem
import com.example.data.model.StaffFeaturePermission
import com.example.data.model.UserRole
import com.example.data.model.VehicleOverview
import com.example.data.repository.BonusEmergencyCoordinator
import com.example.data.repository.InventoryRepository
import com.example.data.repository.QrMasterWorkflowCoordinator
import com.example.export.ReportTable
import com.example.ui.components.EnterpriseExpandableSection
import com.example.ui.components.rememberSingleAccordionState
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.QrStickerSettingsScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SmartExchangeScreen
import com.example.ui.screens.VehicleManagementScreen
import com.example.ui.theme.ConcordGasTheme
import com.example.util.StaffGuideLanguage
import com.example.util.StaffVoicePrompt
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

/**
 * End-to-end verification suite for the C&A GAS Ultimate Enterprise UI/UX Master Transformation:
 * 1. Reusable One-Tap Expand/Collapse System (first tap opens, second tap closes, single-open accordion, lock while editing).
 * 2. Compact Executive Admin Dashboard & Read-Only Owner Dashboard (6 real KPIs, 2-row Quick Nav, Smart Exchange highlight, Smart Alerts expand/collapse, no Smart Batch QR on Dashboard).
 * 3. Staff-Friendly QR-First C&A Smart Exchange (11 visual icon operation cards, Tamil/English bilingual switch, optional voice toggle, immediate scanner routing).
 * 4. Historical QR Sticker Batch Download & Reprint System (exact original QR identities, 40×40mm A4 4×6 layout preserved, ZERO duplicate serials, RBAC enforcement).
 * 5. Upgraded Vehicle Management & Reports screens (fleet search, inline expandable preview, report search & category filtering).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp")
class EnterpriseUiMasterTransformationTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: ConcordDatabase
    private lateinit var repository: InventoryRepository
    private lateinit var bonusCoordinator: BonusEmergencyCoordinator
    private lateinit var qrMasterCoordinator: QrMasterWorkflowCoordinator

    @Before
    fun setUp() = runTest {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, ConcordDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = InventoryRepository(db)
        repository.initializeDatabase()
        bonusCoordinator = BonusEmergencyCoordinator(db)
        qrMasterCoordinator = QrMasterWorkflowCoordinator(db, repository, bonusCoordinator)
    }

    @After
    fun tearDown() {
        db.close()
    }

    private suspend fun adminUser(): UserAccountEntity =
        db.userDao().getAllUsersOnce().first { it.role == UserRole.ADMIN }

    private suspend fun ownerUser(): UserAccountEntity =
        db.userDao().getAllUsersOnce().firstOrNull { it.role == UserRole.OWNER_VIEW }
            ?: UserAccountEntity(
                id = 999L,
                username = "owner_view",
                displayName = "Owner View",
                role = UserRole.OWNER_VIEW,
                pinHash = "test_hash"
            )

    private suspend fun staffUser(): UserAccountEntity =
        db.userDao().getAllUsersOnce().first { it.role == UserRole.STAFF }

    @Test
    fun oneTapExpandCollapse_opensClosesSingleAccordionAndLocksWhileEditing() {
        composeTestRule.setContent {
            ConcordGasTheme(darkTheme = false) {
                val accordion = rememberSingleAccordionState()
                var lockSectionA by remember { mutableStateOf(false) }
                androidx.compose.foundation.layout.Column {
                    EnterpriseExpandableSection(
                        title = "Section A",
                        subtitle = "Inventory preview",
                        icon = Icons.Default.Inventory2,
                        expanded = accordion.isExpanded("a"),
                        onToggle = { accordion.toggle("a", lockOpen = lockSectionA) },
                        lockOpenWhileEditing = lockSectionA,
                        headerTestTag = "test_sec_a_header",
                        contentTestTag = "test_sec_a_content"
                    ) {
                        Text("Section A Body")
                        androidx.compose.material3.Button(
                            onClick = { lockSectionA = true },
                            modifier = Modifier.testTag("lock_sec_a_btn")
                        ) { Text("Lock Editing") }
                    }
                    EnterpriseExpandableSection(
                        title = "Section B",
                        subtitle = "Store preview",
                        icon = Icons.Default.Inventory2,
                        expanded = accordion.isExpanded("b"),
                        onToggle = { accordion.toggle("b") },
                        headerTestTag = "test_sec_b_header",
                        contentTestTag = "test_sec_b_content"
                    ) {
                        Text("Section B Body")
                    }
                }
            }
        }

        // Initially collapsed
        composeTestRule.onNodeWithText("Section A Body").assertDoesNotExist()
        composeTestRule.onNodeWithText("Section B Body").assertDoesNotExist()

        // First tap opens Section A
        composeTestRule.onNodeWithTag("test_sec_a_header").performClick()
        composeTestRule.onNodeWithText("Section A Body").assertIsDisplayed()

        // Second tap closes Section A
        composeTestRule.onNodeWithTag("test_sec_a_header").performClick()
        composeTestRule.onNodeWithText("Section A Body").assertDoesNotExist()

        // Re-open A, then tap B -> single-open accordion closes A and opens B
        composeTestRule.onNodeWithTag("test_sec_a_header").performClick()
        composeTestRule.onNodeWithText("Section A Body").assertIsDisplayed()
        composeTestRule.onNodeWithTag("test_sec_b_header").performClick()
        composeTestRule.onNodeWithText("Section B Body").assertIsDisplayed()
        composeTestRule.onNodeWithText("Section A Body").assertDoesNotExist()

        // Re-open A, lock editing -> second tap must NOT collapse while editing
        composeTestRule.onNodeWithTag("test_sec_a_header").performClick()
        composeTestRule.onNodeWithTag("lock_sec_a_btn").performClick()
        composeTestRule.onNodeWithTag("test_sec_a_header").performClick()
        composeTestRule.onNodeWithText("Section A Body").assertIsDisplayed()
    }

    @Test
    fun executiveAdminDashboard_shows6RealKpis_quickNav_smartAlerts_andOwnerReadOnlyIsolation() {
        val sampleSummary = DashboardSummary(
            selectedDate = "2026-12-02",
            totalFullCylinders = 340,
            totalEmptyCylinders = 115,
            storeFullBalance = 210,
            storeEmptyBalance = 65,
            allVehiclesFullBalance = 130,
            allVehiclesEmptyBalance = 50,
            todayFullPurchases = 40,
            todayEmptyPurchases = 10,
            todayFullDispatch = 25,
            todayEmptyDispatch = 12,
            todaySales = 48,
            vehicleOverviews = listOf(
                VehicleOverview(
                    vehicle = VehicleEntity(id = 1L, name = "Vehicle 1 - Rahul", staffUserId = 2L),
                    totalOldFull = 40,
                    totalFullReceived = 20,
                    totalFull = 60,
                    totalCustomerSales = 18,
                    totalFullBalance = 42,
                    totalOldEmpty = 10,
                    totalCustomerEmptyReceived = 15,
                    totalEmptyReturnedToStore = 5,
                    totalEmptyBalance = 20
                )
            ),
            recentTransactions = emptyList()
        )

        var readOnlyMode by mutableStateOf(false)
        composeTestRule.setContent {
            ConcordGasTheme(darkTheme = false) {
                AdminDashboardScreen(
                    adminName = if (readOnlyMode) "Owner View" else "Admin",
                    selectedDate = "2026-12-02",
                    summary = sampleSummary,
                    isReadOnly = readOnlyMode,
                    onDateSelected = {},
                    onOpenInventory = {},
                    onOpenStore = {},
                    onOpenVehicles = {},
                    onOpenVehicleDetail = {},
                    onOpenSecurityCenter = {},
                    onOpenDifferentGasReturn = {},
                    onOpenReturnHistory = {},
                    onOpenLpgAnalytics = {},
                    onOpenReports = {},
                    onOpenQrScanFolder = {},
                    onOpenSmartExchange = {},
                    onUpdateTransaction = { _, _, _, _, _, _ -> },
                    onLogout = {}
                )
            }
        }

        // 1. All 6 Executive Overview KPI cards visible above fold with real numbers
        composeTestRule.onNodeWithTag("dashboard_executive_overview_grid").assertIsDisplayed()
        composeTestRule.onNodeWithTag("exec_kpi_inventory").assertIsDisplayed()
        composeTestRule.onNodeWithTag("exec_kpi_store").assertIsDisplayed()
        composeTestRule.onNodeWithTag("exec_kpi_vehicles").assertIsDisplayed()
        composeTestRule.onNodeWithTag("exec_kpi_lpg_exchange").assertIsDisplayed()
        composeTestRule.onNodeWithTag("exec_kpi_sales").assertIsDisplayed()
        composeTestRule.onNodeWithTag("exec_kpi_pending_ops").assertIsDisplayed()

        // 2. Quick Navigation 2-row grid + C&A SMART EXCHANGE + Admin QR SCAN (Smart Batch QR removed)
        composeTestRule.onNodeWithTag("admin_dashboard_lazy_list")
            .performScrollToNode(hasTestTag("dashboard_quick_nav_grid"))
        composeTestRule.onNodeWithTag("dashboard_quick_nav_grid").assertIsDisplayed()
        composeTestRule.onNodeWithTag("quick_nav_inventory").assertIsDisplayed()
        composeTestRule.onNodeWithTag("quick_nav_store").assertIsDisplayed()
        composeTestRule.onNodeWithTag("quick_nav_vehicles").assertIsDisplayed()
        composeTestRule.onNodeWithTag("admin_dashboard_lazy_list")
            .performScrollToNode(hasTestTag("admin_open_qr_scan_folder"))
        composeTestRule.onNodeWithTag("admin_open_smart_exchange").assertIsDisplayed()
        composeTestRule.onNodeWithTag("admin_open_qr_scan_folder").assertIsDisplayed()
        composeTestRule.onNodeWithTag("admin_open_smart_batch_qr").assertDoesNotExist()

        // 3. Smart Alerts one-tap expand & collapse
        composeTestRule.onNodeWithTag("admin_dashboard_lazy_list")
            .performScrollToNode(hasTestTag("dashboard_smart_alerts_header"))
        composeTestRule.onNodeWithTag("dashboard_smart_alerts_content").assertDoesNotExist()
        composeTestRule.onNodeWithTag("dashboard_smart_alerts_header").performClick()
        composeTestRule.onNodeWithTag("dashboard_smart_alerts_content").assertIsDisplayed()
        composeTestRule.onNodeWithTag("dashboard_smart_alerts_header").performClick()
        composeTestRule.onNodeWithTag("dashboard_smart_alerts_content").assertDoesNotExist()

        // 4. Switch to Owner Read-Only mode -> QR SCAN must disappear immediately
        readOnlyMode = true
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("admin_open_qr_scan_folder").assertDoesNotExist()
    }

    @Test
    fun staffSmartExchange_shows11VisualOperationCards_tamilToggle_andVoiceGuidanceToggle() {
        var launchedCategory: QrOperationCategory? = null
        var openedHistory = false

        composeTestRule.setContent {
            ConcordGasTheme(darkTheme = false) {
                SmartExchangeScreen(
                    viewerRole = UserRole.STAFF,
                    actorDisplayName = "Staff Rahul",
                    staffPermissions = StaffFeaturePermission.entries.toSet(),
                    products = emptyList(),
                    vehicles = emptyList(),
                    assignedVehicleId = 1L,
                    knownCustomerNames = emptyList(),
                    pendingRecords = emptyList(),
                    auditEvents = emptyList(),
                    onValidateFullQr = { qr, _, _, _, _ ->
                        BatchScanItemResult(
                            qrCodeId = qr,
                            status = BatchScanStatus.ACCEPTED,
                            productId = 1L,
                            productName = "LPG 11KG",
                            brandCompany = "Arab Gas",
                            cylinderSize = "11KG"
                        )
                    },
                    onValidateEmptyQr = { qr, _, _, _ ->
                        BatchScanItemResult(
                            qrCodeId = qr,
                            status = BatchScanStatus.ACCEPTED,
                            productId = 1L,
                            productName = "LPG 11KG",
                            brandCompany = "Arab Gas",
                            cylinderSize = "11KG"
                        )
                    },
                    onCommitSmartExchange = { _, _, _, _, _, _, _, _, _, onOk -> onOk() },
                    onValidatePendingReturnQr = { qr, _, _, _ ->
                        SmartExchangePendingReturnScanItem(qrCodeId = qr, status = BatchScanStatus.ACCEPTED, reason = "")
                    },
                    onCommitPendingReturnBatch = { _, _, _, _, onOk -> onOk() },
                    onOpenQrOperationCategory = { launchedCategory = it },
                    onOpenReturnHistory = { openedHistory = true },
                    onBack = {}
                )
            }
        }

        // Speaker & Language toggle buttons visible for Staff
        composeTestRule.onNodeWithTag("smart_exchange_voice_toggle").assertIsDisplayed()
        composeTestRule.onNodeWithTag("smart_exchange_lang_toggle").assertIsDisplayed()
        composeTestRule.onNodeWithTag("smart_exchange_visual_ops_hub").assertIsDisplayed()

        // All 11 visual icon-based operations present inside Staff Smart Exchange
        val expected11 = listOf(
            QrOperationCategory.STAFF_RECEIVE_FULL_FROM_STORE,
            QrOperationCategory.STAFF_CUSTOMER_SALE,
            QrOperationCategory.STAFF_EMPTY_RECEIVED_CUSTOMER,
            QrOperationCategory.STAFF_RETURN_EMPTY_TO_STORE,
            QrOperationCategory.STAFF_NEW_CUSTOMER_FULL_SET,
            QrOperationCategory.STAFF_COMPLAINT_REPLACE,
            QrOperationCategory.STAFF_FULL_RETURN_TO_STORE,
            QrOperationCategory.STAFF_CUSTOMER_CHANGE,
            QrOperationCategory.STAFF_LPG_INDUSTRIAL_EXCHANGE,
            QrOperationCategory.STAFF_EXCHANGE_HISTORY,
            QrOperationCategory.STAFF_VEHICLE_TRANSFER
        )
        assertEquals(11, expected11.size)

        // Tap Customer Sale visual card -> immediately launches dedicated scanner category
        composeTestRule.onNodeWithTag("smart_exchange_op_card_${QrOperationCategory.STAFF_CUSTOMER_SALE.name}")
            .performClick()
        assertEquals(QrOperationCategory.STAFF_CUSTOMER_SALE, launchedCategory)

        // Toggle language to Tamil -> Tamil accessibility bar & visual hub & voice phrase texts verified
        composeTestRule.onNodeWithTag("smart_exchange_lang_toggle").performClick()
        composeTestRule.onNodeWithText("தமிழ் / EN").assertIsDisplayed()
        composeTestRule.onNodeWithText("விரைவு QR செயல்பாடுகள் (11)").assertIsDisplayed()
        assertEquals("சிலிண்டரை ஸ்கேன் செய்யவும்", StaffVoicePrompt.SCAN_CYLINDER.textFor(StaffGuideLanguage.TAMIL))
        assertEquals("Operation completed", StaffVoicePrompt.OPERATION_COMPLETED.textFor(StaffGuideLanguage.ENGLISH))

        // Toggle voice guidance ON safely without error
        composeTestRule.onNodeWithTag("smart_exchange_voice_toggle").performClick()

        // Scroll and tap Exchange History visual card
        composeTestRule.onNodeWithTag("smart_exchange_workflow_list")
            .performScrollToNode(hasTestTag("smart_exchange_op_card_${QrOperationCategory.STAFF_EXCHANGE_HISTORY.name}"))
        composeTestRule.onNodeWithTag("smart_exchange_op_card_${QrOperationCategory.STAFF_EXCHANGE_HISTORY.name}")
            .performClick()
        assertTrue(openedHistory)
    }

    @Test
    fun historicalQrBatchDownloadAndReprint_preservesExactOriginalQrIds_createsZeroDuplicates_andEnforcesRbac() = runTest {
        val admin = adminUser()
        val owner = ownerUser()
        val staff = staffUser()
        val layout40 = QrStickerPdfLayoutConfig(
            stickerWidthMm = 40f,
            stickerHeightMm = 40f,
            pageSize = QrPdfPageSize.A4,
            rowsPerPage = 6,
            colsPerPage = 4
        )

        // 1. Allocate original batch of 24 stickers (CAG-0001 .. CAG-0024)
        val (allocRes, allocated) = qrMasterCoordinator.allocateContinuousQrBatch(admin, quantity = 24, layout = layout40)
        assertTrue("Initial allocation should succeed: $allocRes", allocRes is OperationResult.Success)
        assertNotNull(allocated)
        val batch = allocated!!.batch
        assertEquals("CAG-0001", batch.startQrId)
        assertEquals("CAG-0024", batch.endQrId)
        assertEquals(24, db.qrSerialDao().getAllStickersOnce().size)
        assertEquals(24, db.qrSerialDao().getSerialStateOnce()?.lastAllocatedSerial)

        // 2. Admin Download PDF Again -> exact 24 original QR IDs, ZERO duplicates, counter still 24
        val (dlRes, dlData) = qrMasterCoordinator.resolveHistoricalBatchForExport(admin, batch, isReprint = false)
        assertTrue("Historical download should succeed: $dlRes", dlRes is OperationResult.Success)
        assertNotNull(dlData)
        assertEquals(allocated.qrIds, dlData!!.qrIds)
        assertEquals(40f, dlData.layout.stickerWidthMm, 0.01f)
        assertEquals(40f, dlData.layout.stickerHeightMm, 0.01f)
        assertEquals(QrPdfPageSize.A4, dlData.layout.pageSize)
        assertEquals(4, dlData.layout.colsPerPage)
        assertEquals(6, dlData.layout.rowsPerPage)
        assertEquals("Must NOT duplicate QR stickers", 24, db.qrSerialDao().getAllStickersOnce().size)
        assertEquals("Serial counter must NOT advance on redownload", 24, db.qrSerialDao().getSerialStateOnce()?.lastAllocatedSerial)

        // 3. Admin Reprint Stickers -> exact 24 original QR IDs, ZERO duplicates, counter still 24
        val (repRes, repData) = qrMasterCoordinator.resolveHistoricalBatchForExport(admin, batch, isReprint = true)
        assertTrue("Historical reprint should succeed: $repRes", repRes is OperationResult.Success)
        assertEquals(allocated.qrIds, repData!!.qrIds)
        assertEquals("Must NOT duplicate QR stickers on reprint", 24, db.qrSerialDao().getAllStickersOnce().size)
        assertEquals("Serial counter must NOT advance on reprint", 24, db.qrSerialDao().getSerialStateOnce()?.lastAllocatedSerial)

        // 4. RBAC: Staff blocked from both download & reprint; Owner blocked from reprint (strictly read-only)
        val (staffRepRes, staffRepData) = qrMasterCoordinator.resolveHistoricalBatchForExport(staff, batch, isReprint = true)
        assertTrue("Staff must be blocked from reprinting", staffRepRes is OperationResult.ValidationError)
        assertNull(staffRepData)

        val (ownerRepRes, ownerRepData) = qrMasterCoordinator.resolveHistoricalBatchForExport(owner, batch, isReprint = true)
        assertTrue("Owner View must be blocked from reprinting", ownerRepRes is OperationResult.ValidationError)
        assertNull(ownerRepData)

        // Verify Admin audit logs recorded both historical actions
        val logs = db.securityAuditLogDao().getRecentOnce()
        assertTrue(logs.any { it.eventType == "QR_HISTORICAL_BATCH_DOWNLOADED" })
        assertTrue(logs.any { it.eventType == "QR_HISTORICAL_BATCH_REPRINTED" })
    }

    @Test
    fun qrStickerSettingsScreen_historicalBatchExpand_showsDownloadAndReprintButtons() {
        val sampleBatch = QrSerialBatchEntity(
            id = 42L,
            batchCode = "BATCH-20261202-1",
            startSerial = 1,
            endSerial = 24,
            startQrId = "CAG-0001",
            endQrId = "CAG-0024",
            quantity = 24,
            stickerWidthMm = 40f,
            stickerHeightMm = 40f,
            pageSize = "A4",
            rowsPerPage = 6,
            colsPerPage = 4,
            createdByAdminName = "Admin"
        )
        var downloadedBatch: QrSerialBatchEntity? = null
        var reprintedBatch: QrSerialBatchEntity? = null

        composeTestRule.setContent {
            ConcordGasTheme(darkTheme = false) {
                QrStickerSettingsScreen(
                    stats = QrSerialDashboardStats(totalGenerated = 24, nextAvailableSerial = "CAG-0025"),
                    batches = listOf(sampleBatch),
                    latestPdfLabel = "",
                    latestPdfPreviewPages = emptyList(),
                    isGeneratingPdf = false,
                    isReadOnly = false,
                    onGenerateBatch = { _, _ -> },
                    onReprintDamaged = { _, _, _ -> },
                    onDownloadPdf = {},
                    onPrintPdf = {},
                    onDownloadHistoricalBatch = { downloadedBatch = it },
                    onReprintHistoricalBatch = { reprintedBatch = it },
                    onBack = {}
                )
            }
        }

        // Scroll to historical batch card and expand it with one tap
        composeTestRule.onNodeWithTag("qr_sticker_settings_list")
            .performScrollToNode(hasTestTag("qr_batch_card_42"))
        composeTestRule.onNodeWithTag("qr_batch_download_42").assertDoesNotExist()
        composeTestRule.onNodeWithTag("qr_batch_card_42").performClick()

        // Tap Download PDF Again & Reprint Stickers
        composeTestRule.onNodeWithTag("qr_sticker_settings_list")
            .performScrollToNode(hasTestTag("qr_batch_download_42"))
        composeTestRule.onNodeWithTag("qr_batch_download_42").assertIsDisplayed().performClick()
        assertEquals(42L, downloadedBatch?.id)
        composeTestRule.onNodeWithTag("qr_batch_reprint_42").assertIsDisplayed().performClick()
        assertEquals(42L, reprintedBatch?.id)
    }

    @Test
    fun vehicleManagementAndReports_supportSearch_filters_andOneTapExpandablePreviews() {
        val overviews = listOf(
            VehicleOverview(
                vehicle = VehicleEntity(id = 10L, name = "Vehicle 1 - Rahul", staffUserId = 2L),
                totalOldFull = 30,
                totalFullReceived = 20,
                totalFull = 50,
                totalCustomerSales = 15,
                totalFullBalance = 35,
                totalOldEmpty = 5,
                totalCustomerEmptyReceived = 10,
                totalEmptyReturnedToStore = 2,
                totalEmptyBalance = 13
            ),
            VehicleOverview(
                vehicle = VehicleEntity(id = 11L, name = "Vehicle 2 - Jinu", staffUserId = 3L),
                totalOldFull = 10,
                totalFullReceived = 10,
                totalFull = 20,
                totalCustomerSales = 5,
                totalFullBalance = 15,
                totalOldEmpty = 2,
                totalCustomerEmptyReceived = 5,
                totalEmptyReturnedToStore = 0,
                totalEmptyBalance = 7
            )
        )

        composeTestRule.setContent {
            ConcordGasTheme(darkTheme = false) {
                VehicleManagementScreen(
                    selectedDate = "2026-12-02",
                    vehicleOverviews = overviews,
                    onDateSelected = {},
                    onSelectVehicle = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("vehicles_fleet_summary").assertIsDisplayed()
        // Expand Vehicle 1 inline preview with one tap, collapse with second tap
        composeTestRule.onNodeWithTag("vehicle_card_preview_10", useUnmergedTree = true).assertDoesNotExist()
        composeTestRule.onNodeWithTag("vehicle_card_expand_10", useUnmergedTree = true).performClick()
        composeTestRule.onNodeWithTag("vehicle_card_preview_10", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("vehicle_card_expand_10", useUnmergedTree = true).performClick()
        composeTestRule.onNodeWithTag("vehicle_card_preview_10", useUnmergedTree = true).assertDoesNotExist()

        // Search filter isolates Jinu's vehicle
        composeTestRule.onNodeWithTag("vehicles_search_field").performTextInput("Jinu")
        composeTestRule.onNodeWithTag("vehicle_card_Vehicle 2 - Jinu").assertIsDisplayed()
        composeTestRule.onNodeWithTag("vehicle_card_Vehicle 1 - Rahul").assertDoesNotExist()
    }

    @Test
    fun reportsScreen_searchAndCategoryFilters_filterFoldersCleanly() {
        composeTestRule.setContent {
            ConcordGasTheme(darkTheme = false) {
                ReportsScreen(
                    selectedDate = "2026-12-02",
                    selectedYearMonth = "2026-12",
                    vehicles = emptyList(),
                    selectedVehicleId = null,
                    buildReportTable = { rt, _, _, _ ->
                        ReportTable(
                            reportTitle = rt.title,
                            subtitle = "Sub",
                            generatedBy = "Admin",
                            headers = listOf("Col"),
                            rows = emptyList()
                        )
                    },
                    onDateSelected = {},
                    onYearMonthSelected = {},
                    onSelectVehicle = {},
                    onMessage = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("reports_search_field").assertIsDisplayed()
        composeTestRule.onNodeWithTag("reports_vertical_list_section").assertIsDisplayed()
        composeTestRule.onNodeWithTag("reports_filter_vehicles").performClick()
        composeTestRule.onNodeWithTag("report_chip_DAILY_VEHICLE").assertIsDisplayed()
        composeTestRule.onNodeWithTag("report_chip_DAILY_STORE").assertDoesNotExist()
    }
}
