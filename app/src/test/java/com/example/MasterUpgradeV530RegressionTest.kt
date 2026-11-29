package com.example

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import com.example.data.local.ConcordDatabase
import com.example.data.local.ProductEntity
import com.example.data.local.SupplierEntity
import com.example.data.local.UserAccountEntity
import com.example.data.model.OperationResult
import com.example.data.model.ProductCategory
import com.example.data.model.ProductUnitType
import com.example.data.model.ReportType
import com.example.data.model.ThemePreset
import com.example.data.model.TransactionType
import com.example.data.model.UserRole
import com.example.data.repository.InventoryRepository
import com.example.export.BackupManager
import com.example.export.ReportExporter
import com.example.export.ReportTable
import com.example.ui.components.GlobalQuickItemSearchDialog
import com.example.ui.components.ProductSearchEngine
import com.example.ui.components.QuickCalculatorPopupDialog
import com.example.ui.components.SearchableSupplierPicker
import com.example.ui.screens.ReportsScreen
import com.example.ui.theme.ConcordGasTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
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
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream

/**
 * Comprehensive Robolectric regression suite for C&A GAS v5.3.0 Total Final Master Update:
 * - Unified C&A GAS branding & version bump (v5.3.0 / versionCode 21)
 * - Reports module separate full-screen navigation + Back button (zero inline expansion)
 * - Shared Purchase Company / Supplier Master across Full & Empty purchases + Backup v6
 * - Global Quick Item Search (products only, multi-attribute, non-mutating)
 * - Preserved 4-category Product Master, zero forbidden brand rows, & 5% VAT Calculator
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MasterUpgradeV530RegressionTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: ConcordDatabase
    private lateinit var repository: InventoryRepository
    private lateinit var backupManager: BackupManager

    @Before
    fun setUp() {
        runBlocking {
            context = ApplicationProvider.getApplicationContext()
            db = Room.inMemoryDatabaseBuilder(context, ConcordDatabase::class.java)
                .allowMainThreadQueries()
                .build()
            repository = InventoryRepository(db)
            backupManager = BackupManager(db)
            repository.initializeDatabase()
        }
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun brandIdentity_unifiedCAGasAndExportHeaders() {
        assertEquals("C&A GAS", context.getString(R.string.app_name))
        assertEquals("C&A GAS", context.getString(R.string.company_full_name))
        assertEquals("5.3.0", BuildConfig.VERSION_NAME)
        assertEquals(21, BuildConfig.VERSION_CODE)

        val table = ReportTable(
            reportTitle = "Daily Store Stock Report",
            subtitle = "Date: 2026-11-29",
            generatedBy = "Admin",
            headers = listOf("Category", "Product", "Cur Full"),
            rows = listOf(listOf("Industrial Regular", "Oxygen", "10"))
        )

        val xlsxOut = ByteArrayOutputStream()
        ReportExporter.writeXlsx(table, xlsxOut)
        val xlsxBytes = xlsxOut.toByteArray()
        assertTrue(xlsxBytes.size > 100)

        var sheetXml = ""
        ZipInputStream(xlsxBytes.inputStream()).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (entry.name == "xl/worksheets/sheet1.xml") {
                    sheetXml = zis.readBytes().toString(Charsets.UTF_8)
                    break
                }
                entry = zis.nextEntry
            }
        }
        assertTrue("Excel worksheet should display C&A GAS branding", sheetXml.contains("C&amp;A GAS"))
        assertFalse("Excel worksheet should not retain old Concord branding", sheetXml.contains("CONCORD &amp; ATOZ"))

        // Verify Room MIGRATION_10_11 creates suppliers table and backfills historical purchase companies safely
        val migDbName = "migration_v10_v11_test.db"
        context.deleteDatabase(migDbName)
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(migDbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(10) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS stock_transactions (
                                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                                purchaseCompanyName TEXT NOT NULL DEFAULT ''
                            )
                            """.trimIndent()
                        )
                        db.execSQL("INSERT INTO stock_transactions (purchaseCompanyName) VALUES ('Sharjah Gas Plant LLC')")
                        db.execSQL("INSERT INTO stock_transactions (purchaseCompanyName) VALUES ('sharjah gas plant llc')")
                        db.execSQL("INSERT INTO stock_transactions (purchaseCompanyName) VALUES ('ADNOC Refill Depot')")
                    }
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
                })
                .build()
        )
        val sqlite = helper.writableDatabase
        ConcordDatabase.MIGRATION_10_11.migrate(sqlite)
        sqlite.query("SELECT companyName FROM suppliers ORDER BY companyName ASC").use { c ->
            assertEquals("Expected deduplicated backfilled suppliers", 2, c.count)
            assertTrue(c.moveToFirst())
            assertEquals("ADNOC Refill Depot", c.getString(0))
            assertTrue(c.moveToNext())
            assertEquals("Sharjah Gas Plant LLC", c.getString(0))
        }
        helper.close()
        context.deleteDatabase(migDbName)
    }

    @Test
    fun reportsModule_separateFullScreenNavigationAndBackReturn() {
        val sampleTable = ReportTable(
            reportTitle = "Daily Store Stock Report",
            subtitle = "Date: 2026-11-29",
            generatedBy = "Admin",
            headers = listOf("Category", "Product", "Op Full", "Cur Full"),
            rows = listOf(listOf("Industrial Regular", "Oxygen", "10", "15"))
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

        // 1. Directory renders vertical list with ZERO inline detail expanded underneath
        composeRule.onNodeWithTag("reports_vertical_list_section").assertIsDisplayed()
        assertEquals(
            0,
            composeRule.onAllNodesWithTag("reports_detail_fullscreen_${ReportType.DAILY_STORE.name}")
                .fetchSemanticsNodes().size
        )

        // 2. Tapping a report opens its own dedicated full-screen report page
        composeRule.onNodeWithTag("report_chip_${ReportType.DAILY_STORE.name}").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("reports_detail_fullscreen_${ReportType.DAILY_STORE.name}").assertIsDisplayed()
        composeRule.onNodeWithTag("reports_detail_back_button").assertIsDisplayed()
        assertEquals(
            0,
            composeRule.onAllNodesWithTag("reports_vertical_list_section").fetchSemanticsNodes().size
        )

        // 3. Tapping Back returns cleanly to the Reports directory
        composeRule.onNodeWithTag("reports_detail_back_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("reports_vertical_list_section").assertIsDisplayed()
        assertEquals(
            0,
            composeRule.onAllNodesWithTag("reports_detail_fullscreen_${ReportType.DAILY_STORE.name}")
                .fetchSemanticsNodes().size
        )
    }

    @Test
    fun sharedSupplierMaster_crudDuplicateGuardHistoricalPreservationAndBackupRestore(): Unit = runBlocking {
        val users = repository.usersFlow.first()
        val admin = users.first { it.role == UserRole.ADMIN }
        val staff = users.first { it.role == UserRole.STAFF }
        val owner = UserAccountEntity(
            id = 999L,
            username = "owner_view",
            displayName = "Owner View",
            role = UserRole.OWNER_VIEW,
            pin = ""
        )
        val oxygen = repository.activeProductsFlow.first().first { it.name == "Oxygen" }
        val today = "2026-11-29"

        // 1. Non-admin cannot create suppliers
        val staffBlocked = repository.addSupplier(
            companyName = "Unauthorized Supplier",
            actor = staff
        )
        assertTrue(staffBlocked.first is OperationResult.ValidationError)
        val ownerBlocked = repository.addSupplier(
            companyName = "Owner Blocked Supplier",
            actor = owner
        )
        assertTrue(ownerBlocked.first is OperationResult.ValidationError)

        // 2. Admin creates supplier with all 8 fields
        val (createResult, createdSupplier) = repository.addSupplier(
            companyName = "Gulf Industrial Gases LLC",
            contactPerson = "Salim Al Hashimi",
            mobileNumber = "+971501234567",
            whatsAppNumber = "+971501234567",
            email = "orders@gulfindustrial.ae",
            address = "Plot 44, Industrial Area 12, Sharjah",
            trnVatNumber = "100234567800003",
            notes = "Morning refill dispatch",
            actor = admin
        )
        assertTrue(createResult is OperationResult.Success)
        assertNotNull(createdSupplier)
        assertEquals("Gulf Industrial Gases LLC", createdSupplier!!.companyName)
        assertEquals("100234567800003", createdSupplier.trnVatNumber)

        // 3. Case-insensitive duplicate blocked
        val (dupResult, dupEntity) = repository.addSupplier(
            companyName = "gulf industrial gases llc",
            actor = admin
        )
        assertTrue(dupResult is OperationResult.ValidationError)
        assertEquals(null, dupEntity)

        // 4. Shared across BOTH Full Cylinder Purchase and Purchase Empty
        assertTrue(
            repository.recordTransaction(
                businessDate = today,
                type = TransactionType.STORE_PURCHASE_FULL,
                productId = oxygen.id,
                vehicleId = null,
                actor = admin,
                quantity = 25,
                notes = "Full batch",
                purchaseCompanyName = createdSupplier.companyName
            ) is OperationResult.Success
        )
        assertTrue(
            repository.recordTransaction(
                businessDate = today,
                type = TransactionType.STORE_PURCHASE_EMPTY,
                productId = oxygen.id,
                vehicleId = null,
                actor = admin,
                quantity = 10,
                notes = "Empty batch",
                purchaseCompanyName = createdSupplier.companyName
            ) is OperationResult.Success
        )

        val sharedNames = repository.recentPurchaseCompaniesFlow.first()
        assertTrue(sharedNames.contains("Gulf Industrial Gases LLC"))

        // 5. Editing supplier updates Supplier Master WITHOUT rewriting historical transaction snapshots
        val updateRes = repository.updateSupplier(
            supplierId = createdSupplier.id,
            companyName = "Gulf Industrial Holdings LLC",
            contactPerson = "Salim Al Hashimi",
            mobileNumber = "+971509998888",
            whatsAppNumber = "+971509998888",
            email = "supply@gulfholdings.ae",
            address = "Sharjah Industrial Zone",
            trnVatNumber = "100234567800003",
            notes = "Updated contract",
            isActive = true,
            actor = admin
        )
        assertTrue(updateRes is OperationResult.Success)

        val updatedSuppliers = repository.suppliersFlow.first()
        assertTrue(updatedSuppliers.any { it.id == createdSupplier.id && it.companyName == "Gulf Industrial Holdings LLC" })

        val historicalTxs = repository.transactionsFlow.first()
            .filter { it.type == TransactionType.STORE_PURCHASE_FULL || it.type == TransactionType.STORE_PURCHASE_EMPTY }
        assertEquals(2, historicalTxs.size)
        assertTrue(
            "Historical transactions must preserve original supplier snapshot",
            historicalTxs.all { it.purchaseCompanyName == "Gulf Industrial Gases LLC" }
        )

        // 6. BackupManager v6 exports & restores suppliers cleanly (preserving internal app header compatibility)
        val json = backupManager.exportBackupJson()
        val parsed = JSONObject(json)
        assertEquals(6, parsed.getInt("schemaVersion"))
        assertTrue(parsed.getString("app") in setOf("C&A GAS", "Concord & A to Z Gas"))
        assertTrue(parsed.getJSONArray("suppliers").length() >= 1)

        val restoreRes = backupManager.restoreBackupJson(json)
        assertTrue(restoreRes is OperationResult.Success)
        // Also verify restore accepts "C&A GAS" header
        parsed.put("app", "C&A GAS")
        assertTrue(backupManager.restoreBackupJson(parsed.toString()) is OperationResult.Success)
        val restoredSuppliers = repository.suppliersFlow.first()
        assertTrue(restoredSuppliers.any { it.companyName == "Gulf Industrial Holdings LLC" })
    }

    @Test
    fun sharedSupplierPicker_createNewCompanyAutoSelectsInUI() {
        var selectedCompany = ""
        var savedSuppliers = listOf(
            SupplierEntity(
                id = 1L,
                companyName = "Sharjah Cryogenic Plant",
                contactPerson = "Hassan",
                mobileNumber = "0501112222"
            )
        )

        composeRule.setContent {
            ConcordGasTheme(themePreset = ThemePreset.EMERALD_CORPORATE, darkTheme = false) {
                var selected by remember { mutableStateOf(selectedCompany) }
                var list by remember { mutableStateOf(savedSuppliers) }
                SearchableSupplierPicker(
                    selectedCompanyName = selected,
                    suppliers = list,
                    onSelectCompany = {
                        selected = it
                        selectedCompany = it
                    },
                    onCreateNewSupplier = { form, onSaved ->
                        val created = SupplierEntity(
                            id = 2L,
                            companyName = form.companyName,
                            contactPerson = form.contactPerson,
                            mobileNumber = form.mobileNumber,
                            whatsAppNumber = form.whatsAppNumber,
                            email = form.email,
                            address = form.address,
                            trnVatNumber = form.trnVatNumber,
                            notes = form.notes
                        )
                        list = list + created
                        savedSuppliers = list
                        onSaved(created)
                    }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("supplier_create_new_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("supplier_editor_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("supplier_field_company_name").performTextInput("Al Noor Gas Refilling LLC")
        composeRule.onNodeWithTag("supplier_field_contact_person").performTextInput("Tariq")
        composeRule.onNodeWithTag("supplier_form_save_btn").performClick()
        composeRule.waitForIdle()

        assertEquals("Al Noor Gas Refilling LLC", selectedCompany)
        assertTrue(savedSuppliers.any { it.companyName == "Al Noor Gas Refilling LLC" && it.contactPerson == "Tariq" })
        composeRule.onNodeWithTag("selected_supplier_card").assertIsDisplayed()
    }

    @Test
    fun globalQuickItemSearch_matchesAllProductAttributesAndExcludesSuppliers(): Unit = runBlocking {
        val products = repository.activeProductsFlow.first()
        val categories = repository.activeCategoriesFlow.first()
        val oxygen = products.first { it.name == "Oxygen" }
        val smallArgon = products.first { it.category == ProductCategory.SMALL_48_CFT && it.name.contains("Argon", ignoreCase = true) }
        val lpg22 = products.first { it.category == ProductCategory.COOKING_GAS && it.cylinderSizeKg.contains("22", ignoreCase = true) }
        val customRegulator = ProductEntity(
            id = 99L,
            category = ProductCategory.COOKING_GAS,
            categoryId = categories.firstOrNull { it.code == "COOKING_GAS" }?.id ?: 0L,
            name = "Heavy Duty Brass Regulator",
            cylinderSizeKg = "Standard",
            unit = "PCS",
            unitType = ProductUnitType.PIECE
        )
        val catalog = products + customRegulator

        // Name, partial & case-insensitive
        assertTrue(ProductSearchEngine.filterProducts(catalog, "oxy", categories).any { it.id == oxygen.id })
        // Product code (e.g., IND-01)
        val oxCode = ProductSearchEngine.productCodeFor(oxygen)
        assertEquals(listOf(oxygen.id), ProductSearchEngine.filterProducts(catalog, oxCode.lowercase(), categories).map { it.id })
        // Numeric Product ID (#id)
        assertTrue(ProductSearchEngine.filterProducts(catalog, "#${oxygen.id}", categories).any { it.id == oxygen.id })
        // Cylinder size (48 CFT & 22 KG)
        assertTrue(ProductSearchEngine.filterProducts(catalog, "48 cft argon", categories).any { it.id == smallArgon.id })
        assertTrue(ProductSearchEngine.filterProducts(catalog, "22 kg", categories).any { it.id == lpg22.id })
        // Unit type (PCS)
        assertEquals(listOf(99L), ProductSearchEngine.filterProducts(catalog, "pcs regulator", categories).map { it.id })
        // Suppliers are NOT products -> must return empty
        assertTrue(ProductSearchEngine.filterProducts(catalog, "Gulf Industrial Gases LLC", categories).isEmpty())

        // Compose UI Dialog test: live filtering, empty state, clear, tap selection
        var pickedProduct: ProductEntity? = null
        composeRule.setContent {
            ConcordGasTheme(themePreset = ThemePreset.EMERALD_CORPORATE, darkTheme = false) {
                GlobalQuickItemSearchDialog(
                    products = catalog,
                    categories = categories,
                    stockSummaryLookup = { "Store: 10 Full" },
                    onSelectProduct = { pickedProduct = it },
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("global_quick_item_search_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("quick_item_search_input").performTextInput("ZZZ_NONEXISTENT_SUPPLIER")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("quick_item_search_empty").assertIsDisplayed()

        composeRule.onNodeWithTag("quick_item_search_clear_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("quick_item_search_input").performTextInput(oxCode)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("quick_item_result_${oxygen.id}").performClick()
        composeRule.waitForIdle()

        assertEquals(oxygen.id, pickedProduct?.id)
    }

    @Test
    fun preservedCoreModules_fourCategoriesNoForbiddenProductsAndVatCalculator() {
        val products = runBlocking { repository.activeProductsFlow.first() }

        // 4 required product categories preserved
        assertEquals(7, products.count { it.category == ProductCategory.INDUSTRIAL_GAS })
        assertEquals(2, products.count { it.category == ProductCategory.MCG_CUTTING_GAS })
        assertEquals(3, products.count { it.category == ProductCategory.COOKING_GAS })
        assertEquals(6, products.count { it.category == ProductCategory.SMALL_48_CFT })

        // Zero forbidden brand rows in LPG product catalog
        assertFalse(products.any { it.name.contains("Arab Gas", ignoreCase = true) })
        assertFalse(products.any { it.name.contains("Emirates Gas", ignoreCase = true) })

        // 5% VAT Calculator shows Bill Amount (Subtotal), VAT (5%), Grand Total & unclipped CLOSE
        composeRule.setContent {
            ConcordGasTheme(themePreset = ThemePreset.EMERALD_CORPORATE, darkTheme = false) {
                QuickCalculatorPopupDialog(onDismiss = {})
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("calc_mode_vat5").performClick()
        composeRule.onNodeWithTag("calc_key_1").performClick()
        composeRule.onNodeWithTag("calc_key_0").performClick()
        composeRule.onNodeWithTag("calc_key_0").performClick()
        composeRule.onNodeWithTag("calc_key_0").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Bill Amount (Subtotal)").assertIsDisplayed()
        composeRule.onNodeWithText("VAT (5%)").assertIsDisplayed()
        composeRule.onNodeWithText("Grand Total").assertIsDisplayed()
        composeRule.onNodeWithTag("calc_vat_bill_amount").assertIsDisplayed()
        composeRule.onNodeWithTag("calc_vat_tax_amount").assertIsDisplayed()
        composeRule.onNodeWithTag("calc_vat_grand_total").assertIsDisplayed()
        composeRule.onNodeWithTag("calc_close_button").assertIsDisplayed()
    }
}
