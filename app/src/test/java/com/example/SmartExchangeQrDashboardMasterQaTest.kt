package com.example

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.auth.AdminCredentialCrypto
import com.example.data.local.AdminStoreOpLineItem
import com.example.data.local.AdminStoreOpSyncStatus
import com.example.data.local.AdminStoreOpType
import com.example.data.local.AuthorizedMobileEntity
import com.example.data.local.ConcordDatabase
import com.example.data.local.CylinderQrEntity
import com.example.data.local.OpeningStockEntity
import com.example.data.local.StaffManualOperationScope
import com.example.data.local.UserAccountEntity
import com.example.data.local.VehicleEntity
import com.example.data.model.CylinderFillStatus
import com.example.data.model.CylinderLocationType
import com.example.data.model.OperationResult
import com.example.data.model.ProductCategory
import com.example.data.model.ReportType
import com.example.data.model.StaffFeaturePermission
import com.example.data.model.StockCalculator
import com.example.data.model.TransactionType
import com.example.data.model.UserRole
import com.example.data.remote.CloudAdminStoreOpBatch
import com.example.data.remote.CloudStaffManualAccessPolicy
import com.example.data.repository.InventoryRepository
import com.example.ui.components.BigBoldQrSmartScanButton
import com.example.ui.components.DashboardQuickAccessGrid
import com.example.ui.components.StaffManualEntryAccessAdminCard
import com.example.ui.screens.AdminStoreOperationsScreen
import com.example.ui.theme.ConcordGasTheme
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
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
 * Master QA Suite for:
 * **C&A GAS – SMART EXCHANGE QR DASHBOARD (v9.5.0 / versionCode 35)**
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "w411dp-h891dp")
class SmartExchangeQrDashboardMasterQaTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var db: ConcordDatabase
    private lateinit var repo: InventoryRepository

    private lateinit var adminUser: UserAccountEntity
    private lateinit var ownerUser: UserAccountEntity
    private lateinit var staffUser: UserAccountEntity
    private lateinit var vehicleA: VehicleEntity

    private var oxygenId: Long = 0L
    private var argonId: Long = 0L
    private var co2Id: Long = 0L
    private val today = "2026-12-06"
    private lateinit var adminPasswordHash: String

    @Before
    fun setUp(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, ConcordDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = InventoryRepository(db)
        repo.initializeDatabase()

        adminPasswordHash = AdminCredentialCrypto.hashPassword("AdminSecret#950")

        val users = db.userDao().getAllUsersOnce()
        adminUser = users.first { it.role == UserRole.ADMIN }
        ownerUser = users.firstOrNull { it.role == UserRole.OWNER_VIEW } ?: run {
            val owner = UserAccountEntity(
                username = "owner_v950",
                displayName = "Owner Monitor",
                role = UserRole.OWNER_VIEW,
                pin = "",
                pinHash = ""
            )
            val id = db.userDao().insert(owner)
            db.userDao().getUserById(id) ?: owner.copy(id = id)
        }
        staffUser = users.firstOrNull { it.role == UserRole.STAFF } ?: run {
            val staff = UserAccountEntity(
                username = "staff_v950",
                displayName = "Fawad",
                role = UserRole.STAFF,
                pin = "",
                pinHash = AdminCredentialCrypto.hashPassword("4455")
            )
            val id = db.userDao().insert(staff)
            db.userDao().getUserById(id) ?: staff.copy(id = id)
        }

        // Authorize staff for QR scanning only (manual entry remains LOCKED by default)
        val existingMobile = db.authorizedMobileDao().getActiveByStaffUserId(staffUser.id)
        val permsCsv = setOf(
            StaffFeaturePermission.STAFF_QR_SCANNER,
            StaffFeaturePermission.VEHICLE_TRANSFER,
            StaffFeaturePermission.MY_VEHICLE_STOCK
        ).joinToString(",") { it.name }
        if (existingMobile == null) {
            db.authorizedMobileDao().upsert(
                AuthorizedMobileEntity(
                    phoneE164 = "+971509500001",
                    displayName = staffUser.displayName,
                    role = UserRole.STAFF,
                    staffUserId = staffUser.id,
                    allowedFeaturesCsv = permsCsv,
                    isActive = true
                )
            )
        }

        val vehicles = db.vehicleDao().getAllVehiclesOnce()
        vehicleA = vehicles.first()

        val products = db.productDao().getAllProductsOnce().filter { it.isActive }
        oxygenId = products.firstOrNull { it.name.contains("Oxygen", ignoreCase = true) }?.id ?: products[0].id
        argonId = products.firstOrNull { it.name.contains("Argon", ignoreCase = true) }?.id ?: products.getOrElse(1) { products[0] }.id
        co2Id = products.firstOrNull { it.name.contains("CO2", ignoreCase = true) }?.id ?: products.getOrElse(2) { products[0] }.id

        // Seed opening stock: 50 Full / 30 Empty in Main Store for Oxygen, Argon, CO2
        listOf(oxygenId, argonId, co2Id).distinct().forEach { pid ->
            db.openingStockDao().upsert(
                OpeningStockEntity(
                    scope = "STORE",
                    vehicleId = 0L,
                    productId = pid,
                    openingFull = 50,
                    openingEmpty = 30
                )
            )
        }

        // Seed physical QR cylinder sticker for Oxygen
        db.qrCylinderDao().insert(
            CylinderQrEntity(
                qrCodeId = "CAG-OXY-9501",
                companyName = "C&A GAS",
                productId = oxygenId,
                productName = "Oxygen",
                cylinderSize = "47L",
                gasCategory = ProductCategory.INDUSTRIAL_GAS,
                fillStatus = CylinderFillStatus.FULL,
                locationType = CylinderLocationType.MAIN_STORE
            )
        )
    }

    private suspend fun storeBalance(productId: Long): Pair<Int, Int> =
        StockCalculator.currentStoreBalance(
            productId = productId,
            openings = db.openingStockDao().getAllOpeningsOnce(),
            transactions = db.transactionDao().getAllTransactionsOnce()
        )

    private suspend fun vehicleBalance(vehicleId: Long, productId: Long): Pair<Int, Int> =
        StockCalculator.currentVehicleBalance(
            vehicleId = vehicleId,
            productId = productId,
            openings = db.openingStockDao().getAllOpeningsOnce(),
            transactions = db.transactionDao().getAllTransactionsOnce()
        )

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun test01_all14AdminStoreOpsPresent_andMultiProductBatchSaveWithIdempotency() = runBlocking {
        // Verify all 14 Admin Store Operations modules exist
        assertEquals(14, AdminStoreOpType.entries.size)
        assertTrue(AdminStoreOpType.entries.any { it == AdminStoreOpType.STORE_STOCK_HISTORY && it.isHistoryTab })

        val batchKey = "SOPK-QA-BATCH-001"
        val oxy = db.productDao().getProductById(oxygenId)!!
        val arg = db.productDao().getProductById(argonId)!!

        val result = repo.adminStoreOpsCoordinator.commitStoreOperationBatch(
            actor = adminUser,
            operationType = AdminStoreOpType.PURCHASE_ENTRY,
            businessDate = today,
            items = listOf(
                AdminStoreOpLineItem(
                    productId = oxy.id,
                    productName = oxy.name,
                    categoryName = oxy.category.displayName,
                    productCategory = oxy.category,
                    fullQty = 12,
                    emptyQty = 0
                ),
                AdminStoreOpLineItem(
                    productId = arg.id,
                    productName = arg.name,
                    categoryName = arg.category.displayName,
                    productCategory = arg.category,
                    fullQty = 8,
                    emptyQty = 0
                )
            ),
            partyName = "Gulf Industrial Supplier",
            notes = "Morning purchase invoice #950",
            batchKey = batchKey,
            deviceInfo = "Pixel-QA (API 33)"
        )
        assertTrue("Multi-product Purchase Entry should succeed: $result", result is OperationResult.Success)

        // Verify store stock updated atomically (50 + 12 = 62 Oxygen, 50 + 8 = 58 Argon)
        assertEquals(62, storeBalance(oxygenId).first)
        assertEquals(58, storeBalance(argonId).first)

        // Verify Store Stock History batch persisted as PENDING for offline sync
        val savedBatch = db.adminStoreOpBatchDao().getByBatchKey(batchKey)
        assertNotNull(savedBatch)
        assertEquals(AdminStoreOpSyncStatus.PENDING.name, savedBatch!!.syncStatus)
        assertEquals(2, savedBatch.totalProducts)
        assertEquals(20, savedBatch.totalFullQty)
        assertEquals("Pixel-QA (API 33)", savedBatch.deviceInfo)

        // Verify idempotency: duplicate submission of same batchKey is blocked
        val dupResult = repo.adminStoreOpsCoordinator.commitStoreOperationBatch(
            actor = adminUser,
            operationType = AdminStoreOpType.PURCHASE_ENTRY,
            businessDate = today,
            items = listOf(
                AdminStoreOpLineItem(
                    productId = oxy.id,
                    productName = oxy.name,
                    categoryName = oxy.category.displayName,
                    productCategory = oxy.category,
                    fullQty = 12,
                    emptyQty = 0
                )
            ),
            partyName = "Gulf Industrial Supplier",
            batchKey = batchKey
        )
        assertTrue("Duplicate batchKey must be rejected", dupResult is OperationResult.ValidationError)

        // Stock must NOT have doubled
        assertEquals(62, storeBalance(oxygenId).first)
    }

    @Test
    fun test02_smartExchangeAutoCalculatesPendingEmptiesAndPreservesGasIdentity() = runBlocking {
        // Customer receives 10 Full Oxygen, returns 8 Empty Oxygen => auto 2 Pending Empty Oxygen
        // Customer receives 6 Full Argon, returns 6 Empty Argon => 0 Pending Empty Argon
        val oxy = db.productDao().getProductById(oxygenId)!!
        val arg = db.productDao().getProductById(argonId)!!

        val res = repo.adminStoreOpsCoordinator.commitStoreOperationBatch(
            actor = adminUser,
            operationType = AdminStoreOpType.FULL_EMPTY_EXCHANGE,
            businessDate = today,
            items = listOf(
                AdminStoreOpLineItem(
                    productId = oxy.id,
                    productName = oxy.name,
                    categoryName = oxy.category.displayName,
                    productCategory = oxy.category,
                    fullQty = 10,
                    emptyQty = 8
                ),
                AdminStoreOpLineItem(
                    productId = arg.id,
                    productName = arg.name,
                    categoryName = arg.category.displayName,
                    productCategory = arg.category,
                    fullQty = 6,
                    emptyQty = 6
                )
            ),
            partyName = "Al Noor Metal Works",
            batchKey = "SOPK-EXCHANGE-001"
        )
        assertTrue("Smart Exchange must succeed: $res", res is OperationResult.Success)

        val batch = db.adminStoreOpBatchDao().getByBatchKey("SOPK-EXCHANGE-001")!!
        assertEquals(16, batch.totalFullQty)
        assertEquals(14, batch.totalEmptyQty)
        assertEquals(2, batch.exchangeBalanceQty) // 10 - 8 = 2 outstanding empty

        val txs = db.transactionDao().getAllTransactionsOnce()

        // Oxygen: Full 50 - 10 = 40; Empty 30 + 8 = 38; Pending Empty = 2
        val (oxyFull, oxyEmpty) = storeBalance(oxygenId)
        assertEquals(40, oxyFull)
        assertEquals(38, oxyEmpty)
        val oxyPending = txs.filter { it.productId == oxygenId && it.type == TransactionType.CUSTOMER_EMPTY_PENDING_ADD }
            .sumOf { it.quantity }
        assertEquals(2, oxyPending)

        // Argon: Full 50 - 6 = 44; Empty 30 + 6 = 36; Pending Empty = 0 (strict gas identity)
        val (argFull, argEmpty) = storeBalance(argonId)
        assertEquals(44, argFull)
        assertEquals(36, argEmpty)
        val argPending = txs.filter { it.productId == argonId && it.type == TransactionType.CUSTOMER_EMPTY_PENDING_ADD }
            .sumOf { it.quantity }
        assertEquals(0, argPending)
    }

    @Test
    fun test03_atomicStoreToVehicleAndVehicleToStoreNeverCreatesStockFromThinAir() = runBlocking {
        val oxy = db.productDao().getProductById(oxygenId)!!

        // 1. Store -> Vehicle: transfer 15 Full Oxygen from Main Store to Vehicle A
        val toVehRes = repo.adminStoreOpsCoordinator.commitStoreOperationBatch(
            actor = adminUser,
            operationType = AdminStoreOpType.STORE_TO_VEHICLE_TRANSFER,
            businessDate = today,
            items = listOf(
                AdminStoreOpLineItem(
                    productId = oxy.id,
                    productName = oxy.name,
                    categoryName = oxy.category.displayName,
                    productCategory = oxy.category,
                    fullQty = 15,
                    emptyQty = 0
                )
            ),
            vehicleId = vehicleA.id,
            batchKey = "SOPK-S2V-001"
        )
        assertTrue("Store-to-Vehicle must succeed: $toVehRes", toVehRes is OperationResult.Success)

        assertEquals(35, storeBalance(oxygenId).first)
        assertEquals(15, vehicleBalance(vehicleA.id, oxygenId).first)

        // 2. Vehicle -> Store: return 5 Full Oxygen from Vehicle A back to Main Store
        val toStoreRes = repo.adminStoreOpsCoordinator.commitStoreOperationBatch(
            actor = adminUser,
            operationType = AdminStoreOpType.VEHICLE_TO_STORE_TRANSFER,
            businessDate = today,
            items = listOf(
                AdminStoreOpLineItem(
                    productId = oxy.id,
                    productName = oxy.name,
                    categoryName = oxy.category.displayName,
                    productCategory = oxy.category,
                    fullQty = 5,
                    emptyQty = 0
                )
            ),
            vehicleId = vehicleA.id,
            batchKey = "SOPK-V2S-001"
        )
        assertTrue("Vehicle-to-Store must succeed: $toStoreRes", toStoreRes is OperationResult.Success)

        assertEquals(40, storeBalance(oxygenId).first)
        assertEquals(10, vehicleBalance(vehicleA.id, oxygenId).first)

        // 3. Attempting to return 99 Full from Vehicle A (only 10 available) MUST fail atomically
        val overTransfer = repo.adminStoreOpsCoordinator.commitStoreOperationBatch(
            actor = adminUser,
            operationType = AdminStoreOpType.VEHICLE_TO_STORE_TRANSFER,
            businessDate = today,
            items = listOf(
                AdminStoreOpLineItem(
                    productId = oxy.id,
                    productName = oxy.name,
                    categoryName = oxy.category.displayName,
                    productCategory = oxy.category,
                    fullQty = 99,
                    emptyQty = 0
                )
            ),
            vehicleId = vehicleA.id,
            batchKey = "SOPK-V2S-OVER"
        )
        assertTrue(
            "Insufficient vehicle stock must be rejected with InsufficientStock: $overTransfer",
            overTransfer is OperationResult.InsufficientStock
        )

        // Balances unchanged after rollback
        assertEquals(40, storeBalance(oxygenId).first)
        assertEquals(10, vehicleBalance(vehicleA.id, oxygenId).first)
    }

    @Test
    fun test04_qrScanResolutionAndDuplicateQrBlockedInStoreOpBatch() = runBlocking {
        // First scan of CAG-OXY-9501 resolves to Oxygen with live store stock (50 Full / 30 Empty)
        val (line1, err1) = repo.adminStoreOpsCoordinator.resolveQrOrBarcodeForStoreOp(
            rawCode = "CAG-OXY-9501",
            operationType = AdminStoreOpType.STORE_STOCK_OUT,
            vehicleId = null,
            existingLines = emptyList(),
            businessDate = today
        )
        assertNullOrBlank(err1)
        assertNotNull(line1)
        assertEquals(oxygenId, line1!!.productId)
        assertEquals(50, line1.currentStoreFull)
        assertEquals(30, line1.currentStoreEmpty)
        assertEquals(1, line1.scannedQrCodes.size)

        // Scanning exact same QR again in same batch MUST be blocked as duplicate
        val (dupLine, dupErr) = repo.adminStoreOpsCoordinator.resolveQrOrBarcodeForStoreOp(
            rawCode = "CAG-OXY-9501",
            operationType = AdminStoreOpType.STORE_STOCK_OUT,
            vehicleId = null,
            existingLines = listOf(line1),
            businessDate = today
        )
        assertTrue("Duplicate QR must return null line", dupLine == null)
        assertTrue("Duplicate QR must return clear error", dupErr != null && dupErr.contains("Duplicate", ignoreCase = true))
    }

    @Test
    fun test05_staffManualEntryLockedByDefault_andAdminPasswordUnlockImmediateLockWorkflow() = runBlocking {
        // 1. By default, Staff manual entry is LOCKED for every operation scope
        assertFalse(repo.isStaffManualOperationAllowed(staffUser.id, StaffManualOperationScope.MANUAL_CUSTOMER_DELIVERY.code))
        assertFalse(repo.isStaffManualOperationAllowed(staffUser.id, StaffManualOperationScope.MANUAL_VEHICLE_TRANSFER.code))
        assertFalse(repo.isStaffManualOperationAllowed(staffUser.id, StaffManualOperationScope.MANUAL_EXCHANGE_QTY.code))

        // 2. Owner and Staff CANNOT unlock Staff Manual Entry (even if they know password)
        val ownerAttempt = repo.verifyAdminPasswordAndSetStaffManualAccess(
            actor = ownerUser,
            rawAdminPassword = "AdminSecret#950",
            configuredAdminPasswordHash = adminPasswordHash,
            targetStaffId = staffUser.id,
            enableManualEntry = true,
            deviceInfo = "OwnerTablet (API 33)"
        )
        assertTrue("Owner must be rejected", ownerAttempt is OperationResult.ValidationError)

        val staffSelfAttempt = repo.verifyAdminPasswordAndSetStaffManualAccess(
            actor = staffUser,
            rawAdminPassword = "AdminSecret#950",
            configuredAdminPasswordHash = adminPasswordHash,
            targetStaffId = staffUser.id,
            enableManualEntry = true,
            deviceInfo = "StaffPhone (API 33)"
        )
        assertTrue("Staff must be rejected", staffSelfAttempt is OperationResult.ValidationError)

        // 3. Admin with WRONG password is rejected and alert-logged
        val wrongPwdAttempt = repo.verifyAdminPasswordAndSetStaffManualAccess(
            actor = adminUser,
            rawAdminPassword = "WrongPassword123",
            configuredAdminPasswordHash = adminPasswordHash,
            targetStaffId = staffUser.id,
            enableManualEntry = true,
            deviceInfo = "AdminPhone (API 33)"
        )
        assertTrue("Wrong Admin password must fail", wrongPwdAttempt is OperationResult.ValidationError)
        assertFalse("Staff must remain LOCKED after wrong password", repo.isStaffManualOperationAllowed(staffUser.id))

        // 4. Admin with VALID salted PBKDF2 password unlocks ONLY Delivery + Exchange Manual Entry
        val scopedCsv = "${StaffManualOperationScope.MANUAL_CUSTOMER_DELIVERY.code},${StaffManualOperationScope.MANUAL_EXCHANGE_QTY.code}"
        val unlockResult = repo.verifyAdminPasswordAndSetStaffManualAccess(
            actor = adminUser,
            rawAdminPassword = "AdminSecret#950",
            configuredAdminPasswordHash = adminPasswordHash,
            targetStaffId = staffUser.id,
            enableManualEntry = true,
            allowedOperationsCsv = scopedCsv,
            reason = "Emergency evening stock count",
            durationMinutes = 60L,
            deviceInfo = "AdminPhone (API 33)"
        )
        assertTrue("Valid Admin password unlock must succeed: $unlockResult", unlockResult is OperationResult.Success)
        assertTrue(repo.isStaffManualOperationAllowed(staffUser.id, StaffManualOperationScope.MANUAL_CUSTOMER_DELIVERY.code))
        assertTrue(repo.isStaffManualOperationAllowed(staffUser.id, StaffManualOperationScope.MANUAL_EXCHANGE_QTY.code))
        assertFalse(
            "Unselected scope must remain LOCKED",
            repo.isStaffManualOperationAllowed(staffUser.id, StaffManualOperationScope.MANUAL_VEHICLE_TRANSFER.code)
        )

        // 5. Admin Immediate Lock revokes access instantly
        val lockResult = repo.lockStaffManualEntryImmediately(
            actor = adminUser,
            targetStaffId = staffUser.id,
            reason = "Shift completed",
            deviceInfo = "AdminPhone (API 33)"
        )
        assertTrue("Immediate lock must succeed: $lockResult", lockResult is OperationResult.Success)
        assertFalse(repo.isStaffManualOperationAllowed(staffUser.id, StaffManualOperationScope.MANUAL_CUSTOMER_DELIVERY.code))
        assertFalse(repo.isStaffManualOperationAllowed(staffUser.id, StaffManualOperationScope.MANUAL_EXCHANGE_QTY.code))

        // 6. Staff Access History records both unlock and lock with device info
        val accessHistory = db.manualStockControlDao().getAllAuditLogsOnce()
        assertTrue("Grant audit must be recorded", accessHistory.any { it.eventKind == "PERMISSION_GRANTED" && it.deviceInfo == "AdminPhone (API 33)" })
        assertTrue("Revoke audit must be recorded", accessHistory.any { it.eventKind == "PERMISSION_REVOKED" && it.deviceInfo == "AdminPhone (API 33)" })
    }

    @Test
    fun test06_rbacBlocksStaffAndOwnerFromAdminStoreOperationsWithAuditLog() = runBlocking {
        val oxy = db.productDao().getProductById(oxygenId)!!
        val line = AdminStoreOpLineItem(
            productId = oxy.id,
            productName = oxy.name,
            categoryName = oxy.category.displayName,
            productCategory = oxy.category,
            fullQty = 3,
            emptyQty = 0
        )

        val ownerRes = repo.adminStoreOpsCoordinator.commitStoreOperationBatch(
            actor = ownerUser,
            operationType = AdminStoreOpType.STORE_STOCK_IN,
            businessDate = today,
            items = listOf(line),
            batchKey = "SOPK-OWNER-BLOCK"
        )
        assertTrue("Owner must be blocked as view-only", ownerRes is OperationResult.ValidationError)

        val staffRes = repo.adminStoreOpsCoordinator.commitStoreOperationBatch(
            actor = staffUser,
            operationType = AdminStoreOpType.STORE_STOCK_IN,
            businessDate = today,
            items = listOf(line),
            batchKey = "SOPK-STAFF-BLOCK"
        )
        assertTrue("Staff must be blocked from Admin Store Operations", staffRes is OperationResult.ValidationError)

        val alerts = db.securityAuditLogDao().getRecentOnce()
        assertTrue(alerts.any { it.eventType == "ADMIN_STORE_OP_UNAUTHORIZED" && it.role == UserRole.OWNER_VIEW.name })
        assertTrue(alerts.any { it.eventType == "ADMIN_STORE_OP_UNAUTHORIZED" && it.role == UserRole.STAFF.name })
    }

    @Test
    fun test07_offlineSyncLifecycleAndCloudDtoSerializationAndReportTypes() = runBlocking {
        val oxy = db.productDao().getProductById(oxygenId)!!
        val batchKey = "SOPK-SYNC-001"
        val res = repo.adminStoreOpsCoordinator.commitStoreOperationBatch(
            actor = adminUser,
            operationType = AdminStoreOpType.DAMAGED_STOCK_ENTRY,
            businessDate = today,
            items = listOf(
                AdminStoreOpLineItem(
                    productId = oxy.id,
                    productName = oxy.name,
                    categoryName = oxy.category.displayName,
                    productCategory = oxy.category,
                    fullQty = 2,
                    emptyQty = 0
                )
            ),
            notes = "Valve leak inspection",
            batchKey = batchKey
        )
        assertTrue(res is OperationResult.Success)

        // PENDING -> FAILED -> SYNCED lifecycle
        assertEquals(1, repo.adminStoreOpsCoordinator.getPendingOrFailedBatchesOnce().count { it.batchKey == batchKey })
        repo.adminStoreOpsCoordinator.markBatchSyncState(batchKey, AdminStoreOpSyncStatus.FAILED, "Offline timeout")
        assertEquals(AdminStoreOpSyncStatus.FAILED.name, db.adminStoreOpBatchDao().getByBatchKey(batchKey)!!.syncStatus)
        repo.adminStoreOpsCoordinator.markBatchSyncState(batchKey, AdminStoreOpSyncStatus.SYNCED, "", batchKey)
        assertEquals(AdminStoreOpSyncStatus.SYNCED.name, db.adminStoreOpBatchDao().getByBatchKey(batchKey)!!.syncStatus)
        assertTrue(repo.adminStoreOpsCoordinator.getPendingOrFailedBatchesOnce().none { it.batchKey == batchKey })

        // Cloud DTOs construct cleanly for Firestore rules
        val entity = db.adminStoreOpBatchDao().getByBatchKey(batchKey)!!
        val cloudBatch = CloudAdminStoreOpBatch(
            batchKey = entity.batchKey,
            referenceNumber = entity.referenceNumber,
            businessDate = entity.businessDate,
            timestampMs = entity.timestampMs,
            operationType = entity.operationType,
            actorId = entity.actorId,
            actorName = entity.actorName,
            actorRole = entity.actorRole,
            deviceInfo = entity.deviceInfo,
            sourceLabel = entity.sourceLabel,
            destinationLabel = entity.destinationLabel,
            totalProducts = entity.totalProducts,
            totalFullQty = entity.totalFullQty,
            totalEmptyQty = entity.totalEmptyQty,
            exchangeBalanceQty = entity.exchangeBalanceQty,
            summaryText = entity.summaryText,
            itemsJson = entity.itemsJson,
            createdByUid = "uid-admin"
        )
        assertEquals(batchKey, cloudBatch.batchKey)
        val parsedJson = JSONArray(cloudBatch.itemsJson)
        assertEquals(1, parsedJson.length())
        assertEquals(2, parsedJson.getJSONObject(0).getInt("fullQty"))

        val cloudPolicy = CloudStaffManualAccessPolicy(
            staffDocId = "staff_${staffUser.id}",
            targetUserId = staffUser.id,
            targetUserName = staffUser.displayName,
            targetUserRole = staffUser.role.name,
            isUnlocked = false,
            updatedByUid = "uid-admin"
        )
        assertFalse(cloudPolicy.isUnlocked)

        // Verify all 3 new Report Types exist for PDF & Excel export
        assertTrue(ReportType.entries.contains(ReportType.QR_SCAN_HISTORY))
        assertTrue(ReportType.entries.contains(ReportType.VEHICLE_TRANSFER_REPORT))
        assertTrue(ReportType.entries.contains(ReportType.MANUAL_ENTRY_REPORT))
    }

    @Test
    fun test08_uiDashboardHeroQuickAccessAndStaffManualLockCardRenderCorrectly() {
        composeRule.setContent {
            ConcordGasTheme {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    BigBoldQrSmartScanButton(
                        subtitle = "Instant Full / Empty Cylinder QR & Barcode Scan",
                        onClick = {}
                    )
                    DashboardQuickAccessGrid(
                        viewerRole = UserRole.ADMIN,
                        onQrSmartScan = {},
                        onSmartExchange = {},
                        onStoreStock = {},
                        onVehicleStock = {},
                        onStoreEntries = {},
                        onVehicleTransfer = {},
                        onTransactionHistory = {},
                        onReports = {}
                    )
                    StaffManualEntryAccessAdminCard(
                        staffUsers = listOf(staffUser),
                        permissions = emptyList(),
                        auditLogs = emptyList(),
                        onUnlockWithAdminPassword = { _, _, _, _, _ -> OperationResult.Success("Unlocked") },
                        onLockImmediately = { _, _ -> OperationResult.Success("Locked") }
                    )
                }
            }
        }

        composeRule.onNodeWithTag("dashboard_hero_qr_smart_scan").assertIsDisplayed()
        composeRule.onNodeWithTag("qa_smart_exchange").assertIsDisplayed()
        composeRule.onNodeWithTag("qa_store_entries").assertIsDisplayed()
        composeRule.onNodeWithTag("qa_vehicle_transfer").assertIsDisplayed()
        composeRule.onNodeWithTag("qa_reports").assertIsDisplayed()
        composeRule.onNodeWithTag("staff_manual_access_status").assertExists()
        composeRule.onNodeWithTag("btn_enable_staff_manual_entry_${staffUser.id}").assertExists()
    }

    @Test
    fun test09_uiAdminStoreOperationsEnforcesOwnerViewOnlyMode() {
        composeRule.setContent {
            ConcordGasTheme {
                AdminStoreOperationsScreen(
                    viewerRole = UserRole.OWNER_VIEW,
                    selectedDate = today,
                    products = emptyList(),
                    storeRows = emptyList(),
                    vehicles = listOf(vehicleA),
                    batches = emptyList(),
                    onResolveQrCode = { _, _, _, _ -> null to null },
                    onCommitBatch = { _, _, _, _, _ -> OperationResult.ValidationError("Read only") },
                    onSyncPendingNow = { "Synced" },
                    onBack = {}
                )
            }
        }

        composeRule.onNodeWithText(
            "Read-Only Monitoring Mode: Store stock history is visible, while entry and edit controls are restricted to Admin."
        ).assertIsDisplayed()
        composeRule.onNodeWithTag("admin_store_ops_save_entry").assertDoesNotExist()
    }

    private fun assertNullOrBlank(value: String?) {
        assertTrue("Expected null or blank, got: $value", value.isNullOrBlank())
    }
}
