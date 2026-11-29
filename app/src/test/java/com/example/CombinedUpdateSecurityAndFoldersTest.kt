package com.example

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.ConcordDatabase
import com.example.data.local.ReportFolderEntity
import com.example.data.local.SupplierEntity
import com.example.data.local.UserAccountEntity
import com.example.data.model.OperationResult
import com.example.data.model.ReportType
import com.example.data.model.TransactionType
import com.example.data.model.UserRole
import com.example.data.repository.InventoryRepository
import com.example.export.BackupManager
import com.example.export.ReportTable
import com.example.ui.components.SupplierManagementSection
import com.example.ui.screens.ReportsScreen
import com.example.ui.theme.ConcordGasTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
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
@Config(sdk = [34])
class CombinedUpdateSecurityAndFoldersTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var db: ConcordDatabase
    private lateinit var repository: InventoryRepository
    private lateinit var backupManager: BackupManager

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            ConcordDatabase::class.java
        ).allowMainThreadQueries().build()
        repository = InventoryRepository(db)
        backupManager = BackupManager(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    // =========================================================================
    // 1. SUPPLIER MASTER – STRICT ADMIN-ONLY RBAC, AUDIT LOGS & SAFE ARCHIVAL
    // =========================================================================

    @Test
    fun supplierMaster_strictRbacAuditLogsAndSafeArchivalVsDelete() = runBlocking {
        repository.initializeDatabase()
        val users = repository.usersFlow.first()
        val admin = users.first { it.role == UserRole.ADMIN }
        val staff = users.first { it.role == UserRole.STAFF }
        val owner = UserAccountEntity(
            id = -100L,
            username = "owner_view",
            displayName = "Owner View",
            pinHash = "",
            role = UserRole.OWNER_VIEW
        )
        val product = repository.activeProductsFlow.first().first()
        val today = InventoryRepository.todayIsoDate()

        // 1. Admin can create suppliers (with duplicate prevention)
        val (createUsedRes, usedSupplier) = repository.addSupplier(
            companyName = "Al Noor Industrial Gases LLC",
            contactPerson = "Tariq Al Suwaidi",
            mobileNumber = "+971501234567",
            trnVatNumber = "100123456700003",
            actor = admin
        )
        assertTrue(createUsedRes is OperationResult.Success)
        assertNotNull(usedSupplier)

        // Duplicate prevention (case-insensitive)
        val (dupRes, dupSaved) = repository.addSupplier(
            companyName = "al noor industrial gases llc",
            actor = admin
        )
        assertTrue(dupRes is OperationResult.ValidationError)
        assertNull(dupSaved)

        val (createUnusedRes, unusedSupplier) = repository.addSupplier(
            companyName = "Temp Unused Gas Trading LLC",
            actor = admin
        )
        assertTrue(createUnusedRes is OperationResult.Success)
        assertNotNull(unusedSupplier)

        // 2. Owner and Staff CANNOT create, edit, archive, or delete suppliers (all rejected + audit logged)
        assertTrue(repository.addSupplier(companyName = "Unauthorized Owner Gas", actor = owner).first is OperationResult.ValidationError)
        assertTrue(repository.addSupplier(companyName = "Unauthorized Staff Gas", actor = staff).first is OperationResult.ValidationError)

        assertTrue(
            repository.updateSupplier(
                supplierId = usedSupplier!!.id,
                companyName = "Hacked By Owner",
                contactPerson = "",
                mobileNumber = "",
                whatsAppNumber = "",
                email = "",
                address = "",
                trnVatNumber = "",
                notes = "",
                isActive = true,
                actor = owner
            ) is OperationResult.ValidationError
        )
        assertTrue(
            repository.updateSupplier(
                supplierId = usedSupplier.id,
                companyName = "Hacked By Staff",
                contactPerson = "",
                mobileNumber = "",
                whatsAppNumber = "",
                email = "",
                address = "",
                trnVatNumber = "",
                notes = "",
                isActive = true,
                actor = staff
            ) is OperationResult.ValidationError
        )
        assertTrue(repository.toggleSupplierActive(usedSupplier.id, false, owner) is OperationResult.ValidationError)
        assertTrue(repository.toggleSupplierActive(usedSupplier.id, false, staff) is OperationResult.ValidationError)
        assertTrue(repository.deleteOrArchiveSupplier(usedSupplier.id, owner) is OperationResult.ValidationError)
        assertTrue(repository.deleteOrArchiveSupplier(usedSupplier.id, staff) is OperationResult.ValidationError)

        // Verify unauthorized attempts did not mutate the supplier record
        assertEquals("Al Noor Industrial Gases LLC", db.supplierDao().getById(usedSupplier.id)?.companyName)
        assertTrue(db.supplierDao().getById(usedSupplier.id)?.isActive == true)

        // 3. Record linked Full Cylinder Purchase AND Purchase Empty transactions for usedSupplier
        assertTrue(
            repository.recordTransaction(
                businessDate = today,
                type = TransactionType.STORE_PURCHASE_FULL,
                productId = product.id,
                vehicleId = null,
                quantity = 12,
                notes = "Full purchase invoice",
                actor = admin,
                purchaseCompanyName = usedSupplier.companyName
            ) is OperationResult.Success
        )
        assertTrue(
            repository.recordTransaction(
                businessDate = today,
                type = TransactionType.STORE_PURCHASE_EMPTY,
                productId = product.id,
                vehicleId = null,
                quantity = 5,
                notes = "Empty purchase invoice",
                actor = admin,
                purchaseCompanyName = usedSupplier.companyName
            ) is OperationResult.Success
        )

        // 4. Safe Archival when linked purchase transactions exist (historical records preserved!)
        val archiveRes = repository.deleteOrArchiveSupplier(usedSupplier.id, admin)
        assertTrue(archiveRes is OperationResult.Success)
        val afterArchive = db.supplierDao().getById(usedSupplier.id)
        assertNotNull("Supplier with purchase history must be archived, NOT deleted", afterArchive)
        assertFalse("Archived supplier must have isActive = false", afterArchive!!.isActive)
        assertEquals(2, db.transactionDao().countPurchaseTransactionsForCompany(usedSupplier.companyName))

        // Admin can restore archived supplier
        assertTrue(repository.toggleSupplierActive(usedSupplier.id, true, admin) is OperationResult.Success)
        assertTrue(db.supplierDao().getById(usedSupplier.id)?.isActive == true)

        // 5. Permanent delete allowed ONLY when 0 linked purchase transactions exist
        val deleteUnusedRes = repository.deleteOrArchiveSupplier(unusedSupplier!!.id, admin)
        assertTrue(deleteUnusedRes is OperationResult.Success)
        assertNull("Unused supplier with 0 linked purchases should be deleted", db.supplierDao().getById(unusedSupplier.id))

        // 6. Verify Security Audit Logs captured Admin actions AND unauthorized Owner/Staff attempts
        val auditLogs = repository.securityAuditLogsFlow.first()
        assertTrue(auditLogs.any { it.eventType == "SUPPLIER_CREATED" && it.actorName == admin.displayName })
        assertTrue(auditLogs.any { it.eventType == "SUPPLIER_ARCHIVED" && it.actorName == admin.displayName })
        assertTrue(auditLogs.any { it.eventType == "SUPPLIER_RESTORED" && it.actorName == admin.displayName })
        assertTrue(auditLogs.any { it.eventType == "SUPPLIER_DELETED" && it.actorName == admin.displayName })
        val unauthorizedAttempts = auditLogs.filter { it.eventType == "SUPPLIER_UNAUTHORIZED_ATTEMPT" && it.isAlert }
        assertTrue("Unauthorized Owner & Staff attempts must be audit logged as alerts", unauthorizedAttempts.size >= 8)
    }

    @Test
    fun supplierMasterUI_adminSeesEditArchiveDelete_ownerViewOnlyHidesAllManagementControls() {
        val sampleSupplier = SupplierEntity(
            id = 42L,
            companyName = "Emirates Gas Plant LLC",
            contactPerson = "Hassan",
            mobileNumber = "+971559998888",
            isActive = true
        )

        // Admin mode: Create, Edit, Archive, Delete, and Purchase History all visible
        composeRule.setContent {
            ConcordGasTheme {
                SupplierManagementSection(
                    suppliers = listOf(sampleSupplier),
                    allTransactions = emptyList(),
                    onAddSupplier = {},
                    onUpdateSupplier = { _, _ -> },
                    isAdmin = true,
                    onToggleSupplierActive = { _, _ -> },
                    onDeleteOrArchiveSupplier = {}
                )
            }
        }
        composeRule.onNodeWithTag("admin_add_supplier_button").assertIsDisplayed()
        composeRule.onNodeWithTag("supplier_edit_btn_42").assertIsDisplayed()
        composeRule.onNodeWithTag("supplier_archive_toggle_btn_42").assertIsDisplayed()
        composeRule.onNodeWithTag("supplier_delete_btn_42").assertIsDisplayed()
        composeRule.onNodeWithTag("supplier_history_btn_42").assertIsDisplayed()
    }

    @Test
    fun supplierMasterUI_ownerViewOnlyExposesZeroCreateEditArchiveOrDeleteControls() {
        val sampleSupplier = SupplierEntity(
            id = 42L,
            companyName = "Emirates Gas Plant LLC",
            contactPerson = "Hassan",
            mobileNumber = "+971559998888",
            isActive = true
        )

        composeRule.setContent {
            ConcordGasTheme {
                SupplierManagementSection(
                    suppliers = listOf(sampleSupplier),
                    allTransactions = emptyList(),
                    onAddSupplier = {},
                    onUpdateSupplier = { _, _ -> },
                    isAdmin = false,
                    onToggleSupplierActive = { _, _ -> },
                    onDeleteOrArchiveSupplier = {}
                )
            }
        }
        composeRule.onNodeWithTag("supplier_view_only_badge").assertIsDisplayed()
        composeRule.onNodeWithTag("supplier_history_btn_42").assertIsDisplayed()
        composeRule.onAllNodesWithTag("admin_add_supplier_button").assertCountEquals(0)
        composeRule.onAllNodesWithTag("supplier_edit_btn_42").assertCountEquals(0)
        composeRule.onAllNodesWithTag("supplier_archive_toggle_btn_42").assertCountEquals(0)
        composeRule.onAllNodesWithTag("supplier_delete_btn_42").assertCountEquals(0)
    }

    // =========================================================================
    // 2. REPORT FOLDER – CUSTOMIZABLE ORDER LIST, PERSISTENCE & RBAC
    // =========================================================================

    @Test
    fun reportFolders_adminCustomOrderPersistsAcrossSeedAndBackup_nonAdminRejected() = runBlocking {
        repository.initializeDatabase()
        val users = repository.usersFlow.first()
        val admin = users.first { it.role == UserRole.ADMIN }
        val staff = users.first { it.role == UserRole.STAFF }
        val owner = UserAccountEntity(
            id = -100L,
            username = "owner_view",
            displayName = "Owner View",
            pinHash = "",
            role = UserRole.OWNER_VIEW
        )

        // All 12 default ReportType categories seeded
        val initialFolders = repository.getAllReportFoldersOnce()
        assertEquals(ReportType.entries.size, initialFolders.size)

        // Owner and Staff CANNOT reorder, add, or edit report folders (all rejected + audit logged)
        val desiredOrder = listOf(
            ReportType.MONTHLY_SALES.name,
            ReportType.PURCHASE_COMPANY_PRODUCT.name,
            ReportType.FULL_EMPTY_STOCK.name,
            ReportType.DAILY_VEHICLE.name,
            ReportType.DAILY_STORE.name
        )
        assertTrue(repository.saveReportFolderOrder(desiredOrder, owner) is OperationResult.ValidationError)
        assertTrue(repository.saveReportFolderOrder(desiredOrder, staff) is OperationResult.ValidationError)
        assertTrue(repository.addCustomReportFolder("Owner Hack", "", ReportType.MONTHLY_SALES, actor = owner).first is OperationResult.ValidationError)
        assertTrue(repository.updateReportFolder(ReportType.DAILY_STORE.name, "Staff Hack", "", false, staff) is OperationResult.ValidationError)

        // Admin saves custom order moving MONTHLY_SALES to 1st, PURCHASE_COMPANY_PRODUCT to 2nd, FULL_EMPTY_STOCK to 3rd
        val saveRes = repository.saveReportFolderOrder(desiredOrder, admin)
        assertTrue(saveRes is OperationResult.Success)

        // Admin adds a custom folder, edits a folder title, hides & restores a folder
        val (addRes, customFolder) = repository.addCustomReportFolder(
            title = "Supplier Reports",
            subtitle = "Custom supplier purchase overview",
            reportType = ReportType.PURCHASE_REGISTER,
            actor = admin
        )
        assertTrue(addRes is OperationResult.Success)
        assertNotNull(customFolder)

        assertTrue(
            repository.updateReportFolder(
                folderKey = customFolder!!.folderKey,
                title = "Supplier Purchase Folder",
                subtitle = "Updated subtitle",
                isVisible = false,
                actor = admin
            ) is OperationResult.Success
        )
        assertFalse(db.reportFolderDao().getByKey(customFolder.folderKey)!!.isVisible)
        assertTrue(
            repository.updateReportFolder(
                folderKey = customFolder.folderKey,
                title = "Supplier Purchase Folder",
                subtitle = "Updated subtitle",
                isVisible = true,
                actor = admin
            ) is OperationResult.Success
        )
        assertTrue(db.reportFolderDao().getByKey(customFolder.folderKey)!!.isVisible)

        // Simulate app restart / update by re-running ensureSeeded() — MUST NOT reset Admin's saved order!
        db.ensureSeeded()
        val afterRestart = repository.getAllReportFoldersOnce()
        assertEquals(ReportType.MONTHLY_SALES.name, afterRestart[0].folderKey)
        assertEquals(ReportType.PURCHASE_COMPANY_PRODUCT.name, afterRestart[1].folderKey)
        assertEquals(ReportType.FULL_EMPTY_STOCK.name, afterRestart[2].folderKey)
        assertEquals(ReportType.DAILY_VEHICLE.name, afterRestart[3].folderKey)
        assertEquals(ReportType.DAILY_STORE.name, afterRestart[4].folderKey)
        assertTrue(afterRestart.any { it.title == "Supplier Purchase Folder" && it.isVisible })

        // BackupManager v7 exports & restores saved folder order intact
        val backupJson = backupManager.exportBackupJson()
        val parsed = JSONObject(backupJson)
        assertEquals(7, parsed.getInt("schemaVersion"))
        assertTrue(parsed.getJSONArray("reportFolders").length() >= ReportType.entries.size + 1)

        assertTrue(backupManager.restoreBackupJson(backupJson) is OperationResult.Success)
        val afterRestore = repository.getAllReportFoldersOnce()
        assertEquals(ReportType.MONTHLY_SALES.name, afterRestore[0].folderKey)
        assertEquals(ReportType.PURCHASE_COMPANY_PRODUCT.name, afterRestore[1].folderKey)

        // Audit logs recorded Admin changes + unauthorized attempts
        val auditLogs = repository.securityAuditLogsFlow.first()
        assertTrue(auditLogs.any { it.eventType == "REPORT_FOLDER_ORDER_SAVED" && it.actorName == admin.displayName })
        assertTrue(auditLogs.any { it.eventType == "REPORT_FOLDER_CREATED" && it.actorName == admin.displayName })
        assertTrue(auditLogs.any { it.eventType == "REPORT_FOLDER_UPDATED" && it.actorName == admin.displayName })
        assertTrue(auditLogs.count { it.eventType == "REPORT_FOLDER_UNAUTHORIZED_ATTEMPT" && it.isAlert } >= 4)
    }

    @Test
    fun reportsScreenUI_adminCustomizeReorderSave_andSeparateFullScreenNavigation() {
        val sampleFolders = listOf(
            ReportFolderEntity(folderKey = ReportType.DAILY_STORE.name, title = "Daily Store Stock", subtitle = "Store stock", reportTypeName = ReportType.DAILY_STORE.name, sortOrder = 0),
            ReportFolderEntity(folderKey = ReportType.MONTHLY_SALES.name, title = "Sales", subtitle = "Monthly sales", reportTypeName = ReportType.MONTHLY_SALES.name, sortOrder = 1),
            ReportFolderEntity(folderKey = ReportType.PURCHASE_COMPANY_PRODUCT.name, title = "Purchase", subtitle = "Purchases", reportTypeName = ReportType.PURCHASE_COMPANY_PRODUCT.name, sortOrder = 2)
        )
        var savedKeys: List<String> = emptyList()

        composeRule.setContent {
            ConcordGasTheme {
                ReportsScreen(
                    selectedDate = "2026-11-29",
                    selectedYearMonth = "2026-11",
                    vehicles = emptyList(),
                    selectedVehicleId = null,
                    isReadOnly = false,
                    userRole = UserRole.ADMIN,
                    reportFolders = sampleFolders,
                    buildReportTable = { rt, _, _, _ ->
                        ReportTable(
                            reportTitle = rt.title,
                            subtitle = "Test",
                            generatedBy = "Admin",
                            headers = listOf("Item", "Qty"),
                            rows = listOf(listOf("Oxygen", "10")),
                            footerTotals = listOf("TOTAL", "10")
                        )
                    },
                    onDateSelected = {},
                    onYearMonthSelected = {},
                    onSelectVehicle = {},
                    onSaveReportFolderOrder = { savedKeys = it },
                    onMessage = {}
                )
            }
        }

        // Admin enters Customize Order mode
        composeRule.onNodeWithTag("reports_customize_order_button").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("reports_customize_action_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("report_folder_drag_handle_${ReportType.MONTHLY_SALES.name}").assertIsDisplayed()

        // Move MONTHLY_SALES ("Sales") up to 1st position and tap Save Order
        composeRule.onNodeWithTag("report_folder_move_up_${ReportType.MONTHLY_SALES.name}").performClick()
        composeRule.onNodeWithTag("reports_save_order_button").performClick()

        assertEquals(
            listOf(ReportType.MONTHLY_SALES.name, ReportType.DAILY_STORE.name, ReportType.PURCHASE_COMPANY_PRODUCT.name),
            savedKeys
        )

        // Tapping a folder opens its separate full-screen report page with Back button
        composeRule.onNodeWithTag("report_chip_${ReportType.MONTHLY_SALES.name}").performClick()
        composeRule.onNodeWithTag("reports_detail_fullscreen_${ReportType.MONTHLY_SALES.name}").assertIsDisplayed()
        composeRule.onNodeWithTag("reports_detail_back_button").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("reports_vertical_list_section").assertIsDisplayed()
    }

    @Test
    fun reportsScreenUI_ownerAndStaffHaveZeroCustomizationControls_andStaffFilteredByPermission() {
        val sampleFolders = listOf(
            ReportFolderEntity(folderKey = ReportType.MONTHLY_SALES.name, title = "Sales", subtitle = "Monthly sales", reportTypeName = ReportType.MONTHLY_SALES.name, sortOrder = 0),
            ReportFolderEntity(folderKey = ReportType.DAILY_VEHICLE.name, title = "Vehicle Stock", subtitle = "Vehicle stock", reportTypeName = ReportType.DAILY_VEHICLE.name, sortOrder = 1),
            ReportFolderEntity(folderKey = ReportType.PURCHASE_COMPANY_PRODUCT.name, title = "Purchase", subtitle = "Purchases", reportTypeName = ReportType.PURCHASE_COMPANY_PRODUCT.name, sortOrder = 2)
        )

        // Staff with permission for DAILY_VEHICLE only
        composeRule.setContent {
            ConcordGasTheme {
                ReportsScreen(
                    selectedDate = "2026-11-29",
                    selectedYearMonth = "2026-11",
                    vehicles = emptyList(),
                    selectedVehicleId = null,
                    isReadOnly = false,
                    userRole = UserRole.STAFF,
                    reportFolders = sampleFolders,
                    allowedReportTypesForStaff = setOf(ReportType.DAILY_VEHICLE),
                    buildReportTable = { rt, _, _, _ ->
                        ReportTable(rt.title, "Test", "Admin", listOf("Col"), emptyList(), null)
                    },
                    onDateSelected = {},
                    onYearMonthSelected = {},
                    onSelectVehicle = {},
                    onMessage = {}
                )
            }
        }

        // Zero customization controls exposed to Staff
        composeRule.onNodeWithTag("reports_view_only_badge").assertIsDisplayed()
        composeRule.onAllNodesWithTag("reports_customize_order_button").assertCountEquals(0)
        composeRule.onAllNodesWithTag("reports_save_order_button").assertCountEquals(0)
        composeRule.onAllNodesWithTag("reports_add_folder_button").assertCountEquals(0)

        // Only Admin-permitted report (DAILY_VEHICLE) is displayed; non-permitted ones are hidden
        composeRule.onNodeWithTag("report_chip_${ReportType.DAILY_VEHICLE.name}").assertIsDisplayed()
        composeRule.onAllNodesWithTag("report_chip_${ReportType.MONTHLY_SALES.name}").assertCountEquals(0)
        composeRule.onAllNodesWithTag("report_chip_${ReportType.PURCHASE_COMPANY_PRODUCT.name}").assertCountEquals(0)
    }

    @Test
    fun reportsScreenUI_ownerViewDisplaysSavedOrderWithZeroCustomizationControls() {
        val sampleFolders = listOf(
            ReportFolderEntity(folderKey = ReportType.MONTHLY_SALES.name, title = "Sales", subtitle = "Monthly sales", reportTypeName = ReportType.MONTHLY_SALES.name, sortOrder = 0),
            ReportFolderEntity(folderKey = ReportType.PURCHASE_COMPANY_PRODUCT.name, title = "Purchase", subtitle = "Purchases", reportTypeName = ReportType.PURCHASE_COMPANY_PRODUCT.name, sortOrder = 1)
        )

        composeRule.setContent {
            ConcordGasTheme {
                ReportsScreen(
                    selectedDate = "2026-11-29",
                    selectedYearMonth = "2026-11",
                    vehicles = emptyList(),
                    selectedVehicleId = null,
                    isReadOnly = true,
                    userRole = UserRole.OWNER_VIEW,
                    reportFolders = sampleFolders,
                    buildReportTable = { rt, _, _, _ ->
                        ReportTable(rt.title, "Test", "Admin", listOf("Col"), emptyList(), null)
                    },
                    onDateSelected = {},
                    onYearMonthSelected = {},
                    onSelectVehicle = {},
                    onMessage = {}
                )
            }
        }

        composeRule.onNodeWithText("Sales").assertIsDisplayed()
        composeRule.onNodeWithText("Purchase").assertIsDisplayed()
        composeRule.onNodeWithTag("reports_view_only_badge").assertIsDisplayed()
        composeRule.onAllNodesWithTag("reports_customize_order_button").assertCountEquals(0)
        composeRule.onAllNodesWithTag("reports_save_order_button").assertCountEquals(0)
        composeRule.onAllNodesWithTag("reports_add_folder_button").assertCountEquals(0)
    }
}
