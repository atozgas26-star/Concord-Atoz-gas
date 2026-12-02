package com.example

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.ConcordDatabase
import com.example.data.local.UserAccountEntity
import com.example.data.local.VehicleEntity
import com.example.data.model.BatchScanStatus
import com.example.data.model.CustomerChangeMode
import com.example.data.model.CustomerExchangeItem
import com.example.data.model.CylinderFillStatus
import com.example.data.model.CylinderLocationType
import com.example.data.model.OperationResult
import com.example.data.model.ProductCategory
import com.example.data.model.QrOperationCategory
import com.example.data.model.QrStockAdjustmentMode
import com.example.data.model.SmartQrBatchWorkflow
import com.example.data.model.StaffFeaturePermission
import com.example.data.model.StockCalculator
import com.example.data.model.TransactionType
import com.example.data.model.UserRole
import com.example.data.repository.InventoryRepository
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.QrDedicatedScannerScreen
import com.example.ui.screens.QrScanHubScreen
import com.example.ui.screens.StaffDashboardScreen
import com.example.ui.theme.ConcordGasTheme
import kotlinx.coroutines.runBlocking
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
 * Comprehensive verification suite for C&A GAS v5.7.0 Dashboard & QR Security Update:
 * 1. Dashboard-only removal of Smart Batch QR (Staff & Admin Dashboards)
 * 2. Smart Batch QR preservation inside authorized workflows (QrScanHubScreen + QrSmartWorkflowCoordinator)
 * 3. Admin-only lock on all 11 Vehicle Operations (Quick Cylinder Entries) — UI + Backend RBAC + Admin PIN + Audit Logs + Owner Read-Only
 * 4. Normal QR Cylinder Linking directly by Admin (UI + Backend), duplicate rejection, Staff restriction, and stock/history preservation
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DashboardAndQrSecurityUpdateTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: ConcordDatabase
    private lateinit var repository: InventoryRepository

    private val testDate = "2026-12-01"
    private val adminPin = "9999"

    @Before
    fun setUp() = runTest {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, ConcordDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = InventoryRepository(db)
        repository.initializeDatabase()
        val admin = adminUser()
        // Set known Admin PIN in test DB using production PBKDF2 hashing path
        val pinUpdate = repository.updateUserPin(admin.id, adminPin, admin.displayName)
        assertTrue("Setting test Admin PIN must succeed: $pinUpdate", pinUpdate is OperationResult.Success)
    }

    @After
    fun tearDown() {
        db.close()
    }

    private suspend fun adminUser(): UserAccountEntity =
        db.userDao().getAllUsersOnce().first { it.role == UserRole.ADMIN }

    private suspend fun staffUser(): UserAccountEntity =
        db.userDao().getAllUsersOnce().first { it.role == UserRole.STAFF && it.isActive }

    private suspend fun ownerUser(): UserAccountEntity =
        db.userDao().getAllUsersOnce().firstOrNull { it.role == UserRole.OWNER_VIEW }
            ?: UserAccountEntity(
                id = 9901L,
                username = "owner",
                displayName = "Owner View",
                pinHash = "hash",
                role = UserRole.OWNER_VIEW
            )

    private suspend fun vehicles(): List<VehicleEntity> =
        db.vehicleDao().getAllVehiclesOnce().filter { it.isActive }

    private suspend fun vehicleFor(staff: UserAccountEntity): VehicleEntity =
        db.vehicleDao().getVehicleByStaffUserId(staff.id) ?: vehicles().first()

    private suspend fun lpgProductId(): Long {
        val active = db.productDao().getAllProductsOnce().filter { it.isActive }
        return active.firstOrNull { it.category == ProductCategory.COOKING_GAS }?.id ?: active.first().id
    }

    private suspend fun industrialProductId(): Long {
        val active = db.productDao().getAllProductsOnce().filter { it.isActive }
        return active.firstOrNull { it.category != ProductCategory.COOKING_GAS }?.id ?: active.last().id
    }

    private suspend fun storeBalanceFor(productId: Long): Pair<Int, Int> {
        val openings = db.openingStockDao().getAllOpeningsOnce()
        val txs = db.transactionDao().getAllTransactionsOnce()
        return StockCalculator.currentStoreBalance(productId, openings, txs)
    }

    private suspend fun vehicleBalanceFor(vehicleId: Long, productId: Long): Pair<Int, Int> {
        val openings = db.openingStockDao().getAllOpeningsOnce()
        val txs = db.transactionDao().getAllTransactionsOnce()
        return StockCalculator.currentVehicleBalance(vehicleId, productId, openings, txs)
    }

    private suspend fun seedStoreAndVehicleStock(productId: Long, vehicleId: Long, qty: Int = 25) {
        val admin = adminUser()
        assertTrue(
            repository.recordTransaction(
                businessDate = testDate,
                type = TransactionType.STORE_PURCHASE_FULL,
                productId = productId,
                vehicleId = null,
                actor = admin,
                quantity = qty,
                notes = "Seed purchase",
                purchaseCompanyName = "Seed Supplier"
            ) is OperationResult.Success
        )
        assertTrue(
            repository.recordTransaction(
                businessDate = testDate,
                type = TransactionType.VEHICLE_FULL_RECEIVED,
                productId = productId,
                vehicleId = vehicleId,
                actor = admin,
                quantity = 12,
                notes = "Seed vehicle full"
            ) is OperationResult.Success
        )
        assertTrue(
            repository.recordTransaction(
                businessDate = testDate,
                type = TransactionType.VEHICLE_EMPTY_FROM_CUSTOMER,
                productId = productId,
                vehicleId = vehicleId,
                actor = admin,
                quantity = 6,
                notes = "Seed vehicle empty",
                customerName = "Seed Customer"
            ) is OperationResult.Success
        )
    }

    // -------------------------------------------------------------------------
    // TEST 1: Dashboard-only removal of Smart Batch QR (Staff & Admin)
    // -------------------------------------------------------------------------
    @Test
    fun test01_staffDashboard_removesSmartBatchQrButton_whilePreservingSmartExchangeAndQrScan() {
        val staff = runBlocking { staffUser() }
        val vehicle = runBlocking { vehicleFor(staff) }

        composeTestRule.setContent {
            ConcordGasTheme {
                StaffDashboardScreen(
                    staffUser = staff,
                    assignedVehicle = vehicle,
                    selectedDate = testDate,
                    vehicleRows = emptyList(),
                    storeRows = emptyList(),
                    products = emptyList(),
                    allTransactions = emptyList(),
                    onDateSelected = {},
                    onRecordTransaction = { _, _, _, _, _, _, _ -> },
                    allowedFeatures = StaffFeaturePermission.entries.toSet(),
                    qrRegisteredCount = 10,
                    onOpenQrScanFolder = {},
                    onOpenSmartExchange = {},
                    onLogout = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // Smart Batch QR MUST NOT appear on Staff Dashboard
        composeTestRule.onNodeWithTag("staff_open_smart_batch_qr").assertDoesNotExist()
        composeTestRule.onNodeWithText("SMART BATCH QR (Multi-Scan Full & Empty)", substring = true)
            .assertDoesNotExist()

        // Existing authorized buttons remain intact
        composeTestRule.onNodeWithTag("staff_smooth_scroll_list")
            .performScrollToNode(hasTestTag("staff_open_qr_scan_folder"))
        composeTestRule.onNodeWithTag("staff_open_qr_scan_folder").assertIsDisplayed()

        composeTestRule.onNodeWithTag("staff_smooth_scroll_list")
            .performScrollToNode(hasTestTag("staff_open_smart_exchange"))
        composeTestRule.onNodeWithTag("staff_open_smart_exchange").assertIsDisplayed()
    }

    @Test
    fun test01b_adminDashboard_removesSmartBatchQrCard_whilePreservingQrScanAndSmartExchange() {
        composeTestRule.setContent {
            ConcordGasTheme {
                AdminDashboardScreen(
                    adminName = "Super Admin",
                    selectedDate = testDate,
                    summary = null,
                    isReadOnly = false,
                    onDateSelected = {},
                    onOpenInventory = {},
                    onOpenStore = {},
                    onOpenVehicles = {},
                    onOpenVehicleDetail = {},
                    onOpenReports = {},
                    qrRegisteredCount = 15,
                    onOpenQrScanFolder = {},
                    onOpenSmartExchange = {},
                    onLogout = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // Smart Batch QR MUST NOT appear on Admin Dashboard
        composeTestRule.onNodeWithTag("admin_open_smart_batch_qr").assertDoesNotExist()
        // QR SCAN folder remains visible
        composeTestRule.onNodeWithTag("admin_open_qr_scan_folder").performScrollTo().assertIsDisplayed()
    }

    // -------------------------------------------------------------------------
    // TEST 2: Smart Batch QR remains accessible in authorized QR workflow
    // -------------------------------------------------------------------------
    @Test
    fun test02_smartBatchQr_remainsAccessibleInQrScanHub_andBatchEngineStillWorks() = runTest {
        val staff = staffUser()
        val vehicle = vehicleFor(staff)
        val prodId = lpgProductId()
        seedStoreAndVehicleStock(prodId, vehicle.id)

        var openedBatchFromHub = false
        composeTestRule.setContent {
            ConcordGasTheme {
                QrScanHubScreen(
                    userRole = UserRole.STAFF,
                    actorDisplayName = staff.displayName,
                    assignedVehicle = vehicle,
                    staffPermissions = StaffFeaturePermission.entries.toSet(),
                    registeredCylinders = emptyList(),
                    recentScanLogs = emptyList(),
                    onOpenSmartExchange = {},
                    onOpenSmartBatchQr = { openedBatchFromHub = true },
                    onSelectCategory = {},
                    onBack = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("staff_qr_scan_folder_list")
            .performScrollToNode(hasTestTag("qr_hub_open_smart_batch_qr"))
        composeTestRule.onNodeWithTag("qr_hub_open_smart_batch_qr").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertTrue("Smart Batch QR must open from QR SCAN hub", openedBatchFromHub)

        // Verify underlying Smart Batch QR coordinator still works for authorized Staff
        val admin = adminUser()
        val linkBeforeBatch = repository.qrCoordinator.linkUnlinkedCylinderQr(
            actor = admin,
            rawQrCodeId = "CAG-BATCH-KEEP-001",
            productId = prodId,
            companyName = "C&A GAS",
            cylinderSize = "44 KG",
            initialFillStatus = CylinderFillStatus.FULL,
            initialLocationType = CylinderLocationType.VEHICLE,
            initialVehicleId = vehicle.id,
            businessDate = testDate
        )
        assertTrue("Seeding linked vehicle cylinder must succeed: $linkBeforeBatch", linkBeforeBatch is OperationResult.Success)

        val batchCheck = repository.qrSmartCoordinator.validateBatchScanItem(
            rawQrCodeId = "CAG-BATCH-KEEP-001",
            workflow = SmartQrBatchWorkflow.VEHICLE_CUSTOMER_FULL_DELIVERY,
            actor = staff,
            alreadyAcceptedQrIds = emptySet(),
            sourceVehicleId = vehicle.id,
            customerName = "Batch Customer",
            businessDate = testDate,
            allowedProductIds = setOf(prodId)
        )
        assertEquals(
            "Smart Batch QR backend must stay functional: ${batchCheck.reason}",
            BatchScanStatus.ACCEPTED,
            batchCheck.status
        )
    }

    // -------------------------------------------------------------------------
    // TEST 3: Staff UI Lock & Admin PIN Dialog on Quick Cylinder Entries
    // -------------------------------------------------------------------------
    @Test
    fun test03_staffDashboard_locksQuickCylinderEntries_andRequiresValidAdminPin() {
        val staff = runBlocking { staffUser() }
        val vehicle = runBlocking { vehicleFor(staff) }

        composeTestRule.setContent {
            var verifiedAdmin by remember { mutableStateOf<String?>(null) }
            ConcordGasTheme {
                StaffDashboardScreen(
                    staffUser = staff,
                    assignedVehicle = vehicle,
                    selectedDate = testDate,
                    vehicleRows = emptyList(),
                    storeRows = emptyList(),
                    products = emptyList(),
                    allTransactions = emptyList(),
                    onDateSelected = {},
                    onRecordTransaction = { _, _, _, _, _, _, _ -> },
                    allowedFeatures = StaffFeaturePermission.entries.toSet(),
                    verifiedVehicleOpsAdminName = verifiedAdmin,
                    onAuthorizeVehicleOpsWithAdminPin = { pin, _, cb ->
                        if (pin == adminPin) {
                            verifiedAdmin = "Super Admin"
                            cb(true, "Super Admin")
                        } else {
                            cb(false, "Invalid Admin PIN.")
                        }
                    },
                    onLockVehicleOpsAdminSession = { verifiedAdmin = null },
                    onLogout = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // Lock banner must be displayed for Staff
        composeTestRule.onNodeWithTag("staff_smooth_scroll_list")
            .performScrollToNode(hasTestTag("vehicle_ops_admin_lock_banner"))
        composeTestRule.onNodeWithTag("vehicle_ops_admin_lock_banner").assertIsDisplayed()

        // Tapping a Quick Cylinder Entry button MUST open the Admin PIN dialog (NOT the entry form)
        composeTestRule.onNodeWithTag("staff_smooth_scroll_list")
            .performScrollToNode(hasTestTag("staff_action_customer_sale"))
        composeTestRule.onNodeWithTag("staff_action_customer_sale").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("vehicle_ops_admin_pin_dialog").assertIsDisplayed()

        // Wrong PIN must be rejected with inline error
        composeTestRule.onNodeWithTag("vehicle_ops_admin_pin_input").performTextInput("1234")
        composeTestRule.onNodeWithTag("vehicle_ops_admin_pin_confirm").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("vehicle_ops_admin_pin_error").assertIsDisplayed()
    }

    // -------------------------------------------------------------------------
    // TEST 4: Backend Enforcement — Staff Blocked on ALL 11 Vehicle Operations
    // -------------------------------------------------------------------------
    @Test
    fun test04_backend_blocksStaffWithoutAdminPin_forAll11VehicleOperations_andWritesAuditLogs() = runTest {
        val staff = staffUser()
        val allVehicles = vehicles()
        assertTrue("Need at least 2 active vehicles for transfer test", allVehicles.size >= 2)
        val v1 = allVehicles[0]
        val v2 = allVehicles[1]
        val lpgId = lpgProductId()
        val indId = industrialProductId()
        seedStoreAndVehicleStock(lpgId, v1.id)
        seedStoreAndVehicleStock(indId, v1.id)

        val beforeStoreLpg = storeBalanceFor(lpgId)
        val beforeV1Lpg = vehicleBalanceFor(v1.id, lpgId)
        val beforeTxCount = db.transactionDao().getAllTransactionsOnce().size

        // Operations #1 through #7
        val singleOps = listOf(
            TransactionType.VEHICLE_FULL_RECEIVED,             // 1. Receive Full from Store
            TransactionType.VEHICLE_CUSTOMER_SALE,             // 2. Customer Sale
            TransactionType.VEHICLE_EMPTY_FROM_CUSTOMER,       // 3. Empty Received (Customer)
            TransactionType.VEHICLE_EMPTY_RETURN_TO_STORE,     // 4. Return Empty to Store
            TransactionType.VEHICLE_NEW_CUSTOMER_SALE,         // 5. New Customer Full Set
            TransactionType.VEHICLE_CUSTOMER_COMPLAINT_REPLACE,// 6. Complaint Replace
            TransactionType.VEHICLE_FULL_RETURN_TO_STORE       // 7. Full Return to Store
        )
        for (opType in singleOps) {
            val res = repository.executeAdminVehicleQuickTransaction(
                businessDate = testDate,
                type = opType,
                productId = lpgId,
                vehicleId = v1.id,
                actor = staff,
                quantity = 1,
                customerName = "Test Customer",
                adminPin = null
            )
            assertTrue(
                "Staff without Admin PIN MUST be blocked for ${opType.label}, got $res",
                res is OperationResult.ValidationError
            )
        }

        // Operation #8: Customer Change (Full / Empty)
        val op8 = repository.executeAdminVehicleQuickCustomerChange(
            businessDate = testDate,
            mode = CustomerChangeMode.FULL_TO_FULL,
            returnedProductId = lpgId,
            givenProductId = indId,
            vehicleId = v1.id,
            actor = staff,
            quantity = 1,
            customerName = "Test Customer",
            adminPin = null
        )
        assertTrue("Staff MUST be blocked for op #8 Customer Change", op8 is OperationResult.ValidationError)

        // Operation #9: LPG & Industrial Gas Exchange
        val op9 = repository.executeAdminVehicleQuickGasExchange(
            businessDate = testDate,
            deliveredItems = listOf(CustomerExchangeItem(lpgId, 1)),
            returnedItems = listOf(CustomerExchangeItem(lpgId, 1)),
            vehicleId = v1.id,
            actor = staff,
            customerName = "Test Customer",
            customerPhone = "0501234567",
            returnedEmptyCompany = "Arab Gas",
            adminPin = null
        )
        assertTrue("Staff MUST be blocked for op #9 Gas Exchange", op9 is OperationResult.ValidationError)

        // Operation #10: Exchange History
        val op10 = repository.verifyVehicleExchangeHistoryAccess(
            actor = staff,
            adminPin = null
        )
        assertTrue("Staff MUST be blocked for op #10 Exchange History", op10 is OperationResult.ValidationError)

        // Operation #11: Vehicle -> Vehicle Transfer (Full & Empty)
        val op11 = repository.executeAdminVehicleQuickTransfer(
            businessDate = testDate,
            sourceVehicleId = v1.id,
            targetVehicleId = v2.id,
            productId = lpgId,
            fullQuantity = 1,
            emptyQuantity = 1,
            actor = staff,
            adminPin = null
        )
        assertTrue("Staff MUST be blocked for op #11 Vehicle Transfer", op11 is OperationResult.ValidationError)

        // Wrong Admin PIN must also be rejected
        val wrongPinAttempt = repository.executeAdminVehicleQuickTransaction(
            businessDate = testDate,
            type = TransactionType.VEHICLE_CUSTOMER_SALE,
            productId = lpgId,
            vehicleId = v1.id,
            actor = staff,
            quantity = 1,
            customerName = "Test Customer",
            adminPin = "0000"
        )
        assertTrue("Wrong Admin PIN must be rejected", wrongPinAttempt is OperationResult.ValidationError)

        // Zero stock or transaction changes allowed
        assertEquals("Store balance must remain untouched", beforeStoreLpg, storeBalanceFor(lpgId))
        assertEquals("Vehicle balance must remain untouched", beforeV1Lpg, vehicleBalanceFor(v1.id, lpgId))
        assertEquals("Transaction count must remain untouched", beforeTxCount, db.transactionDao().getAllTransactionsOnce().size)

        // Audit logs MUST record blocked attempts
        val auditLogs = db.securityAuditLogDao().getRecentOnce()
        val blockedCount = auditLogs.count { it.eventType == "VEHICLE_QUICK_OP_BLOCKED" }
        assertTrue("Expected >= 11 VEHICLE_QUICK_OP_BLOCKED audit logs, found $blockedCount", blockedCount >= 11)
    }

    // -------------------------------------------------------------------------
    // TEST 5: Admin Executes ALL 11 Operations + Admin PIN + Owner View Read-Only
    // -------------------------------------------------------------------------
    @Test
    fun test05_adminAndValidAdminPin_executeAll11Operations_ownerReadOnlyPreserved_andAuditLogged() = runTest {
        val admin = adminUser()
        val staff = staffUser()
        val owner = ownerUser()
        val allVehicles = vehicles()
        val v1 = allVehicles[0]
        val v2 = allVehicles[1]
        val lpgId = lpgProductId()
        val indId = industrialProductId()
        seedStoreAndVehicleStock(lpgId, v1.id, qty = 30)
        seedStoreAndVehicleStock(indId, v1.id, qty = 30)

        // Owner View MUST be blocked from write ops, but ALLOWED view-only Exchange History (#10)
        val ownerWrite = repository.executeAdminVehicleQuickTransaction(
            businessDate = testDate,
            type = TransactionType.VEHICLE_CUSTOMER_SALE,
            productId = lpgId,
            vehicleId = v1.id,
            actor = owner,
            quantity = 1,
            customerName = "Owner Test"
        )
        assertTrue("Owner View must remain read-only for writes", ownerWrite is OperationResult.ValidationError)

        val ownerHistory = repository.verifyVehicleExchangeHistoryAccess(
            actor = owner
        )
        assertTrue("Owner View must retain view-only Exchange History access", ownerHistory is OperationResult.Success)

        // Verify valid Admin PIN authentication succeeds
        val (verifiedAdmin, pinErr) = repository.verifyAdminPinForVehicleOps(
            adminPin = adminPin,
            actionLabel = "Unlock Vehicle Operations",
            requestedByActor = staff
        )
        assertNotNull("Valid Admin PIN must resolve Admin account (err=$pinErr)", verifiedAdmin)
        assertNull(pinErr)

        // Execute ALL 11 operations (mix of direct Admin and Staff-screen-unlocked-with-Admin-PIN)
        val ops1To7 = listOf(
            TransactionType.VEHICLE_FULL_RECEIVED,             // #1
            TransactionType.VEHICLE_CUSTOMER_SALE,             // #2
            TransactionType.VEHICLE_EMPTY_FROM_CUSTOMER,       // #3
            TransactionType.VEHICLE_EMPTY_RETURN_TO_STORE,     // #4
            TransactionType.VEHICLE_NEW_CUSTOMER_SALE,         // #5
            TransactionType.VEHICLE_CUSTOMER_COMPLAINT_REPLACE,// #6
            TransactionType.VEHICLE_FULL_RETURN_TO_STORE       // #7
        )
        for ((idx, opType) in ops1To7.withIndex()) {
            val useStaffWithPin = idx % 2 == 1
            val res = repository.executeAdminVehicleQuickTransaction(
                businessDate = testDate,
                type = opType,
                productId = lpgId,
                vehicleId = v1.id,
                actor = if (useStaffWithPin) staff else admin,
                quantity = 1,
                customerName = "Admin Op Customer",
                adminPin = if (useStaffWithPin) adminPin else null
            )
            assertTrue(
                "Admin execution of #${idx + 1} (${opType.label}) must succeed: $res",
                res is OperationResult.Success
            )
        }

        // #8 Customer Change (Full / Empty)
        val op8 = repository.executeAdminVehicleQuickCustomerChange(
            businessDate = testDate,
            mode = CustomerChangeMode.FULL_TO_FULL,
            returnedProductId = lpgId,
            givenProductId = indId,
            vehicleId = v1.id,
            actor = staff,
            quantity = 1,
            customerName = "Exchange Cust",
            adminPin = adminPin
        )
        assertTrue("Admin op #8 Customer Change must succeed: $op8", op8 is OperationResult.Success)

        // #9 LPG & Industrial Gas Exchange — verify Arab Gas & Emirates Gas brand tracking intact
        val op9Arab = repository.executeAdminVehicleQuickGasExchange(
            businessDate = testDate,
            deliveredItems = listOf(CustomerExchangeItem(lpgId, 1)),
            returnedItems = listOf(CustomerExchangeItem(lpgId, 1)),
            vehicleId = v1.id,
            actor = admin,
            customerName = "Arab Gas Client",
            customerPhone = "0501112233",
            returnedEmptyCompany = "Arab Gas"
        )
        assertTrue("Admin op #9 Arab Gas exchange must succeed: $op9Arab", op9Arab is OperationResult.Success)

        val op9Emirates = repository.executeAdminVehicleQuickGasExchange(
            businessDate = testDate,
            deliveredItems = listOf(CustomerExchangeItem(lpgId, 1)),
            returnedItems = listOf(CustomerExchangeItem(lpgId, 1)),
            vehicleId = v1.id,
            actor = staff,
            customerName = "Emirates Gas Client",
            customerPhone = "0509998877",
            returnedEmptyCompany = "Emirates Gas",
            adminPin = adminPin
        )
        assertTrue("Admin op #9 Emirates Gas exchange must succeed: $op9Emirates", op9Emirates is OperationResult.Success)

        val savedExchanges = db.differentGasReturnDao().getAllOnce()
        assertTrue("Arab Gas brand must be preserved", savedExchanges.any { it.returnedEmptyCompany == "Arab Gas" })
        assertTrue("Emirates Gas brand must be preserved", savedExchanges.any { it.returnedEmptyCompany == "Emirates Gas" })

        // #10 Exchange History
        val op10 = repository.verifyVehicleExchangeHistoryAccess(
            actor = staff,
            adminPin = adminPin
        )
        assertTrue("Admin PIN op #10 Exchange History must succeed: $op10", op10 is OperationResult.Success)

        // #11 Vehicle -> Vehicle Transfer (Full & Empty)
        val op11 = repository.executeAdminVehicleQuickTransfer(
            businessDate = testDate,
            sourceVehicleId = v1.id,
            targetVehicleId = v2.id,
            productId = lpgId,
            fullQuantity = 1,
            emptyQuantity = 1,
            actor = admin
        )
        assertTrue("Admin op #11 Vehicle Transfer must succeed: $op11", op11 is OperationResult.Success)

        // Audit logs MUST record PIN verification and Admin execution events
        val logs = db.securityAuditLogDao().getRecentOnce()
        assertTrue(
            "ADMIN_VEHICLE_OPS_PIN_VERIFIED must be logged",
            logs.any { it.eventType == "ADMIN_VEHICLE_OPS_PIN_VERIFIED" }
        )
        val executedCount = logs.count { it.eventType == "ADMIN_VEHICLE_QUICK_OP_EXECUTED" }
        assertTrue("Expected >= 11 ADMIN_VEHICLE_QUICK_OP_EXECUTED logs, found $executedCount", executedCount >= 11)
    }

    // -------------------------------------------------------------------------
    // TEST 6: Normal QR Cylinder Linking — Backend (Admin OK, Duplicate Rejected,
    //         Staff Blocked, Existing Stock & History Unchanged, Linked QR Works)
    // -------------------------------------------------------------------------
    @Test
    fun test06_normalQrLinking_adminLinksDirect_rejectsDuplicateAndStaff_preservesBalancesAndWorks() = runTest {
        val admin = adminUser()
        val staff = staffUser()
        val vehicle = vehicleFor(staff)
        val lpgId = lpgProductId()
        seedStoreAndVehicleStock(lpgId, vehicle.id, qty = 20)

        val beforeStore = storeBalanceFor(lpgId)
        val beforeVeh = vehicleBalanceFor(vehicle.id, lpgId)
        val beforeTxCount = db.transactionDao().getAllTransactionsOnce().size

        // 1. Previewing unlinked QR 'CAG-0001' as Admin MUST NOT tell Admin to use Smart Batch QR
        val (adminPrev, adminErr) = repository.qrCoordinator.previewQrScan(
            rawQrCodeId = "CAG-0001",
            operation = QrOperationCategory.ADMIN_STORE_PURCHASE_FULL,
            actor = admin,
            staffPermissions = emptySet(),
            assignedVehicleId = null,
            selectedVehicleId = null,
            targetVehicleId = null,
            exchangeProductId = null,
            exchangeMode = CustomerChangeMode.FULL_TO_FULL,
            adjustmentMode = QrStockAdjustmentMode.FULL_IN,
            customerName = "",
            supplierName = ""
        )
        assertNull(adminPrev)
        assertNotNull(adminErr)
        assertFalse(
            "Old Smart Batch QR error message must be gone, got: $adminErr",
            adminErr!!.contains("Use Smart Batch QR", ignoreCase = true)
        )

        // 2. Unauthorized Staff MUST NOT be able to link 'CAG-0001'
        val staffLinkAttempt = repository.qrCoordinator.linkUnlinkedCylinderQr(
            actor = staff,
            rawQrCodeId = "CAG-0001",
            productId = lpgId,
            companyName = "Arab Gas",
            cylinderSize = "44 KG",
            initialFillStatus = CylinderFillStatus.FULL,
            initialLocationType = CylinderLocationType.MAIN_STORE,
            initialVehicleId = null,
            businessDate = testDate
        )
        assertTrue("Staff must be rejected from initial QR linking", staffLinkAttempt is OperationResult.ValidationError)
        assertNull("Cylinder must not be created by unauthorized Staff", repository.qrCoordinator.lookupCylinder("CAG-0001"))
        assertTrue(
            "QR_LINK_BLOCKED audit log must be recorded",
            db.securityAuditLogDao().getRecentOnce().any { it.eventType == "QR_LINK_BLOCKED" }
        )

        // 3. Admin links 'CAG-0001' directly via Normal QR workflow
        val adminLink = repository.qrCoordinator.linkUnlinkedCylinderQr(
            actor = admin,
            rawQrCodeId = "CAG-0001",
            productId = lpgId,
            companyName = "Arab Gas",
            cylinderSize = "44 KG",
            initialFillStatus = CylinderFillStatus.FULL,
            initialLocationType = CylinderLocationType.MAIN_STORE,
            initialVehicleId = null,
            businessDate = testDate
        )
        assertTrue("Admin direct QR linking must succeed: $adminLink", adminLink is OperationResult.Success)

        val linkedCylinder = repository.qrCoordinator.lookupCylinder("CAG-0001")
        assertNotNull("CAG-0001 must now exist in registry", linkedCylinder)
        assertEquals("Arab Gas", linkedCylinder!!.companyName)
        assertEquals(lpgId, linkedCylinder.productId)
        assertEquals(CylinderFillStatus.FULL, linkedCylinder.fillStatus)
        assertEquals(CylinderLocationType.MAIN_STORE, linkedCylinder.locationType)

        // Stock balances & transaction history MUST remain unchanged by linking alone
        assertEquals("Store stock must remain unchanged after linking", beforeStore, storeBalanceFor(lpgId))
        assertEquals("Vehicle stock must remain unchanged after linking", beforeVeh, vehicleBalanceFor(vehicle.id, lpgId))
        assertEquals("Transaction count must remain unchanged after linking", beforeTxCount, db.transactionDao().getAllTransactionsOnce().size)

        // 4. Duplicate QR linking of 'CAG-0001' MUST be rejected and preserve original identity/history
        val duplicateLink = repository.qrCoordinator.linkUnlinkedCylinderQr(
            actor = admin,
            rawQrCodeId = "cag-0001", // case-insensitive normalization check
            productId = industrialProductId(),
            companyName = "Emirates Gas",
            cylinderSize = "50L",
            initialFillStatus = CylinderFillStatus.EMPTY,
            initialLocationType = CylinderLocationType.VEHICLE,
            initialVehicleId = vehicle.id,
            businessDate = testDate
        )
        assertTrue("Duplicate QR linking must be rejected", duplicateLink is OperationResult.ValidationError)
        val preserved = repository.qrCoordinator.lookupCylinder("CAG-0001")!!
        assertEquals("Original company must be preserved", "Arab Gas", preserved.companyName)
        assertEquals("Original product must be preserved", lpgId, preserved.productId)
        val history = repository.qrCoordinator.getCylinderHistoryOnce("CAG-0001")
        assertEquals("Initial linking history entry must be preserved", 1, history.size)
        assertEquals("ADMIN_NORMAL_QR_LINK", history.first().operationCode)

        // 5. Existing linked QR continues working in normal Full & Empty QR operations (e.g., Staff Receive Full from Store)
        val staffTransferRes = repository.qrCoordinator.confirmQrOperation(
            scanSessionKey = "sess_after_link_001",
            businessDate = testDate,
            rawQrCodeId = "CAG-0001",
            operation = QrOperationCategory.STAFF_RECEIVE_FULL_FROM_STORE,
            actor = staff,
            staffPermissions = StaffFeaturePermission.entries.toSet(),
            assignedVehicleId = vehicle.id,
            selectedVehicleId = vehicle.id,
            targetVehicleId = null,
            exchangeProductId = null,
            exchangeMode = CustomerChangeMode.FULL_TO_FULL,
            adjustmentMode = QrStockAdjustmentMode.FULL_IN,
            customerName = "",
            supplierName = ""
        )
        assertTrue(
            "Linked CAG-0001 must work immediately in Staff QR workflow: $staffTransferRes",
            staffTransferRes is OperationResult.Success
        )
        val moved = repository.qrCoordinator.lookupCylinder("CAG-0001")!!
        assertEquals(CylinderLocationType.VEHICLE, moved.locationType)
        assertEquals(vehicle.id, moved.vehicleId)
    }

    // -------------------------------------------------------------------------
    // TEST 7: Normal QR Scanner UI — Admin Sees Direct Link Card, Staff Does Not
    // -------------------------------------------------------------------------
    @Test
    fun test07_normalQrScannerUi_showsAdminDirectLinkCard_andHidesItForStaff() {
        val products = runBlocking { db.productDao().getAllProductsOnce().filter { it.isActive } }
        val allVehicles = runBlocking { vehicles() }
        val admin = runBlocking { adminUser() }

        var linkedQrCalled: String? = null
        composeTestRule.setContent {
            ConcordGasTheme {
                QrDedicatedScannerScreen(
                    category = QrOperationCategory.ADMIN_STORE_PURCHASE_FULL,
                    userRole = UserRole.ADMIN,
                    assignedVehicle = null,
                    products = products,
                    vehicles = allVehicles,
                    suppliers = emptyList(),
                    registeredCylinders = emptyList(),
                    onLookupCylinder = { null },
                    onLoadCylinderHistory = { emptyList() },
                    onGenerateNextQrId = { "CAG-0002" },
                    onPreviewScan = { qr, _, _, _, _, _, _, _, _ ->
                        null to "Cylinder QR '$qr' is not yet linked to a cylinder. Enter or select the cylinder details below and confirm linking."
                    },
                    onRegisterPermanentCylinder = { _, _, _, _, _, _, _, _ -> },
                    onConfirmOperation = { _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
                    onLinkUnlinkedCylinderQr = { rawQr, prodId, company, size, fillStatus, loc, vehId, counterparty, onRes ->
                        linkedQrCalled = rawQr
                        val res = runBlocking {
                            repository.qrCoordinator.linkUnlinkedCylinderQr(
                                actor = admin,
                                rawQrCodeId = rawQr,
                                productId = prodId,
                                companyName = company,
                                cylinderSize = size,
                                initialFillStatus = fillStatus,
                                initialLocationType = loc,
                                initialVehicleId = vehId,
                                supplierOrCustomerName = counterparty,
                                businessDate = testDate
                            )
                        }
                        onRes(res)
                    },
                    onBack = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // Select a gas product to unlock QR scanning, then scroll to QR input & scan unlinked 'CAG-0001'
        val firstProductTag = "dedicated_qr_product_select_item_${products.first().id}"
        composeTestRule.onNodeWithTag(firstProductTag).performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("qr_dedicated_scanner_screen")
            .performScrollToNode(hasTestTag("qr_code_input_field"))
        composeTestRule.onNodeWithTag("qr_code_input_field").performTextInput("CAG-0001")
        composeTestRule.onNodeWithTag("qr_lookup_button").performClick()
        composeTestRule.waitForIdle()

        // Direct linking card MUST appear for Admin
        composeTestRule.onNodeWithTag("qr_dedicated_scanner_screen")
            .performScrollToNode(hasTestTag("admin_direct_qr_link_card"))
        composeTestRule.onNodeWithTag("admin_direct_qr_link_card").assertIsDisplayed()

        // Confirm linking directly from Normal QR Scanner
        composeTestRule.onNodeWithTag("qr_dedicated_scanner_screen")
            .performScrollToNode(hasTestTag("admin_confirm_direct_qr_link_button"))
        composeTestRule.onNodeWithTag("admin_confirm_direct_qr_link_button")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeTestRule.waitForIdle()

        assertEquals("CAG-0001", linkedQrCalled)
        assertNotNull(
            "CAG-0001 must be persisted after clicking Verify & Link",
            runBlocking { repository.qrCoordinator.lookupCylinder("CAG-0001") }
        )
    }

    @Test
    fun test07b_normalQrScannerUi_staffScanningUnlinkedQr_neverSeesAdminLinkCard() {
        val products = runBlocking { db.productDao().getAllProductsOnce().filter { it.isActive } }
        val allVehicles = runBlocking { vehicles() }

        composeTestRule.setContent {
            ConcordGasTheme {
                QrDedicatedScannerScreen(
                    category = QrOperationCategory.STAFF_CUSTOMER_SALE,
                    userRole = UserRole.STAFF,
                    assignedVehicle = allVehicles.first(),
                    products = products,
                    vehicles = allVehicles,
                    suppliers = emptyList(),
                    registeredCylinders = emptyList(),
                    onLookupCylinder = { null },
                    onLoadCylinderHistory = { emptyList() },
                    onGenerateNextQrId = { "CAG-0002" },
                    onPreviewScan = { qr, _, _, _, _, _, _, _, _ ->
                        null to "Cylinder QR '$qr' is not yet linked to a cylinder. Only Admin can perform initial QR linking."
                    },
                    onRegisterPermanentCylinder = { _, _, _, _, _, _, _, _ -> },
                    onConfirmOperation = { _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
                    onBack = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // Select a gas product to unlock QR scanning, then scroll to QR input & scan unlinked 'CAG-0001'
        val firstProductTag = "dedicated_qr_product_select_item_${products.first().id}"
        composeTestRule.onNodeWithTag(firstProductTag).performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("qr_dedicated_scanner_screen")
            .performScrollToNode(hasTestTag("qr_code_input_field"))
        composeTestRule.onNodeWithTag("qr_code_input_field").performTextInput("CAG-0001")
        composeTestRule.onNodeWithTag("qr_lookup_button").performClick()
        composeTestRule.waitForIdle()

        // Staff MUST see validation error banner and MUST NOT see Admin linking card
        composeTestRule.onNodeWithTag("qr_dedicated_scanner_screen")
            .performScrollToNode(hasTestTag("qr_validation_error_banner"))
        composeTestRule.onNodeWithTag("qr_validation_error_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("admin_direct_qr_link_card").assertDoesNotExist()
        composeTestRule.onNodeWithTag("admin_confirm_direct_qr_link_button").assertDoesNotExist()
    }
}
