package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AntiTheftAlertType
import com.example.data.local.ConcordDatabase
import com.example.data.local.CylinderQrEntity
import com.example.data.local.ProductEntity
import com.example.data.local.QrSmartAuditEventEntity
import com.example.data.local.UserAccountEntity
import com.example.data.local.VehicleEntity
import com.example.data.model.BatchScanItemResult
import com.example.data.model.BatchScanStatus
import com.example.data.model.CylinderFillStatus
import com.example.data.model.CylinderLocationType
import com.example.data.model.OperationResult
import com.example.data.model.ProductCategory
import com.example.data.model.SmartExchangePendingReturnScanItem
import com.example.data.model.StaffFeaturePermission
import com.example.data.model.StockCalculator
import com.example.data.model.UserRole
import com.example.data.repository.InventoryRepository
import com.example.ui.screens.SmartExchangeScreen
import com.example.ui.theme.ConcordGasTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * End-to-end verification suite for:
 * **C&A GAS – SMART EXCHANGE MULTIPLE QR ENTRY & ONE-CLICK SAVE (v10.1.0)**
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp")
class SmartExchangeMultiQrOneClickSaveTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: ConcordDatabase
    private lateinit var repository: InventoryRepository

    private val testDate = "2026-12-08"

    @Before
    fun setUp() = runTest {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, ConcordDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = InventoryRepository(db)
        repository.initializeDatabase()
    }

    @After
    fun tearDown() {
        db.close()
    }

    private suspend fun adminUser(): UserAccountEntity =
        db.userDao().getAllUsersOnce().first { it.role == UserRole.ADMIN }

    private suspend fun staffUser(): UserAccountEntity =
        db.userDao().getAllUsersOnce().first { it.role == UserRole.STAFF }

    private suspend fun ownerUser(): UserAccountEntity =
        db.userDao().getAllUsersOnce().firstOrNull { it.role == UserRole.OWNER_VIEW }
            ?: UserAccountEntity(
                id = 998L,
                username = "owner",
                displayName = "Owner View",
                pinHash = "hash",
                role = UserRole.OWNER_VIEW
            )

    private suspend fun supervisorUser(): UserAccountEntity =
        db.userDao().getAllUsersOnce().firstOrNull { it.role == UserRole.SUPERVISOR }
            ?: UserAccountEntity(
                id = 999L,
                username = "supervisor",
                displayName = "Supervisor View",
                pinHash = "hash",
                role = UserRole.SUPERVISOR
            )

    private suspend fun productsByCategory(): Triple<ProductEntity, ProductEntity, ProductEntity> {
        val active = db.productDao().getAllProductsOnce().filter { it.isActive }
        val lpg = active.first { it.category == ProductCategory.COOKING_GAS }
        val industrial = active.first { it.category == ProductCategory.INDUSTRIAL_GAS }
        val mcg = active.firstOrNull { it.category == ProductCategory.MCG_CUTTING_GAS }
            ?: run {
                val id = db.productDao().insert(
                    ProductEntity(
                        category = ProductCategory.MCG_CUTTING_GAS,
                        name = "MCG 21KG Cutting Gas",
                        cylinderSizeKg = "21KG",
                        isActive = true
                    )
                )
                db.productDao().getAllProductsOnce().first { it.id == id }
            }
        return Triple(lpg, industrial, mcg)
    }

    private suspend fun setStoreOpening(prodId: Long, full: Int, empty: Int, admin: UserAccountEntity) {
        val res = repository.setOpeningStockForDate(
            scope = StockCalculator.SCOPE_STORE,
            vehicleId = 0L,
            productId = prodId,
            date = testDate,
            desiredOpeningFull = full,
            desiredOpeningEmpty = empty,
            admin = admin
        )
        assertTrue("Store opening failed: $res", res is OperationResult.Success)
    }

    private suspend fun setVehicleOpening(vehicleId: Long, prodId: Long, full: Int, empty: Int, admin: UserAccountEntity) {
        val res = repository.setOpeningStockForDate(
            scope = StockCalculator.SCOPE_VEHICLE,
            vehicleId = vehicleId,
            productId = prodId,
            date = testDate,
            desiredOpeningFull = full,
            desiredOpeningEmpty = empty,
            admin = admin
        )
        assertTrue("Vehicle opening failed: $res", res is OperationResult.Success)
    }

    private suspend fun seedCylinder(
        qrId: String,
        prodId: Long,
        company: String,
        fill: CylinderFillStatus,
        loc: CylinderLocationType,
        vehicleId: Long? = null,
        party: String = "",
        admin: UserAccountEntity
    ) {
        val res = repository.qrCoordinator.registerPermanentCylinder(
            actor = admin,
            rawQrCodeId = qrId,
            companyName = company,
            productId = prodId,
            initialFillStatus = fill,
            initialLocationType = loc,
            initialVehicleId = vehicleId,
            supplierOrCustomerName = party,
            businessDate = testDate
        )
        assertTrue("Seed cylinder $qrId failed: $res", res is OperationResult.Success)
    }

    // =========================================================================
    // 1. MULTI-CATEGORY (LPG + INDUSTRIAL + MCG) MULTI-QR + 3 FULL - 2 EMPTY = 1 PENDING
    // =========================================================================

    @Test
    fun `multi-product multi-category exchange commits atomically with exact pending balance and full audit`() = runTest {
        val admin = adminUser()
        val (lpg, industrial, mcg) = productsByCategory()

        setStoreOpening(lpg.id, full = 10, empty = 2, admin = admin)
        setStoreOpening(industrial.id, full = 10, empty = 2, admin = admin)
        setStoreOpening(mcg.id, full = 10, empty = 2, admin = admin)

        // 3 Full cylinders across LPG, Industrial, MCG
        seedCylinder("CAGAS-MX-F1", lpg.id, "CONCORD", CylinderFillStatus.FULL, CylinderLocationType.MAIN_STORE, admin = admin)
        seedCylinder("CAGAS-MX-F2", industrial.id, "CONCORD", CylinderFillStatus.FULL, CylinderLocationType.MAIN_STORE, admin = admin)
        seedCylinder("CAGAS-MX-F3", mcg.id, "CONCORD", CylinderFillStatus.FULL, CylinderLocationType.MAIN_STORE, admin = admin)

        // 2 Empty cylinders returned by customer (LPG + Industrial; MCG has 1 pending!)
        seedCylinder("CAGAS-MX-E1", lpg.id, "CONCORD", CylinderFillStatus.EMPTY, CylinderLocationType.CUSTOMER, party = "Apex Fabrication", admin = admin)
        seedCylinder("CAGAS-MX-E2", industrial.id, "CONCORD", CylinderFillStatus.EMPTY, CylinderLocationType.CUSTOMER, party = "Apex Fabrication", admin = admin)

        val selectedAll = setOf(lpg.id, industrial.id, mcg.id)

        // Draft rule: trying to save WITHOUT confirming pending balance (3 Full - 2 Empty = 1 Pending) must FAIL
        val blockedWithoutConfirm = repository.smartExchangeCoordinator.commitSmartExchangeAtomic(
            actor = admin,
            customerName = "Apex Fabrication",
            customerPhone = "9876543210",
            selectedFullProductIds = selectedAll,
            selectedEmptyProductIds = selectedAll,
            fullQrCodeIds = listOf("CAGAS-MX-F1", "CAGAS-MX-F2", "CAGAS-MX-F3"),
            emptyQrCodeIds = listOf("CAGAS-MX-E1", "CAGAS-MX-E2"),
            addPendingConfirmed = false,
            sourceVehicleId = null,
            businessDate = testDate,
            notes = "Multi-category delivery"
        )
        assertTrue("Unconfirmed pending balance must fail validation", blockedWithoutConfirm is OperationResult.ValidationError)

        // Confirm pending balance -> ONE-CLICK SAVE succeeds atomically
        val saveRes = repository.smartExchangeCoordinator.commitSmartExchangeAtomic(
            actor = admin,
            customerName = "Apex Fabrication",
            customerPhone = "9876543210",
            selectedFullProductIds = selectedAll,
            selectedEmptyProductIds = selectedAll,
            fullQrCodeIds = listOf("CAGAS-MX-F1", "CAGAS-MX-F2", "CAGAS-MX-F3"),
            emptyQrCodeIds = listOf("CAGAS-MX-E1", "CAGAS-MX-E2"),
            addPendingConfirmed = true,
            sourceVehicleId = null,
            businessDate = testDate,
            notes = "Multi-category delivery"
        )
        assertTrue("Expected atomic save success: $saveRes", saveRes is OperationResult.Success)

        // Verify stock balances: each product Full decreased by 1; LPG & Industrial Empty increased by 1; MCG Empty unchanged (+0)
        val storeRows = repository.observeStoreStock(testDate).first()
        val lpgRow = storeRows.first { it.product.id == lpg.id }
        val indRow = storeRows.first { it.product.id == industrial.id }
        val mcgRow = storeRows.first { it.product.id == mcg.id }

        assertEquals(9, lpgRow.storeFullBalance)
        assertEquals(3, lpgRow.storeEmptyBalance)
        assertEquals(9, indRow.storeFullBalance)
        assertEquals(3, indRow.storeEmptyBalance)
        assertEquals(9, mcgRow.storeFullBalance)
        assertEquals(2, mcgRow.storeEmptyBalance)

        // Verify pending empty record: exactly 1 MCG empty pending (never falsely marked as returned)
        val pending = db.qrSmartDao().getAllCustomerEmptyPendingOnce()
        val mcgPending = pending.filter { it.customerName == "Apex Fabrication" && it.productId == mcg.id }
        assertEquals(1, mcgPending.size)
        assertEquals(1, mcgPending.first().fullDeliveredQty)
        assertEquals(0, mcgPending.first().emptyReceivedQty)
        assertEquals(1, mcgPending.first().emptyPendingQty)
        assertEquals("OPEN", mcgPending.first().status)

        // Verify all 5 QR serials, User ID, Role, and Transaction ID are persisted in QrSmartAuditEventEntity
        val auditEvents = db.qrSmartDao().getAllAuditEventsOnce()
        val saveAudit = auditEvents.firstOrNull { it.eventType == "SMART_EXCHANGE_SAVE" }
        assertNotNull("SMART_EXCHANGE_SAVE audit event missing", saveAudit)
        assertTrue(saveAudit!!.transactionId.startsWith("SMX-"))
        assertEquals(admin.id, saveAudit.actorId)
        assertEquals(UserRole.ADMIN.name, saveAudit.actorRole)
        listOf("CAGAS-MX-F1", "CAGAS-MX-F2", "CAGAS-MX-F3", "CAGAS-MX-E1", "CAGAS-MX-E2").forEach { qr ->
            assertTrue("Audit details must include $qr: ${saveAudit.details}", saveAudit.details.contains(qr))
        }
        assertTrue("Audit must record UserID", saveAudit.details.contains("UserID:${admin.id}"))
        assertTrue("Audit must record Role", saveAudit.details.contains(UserRole.ADMIN.name))

        // Verify PermanentCylinderAuditEntity written for every cylinder in the transaction
        val permLogs = db.antiTheftDao().getAllPermanentAuditLogsOnce()
        val txPermLogs = permLogs.filter { it.transactionRef == saveAudit.transactionId }
        assertEquals("Expected 5 permanent cylinder audit logs (3 Full + 2 Empty)", 5, txPermLogs.size)

        // Future transaction: customer later returns the 1 pending MCG Empty cylinder
        seedCylinder("CAGAS-MX-E3", mcg.id, "CONCORD", CylinderFillStatus.EMPTY, CylinderLocationType.CUSTOMER, party = "Apex Fabrication", admin = admin)
        val pendingScan = repository.smartExchangeCoordinator.identifyAndValidatePendingReturnQr(
            rawQrCodeId = "CAGAS-MX-E3",
            actor = admin,
            selectedProductIds = setOf(mcg.id),
            alreadyScannedItems = emptyList(),
            selectedPendingRecordId = mcgPending.first().id,
            businessDate = testDate
        )
        assertEquals(BatchScanStatus.ACCEPTED, pendingScan.status)
        val settleRes = repository.smartExchangeCoordinator.commitPendingEmptyReturnBatchAtomic(
            actor = admin,
            selectedProductIds = setOf(mcg.id),
            acceptedItems = listOf(pendingScan),
            sourceVehicleId = null,
            businessDate = testDate,
            notes = "Settled later"
        )
        assertTrue("Pending return settlement failed: $settleRes", settleRes is OperationResult.Success)
        val updatedPending = db.qrSmartDao().getAllCustomerEmptyPendingOnce().first { it.id == mcgPending.first().id }
        assertEquals(0, updatedPending.emptyPendingQty)
        assertEquals("CLEARED", updatedPending.status)
    }

    // =========================================================================
    // 2. AUDITED PRE-SAVE DRAFT QR REMOVAL & PERMISSION CHECKS
    // =========================================================================

    @Test
    fun `draft QR removal logs immutable audit for Admin and permitted Staff, and blocks unauthorized roles`() = runTest {
        val admin = adminUser()
        val staff = staffUser()
        val owner = ownerUser()
        val supervisor = supervisorUser()

        // Admin allowed
        val adminRes = repository.smartExchangeCoordinator.recordDraftScanRemovalAudit(
            actor = admin,
            qrCodeId = "CAGAS-RM-001",
            scanDirection = "FULL",
            customerName = "Metro Hotel",
            reason = "Scanned wrong cylinder",
            businessDate = testDate
        )
        assertTrue(adminRes is OperationResult.Success)

        // Staff with permission allowed
        val staffOk = repository.smartExchangeCoordinator.recordDraftScanRemovalAudit(
            actor = staff,
            qrCodeId = "CAGAS-RM-002",
            scanDirection = "EMPTY",
            customerName = "Metro Hotel",
            reason = "Damaged valve",
            businessDate = testDate,
            staffPermissions = setOf(StaffFeaturePermission.SMART_EXCHANGE)
        )
        assertTrue(staffOk is OperationResult.Success)

        // Staff WITHOUT permission blocked
        val staffDenied = repository.smartExchangeCoordinator.recordDraftScanRemovalAudit(
            actor = staff,
            qrCodeId = "CAGAS-RM-003",
            scanDirection = "FULL",
            customerName = "Metro Hotel",
            reason = "Test",
            businessDate = testDate,
            staffPermissions = emptySet()
        )
        assertTrue(staffDenied is OperationResult.ValidationError)

        // Owner & Supervisor blocked
        assertTrue(
            repository.smartExchangeCoordinator.recordDraftScanRemovalAudit(
                actor = owner,
                qrCodeId = "CAGAS-RM-004",
                scanDirection = "FULL",
                customerName = "Metro Hotel",
                reason = "Test",
                businessDate = testDate
            ) is OperationResult.ValidationError
        )
        assertTrue(
            repository.smartExchangeCoordinator.recordDraftScanRemovalAudit(
                actor = supervisor,
                qrCodeId = "CAGAS-RM-005",
                scanDirection = "EMPTY",
                customerName = "Metro Hotel",
                reason = "Test",
                businessDate = testDate
            ) is OperationResult.ValidationError
        )

        // Verify both audit tables contain the 2 authorized removals and none of the blocked ones
        val smartRemovals = db.qrSmartDao().getAllAuditEventsOnce()
            .filter { it.eventType == "SMART_EXCHANGE_DRAFT_QR_REMOVED" }
        assertEquals(2, smartRemovals.size)
        assertTrue(smartRemovals.any { it.activeQrCodeId == "CAGAS-RM-001" && it.actorRole == "ADMIN" })
        assertTrue(smartRemovals.any { it.activeQrCodeId == "CAGAS-RM-002" && it.actorRole == "STAFF" })

        val permRemovals = db.antiTheftDao().getAllPermanentAuditLogsOnce()
            .filter { it.operationType == "SMART_EXCHANGE_DRAFT_QR_REMOVED" }
        assertEquals(2, permRemovals.size)
    }

    // =========================================================================
    // 3. ATOMIC ROLLBACK ON VALIDATION ERROR & DOUBLE-CLICK IDEMPOTENCY
    // =========================================================================

    @Test
    fun `atomic save rolls back completely on validation error and blocks duplicate transactionId`() = runTest {
        val admin = adminUser()
        val (lpg, _, _) = productsByCategory()

        setStoreOpening(lpg.id, full = 5, empty = 1, admin = admin)
        seedCylinder("CAGAS-AT-F1", lpg.id, "CONCORD", CylinderFillStatus.FULL, CylinderLocationType.MAIN_STORE, admin = admin)
        seedCylinder("CAGAS-AT-F2", lpg.id, "CONCORD", CylinderFillStatus.FULL, CylinderLocationType.MAIN_STORE, admin = admin)
        seedCylinder("CAGAS-AT-E1", lpg.id, "CONCORD", CylinderFillStatus.EMPTY, CylinderLocationType.CUSTOMER, party = "Star Kitchen", admin = admin)

        // Duplicate QR in Full list must fail atomically with ZERO stock/cylinder changes
        val dupRes = repository.smartExchangeCoordinator.commitSmartExchangeAtomic(
            actor = admin,
            customerName = "Star Kitchen",
            customerPhone = "",
            selectedFullProductIds = setOf(lpg.id),
            selectedEmptyProductIds = setOf(lpg.id),
            fullQrCodeIds = listOf("CAGAS-AT-F1", "CAGAS-AT-F1"),
            emptyQrCodeIds = listOf("CAGAS-AT-E1"),
            addPendingConfirmed = true,
            sourceVehicleId = null,
            businessDate = testDate
        )
        assertTrue(dupRes is OperationResult.ValidationError)

        // Stock and cylinder locations must be completely untouched
        val storeRowBefore = repository.observeStoreStock(testDate).first().first { it.product.id == lpg.id }
        assertEquals(5, storeRowBefore.storeFullBalance)
        assertEquals(1, storeRowBefore.storeEmptyBalance)
        assertEquals(CylinderLocationType.MAIN_STORE, db.qrCylinderDao().getByQrCodeId("CAGAS-AT-F1")!!.locationType)

        // Valid save with explicit transactionId
        val txId = "SMX-TEST-IDEMPOTENT-01"
        val firstSave = repository.smartExchangeCoordinator.commitSmartExchangeAtomic(
            actor = admin,
            customerName = "Star Kitchen",
            customerPhone = "",
            selectedFullProductIds = setOf(lpg.id),
            selectedEmptyProductIds = setOf(lpg.id),
            fullQrCodeIds = listOf("CAGAS-AT-F1"),
            emptyQrCodeIds = listOf("CAGAS-AT-E1"),
            addPendingConfirmed = false,
            sourceVehicleId = null,
            businessDate = testDate,
            transactionId = txId
        )
        assertTrue("First save should succeed: $firstSave", firstSave is OperationResult.Success)

        // Double-click / duplicate save with same transactionId must be blocked
        val duplicateSave = repository.smartExchangeCoordinator.commitSmartExchangeAtomic(
            actor = admin,
            customerName = "Star Kitchen",
            customerPhone = "",
            selectedFullProductIds = setOf(lpg.id),
            selectedEmptyProductIds = setOf(lpg.id),
            fullQrCodeIds = listOf("CAGAS-AT-F2"),
            emptyQrCodeIds = emptyList(),
            addPendingConfirmed = true,
            sourceVehicleId = null,
            businessDate = testDate,
            transactionId = txId
        )
        assertTrue("Duplicate transactionId must be blocked", duplicateSave is OperationResult.ValidationError)
        // Store stock only decremented once (5 -> 4)
        val storeRowAfter = repository.observeStoreStock(testDate).first().first { it.product.id == lpg.id }
        assertEquals(4, storeRowAfter.storeFullBalance)
        assertEquals(2, storeRowAfter.storeEmptyBalance)
    }

    // =========================================================================
    // 4. ROLE RULES: ADMIN-ONLY CORRECTION + STAFF ASSIGNED VEHICLE LOCK
    // =========================================================================

    @Test
    fun `admin correction appends audit without altering original, non-admin blocked with security alert, staff locked to assigned vehicle`() = runTest {
        val admin = adminUser()
        val staff = staffUser()
        val owner = ownerUser()
        val (lpg, _, _) = productsByCategory()

        // Admin appends a correction -> succeeds
        val corrOk = repository.smartExchangeCoordinator.recordAdminSmartExchangeCorrection(
            actor = admin,
            originalTransactionId = "SMX-ORIG-1001",
            correctionSummary = "Customer phone updated to 9000112233",
            reason = "Typo during entry",
            businessDate = testDate
        )
        assertTrue("Admin correction should succeed: $corrOk", corrOk is OperationResult.Success)

        // Staff tries to modify history -> blocked AND logged as UNAUTHORIZED_ADJUSTMENT security alert
        val staffAttempt = repository.smartExchangeCoordinator.recordAdminSmartExchangeCorrection(
            actor = staff,
            originalTransactionId = "SMX-ORIG-1001",
            correctionSummary = "Attempted edit",
            reason = "Unauthorized",
            businessDate = testDate
        )
        assertTrue("Staff correction must be blocked", staffAttempt is OperationResult.ValidationError)

        // Owner tries to modify history -> blocked
        val ownerAttempt = repository.smartExchangeCoordinator.recordAdminSmartExchangeCorrection(
            actor = owner,
            originalTransactionId = "SMX-ORIG-1001",
            correctionSummary = "Owner edit",
            reason = "Read only",
            businessDate = testDate
        )
        assertTrue("Owner correction must be blocked", ownerAttempt is OperationResult.ValidationError)

        val alerts = db.antiTheftDao().getAllAlertsOnce()
        assertTrue(
            "Expected UNAUTHORIZED_ADJUSTMENT alert for Staff",
            alerts.any { it.alertType == AntiTheftAlertType.UNAUTHORIZED_ADJUSTMENT && it.staffId == staff.id }
        )

        // Staff assigned-vehicle lock: assign a different staff user to another vehicle and verify Staff cannot dispatch from it
        val vehicles = db.vehicleDao().getAllVehiclesOnce()
        val otherVehicle = vehicles.firstOrNull { it.staffUserId != staff.id }
            ?: run {
                val otherStaffId = db.userDao().insert(
                    UserAccountEntity(
                        username = "other_driver",
                        displayName = "Other Driver",
                        pinHash = "hash",
                        role = UserRole.STAFF
                    )
                )
                val vId = db.vehicleDao().insert(
                    VehicleEntity(
                        name = "Other Staff Van",
                        staffUserId = otherStaffId
                    )
                )
                db.vehicleDao().getAllVehiclesOnce().first { it.id == vId }
            }

        setVehicleOpening(otherVehicle.id, lpg.id, full = 3, empty = 0, admin = admin)
        seedCylinder(
            "CAGAS-LOCK-F1",
            lpg.id,
            "CONCORD",
            CylinderFillStatus.FULL,
            CylinderLocationType.VEHICLE,
            vehicleId = otherVehicle.id,
            admin = admin
        )

        val crossVehicleBlocked = repository.smartExchangeCoordinator.commitSmartExchangeAtomic(
            actor = staff,
            customerName = "Blocked Customer",
            customerPhone = "",
            selectedFullProductIds = setOf(lpg.id),
            selectedEmptyProductIds = setOf(lpg.id),
            fullQrCodeIds = listOf("CAGAS-LOCK-F1"),
            emptyQrCodeIds = emptyList(),
            addPendingConfirmed = true,
            sourceVehicleId = otherVehicle.id,
            businessDate = testDate
        )
        assertTrue("Staff cross-vehicle dispatch must be blocked", crossVehicleBlocked is OperationResult.ValidationError)
    }

    // =========================================================================
    // 5. COMPOSE UI: 8-STEP MULTI-QR WORKFLOW, DRAFT PRESERVATION & AUDITED REMOVAL
    // =========================================================================

    @Test
    fun `compose UI supports LPG Industrial MCG tabs, multi-QR draft removal, preserves draft on error, and shows confirmation on save`() {
        val lpgProd = ProductEntity(id = 1L, category = ProductCategory.COOKING_GAS, name = "12KG LPG", cylinderSizeKg = "12KG")
        val indProd = ProductEntity(id = 2L, category = ProductCategory.INDUSTRIAL_GAS, name = "Oxygen 7M3", cylinderSizeKg = "7M3")
        val mcgProd = ProductEntity(id = 3L, category = ProductCategory.MCG_CUTTING_GAS, name = "MCG 21KG", cylinderSizeKg = "21KG")
        val products = listOf(lpgProd, indProd, mcgProd)

        var failNextSave = true
        val removedLog = mutableListOf<Triple<String, String, String>>()
        val savedCalls = mutableListOf<Pair<List<String>, List<String>>>()

        composeRule.setContent {
            ConcordGasTheme {
                SmartExchangeScreen(
                    viewerRole = UserRole.ADMIN,
                    actorDisplayName = "Admin Boss",
                    staffPermissions = StaffFeaturePermission.entries.toSet(),
                    products = products,
                    vehicles = emptyList(),
                    assignedVehicleId = null,
                    knownCustomerNames = listOf("Metro Gas Depot"),
                    pendingRecords = emptyList(),
                    auditEvents = listOf(
                        QrSmartAuditEventEntity(
                            id = 1L,
                            eventKey = "EV-1",
                            transactionId = "SMX-20261208-AAA111",
                            activeQrCodeId = "CAGAS-001",
                            eventType = "SMART_EXCHANGE_SAVE",
                            actorId = 1L,
                            actorName = "Admin Boss",
                            actorRole = "ADMIN",
                            newLocation = "Metro Gas Depot",
                            details = "Smart Exchange SMX-20261208-AAA111",
                            businessDate = testDate,
                            timestampMs = 1700000000000L
                        )
                    ),
                    onValidateFullQr = { rawQr, selectedProds, scannedFull, _, _ ->
                        val prod = if (rawQr.contains("IND")) indProd else lpgProd
                        if (prod.id !in selectedProds) {
                            BatchScanItemResult(rawQr, BatchScanStatus.PRODUCT_MISMATCH, "Wrong product")
                        } else if (rawQr in scannedFull) {
                            BatchScanItemResult(rawQr, BatchScanStatus.DUPLICATE, "Duplicate")
                        } else {
                            BatchScanItemResult(
                                qrCodeId = rawQr,
                                status = BatchScanStatus.ACCEPTED,
                                reason = "Accepted",
                                cylinder = CylinderQrEntity(
                                    qrCodeId = rawQr,
                                    productId = prod.id,
                                    productName = prod.name,
                                    companyName = "CONCORD",
                                    cylinderSize = prod.cylinderSizeKg,
                                    fillStatus = CylinderFillStatus.FULL,
                                    locationType = CylinderLocationType.MAIN_STORE
                                )
                            )
                        }
                    },
                    onValidateEmptyQr = { rawQr, _, _, _ ->
                        BatchScanItemResult(
                            qrCodeId = rawQr,
                            status = BatchScanStatus.ACCEPTED,
                            reason = "Accepted Empty",
                            cylinder = CylinderQrEntity(
                                qrCodeId = rawQr,
                                productId = lpgProd.id,
                                productName = lpgProd.name,
                                companyName = "CONCORD",
                                cylinderSize = lpgProd.cylinderSizeKg,
                                fillStatus = CylinderFillStatus.EMPTY,
                                locationType = CylinderLocationType.CUSTOMER
                            )
                        )
                    },
                    onCommitSmartExchange = { _, _, _, _, _, _, _, _, _, _ -> },
                    onValidatePendingReturnQr = { rawQr, _, _, _ ->
                        SmartExchangePendingReturnScanItem(rawQr, BatchScanStatus.INVALID, "N/A")
                    },
                    onCommitPendingReturnBatch = { _, _, _, _, _ -> },
                    onCommitSmartExchangeDetailed = { _, _, _, _, fullQrs, emptyQrs, _, _, _ ->
                        if (failNextSave) {
                            failNextSave = false
                            OperationResult.ValidationError("Simulated network/stock validation error")
                        } else {
                            savedCalls += fullQrs to emptyQrs
                            OperationResult.Success("Saved SMX-20261208-OK999 • Full:${fullQrs.size} Empty:${emptyQrs.size}")
                        }
                    },
                    onLogDraftQrRemoval = { qrId, direction, _, reason ->
                        removedLog += Triple(qrId, direction, reason)
                        OperationResult.Success("Removed $qrId")
                    },
                    onAdminCorrectTransaction = { _, _, _ -> },
                    onBack = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Bold Hero Card, DRAFT badge, live counters, and FULL SCAN / EMPTY SCAN buttons visible
        composeRule.onNodeWithTag("smart_exchange_hero_card").assertIsDisplayed()
        composeRule.onNodeWithTag("smart_exchange_draft_badge").assertIsDisplayed()
        composeRule.onNodeWithTag("smart_exchange_counter_full").assertIsDisplayed()
        composeRule.onNodeWithTag("smart_exchange_counter_empty").assertIsDisplayed()
        composeRule.onNodeWithTag("smart_exchange_counter_pending").assertIsDisplayed()
        composeRule.onNodeWithTag("smart_exchange_full_scan_mode_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("smart_exchange_empty_scan_mode_btn").assertIsDisplayed()

        // STEP 1: Enter customer
        composeRule.onNodeWithTag("smart_exchange_workflow_list")
            .performScrollToNode(hasTestTag("smart_exchange_customer_name"))
        composeRule.onNodeWithTag("smart_exchange_customer_name").performTextInput("Metro Gas Depot")

        // STEP 2: Verify LPG / Industrial / MCG category tabs and select LPG + Industrial
        composeRule.onNodeWithTag("smart_exchange_workflow_list")
            .performScrollToNode(hasTestTag("smart_exchange_full_product_category_tabs"))
        composeRule.onNodeWithTag("smart_exchange_full_product_cat_lpg").assertIsDisplayed()
        composeRule.onNodeWithTag("smart_exchange_full_product_cat_industrial").assertIsDisplayed()
        composeRule.onNodeWithTag("smart_exchange_full_product_cat_mcg").assertIsDisplayed()

        composeRule.onNodeWithTag("smart_exchange_workflow_list")
            .performScrollToNode(hasTestTag("smart_exchange_full_product_item_1"))
        composeRule.onNodeWithTag("smart_exchange_full_product_item_1").performClick()
        composeRule.onNodeWithTag("smart_exchange_workflow_list")
            .performScrollToNode(hasTestTag("smart_exchange_full_product_item_2"))
        composeRule.onNodeWithTag("smart_exchange_full_product_item_2").performClick()

        // STEP 3: Scan 3 Full Cylinders (1 mistaken QR to remove with audit, 2 kept)
        composeRule.onNodeWithTag("smart_exchange_workflow_list")
            .performScrollToNode(hasTestTag("smart_exchange_full_qr_input"))
        composeRule.onNodeWithTag("smart_exchange_full_qr_input").performTextInput("CAGAS-UI-F1")
        composeRule.onNodeWithTag("smart_exchange_full_qr_scan_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("smart_exchange_full_qr_input").performTextInput("CAGAS-UI-IND2")
        composeRule.onNodeWithTag("smart_exchange_full_qr_scan_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("smart_exchange_full_qr_input").performTextInput("CAGAS-UI-WRONG")
        composeRule.onNodeWithTag("smart_exchange_full_qr_scan_button").performClick()
        composeRule.waitForIdle()

        // Remove mistaken QR via audited removal dialog
        composeRule.onNodeWithTag("smart_exchange_workflow_list")
            .performScrollToNode(hasTestTag("smart_exchange_remove_CAGAS-UI-WRONG"))
        composeRule.onNodeWithTag("smart_exchange_remove_CAGAS-UI-WRONG").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("smart_exchange_remove_reason_input").performTextInput("Wrong sticker")
        composeRule.onNodeWithTag("smart_exchange_confirm_remove_button").performClick()
        composeRule.waitForIdle()

        assertEquals(1, removedLog.size)
        assertEquals("CAGAS-UI-WRONG", removedLog.first().first)
        assertEquals("FULL", removedLog.first().second)

        // STEP 5 & 6: Scan 1 Returned Empty Cylinder (2 Full - 1 Empty = 1 Pending)
        composeRule.onNodeWithTag("smart_exchange_workflow_list")
            .performScrollToNode(hasTestTag("smart_exchange_empty_qr_input"))
        composeRule.onNodeWithTag("smart_exchange_empty_qr_input").performTextInput("CAGAS-UI-E1")
        composeRule.onNodeWithTag("smart_exchange_empty_qr_scan_button").performClick()
        composeRule.waitForIdle()

        // STEP 7: Confirm pending empty balance
        composeRule.onNodeWithTag("smart_exchange_workflow_list")
            .performScrollToNode(hasTestTag("smart_exchange_add_pending_button"))
        composeRule.onNodeWithTag("smart_exchange_add_pending_button").performClick()
        composeRule.waitForIdle()

        // STEP 8: First click fails validation -> draft MUST be preserved (2 Full QRs & 1 Empty QR still present!)
        composeRule.onNodeWithTag("smart_exchange_workflow_list")
            .performScrollToNode(hasTestTag("smart_exchange_save_entry_button"))
        composeRule.onNodeWithTag("smart_exchange_save_entry_button").performClick()
        composeRule.waitForIdle()
        assertEquals("Failed save must not clear draft or commit", 0, savedCalls.size)

        // Second click succeeds -> ONE-CLICK SAVE commits all QRs and displays saved confirmation banner
        composeRule.onNodeWithTag("smart_exchange_save_entry_button").performClick()
        composeRule.waitForIdle()
        assertEquals(1, savedCalls.size)
        assertEquals(2, savedCalls.first().first.size)
        assertEquals(setOf("CAGAS-UI-F1", "CAGAS-UI-IND2"), savedCalls.first().first.toSet())
        assertEquals(listOf("CAGAS-UI-E1"), savedCalls.first().second)

        composeRule.onNodeWithTag("smart_exchange_workflow_list")
            .performScrollToNode(hasTestTag("smart_exchange_saved_confirmation"))
        composeRule.onNodeWithTag("smart_exchange_saved_confirmation").assertIsDisplayed()

        // Admin History tab shows Admin-only Correct action button
        composeRule.onNodeWithTag("smart_exchange_tab_history").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("smart_exchange_admin_correct_SMX-20261208-AAA111").assertIsDisplayed()
    }

    @Test
    fun `staff Smart Exchange history hides Admin correction button and keeps workflow simple`() {
        composeRule.setContent {
            ConcordGasTheme {
                SmartExchangeScreen(
                    viewerRole = UserRole.STAFF,
                    actorDisplayName = "Driver Ravi",
                    staffPermissions = setOf(StaffFeaturePermission.SMART_EXCHANGE),
                    products = listOf(
                        ProductEntity(id = 1L, category = ProductCategory.COOKING_GAS, name = "12KG LPG", cylinderSizeKg = "12KG")
                    ),
                    vehicles = listOf(VehicleEntity(id = 10L, name = "Van 1", staffUserId = 2L)),
                    assignedVehicleId = 10L,
                    knownCustomerNames = emptyList(),
                    pendingRecords = emptyList(),
                    auditEvents = listOf(
                        QrSmartAuditEventEntity(
                            id = 1L,
                            eventKey = "EV-STAFF-1",
                            transactionId = "SMX-20261208-BBB222",
                            activeQrCodeId = "CAGAS-001",
                            eventType = "SMART_EXCHANGE_SAVE",
                            actorId = 2L,
                            actorName = "Driver Ravi",
                            actorRole = "STAFF",
                            newLocation = "City Cafe",
                            details = "Smart Exchange SMX-20261208-BBB222",
                            businessDate = testDate,
                            timestampMs = 1700000000000L
                        )
                    ),
                    onValidateFullQr = { rawQr, _, _, _, _ -> BatchScanItemResult(rawQr, BatchScanStatus.INVALID, "N/A") },
                    onValidateEmptyQr = { rawQr, _, _, _ -> BatchScanItemResult(rawQr, BatchScanStatus.INVALID, "N/A") },
                    onCommitSmartExchange = { _, _, _, _, _, _, _, _, _, _ -> },
                    onValidatePendingReturnQr = { rawQr, _, _, _ -> SmartExchangePendingReturnScanItem(rawQr, BatchScanStatus.INVALID, "N/A") },
                    onCommitPendingReturnBatch = { _, _, _, _, _ -> },
                    onAdminCorrectTransaction = null,
                    onBack = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("smart_exchange_hero_card").assertIsDisplayed()
        composeRule.onNodeWithTag("smart_exchange_tab_history").performClick()
        composeRule.waitForIdle()

        // Staff must NEVER see the Admin correction button
        val adminCorrectNodes = composeRule.onAllNodesWithTag("smart_exchange_admin_correct_SMX-20261208-BBB222").fetchSemanticsNodes()
        assertTrue("Staff must not see Admin correction button", adminCorrectNodes.isEmpty())
    }
}
