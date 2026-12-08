package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AntiTheftAlertType
import com.example.data.local.ConcordDatabase
import com.example.data.local.CylinderQrEntity
import com.example.data.local.OpeningStockEntity
import com.example.data.local.ProductEntity
import com.example.data.local.SmartQrMasterOperation
import com.example.data.local.UserAccountEntity
import com.example.data.local.VehicleEntity
import com.example.data.model.BatchScanStatus
import com.example.data.model.CylinderFillStatus
import com.example.data.model.CylinderLocationType
import com.example.data.model.OperationResult
import com.example.data.model.ProductCategory
import com.example.data.model.StaffFeaturePermission
import com.example.data.model.StockCalculator
import com.example.data.model.UserRole
import com.example.data.repository.CustomerCreateResult
import com.example.data.repository.CustomerMasterCoordinator
import com.example.data.repository.InventoryRepository
import com.example.data.repository.SmartQrScanMasterCoordinator
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.CustomerMasterScreen
import com.example.ui.screens.StaffDashboardScreen
import com.example.ui.theme.ConcordGasTheme
import kotlinx.coroutines.runBlocking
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

/**
 * **C&A GAS – FINAL MASTER UPDATE (v11.0.0) – 20-ITEM END-TO-END VERIFICATION SUITE**
 *
 * Covers every mandatory Section 12 test scenario:
 *  1. Admin login & full permissions
 *  2. Staff login & QR-first permissions
 *  3. Owner & Supervisor equal view-only permissions
 *  4. Create new customer with auto-generated permanent Customer ID (`CA-CUST-xxxx`)
 *  5. Search existing customer by Name, Mobile Number, and Customer ID
 *  6. Select customer by touch + Customer Profile loads Name, ID, Balance, Last Delivery, Exchanges, Pending, History
 *  7. First-time customer delivery (`FULL_CYLINDER_DELIVERY`) linked to permanent Customer ID
 *  8. Existing customer next delivery accumulating balance & history under same Customer ID
 *  9. Customer Full Exchange (`CUSTOMER_FULL_EXCHANGE`) + automatic Pending Empty shortfall tracking
 * 10. Empty Return Store — Vehicle scanning (`PENDING_STORE_RECEIPT`, Store Empty NOT inflated yet)
 * 11. Empty Return Store — Store receiving confirmation (`Vehicle Empty -1`, `Store Empty +1`, duplicate confirm blocked)
 * 12. Multiple QR scanning across LPG (Arab Gas & Emirates Gas), Oxygen, and MCG in one transaction
 * 13. Duplicate QR rejection (in-batch, already delivered, already pending store, idempotency replay)
 * 14. Duplicate customer prevention & Admin non-destructive merge re-linking ALL history
 * 15. Wrong product & wrong brand rejection (never mixes Arab Gas & Emirates Gas)
 * 16. Vehicle & Store stock reconciliation across all operations + negative stock protection
 * 17. Customer transaction history linked to permanent Customer ID across ledger & stock transactions
 * 18. Offline & online idempotent sync + conflict alert preservation
 * 19. Non-destructive Room v29 -> v30 migration preserving all historical records
 * 20. App / Dashboard duplicate removal & unified Smart QR Scan + Customer Master UI verification
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp")
class FinalMasterUpdateEndToEndTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: ConcordDatabase
    private lateinit var repository: InventoryRepository
    private lateinit var customerCoordinator: CustomerMasterCoordinator
    private lateinit var smartQrCoordinator: SmartQrScanMasterCoordinator

    private lateinit var adminUser: UserAccountEntity
    private lateinit var staffA: UserAccountEntity
    private lateinit var staffB: UserAccountEntity
    private lateinit var ownerUser: UserAccountEntity
    private lateinit var supervisorUser: UserAccountEntity

    private lateinit var vehicleA: VehicleEntity
    private lateinit var vehicleB: VehicleEntity

    private lateinit var lpg22: ProductEntity
    private lateinit var oxygen: ProductEntity
    private lateinit var mcg22: ProductEntity

    private val testDate = "2026-12-08"

    @Before
    fun setup() {
        runBlocking {
            context = ApplicationProvider.getApplicationContext()
            db = Room.inMemoryDatabaseBuilder(context, ConcordDatabase::class.java)
                .allowMainThreadQueries()
                .build()
            repository = InventoryRepository(db)
            customerCoordinator = repository.customerMasterCoordinator
            smartQrCoordinator = repository.smartQrScanMasterCoordinator

            val adminId = db.userDao().insert(
                UserAccountEntity(
                    username = "admin",
                    displayName = "C&A Admin",
                    role = UserRole.ADMIN,
                    pinHash = "1234",
                    isActive = true
                )
            )
            val staffAId = db.userDao().insert(
                UserAccountEntity(
                    username = "staff_a",
                    displayName = "Driver A",
                    role = UserRole.STAFF,
                    pinHash = "1111",
                    isActive = true
                )
            )
            val staffBId = db.userDao().insert(
                UserAccountEntity(
                    username = "staff_b",
                    displayName = "Driver B",
                    role = UserRole.STAFF,
                    pinHash = "2222",
                    isActive = true
                )
            )
            val ownerId = db.userDao().insert(
                UserAccountEntity(
                    username = "owner",
                    displayName = "C&A Owner",
                    role = UserRole.OWNER_VIEW,
                    pinHash = "9999",
                    isActive = true
                )
            )
            val supervisorId = db.userDao().insert(
                UserAccountEntity(
                    username = "supervisor",
                    displayName = "C&A Supervisor",
                    role = UserRole.SUPERVISOR,
                    pinHash = "8888",
                    isActive = true
                )
            )

            adminUser = db.userDao().getUserById(adminId)!!
            staffA = db.userDao().getUserById(staffAId)!!
            staffB = db.userDao().getUserById(staffBId)!!
            ownerUser = db.userDao().getUserById(ownerId)!!
            supervisorUser = db.userDao().getUserById(supervisorId)!!

            val vehAId = db.vehicleDao().insert(VehicleEntity(name = "Vehicle A", staffUserId = staffAId, isActive = true))
            val vehBId = db.vehicleDao().insert(VehicleEntity(name = "Vehicle B", staffUserId = staffBId, isActive = true))
            vehicleA = db.vehicleDao().getVehicleById(vehAId)!!
            vehicleB = db.vehicleDao().getVehicleById(vehBId)!!

            val lpgId = db.productDao().insert(
                ProductEntity(category = ProductCategory.COOKING_GAS, name = "LPG 22 KG", cylinderSizeKg = "22 KG", isActive = true)
            )
            val oxyId = db.productDao().insert(
                ProductEntity(category = ProductCategory.INDUSTRIAL_GAS, name = "Oxygen", cylinderSizeKg = "40 L", isActive = true)
            )
            val mcgId = db.productDao().insert(
                ProductEntity(category = ProductCategory.MCG_CUTTING_GAS, name = "MCG 22 KG", cylinderSizeKg = "22 KG", isActive = true)
            )
            lpg22 = db.productDao().getProductById(lpgId)!!
            oxygen = db.productDao().getProductById(oxyId)!!
            mcg22 = db.productDao().getProductById(mcgId)!!
        }
    }

    @After
    fun tearDown() {
        db.close()
    }

    private suspend fun seedOpening(productId: Long, vehicleId: Long? = null, full: Int = 0, empty: Int = 0) {
        db.openingStockDao().upsert(
            OpeningStockEntity(
                scope = if (vehicleId == null) "STORE" else "VEHICLE",
                vehicleId = vehicleId ?: 0L,
                productId = productId,
                openingFull = full,
                openingEmpty = empty
            )
        )
    }

    private suspend fun seedCylinder(
        qrId: String,
        product: ProductEntity,
        brand: String,
        fillStatus: CylinderFillStatus,
        location: CylinderLocationType,
        vehicle: VehicleEntity? = null,
        customerName: String = ""
    ): CylinderQrEntity {
        val entity = CylinderQrEntity(
            qrCodeId = qrId,
            companyName = brand,
            productId = product.id,
            productName = product.name,
            cylinderSize = product.cylinderSizeKg,
            gasCategory = product.category,
            fillStatus = fillStatus,
            locationType = location,
            lifecycleStatus = if (location == CylinderLocationType.CUSTOMER) "CUSTOMER_DELIVERED" else "",
            vehicleId = vehicle?.id,
            vehicleName = vehicle?.name ?: "",
            customerName = customerName,
            isActive = true
        )
        db.qrCylinderDao().insert(entity)
        return entity
    }

    private suspend fun storeBalance(productId: Long): Pair<Int, Int> {
        val openings = db.openingStockDao().getAllOpeningsOnce()
        val txs = db.transactionDao().getAllTransactionsOnce()
        return StockCalculator.currentStoreBalance(productId, openings, txs)
    }

    private suspend fun vehicleBalance(vehicleId: Long, productId: Long): Pair<Int, Int> {
        val openings = db.openingStockDao().getAllOpeningsOnce()
        val txs = db.transactionDao().getAllTransactionsOnce()
        return StockCalculator.currentVehicleBalance(vehicleId, productId, openings, txs)
    }

    // =========================================================================
    // TEST 1: Admin Login & Full Permissions
    // =========================================================================
    @Test
    fun test01_adminPermissionsFullAccess() {
        assertTrue(SmartQrScanMasterCoordinator.hasWriteAccess(adminUser.role))
        assertTrue(SmartQrScanMasterCoordinator.hasVehicleTransferAccess(adminUser.role))
        assertTrue(CustomerMasterCoordinator.canCreateCustomer(adminUser.role))
        assertTrue(CustomerMasterCoordinator.canMergeDuplicates(adminUser.role))
    }

    // =========================================================================
    // TEST 2: Staff Login & QR-First Permissions (No Duplicate Merge)
    // =========================================================================
    @Test
    fun test02_staffPermissionsQrFirstAndNoMerge() {
        assertTrue(SmartQrScanMasterCoordinator.hasWriteAccess(staffA.role))
        assertTrue(CustomerMasterCoordinator.canCreateCustomer(staffA.role))
        assertFalse(CustomerMasterCoordinator.canMergeDuplicates(staffA.role))

        // Revoking Staff QR permissions removes write access cleanly
        assertFalse(SmartQrScanMasterCoordinator.hasWriteAccess(staffA.role, emptySet()))
    }

    // =========================================================================
    // TEST 3: Owner & Supervisor Equal View-Only Permissions
    // =========================================================================
    @Test
    fun test03_ownerAndSupervisorEqualViewOnlyPermissions() {
        runBlocking {
            listOf(ownerUser, supervisorUser).forEach { viewer ->
                assertFalse(SmartQrScanMasterCoordinator.hasWriteAccess(viewer.role))
                assertFalse(SmartQrScanMasterCoordinator.hasVehicleTransferAccess(viewer.role))
                assertFalse(CustomerMasterCoordinator.canCreateCustomer(viewer.role))
                assertFalse(CustomerMasterCoordinator.canMergeDuplicates(viewer.role))

                val createRes = customerCoordinator.createCustomer(
                    actor = viewer,
                    name = "Blocked Viewer Customer",
                    mobileNumber = "0501234567"
                )
                assertTrue(createRes is CustomerCreateResult.ValidationError)

                val deliveryRes = smartQrCoordinator.commitFullCylinderDeliveryAtomic(
                    actor = viewer,
                    customerName = "Blocked Delivery",
                    sourceVehicleId = vehicleA.id,
                    qrCodeIds = listOf("CA-ANY-1"),
                    businessDate = testDate
                )
                assertTrue(deliveryRes is OperationResult.ValidationError)
            }
        }
    }

    // =========================================================================
    // TEST 4: Create New Customer with Auto-Generated Permanent Customer ID
    // =========================================================================
    @Test
    fun test04_createNewCustomerAutoGeneratesPermanentId() {
        runBlocking {
            val res = customerCoordinator.createCustomer(
                actor = staffA,
                name = "Al Madina Kitchen",
                mobileNumber = "+971 50 444 1234",
                address = "Al Quoz Industrial Area 3",
                customerType = "RESTAURANT",
                notes = "Morning deliveries preferred",
                businessDate = testDate
            )
            assertTrue(res is CustomerCreateResult.Created)
            val created = (res as CustomerCreateResult.Created).customer
            assertTrue(created.customerCode.startsWith("CA-CUST-"))
            assertEquals("Al Madina Kitchen", created.name)
            assertEquals("971504441234", created.normalizedMobile)
            assertEquals("ACTIVE", created.status)

            val persisted = db.enterprise4Dao().getCustomerById(created.id)
            assertNotNull(persisted)
            assertEquals(created.customerCode, persisted!!.customerCode)
        }
    }

    // =========================================================================
    // TEST 5: Search Existing Customer by Name, Mobile, and Customer ID
    // =========================================================================
    @Test
    fun test05_searchCustomerByNameMobileAndId() {
        runBlocking {
            val c1 = (customerCoordinator.createCustomer(
                actor = adminUser,
                name = "Gulf Star Bakery",
                mobileNumber = "055-987-6543",
                address = "Deira"
            ) as CustomerCreateResult.Created).customer
            customerCoordinator.createCustomer(
                actor = adminUser,
                name = "Oasis Metal Works",
                mobileNumber = "052-111-2222",
                address = "Sharjah"
            )

            val byName = customerCoordinator.searchCustomers("Gulf Star")
            assertEquals(1, byName.size)
            assertEquals(c1.id, byName.first().id)

            val byMobile = customerCoordinator.searchCustomers("9876543")
            assertEquals(1, byMobile.size)
            assertEquals(c1.id, byMobile.first().id)

            val byCode = customerCoordinator.searchCustomers(c1.customerCode)
            assertEquals(1, byCode.size)
            assertEquals(c1.id, byCode.first().id)
        }
    }

    // =========================================================================
    // TEST 6: Select Customer by Touch & Profile Summary in Compose UI
    // =========================================================================
    @Test
    fun test06_touchCustomerOpensCompleteProfileSummaryInUi() {
        val customer = runBlocking {
            val c = (customerCoordinator.createCustomer(
                actor = staffA,
                name = "Crescent Grill",
                mobileNumber = "0507778899",
                address = "Bur Dubai",
                customerType = "RESTAURANT"
            ) as CustomerCreateResult.Created).customer
            seedOpening(lpg22.id, vehicleA.id, full = 3, empty = 0)
            seedCylinder("CA-PROF-01", lpg22, "Arab Gas", CylinderFillStatus.FULL, CylinderLocationType.VEHICLE, vehicleA)
            smartQrCoordinator.commitFullCylinderDeliveryAtomic(
                actor = staffA,
                customerId = c.id,
                customerCode = c.customerCode,
                customerName = c.name,
                sourceVehicleId = vehicleA.id,
                qrCodeIds = listOf("CA-PROF-01"),
                businessDate = testDate
            )
            db.enterprise4Dao().getCustomerById(c.id)!!
        }

        var startedSmartQrCustomerId: Long? = null
        composeRule.setContent {
            ConcordGasTheme(darkTheme = false) {
                CustomerMasterScreen(
                    currentUser = staffA,
                    customers = listOf(customer),
                    onCreateCustomer = { name, mobile, address, type, notes, override ->
                        customerCoordinator.createCustomer(staffA, name, mobile, address, type, notes, override, testDate)
                    },
                    onLoadProfileSnapshot = { id -> customerCoordinator.loadCustomerProfileSnapshot(id) },
                    onMergeDuplicateCustomers = { p, d, r -> customerCoordinator.mergeDuplicateCustomersAtomic(staffA, p, d, r, testDate) },
                    onStartSmartQrForCustomer = { picked, _ -> startedSmartQrCustomerId = picked.id },
                    onBack = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Touch the customer row to open Customer Profile
        composeRule.onNodeWithTag("customer_master_list")
            .performScrollToNode(hasTestTag("customer_row_${customer.id}"))
        composeRule.onNodeWithTag("customer_row_${customer.id}").performClick()
        composeRule.waitForIdle()

        composeRule.waitUntil(5_000) {
            runCatching {
                composeRule.onNodeWithTag("customer_profile_card").assertExists()
                true
            }.getOrDefault(false)
        }
        composeRule.onNodeWithTag("customer_master_list")
            .performScrollToNode(hasTestTag("customer_profile_card"))
        composeRule.onNodeWithTag("customer_profile_card").assertIsDisplayed()
        assertTrue(
            composeRule.onAllNodesWithText(customer.customerCode, substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        )

        // Tap Full Delivery shortcut from profile
        composeRule.onNodeWithTag("customer_master_list")
            .performScrollToNode(hasTestTag("customer_profile_start_qr_delivery"))
        composeRule.onNodeWithTag("customer_profile_start_qr_delivery").performClick()
        composeRule.waitForIdle()
        assertEquals(customer.id, startedSmartQrCustomerId)
    }

    // =========================================================================
    // TEST 7: First-Time Customer Delivery Linked to Permanent Customer ID
    // =========================================================================
    @Test
    fun test07_firstTimeCustomerDeliveryLinksPermanentCustomerId() {
        runBlocking {
            val cust = (customerCoordinator.createCustomer(
                actor = staffA,
                name = "First Time Villa",
                mobileNumber = "0501119999",
                address = "Jumeirah 2"
            ) as CustomerCreateResult.Created).customer

            seedOpening(lpg22.id, vehicleA.id, full = 4, empty = 0)
            seedCylinder("CA-FTD-001", lpg22, "Arab Gas", CylinderFillStatus.FULL, CylinderLocationType.VEHICLE, vehicleA)

            val res = smartQrCoordinator.commitFullCylinderDeliveryAtomic(
                actor = staffA,
                customerId = cust.id,
                customerCode = cust.customerCode,
                customerName = cust.name,
                sourceVehicleId = vehicleA.id,
                qrCodeIds = listOf("CA-FTD-001"),
                businessDate = testDate
            )
            assertTrue(res is OperationResult.Success)
            assertEquals(3 to 0, vehicleBalance(vehicleA.id, lpg22.id))

            val updatedCyl = db.qrCylinderDao().getByQrCodeId("CA-FTD-001")!!
            assertEquals(CylinderLocationType.CUSTOMER, updatedCyl.locationType)
            assertEquals(cust.name, updatedCyl.customerName)

            val updatedCust = db.enterprise4Dao().getCustomerById(cust.id)!!
            assertTrue(updatedCust.lastDeliveryAtMs > 0L)

            val snapshot = customerCoordinator.loadCustomerProfileSnapshot(cust.id)!!
            assertEquals(1, snapshot.currentCylinderBalance)
            assertEquals(1, snapshot.ledgerHistory.size)
            assertEquals(cust.id, snapshot.ledgerHistory.first().customerId)
            assertEquals(cust.customerCode, snapshot.ledgerHistory.first().customerCode)
        }
    }

    // =========================================================================
    // TEST 8: Existing Customer Next Delivery Accumulates Under Same Customer ID
    // =========================================================================
    @Test
    fun test08_existingCustomerNextDeliveryAccumulatesHistory() {
        runBlocking {
            val cust = (customerCoordinator.createCustomer(
                actor = adminUser,
                name = "Repeat Hotel",
                mobileNumber = "0502223344"
            ) as CustomerCreateResult.Created).customer

            seedOpening(lpg22.id, vehicleA.id, full = 5, empty = 0)
            seedCylinder("CA-REP-001", lpg22, "Arab Gas", CylinderFillStatus.FULL, CylinderLocationType.VEHICLE, vehicleA)
            seedCylinder("CA-REP-002", lpg22, "Arab Gas", CylinderFillStatus.FULL, CylinderLocationType.VEHICLE, vehicleA)

            val d1 = smartQrCoordinator.commitFullCylinderDeliveryAtomic(
                actor = staffA,
                customerId = cust.id,
                customerCode = cust.customerCode,
                customerName = cust.name,
                sourceVehicleId = vehicleA.id,
                qrCodeIds = listOf("CA-REP-001"),
                businessDate = testDate
            )
            val d2 = smartQrCoordinator.commitFullCylinderDeliveryAtomic(
                actor = staffA,
                customerId = cust.id,
                customerCode = cust.customerCode,
                customerName = cust.name,
                sourceVehicleId = vehicleA.id,
                qrCodeIds = listOf("CA-REP-002"),
                businessDate = testDate
            )
            assertTrue(d1 is OperationResult.Success)
            assertTrue(d2 is OperationResult.Success)
            assertEquals(3 to 0, vehicleBalance(vehicleA.id, lpg22.id))

            val snapshot = customerCoordinator.loadCustomerProfileSnapshot(cust.id)!!
            assertEquals(2, snapshot.currentCylinderBalance)
            assertEquals(2, snapshot.ledgerHistory.size)
            assertTrue(snapshot.ledgerHistory.all { it.customerId == cust.id && it.customerCode == cust.customerCode })
        }
    }

    // =========================================================================
    // TEST 9: Customer Full Exchange (Full Out + Empty In + Auto Pending Empty)
    // =========================================================================
    @Test
    fun test09_customerFullExchangeWithPartialEmptyAutoTracksPendingEmpty() {
        runBlocking {
            val cust = (customerCoordinator.createCustomer(
                actor = staffA,
                name = "Spice Route Cafe",
                mobileNumber = "0563334455"
            ) as CustomerCreateResult.Created).customer

            seedOpening(lpg22.id, vehicleA.id, full = 4, empty = 0)
            seedCylinder("CA-EXF-01", lpg22, "Arab Gas", CylinderFillStatus.FULL, CylinderLocationType.VEHICLE, vehicleA)
            seedCylinder("CA-EXF-02", lpg22, "Arab Gas", CylinderFillStatus.FULL, CylinderLocationType.VEHICLE, vehicleA)
            seedCylinder("CA-EXE-01", lpg22, "Arab Gas", CylinderFillStatus.EMPTY, CylinderLocationType.CUSTOMER, customerName = cust.name)

            // Deliver 2 Full, collect only 1 Empty -> automatically logs 1 Pending Empty!
            val res = smartQrCoordinator.commitCustomerFullExchangeAtomic(
                actor = staffA,
                customerId = cust.id,
                customerCode = cust.customerCode,
                customerName = cust.name,
                sourceVehicleId = vehicleA.id,
                fullQrCodeIds = listOf("CA-EXF-01", "CA-EXF-02"),
                emptyQrCodeIds = listOf("CA-EXE-01"),
                businessDate = testDate
            )
            assertTrue(res is OperationResult.Success)
            assertEquals(2 to 1, vehicleBalance(vehicleA.id, lpg22.id))
            assertEquals(CylinderLocationType.CUSTOMER, db.qrCylinderDao().getByQrCodeId("CA-EXF-01")!!.locationType)
            assertEquals(CylinderLocationType.VEHICLE, db.qrCylinderDao().getByQrCodeId("CA-EXE-01")!!.locationType)
            assertEquals(vehicleA.id, db.qrCylinderDao().getByQrCodeId("CA-EXE-01")!!.vehicleId)

            val snapshot = customerCoordinator.loadCustomerProfileSnapshot(cust.id)!!
            assertEquals(1, snapshot.previousExchangesCount)
            assertEquals(1, snapshot.totalPendingEmptyQty)
            assertEquals(cust.id, snapshot.pendingEmptyRecords.first().customerId)
        }
    }

    // =========================================================================
    // TEST 10: Empty Return Store — Vehicle Scanning (Phase 1 Pending Receipt)
    // =========================================================================
    @Test
    fun test10_emptyReturnStoreVehicleScanningPendingUntilStoreConfirm() {
        runBlocking {
            seedOpening(lpg22.id, null, full = 2, empty = 5)
            seedOpening(lpg22.id, vehicleA.id, full = 0, empty = 3)
            seedCylinder("CA-ERS-01", lpg22, "Arab Gas", CylinderFillStatus.EMPTY, CylinderLocationType.VEHICLE, vehicleA)

            val submit = smartQrCoordinator.submitEmptyReturnStorePendingAtomic(
                actor = staffA,
                sourceVehicleId = vehicleA.id,
                qrCodeIds = listOf("CA-ERS-01"),
                businessDate = testDate
            )
            assertTrue(submit is OperationResult.Success)

            // Store Empty MUST NOT inflate yet; Vehicle Empty stays 3 until Store confirms
            assertEquals(2 to 5, storeBalance(lpg22.id))
            assertEquals(0 to 3, vehicleBalance(vehicleA.id, lpg22.id))

            val pending = db.customerMasterDao().getActivePendingEmptyStoreReturnByQr("CA-ERS-01")
            assertNotNull(pending)
            assertEquals("PENDING_STORE_RECEIPT", pending!!.status)

            // Duplicate pending submission for the same QR must be blocked!
            val dupSubmit = smartQrCoordinator.submitEmptyReturnStorePendingAtomic(
                actor = staffA,
                sourceVehicleId = vehicleA.id,
                qrCodeIds = listOf("CA-ERS-01"),
                businessDate = testDate
            )
            assertTrue(dupSubmit is OperationResult.ValidationError)
        }
    }

    // =========================================================================
    // TEST 11: Empty Return Store — Store Receiving Confirmation (Phase 2)
    // =========================================================================
    @Test
    fun test11_emptyReturnStoreConfirmationReconcilesVehicleAndStore() {
        runBlocking {
            seedOpening(lpg22.id, null, full = 2, empty = 5)
            seedOpening(lpg22.id, vehicleA.id, full = 0, empty = 3)
            seedCylinder("CA-ERS-02", lpg22, "Arab Gas", CylinderFillStatus.EMPTY, CylinderLocationType.VEHICLE, vehicleA)

            val phase1 = smartQrCoordinator.submitEmptyReturnStorePendingAtomic(
                actor = staffA,
                sourceVehicleId = vehicleA.id,
                qrCodeIds = listOf("CA-ERS-02"),
                businessDate = testDate
            )
            assertTrue(phase1 is OperationResult.Success)

            val phase2 = smartQrCoordinator.confirmEmptyReturnStoreReceiptAtomic(
                storeActor = adminUser,
                rawQrCodeId = "CA-ERS-02",
                businessDate = testDate
            )
            assertTrue(phase2 is OperationResult.Success)

            // Vehicle Empty -1 (3 -> 2), Store Empty +1 (5 -> 6)
            assertEquals(0 to 2, vehicleBalance(vehicleA.id, lpg22.id))
            assertEquals(2 to 6, storeBalance(lpg22.id))
            assertEquals(CylinderLocationType.MAIN_STORE, db.qrCylinderDao().getByQrCodeId("CA-ERS-02")!!.locationType)

            // Duplicate Store confirmation must be rejected!
            val dupConfirm = smartQrCoordinator.confirmEmptyReturnStoreReceiptAtomic(
                storeActor = adminUser,
                rawQrCodeId = "CA-ERS-02",
                businessDate = testDate
            )
            assertTrue(dupConfirm is OperationResult.ValidationError)
            assertEquals(2 to 6, storeBalance(lpg22.id))
        }
    }

    // =========================================================================
    // TEST 12: Multiple QR Scanning Across Brands & Categories in One Transaction
    // =========================================================================
    @Test
    fun test12_multipleQrBatchDeliveryAndExchangeAcrossProductsAndBrands() {
        runBlocking {
            val cust = (customerCoordinator.createCustomer(
                actor = adminUser,
                name = "Industrial Hub LLC",
                mobileNumber = "0508887766",
                customerType = "INDUSTRIAL"
            ) as CustomerCreateResult.Created).customer

            listOf(lpg22, oxygen, mcg22).forEach { prod ->
                seedOpening(prod.id, vehicleA.id, full = 5, empty = 0)
            }
            val qrs = listOf(
                seedCylinder("CA-MULTI-ARAB", lpg22, "Arab Gas", CylinderFillStatus.FULL, CylinderLocationType.VEHICLE, vehicleA).qrCodeId,
                seedCylinder("CA-MULTI-EMIR", lpg22, "Emirates Gas", CylinderFillStatus.FULL, CylinderLocationType.VEHICLE, vehicleA).qrCodeId,
                seedCylinder("CA-MULTI-OXY", oxygen, "C&A Industrial", CylinderFillStatus.FULL, CylinderLocationType.VEHICLE, vehicleA).qrCodeId,
                seedCylinder("CA-MULTI-MCG", mcg22, "C&A MCG", CylinderFillStatus.FULL, CylinderLocationType.VEHICLE, vehicleA).qrCodeId
            )

            val res = smartQrCoordinator.commitFullCylinderDeliveryAtomic(
                actor = staffA,
                customerId = cust.id,
                customerCode = cust.customerCode,
                customerName = cust.name,
                sourceVehicleId = vehicleA.id,
                qrCodeIds = qrs,
                businessDate = testDate
            )
            assertTrue(res is OperationResult.Success)
            assertEquals(3 to 0, vehicleBalance(vehicleA.id, lpg22.id))
            assertEquals(4 to 0, vehicleBalance(vehicleA.id, oxygen.id))
            assertEquals(4 to 0, vehicleBalance(vehicleA.id, mcg22.id))

            val snapshot = customerCoordinator.loadCustomerProfileSnapshot(cust.id)!!
            assertEquals(4, snapshot.currentCylinderBalance)
        }
    }

    // =========================================================================
    // TEST 13: Duplicate QR Rejection (Batch, Already Delivered, Replay Key)
    // =========================================================================
    @Test
    fun test13_duplicateQrRejectionAndIdempotencyProtection() {
        runBlocking {
            seedOpening(lpg22.id, vehicleA.id, full = 3, empty = 0)
            seedCylinder("CA-DUP-100", lpg22, "Arab Gas", CylinderFillStatus.FULL, CylinderLocationType.VEHICLE, vehicleA)

            val dupValidation = smartQrCoordinator.validateQrForOperation(
                operation = SmartQrMasterOperation.FULL_CYLINDER_DELIVERY,
                rawQrCodeId = "CA-DUP-100",
                actor = staffA,
                alreadyScannedQrIds = setOf("CA-DUP-100"),
                sourceVehicleId = vehicleA.id
            )
            assertEquals(BatchScanStatus.DUPLICATE, dupValidation.status)

            val dupBatchCommit = smartQrCoordinator.commitFullCylinderDeliveryAtomic(
                actor = staffA,
                customerName = "Dup Test Customer",
                sourceVehicleId = vehicleA.id,
                qrCodeIds = listOf("CA-DUP-100", "CA-DUP-100"),
                businessDate = testDate
            )
            assertTrue(dupBatchCommit is OperationResult.ValidationError)

            // Valid single commit with fixed idempotency key
            val firstCommit = smartQrCoordinator.commitFullCylinderDeliveryAtomic(
                actor = staffA,
                customerName = "Dup Test Customer",
                sourceVehicleId = vehicleA.id,
                qrCodeIds = listOf("CA-DUP-100"),
                businessDate = testDate,
                idempotencyKey = "FIXED-KEY-DUP-100"
            )
            assertTrue(firstCommit is OperationResult.Success)
            assertEquals(2 to 0, vehicleBalance(vehicleA.id, lpg22.id))

            // Replay with same idempotency key is strictly rejected and does NOT deduct stock twice
            val replay = smartQrCoordinator.commitFullCylinderDeliveryAtomic(
                actor = staffA,
                customerName = "Dup Test Customer",
                sourceVehicleId = vehicleA.id,
                qrCodeIds = listOf("CA-DUP-100"),
                businessDate = testDate,
                idempotencyKey = "FIXED-KEY-DUP-100"
            )
            assertTrue(replay is OperationResult.ValidationError)
            assertEquals(2 to 0, vehicleBalance(vehicleA.id, lpg22.id))

            // Scanning the already-delivered QR again with a new key is rejected!
            val secondDelivery = smartQrCoordinator.commitFullCylinderDeliveryAtomic(
                actor = staffA,
                customerName = "Another Customer",
                sourceVehicleId = vehicleA.id,
                qrCodeIds = listOf("CA-DUP-100"),
                businessDate = testDate
            )
            assertTrue(secondDelivery is OperationResult.ValidationError)
        }
    }

    // =========================================================================
    // TEST 14: Duplicate Customer Prevention & Admin Non-Destructive Merge
    // =========================================================================
    @Test
    fun test14_duplicateCustomerPreventionAndAdminNonDestructiveMerge() {
        runBlocking {
            val primary = (customerCoordinator.createCustomer(
                actor = adminUser,
                name = "Al Barsha Restaurant",
                mobileNumber = "050-555-0001",
                address = "Al Barsha 1"
            ) as CustomerCreateResult.Created).customer

            // Staff attempting to create same name or same mobile gets DuplicateWarning
            val dupByName = customerCoordinator.createCustomer(
                actor = staffA,
                name = "al barsha restaurant",
                mobileNumber = "050-999-8888"
            )
            assertTrue(dupByName is CustomerCreateResult.DuplicateWarning)

            val dupByMobile = customerCoordinator.createCustomer(
                actor = staffA,
                name = "Barsha Kitchen",
                mobileNumber = "0505550001"
            )
            assertTrue(dupByMobile is CustomerCreateResult.DuplicateWarning)

            // Admin explicitly overrides to create a legacy duplicate record, then commits a delivery on it
            val duplicate = (customerCoordinator.createCustomer(
                actor = adminUser,
                name = "Al Barsha Restaurant Old",
                mobileNumber = "050-555-0001",
                allowDuplicateOverrideByAdmin = true
            ) as CustomerCreateResult.Created).customer

            seedOpening(lpg22.id, vehicleA.id, full = 4, empty = 0)
            seedCylinder("CA-MRG-01", lpg22, "Arab Gas", CylinderFillStatus.FULL, CylinderLocationType.VEHICLE, vehicleA)
            seedCylinder("CA-MRG-02", lpg22, "Arab Gas", CylinderFillStatus.FULL, CylinderLocationType.VEHICLE, vehicleA)

            smartQrCoordinator.commitFullCylinderDeliveryAtomic(
                actor = staffA,
                customerId = primary.id,
                customerCode = primary.customerCode,
                customerName = primary.name,
                sourceVehicleId = vehicleA.id,
                qrCodeIds = listOf("CA-MRG-01"),
                businessDate = testDate
            )
            smartQrCoordinator.commitFullCylinderDeliveryAtomic(
                actor = staffA,
                customerId = duplicate.id,
                customerCode = duplicate.customerCode,
                customerName = duplicate.name,
                sourceVehicleId = vehicleA.id,
                qrCodeIds = listOf("CA-MRG-02"),
                createPendingEmpty = true,
                businessDate = testDate
            )

            // Staff merge must be blocked!
            val staffMergeBlocked = customerCoordinator.mergeDuplicateCustomersAtomic(
                admin = staffA,
                primaryCustomerId = primary.id,
                duplicateCustomerId = duplicate.id,
                reason = "Unauthorized attempt",
                businessDate = testDate
            )
            assertTrue(staffMergeBlocked is OperationResult.ValidationError)

            // Admin non-destructive merge re-links ALL transactions, ledger, pending empties, and cylinders!
            val adminMerge = customerCoordinator.mergeDuplicateCustomersAtomic(
                admin = adminUser,
                primaryCustomerId = primary.id,
                duplicateCustomerId = duplicate.id,
                reason = "Consolidating duplicate branch profile",
                businessDate = testDate
            )
            assertTrue(adminMerge is OperationResult.Success)

            val mergedEntity = db.enterprise4Dao().getCustomerById(duplicate.id)!!
            assertEquals("MERGED", mergedEntity.status)
            assertEquals(primary.id, mergedEntity.mergedIntoCustomerId)

            val primarySnapshot = customerCoordinator.loadCustomerProfileSnapshot(primary.id)!!
            assertEquals(2, primarySnapshot.currentCylinderBalance)
            assertEquals(2, primarySnapshot.ledgerHistory.size)
            assertEquals(2, primarySnapshot.stockTransactions.size)
            assertEquals(1, primarySnapshot.totalPendingEmptyQty)
            assertTrue(primarySnapshot.ledgerHistory.all { it.customerId == primary.id && it.customerCode == primary.customerCode })
        }
    }

    // =========================================================================
    // TEST 15: Wrong Product & Wrong Brand Rejection (Arab Gas vs Emirates Gas)
    // =========================================================================
    @Test
    fun test15_wrongProductAndWrongBrandNeverMixed() {
        runBlocking {
            seedCylinder("CA-OXY-90", oxygen, "C&A Industrial", CylinderFillStatus.FULL, CylinderLocationType.VEHICLE, vehicleA)
            seedCylinder("CA-EMIR-90", lpg22, "Emirates Gas", CylinderFillStatus.FULL, CylinderLocationType.VEHICLE, vehicleA)

            val wrongProduct = smartQrCoordinator.validateQrForOperation(
                operation = SmartQrMasterOperation.FULL_CYLINDER_DELIVERY,
                rawQrCodeId = "CA-OXY-90",
                actor = staffA,
                sourceVehicleId = vehicleA.id,
                expectedProductId = lpg22.id
            )
            assertEquals(BatchScanStatus.PRODUCT_MISMATCH, wrongProduct.status)

            val wrongBrand = smartQrCoordinator.validateQrForOperation(
                operation = SmartQrMasterOperation.FULL_CYLINDER_DELIVERY,
                rawQrCodeId = "CA-EMIR-90",
                actor = staffA,
                sourceVehicleId = vehicleA.id,
                expectedProductId = lpg22.id,
                expectedBrand = "Arab Gas"
            )
            assertEquals(BatchScanStatus.PRODUCT_MISMATCH, wrongBrand.status)
            assertTrue(wrongBrand.reason.contains("Wrong brand", ignoreCase = true))
        }
    }

    // =========================================================================
    // TEST 16: Full Vehicle & Store Stock Reconciliation + Negative Stock Block
    // =========================================================================
    @Test
    fun test16_vehicleAndStoreStockReconciliationAndNegativeStockPrevention() {
        runBlocking {
            // Start: Store(Full=4, Empty=2), VehicleA(Full=0, Empty=0), VehicleB(Full=0, Empty=0)
            seedOpening(lpg22.id, null, full = 4, empty = 2)
            seedOpening(lpg22.id, vehicleA.id, full = 0, empty = 0)
            seedOpening(lpg22.id, vehicleB.id, full = 0, empty = 0)

            seedCylinder("CA-REC-F1", lpg22, "Arab Gas", CylinderFillStatus.FULL, CylinderLocationType.MAIN_STORE)
            seedCylinder("CA-REC-F2", lpg22, "Arab Gas", CylinderFillStatus.FULL, CylinderLocationType.MAIN_STORE)
            seedCylinder("CA-REC-E1", lpg22, "Arab Gas", CylinderFillStatus.EMPTY, CylinderLocationType.MAIN_STORE)
            seedCylinder("CA-REC-CE1", lpg22, "Arab Gas", CylinderFillStatus.EMPTY, CylinderLocationType.CUSTOMER, customerName = "Reconcile Buyer")

            // 1. Store -> VehicleA (2 Full)
            assertTrue(
                smartQrCoordinator.commitFullStoreExchangeAtomic(
                    adminUser, vehicleA.id, listOf("CA-REC-F1", "CA-REC-F2"), businessDate = testDate
                ) is OperationResult.Success
            )
            assertEquals(2 to 2, storeBalance(lpg22.id))
            assertEquals(2 to 0, vehicleBalance(vehicleA.id, lpg22.id))

            // 2. Store -> VehicleA (1 Empty)
            assertTrue(
                smartQrCoordinator.commitLoadingEmptyAtomic(
                    adminUser, vehicleA.id, listOf("CA-REC-E1"), businessDate = testDate
                ) is OperationResult.Success
            )
            assertEquals(2 to 1, storeBalance(lpg22.id))
            assertEquals(2 to 1, vehicleBalance(vehicleA.id, lpg22.id))

            // 3. VehicleA -> Customer Exchange (1 Full out, 1 Empty in)
            assertTrue(
                smartQrCoordinator.commitCustomerFullExchangeAtomic(
                    actor = staffA,
                    customerName = "Reconcile Buyer",
                    sourceVehicleId = vehicleA.id,
                    fullQrCodeIds = listOf("CA-REC-F1"),
                    emptyQrCodeIds = listOf("CA-REC-CE1"),
                    businessDate = testDate
                ) is OperationResult.Success
            )
            assertEquals(1 to 2, vehicleBalance(vehicleA.id, lpg22.id))

            // 4. VehicleA -> Store Empty Return (2-phase: submit + confirm)
            assertTrue(
                smartQrCoordinator.submitEmptyReturnStorePendingAtomic(
                    staffA, vehicleA.id, listOf("CA-REC-CE1"), businessDate = testDate
                ) is OperationResult.Success
            )
            assertTrue(
                smartQrCoordinator.confirmEmptyReturnStoreReceiptAtomic(
                    adminUser, "CA-REC-CE1", businessDate = testDate
                ) is OperationResult.Success
            )
            assertEquals(1 to 1, vehicleBalance(vehicleA.id, lpg22.id))
            assertEquals(2 to 2, storeBalance(lpg22.id))

            // 5. VehicleA -> VehicleB Transfer (1 Full, 1 Empty)
            assertTrue(
                smartQrCoordinator.commitVehicleToVehicleTransferAtomic(
                    adminUser, vehicleA.id, vehicleB.id, listOf("CA-REC-F2", "CA-REC-E1"), businessDate = testDate
                ) is OperationResult.Success
            )
            assertEquals(0 to 0, vehicleBalance(vehicleA.id, lpg22.id))
            assertEquals(1 to 1, vehicleBalance(vehicleB.id, lpg22.id))

            // 6. Negative stock block: VehicleA has 0 Full; attempting delivery with a cylinder assigned to VehicleA fails
            seedCylinder("CA-REC-ZERO", lpg22, "Arab Gas", CylinderFillStatus.FULL, CylinderLocationType.VEHICLE, vehicleA)
            val negRes = smartQrCoordinator.commitFullCylinderDeliveryAtomic(
                actor = staffA,
                customerName = "Zero Stock Check",
                sourceVehicleId = vehicleA.id,
                qrCodeIds = listOf("CA-REC-ZERO"),
                businessDate = testDate
            )
            assertTrue(negRes is OperationResult.ValidationError)
            assertEquals(0 to 0, vehicleBalance(vehicleA.id, lpg22.id))
        }
    }

    // =========================================================================
    // TEST 17: Customer Transaction History Permanently Linked to Customer ID
    // =========================================================================
    @Test
    fun test17_customerHistoryLinkedToPermanentCustomerIdAcrossTables() {
        runBlocking {
            val cust = (customerCoordinator.createCustomer(
                actor = staffA,
                name = "Marina Seafood",
                mobileNumber = "0546667788"
            ) as CustomerCreateResult.Created).customer

            seedOpening(lpg22.id, vehicleA.id, full = 3, empty = 0)
            seedCylinder("CA-HIST-01", lpg22, "Arab Gas", CylinderFillStatus.FULL, CylinderLocationType.VEHICLE, vehicleA)
            seedCylinder("CA-HIST-E1", lpg22, "Arab Gas", CylinderFillStatus.EMPTY, CylinderLocationType.CUSTOMER, customerName = cust.name)

            assertTrue(
                smartQrCoordinator.commitFullCylinderDeliveryAtomic(
                    actor = staffA,
                    customerId = cust.id,
                    customerCode = cust.customerCode,
                    customerName = cust.name,
                    sourceVehicleId = vehicleA.id,
                    qrCodeIds = listOf("CA-HIST-01"),
                    businessDate = testDate
                ) is OperationResult.Success
            )
            assertTrue(
                smartQrCoordinator.commitAuthorizedEmptyCollectionAtomic(
                    actor = staffA,
                    customerName = cust.name,
                    receivingVehicleId = vehicleA.id,
                    qrCodeIds = listOf("CA-HIST-E1"),
                    customerId = cust.id,
                    customerCode = cust.customerCode,
                    businessDate = testDate
                ) is OperationResult.Success
            )

            val txs = db.customerMasterDao().getTransactionsForCustomerOnce(cust.id, cust.name)
            val ledgers = db.customerMasterDao().getLedgerForCustomerOnce(cust.id, cust.name)
            assertEquals(2, txs.size)
            assertEquals(2, ledgers.size)
            assertTrue(txs.all { it.customerId == cust.id && it.customerCode == cust.customerCode })
            assertTrue(ledgers.all { it.customerId == cust.id && it.customerCode == cust.customerCode })
        }
    }

    // =========================================================================
    // TEST 18: Offline & Online Idempotent Sync + Conflict Protection
    // =========================================================================
    @Test
    fun test18_offlineQueueSyncForCustomerDeliveryIdempotentAndConflictSafe() {
        runBlocking {
            val cust = (customerCoordinator.createCustomer(
                actor = staffA,
                name = "Desert Camp",
                mobileNumber = "0581231234"
            ) as CustomerCreateResult.Created).customer

            seedOpening(lpg22.id, vehicleA.id, full = 3, empty = 0)
            seedCylinder("CA-OFFD-01", lpg22, "Arab Gas", CylinderFillStatus.FULL, CylinderLocationType.VEHICLE, vehicleA)
            seedCylinder("CA-OFFD-CONF", lpg22, "Arab Gas", CylinderFillStatus.FULL, CylinderLocationType.VEHICLE, vehicleB)

            assertTrue(
                smartQrCoordinator.enqueueOfflineOperation(
                    actor = staffA,
                    operation = SmartQrMasterOperation.FULL_CYLINDER_DELIVERY,
                    qrCodeIds = listOf("CA-OFFD-01"),
                    sourceVehicleId = vehicleA.id,
                    customerName = cust.name,
                    customerId = cust.id,
                    customerCode = cust.customerCode,
                    businessDate = testDate,
                    idempotencyKey = "OFF-DEL-01"
                ) is OperationResult.Success
            )
            assertTrue(
                smartQrCoordinator.enqueueOfflineOperation(
                    actor = staffA,
                    operation = SmartQrMasterOperation.FULL_CYLINDER_DELIVERY,
                    qrCodeIds = listOf("CA-OFFD-CONF"),
                    sourceVehicleId = vehicleA.id,
                    customerName = cust.name,
                    customerId = cust.id,
                    customerCode = cust.customerCode,
                    businessDate = testDate,
                    idempotencyKey = "OFF-DEL-CONF"
                ) is OperationResult.Success
            )

            val report = smartQrCoordinator.syncPendingOfflineQueue(adminUser)
            assertEquals(2, report.processedCount)
            assertEquals(1, report.syncedCount)
            assertEquals(1, report.conflictCount)
            assertEquals(2 to 0, vehicleBalance(vehicleA.id, lpg22.id))
            assertEquals(vehicleB.id, db.qrCylinderDao().getByQrCodeId("CA-OFFD-CONF")!!.vehicleId)
            assertTrue(db.antiTheftDao().getAllAlertsOnce().any { it.alertType == AntiTheftAlertType.OFFLINE_CONFLICT })

            // Re-syncing does nothing and preserves exact balance
            val report2 = smartQrCoordinator.syncPendingOfflineQueue(adminUser)
            assertEquals(0, report2.processedCount)
            assertEquals(2 to 0, vehicleBalance(vehicleA.id, lpg22.id))
        }
    }

    // =========================================================================
    // TEST 19: Non-Destructive Room v29 -> v30 Migration & Data Preservation
    // =========================================================================
    @Test
    fun test19_roomMigration29To30PreservesExistingDataAndAddsCustomerMasterSchema() {
        val dbName = "migration_29_30_test_${System.currentTimeMillis()}.db"
        val factory = FrameworkSQLiteOpenHelperFactory()
        val helper = factory.create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(29) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL("CREATE TABLE enterprise_customers (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, customerCode TEXT NOT NULL, name TEXT NOT NULL)")
                        db.execSQL("INSERT INTO enterprise_customers (customerCode, name) VALUES ('CA-CUST-0001', 'Legacy VIP Buyer')")
                        db.execSQL("CREATE TABLE stock_transactions (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, businessDate TEXT NOT NULL)")
                        db.execSQL("INSERT INTO stock_transactions (businessDate) VALUES ('2026-12-01')")
                        db.execSQL("CREATE TABLE customer_empty_pending_records (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, customerName TEXT NOT NULL)")
                        db.execSQL("INSERT INTO customer_empty_pending_records (customerName) VALUES ('Legacy VIP Buyer')")
                        db.execSQL("CREATE TABLE smart_qr_movement_ledger (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, transactionId TEXT NOT NULL)")
                        db.execSQL("INSERT INTO smart_qr_movement_ledger (transactionId) VALUES ('LEGACY-TX-1')")
                        db.execSQL("CREATE TABLE smart_qr_offline_queue (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, idempotencyKey TEXT NOT NULL)")
                        db.execSQL("INSERT INTO smart_qr_offline_queue (idempotencyKey) VALUES ('LEGACY-OFF-1')")
                    }
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
                })
                .build()
        )
        val rawDb = helper.writableDatabase
        ConcordDatabase.MIGRATION_29_30.migrate(rawDb)

        // Existing rows preserved intact with new non-destructive columns available
        rawDb.query("SELECT customerCode, name, lastDeliveryAtMs, mergedIntoCustomerId FROM enterprise_customers").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("CA-CUST-0001", c.getString(0))
            assertEquals("Legacy VIP Buyer", c.getString(1))
            assertEquals(0L, c.getLong(2))
            assertTrue(c.isNull(3))
        }
        rawDb.query("SELECT businessDate, customerId, customerCode FROM stock_transactions").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("2026-12-01", c.getString(0))
            assertTrue(c.isNull(1))
            assertEquals("", c.getString(2))
        }
        listOf("customer_merge_audit", "smart_qr_pending_empty_store_returns").forEach { tbl ->
            rawDb.query("SELECT name FROM sqlite_master WHERE type='table' AND name='$tbl'").use { c ->
                assertTrue("Table $tbl must exist after MIGRATION_29_30", c.moveToFirst())
            }
        }
        rawDb.close()
        helper.close()
        context.deleteDatabase(dbName)
    }

    // =========================================================================
    // TEST 20: Dashboard Duplicate Removal & Unified Customer + Smart QR UI
    // =========================================================================
    @Test
    fun test20a_adminDashboardRemovesDuplicateSmartExchangeAndExposesCustomerMaster() {
        var openedCustomers = false
        var openedSmartQr = false
        composeRule.setContent {
            ConcordGasTheme(darkTheme = false) {
                AdminDashboardScreen(
                    adminName = adminUser.displayName,
                    selectedDate = testDate,
                    summary = null,
                    isReadOnly = false,
                    viewerRole = UserRole.ADMIN,
                    onDateSelected = {},
                    onOpenInventory = {},
                    onOpenStore = {},
                    onOpenVehicles = {},
                    onOpenVehicleDetail = {},
                    onOpenReports = {},
                    onOpenQrSmartScan = { openedSmartQr = true },
                    onOpenCustomerMaster = { openedCustomers = true },
                    onLogout = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Duplicate standalone Smart Exchange card MUST NOT exist on Admin Dashboard
        composeRule.onNodeWithTag("cagas_unified_smart_exchange_dashboard_card").assertDoesNotExist()
        composeRule.onNodeWithTag("admin_open_smart_exchange").assertDoesNotExist()

        composeRule.onNodeWithTag("admin_dashboard_lazy_list")
            .performScrollToNode(hasTestTag("dashboard_premium_quick_actions"))
        composeRule.onNodeWithTag("quick_action_smart_qr_scan").assertIsDisplayed().performClick()
        assertTrue(openedSmartQr)

        composeRule.onNodeWithTag("quick_action_customers").assertIsDisplayed().performClick()
        assertTrue(openedCustomers)
    }

    @Test
    fun test20b_staffDashboardRemovesDuplicateCardsAndExposesQrFirstAndCustomers() {
        var openedCustomers = false
        var openedCreateCustomer = false
        var openedOp: SmartQrMasterOperation? = null
        composeRule.setContent {
            ConcordGasTheme(darkTheme = false) {
                StaffDashboardScreen(
                    staffUser = staffA,
                    assignedVehicle = vehicleA,
                    selectedDate = testDate,
                    vehicleRows = emptyList(),
                    storeRows = emptyList(),
                    products = listOf(lpg22),
                    allVehicles = listOf(vehicleA, vehicleB),
                    allTransactions = emptyList(),
                    allowedFeatures = StaffFeaturePermission.entries.toSet(),
                    onDateSelected = {},
                    onRecordTransaction = { _, _, _, _, _, _, _ -> },
                    onOpenSimpleQrScanner = {},
                    onOpenCustomerMaster = { openedCustomers = true },
                    onCreateNewCustomer = { openedCreateCustomer = true },
                    onOpenSmartQrOperation = { op -> openedOp = op },
                    onLogout = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Duplicate standalone Smart Exchange card & old duplicate strip MUST NOT exist
        composeRule.onNodeWithTag("staff_unified_smart_exchange_dashboard_card").assertDoesNotExist()
        composeRule.onNodeWithTag("staff_qr_only_operations_strip").assertDoesNotExist()

        composeRule.onNodeWithTag("staff_open_customer_master").assertIsDisplayed().performClick()
        assertTrue(openedCustomers)

        composeRule.onNodeWithTag("staff_create_new_customer").assertIsDisplayed().performClick()
        assertTrue(openedCreateCustomer)

        composeRule.onNodeWithTag("staff_qr_quick_full_delivery").assertIsDisplayed().performClick()
        assertEquals(SmartQrMasterOperation.FULL_CYLINDER_DELIVERY, openedOp)
    }

    @Test
    fun test20c_ownerAndSupervisorHaveEqualViewOnlyDashboardAccess() {
        var viewerOpenedCustomers = false
        composeRule.setContent {
            ConcordGasTheme(darkTheme = false) {
                AdminDashboardScreen(
                    adminName = supervisorUser.displayName,
                    selectedDate = testDate,
                    summary = null,
                    isReadOnly = true,
                    viewerRole = UserRole.SUPERVISOR,
                    onDateSelected = {},
                    onOpenInventory = {},
                    onOpenStore = {},
                    onOpenVehicles = {},
                    onOpenVehicleDetail = {},
                    onOpenReports = {},
                    onOpenCustomerMaster = { viewerOpenedCustomers = true },
                    onLogout = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("admin_dashboard_lazy_list")
            .performScrollToNode(hasTestTag("dashboard_premium_quick_actions"))
        composeRule.onNodeWithTag("quick_action_customers_view").assertIsDisplayed().performClick()
        assertTrue(viewerOpenedCustomers)
        composeRule.onNodeWithTag("quick_action_smart_qr_view").assertIsDisplayed()
        composeRule.onNodeWithTag("quick_action_smart_qr_scan").assertDoesNotExist()
    }
}
