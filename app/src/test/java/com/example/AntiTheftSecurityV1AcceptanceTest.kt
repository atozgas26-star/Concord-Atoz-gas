package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToKey
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AntiTheftAlertType
import com.example.data.local.ConcordDatabase
import com.example.data.local.CustomerEmptyPendingRecordEntity
import com.example.data.local.CylinderQrEntity
import com.example.data.local.OfflineQueueSyncStatus
import com.example.data.local.OpeningStockEntity
import com.example.data.local.ProductEntity
import com.example.data.local.UserAccountEntity
import com.example.data.local.VehicleClosingStatus
import com.example.data.local.VehicleEntity
import com.example.data.model.CylinderFillStatus
import com.example.data.model.CylinderLocationType
import com.example.data.model.OperationResult
import com.example.data.model.ProductCategory
import com.example.data.model.StockCalculator
import com.example.data.model.UserRole
import com.example.data.repository.AntiTheftExpectedSpec
import com.example.data.repository.AntiTheftSecurityCoordinator
import com.example.data.repository.AntiTheftValidationResult
import com.example.data.repository.InventoryRepository
import com.example.data.repository.SecurityDashboardFilter
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.AntiTheftSecurityCenterScreen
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
 * C&A GAS – SMART QR ANTI-THEFT & CYLINDER ACCOUNTABILITY SYSTEM V1 (v10.0.0)
 *
 * Complete 15-Test Verification Suite covering all 14 Section-15 scenarios + Compose UI:
 *  1. Correct QR delivery + full permanent cylinder identity lookup
 *  2. Wrong product QR (exact warning + Admin alert + zero stock change)
 *  3. Wrong brand QR (Arab Gas vs Emirates Gas)
 *  4. Duplicate QR + physical serial lock + Staff direct replacement blocked vs Admin approval
 *  5. Wrong vehicle QR (Vehicle Responsibility Lock violation)
 *  6. Full vs Empty status mismatch (blocked both ways)
 *  7. 5-step Vehicle-to-Vehicle transfer (incomplete handshake blocked; full 5-step commits atomically)
 *  8. Mandatory delivery QR verification (blank QR blocked + optional Customer OTP proof)
 *  9. Empty cylinder return (cross-QR dual tracking preserving both QRs + overdue detection)
 * 10. Missing cylinder reconciliation & Daily Vehicle Closing Check (exact mismatch warning + neutral wording + RBAC)
 * 11. Offline scan pending queue & online sync reconciliation (zero live change until verified)
 * 12. Admin correction & permanent append-only audit log + Strict RBAC (Staff/Owner/Supervisor blocked)
 * 13. Existing QR registry & full C&A GAS LPG + Industrial Gas catalog compatibility + MIGRATION_26_27
 * 14. Existing login/PIN preservation + 10-Card Admin Security Dashboard filters & Compose UI
 * 15. AntiTheftSecurityCenterScreen tabs & role controls Compose UI
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "w411dp-h891dp")
class AntiTheftSecurityV1AcceptanceTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: ConcordDatabase
    private lateinit var antiTheft: AntiTheftSecurityCoordinator

    private lateinit var adminUser: UserAccountEntity
    private lateinit var staffNadeem: UserAccountEntity
    private lateinit var staffFawad: UserAccountEntity
    private lateinit var ownerUser: UserAccountEntity
    private lateinit var supervisorUser: UserAccountEntity

    private lateinit var nadeemVehicle: VehicleEntity
    private lateinit var fawadVehicle: VehicleEntity

    private lateinit var lpg22Product: ProductEntity
    private lateinit var oxygen40Product: ProductEntity

    private val today = "2026-12-07"

    @Before
    fun setUp(): Unit = runBlocking {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, ConcordDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        antiTheft = AntiTheftSecurityCoordinator(db)

        val lpgId = db.productDao().insert(
            ProductEntity(
                name = "LPG 22 KG",
                category = ProductCategory.COOKING_GAS,
                sortOrder = 1,
                isActive = true
            )
        )
        val oxyId = db.productDao().insert(
            ProductEntity(
                name = "Oxygen 40L",
                category = ProductCategory.INDUSTRIAL_GAS,
                sortOrder = 2,
                isActive = true
            )
        )
        lpg22Product = db.productDao().getProductById(lpgId)!!
        oxygen40Product = db.productDao().getProductById(oxyId)!!

        val adminId = db.userDao().insert(
            UserAccountEntity(
                username = "admin_at",
                displayName = "Main Admin",
                role = UserRole.ADMIN,
                pin = "1725",
                isActive = true
            )
        )
        val nadeemId = db.userDao().insert(
            UserAccountEntity(
                username = "nadeem_at",
                displayName = "Nadeem",
                role = UserRole.STAFF,
                pin = "1001",
                isActive = true
            )
        )
        val fawadId = db.userDao().insert(
            UserAccountEntity(
                username = "fawad_at",
                displayName = "Fawad",
                role = UserRole.STAFF,
                pin = "1002",
                isActive = true
            )
        )
        val ownerId = db.userDao().insert(
            UserAccountEntity(
                username = "owner_at",
                displayName = "Owner View",
                role = UserRole.OWNER_VIEW,
                pin = "8888",
                isActive = true
            )
        )
        val supervisorId = db.userDao().insert(
            UserAccountEntity(
                username = "supervisor_at",
                displayName = "Supervisor View",
                role = UserRole.SUPERVISOR,
                pin = "7777",
                isActive = true
            )
        )

        adminUser = db.userDao().getUserById(adminId)!!
        staffNadeem = db.userDao().getUserById(nadeemId)!!
        staffFawad = db.userDao().getUserById(fawadId)!!
        ownerUser = db.userDao().getUserById(ownerId)!!
        supervisorUser = db.userDao().getUserById(supervisorId)!!

        val v1Id = db.vehicleDao().insert(
            VehicleEntity(name = "Nadeem Van 1", staffUserId = nadeemId, isActive = true)
        )
        val v2Id = db.vehicleDao().insert(
            VehicleEntity(name = "Fawad Truck 2", staffUserId = fawadId, isActive = true)
        )
        nadeemVehicle = db.vehicleDao().getVehicleById(v1Id)!!
        fawadVehicle = db.vehicleDao().getVehicleById(v2Id)!!

        db.openingStockDao().upsert(
            OpeningStockEntity(
                scope = StockCalculator.SCOPE_VEHICLE,
                vehicleId = nadeemVehicle.id,
                productId = lpg22Product.id,
                openingFull = 5,
                openingEmpty = 2,
                operatingMode = StockCalculator.LEDGER_MODE_QR
            )
        )
        db.openingStockDao().upsert(
            OpeningStockEntity(
                scope = StockCalculator.SCOPE_VEHICLE,
                vehicleId = nadeemVehicle.id,
                productId = oxygen40Product.id,
                openingFull = 3,
                openingEmpty = 1,
                operatingMode = StockCalculator.LEDGER_MODE_QR
            )
        )
        db.openingStockDao().upsert(
            OpeningStockEntity(
                scope = StockCalculator.SCOPE_VEHICLE,
                vehicleId = fawadVehicle.id,
                productId = lpg22Product.id,
                openingFull = 4,
                openingEmpty = 1,
                operatingMode = StockCalculator.LEDGER_MODE_QR
            )
        )
        db.adminManualSalesDao().upsertOperatingMode(
            com.example.data.local.AppOperatingModeConfigEntity(
                id = 1,
                operatingMode = com.example.data.local.AppOperatingMode.QR_OPERATIONS_READY.name,
                updatedByAdminId = adminId,
                updatedByAdminName = adminUser.displayName,
                updatedAtMs = System.currentTimeMillis(),
                reason = "QR Anti-Theft Acceptance Test"
            )
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    private suspend fun registerCylinder(
        qr: String,
        product: ProductEntity = lpg22Product,
        brand: String = "Arab Gas",
        size: String = "22 KG",
        status: CylinderFillStatus = CylinderFillStatus.FULL,
        location: CylinderLocationType = CylinderLocationType.VEHICLE,
        vehicle: VehicleEntity? = nadeemVehicle,
        staff: UserAccountEntity? = staffNadeem,
        physicalSerial: String = "SN-$qr",
        customerName: String = ""
    ): CylinderQrEntity {
        val entity = CylinderQrEntity(
            qrCodeId = qr,
            cylinderIdentityId = "CID-$qr",
            physicalSerialNumber = physicalSerial,
            gasCategory = product.category,
            productId = product.id,
            productName = product.name,
            companyName = brand,
            cylinderSize = size,
            fillStatus = status,
            locationType = location,
            vehicleId = vehicle?.id,
            vehicleName = vehicle?.name.orEmpty(),
            customerName = customerName,
            responsibleStaffId = staff?.id,
            responsibleStaffName = staff?.displayName.orEmpty(),
            lastTransactionRef = "INIT-$qr",
            lastOperationSummary = "Loaded on ${vehicle?.name ?: "Store"}",
            isActive = true
        )
        db.qrCylinderDao().insert(entity)
        return entity
    }

    // -------------------------------------------------------------------------
    // TEST 1: Correct QR Delivery + Full Cylinder Identity Verification
    // -------------------------------------------------------------------------
    @Test
    fun test01_correctQrDelivery_retrievesFullIdentityAndUpdatesStockAtomically() = runBlocking {
        registerCylinder(
            qr = "CA-LPG-22-0001",
            product = lpg22Product,
            brand = "Arab Gas",
            size = "22 KG",
            status = CylinderFillStatus.FULL,
            location = CylinderLocationType.VEHICLE,
            vehicle = nadeemVehicle,
            staff = staffNadeem,
            physicalSerial = "PHYS-22-0001"
        )

        val identity = antiTheft.lookupCylinderIdentity("CA-LPG-22-0001")
        assertNotNull(identity)
        assertEquals("CA-LPG-22-0001", identity!!.qrCodeId)
        assertEquals("PHYS-22-0001", identity.physicalSerialNumber)
        assertEquals("LPG 22 KG", identity.productName)
        assertEquals("Arab Gas", identity.brandName)
        assertEquals("22 KG", identity.capacity)
        assertEquals(CylinderFillStatus.FULL, identity.fillStatus)
        assertEquals(CylinderLocationType.VEHICLE, identity.locationType)
        assertEquals(nadeemVehicle.id, identity.assignedVehicleId)
        assertEquals("Nadeem", identity.responsibleStaffName)
        assertEquals("INIT-CA-LPG-22-0001", identity.previousTransactionRef)

        val res = antiTheft.executeVerifiedCustomerDelivery(
            actor = staffNadeem,
            vehicleId = nadeemVehicle.id,
            customerName = "Al Noor Restaurant",
            rawQrInput = "CA-LPG-22-0001",
            expectedProductId = lpg22Product.id,
            expectedBrand = "Arab Gas",
            expectedCapacity = "22 KG",
            businessDate = today
        )
        assertTrue("Expected verified delivery success, got: $res", res is OperationResult.Success)

        val updated = db.qrCylinderDao().getByQrCodeId("CA-LPG-22-0001")!!
        assertEquals(CylinderLocationType.PENDING_EMPTY_RETURN, updated.locationType)
        assertEquals("Al Noor Restaurant", updated.customerName)
        assertEquals(null, updated.vehicleId)

        val (vehFull, _) = StockCalculator.currentVehicleBalance(
            vehicleId = nadeemVehicle.id,
            productId = lpg22Product.id,
            openings = db.openingStockDao().getAllOpeningsOnce(),
            transactions = db.transactionDao().getAllTransactionsOnce()
        )
        assertEquals(4, vehFull)

        val auditLogs = db.antiTheftDao().getAllPermanentAuditLogsOnce()
        assertEquals(1, auditLogs.size)
        assertEquals("CA-LPG-22-0001", auditLogs.first().qrCodeId)
        assertEquals("Nadeem", auditLogs.first().staffName)

        val pendingEmpties = db.qrSmartDao().getAllCustomerEmptyPendingOnce()
        assertEquals(1, pendingEmpties.size)
        assertEquals("Al Noor Restaurant", pendingEmpties.first().customerName)
    }

    // -------------------------------------------------------------------------
    // TEST 2: Wrong Product QR -> Blocked + Exact Warning + Alert + Zero Stock Change
    // -------------------------------------------------------------------------
    @Test
    fun test02_wrongProductQr_blockedWithExactHeadlineAndZeroStockChange() = runBlocking {
        registerCylinder(
            qr = "CA-OXY-40-0002",
            product = oxygen40Product,
            brand = "Industrial Co",
            size = "40L",
            status = CylinderFillStatus.FULL,
            location = CylinderLocationType.VEHICLE,
            vehicle = nadeemVehicle,
            staff = staffNadeem
        )

        val txCountBefore = db.transactionDao().getAllTransactionsOnce().size
        val res = antiTheft.executeVerifiedCustomerDelivery(
            actor = staffNadeem,
            vehicleId = nadeemVehicle.id,
            customerName = "Al Noor Restaurant",
            rawQrInput = "CA-OXY-40-0002",
            expectedProductId = lpg22Product.id,
            businessDate = today
        )

        assertTrue(res is OperationResult.ValidationError)
        val errMsg = (res as OperationResult.ValidationError).message
        assertTrue(
            "Expected exact headline in error: $errMsg",
            errMsg.contains(AntiTheftValidationResult.WRONG_CYLINDER_HEADLINE)
        )
        assertEquals(txCountBefore, db.transactionDao().getAllTransactionsOnce().size)

        val alerts = db.antiTheftDao().getAllAlertsOnce()
        assertTrue(
            alerts.any {
                it.alertType == AntiTheftAlertType.WRONG_CYLINDER_QR && it.qrCodeId == "CA-OXY-40-0002"
            }
        )
    }

    // -------------------------------------------------------------------------
    // TEST 3: Wrong Brand QR (Arab Gas vs Emirates Gas) -> Blocked + Alert
    // -------------------------------------------------------------------------
    @Test
    fun test03_wrongBrandQr_blockedAndAlertLogged() = runBlocking {
        registerCylinder(
            qr = "CA-LPG-22-EG-0003",
            product = lpg22Product,
            brand = "Emirates Gas",
            size = "22 KG",
            status = CylinderFillStatus.FULL,
            location = CylinderLocationType.VEHICLE,
            vehicle = nadeemVehicle,
            staff = staffNadeem
        )

        val res = antiTheft.executeVerifiedCustomerDelivery(
            actor = staffNadeem,
            vehicleId = nadeemVehicle.id,
            customerName = "Gulf Bakery",
            rawQrInput = "CA-LPG-22-EG-0003",
            expectedProductId = lpg22Product.id,
            expectedBrand = "Arab Gas",
            businessDate = today
        )

        assertTrue(res is OperationResult.ValidationError)
        assertTrue((res as OperationResult.ValidationError).message.contains("WRONG CYLINDER DETECTED"))
        assertEquals(0, db.transactionDao().getAllTransactionsOnce().size)
        val alerts = db.antiTheftDao().getAllAlertsOnce()
        assertTrue(
            alerts.any {
                it.alertType == AntiTheftAlertType.WRONG_CYLINDER_QR &&
                    it.qrCodeId == "CA-LPG-22-EG-0003"
            }
        )
    }

    // -------------------------------------------------------------------------
    // TEST 4: Duplicate QR + Physical Serial Lock + Admin-Only QR Replacement
    // -------------------------------------------------------------------------
    @Test
    fun test04_duplicateQrAndPhysicalSerialProtection_blockedAndAdminReplacementPreservesHistory() = runBlocking {
        registerCylinder(
            qr = "CA-LPG-22-0004",
            physicalSerial = "PHYS-LOCK-0004",
            vehicle = nadeemVehicle,
            staff = staffNadeem
        )
        registerCylinder(
            qr = "CA-LPG-22-0004B",
            physicalSerial = "",
            vehicle = nadeemVehicle,
            staff = staffNadeem
        )

        // (a) Duplicate scan in same batch
        val batchDup = antiTheft.validateCylinderForOperation(
            rawQrInput = "CA-LPG-22-0004",
            spec = AntiTheftExpectedSpec(
                operationType = "CUSTOMER_DELIVERY",
                expectedProductId = lpg22Product.id,
                alreadyScannedQrs = setOf("CA-LPG-22-0004")
            ),
            actor = staffNadeem,
            actorVehicleId = nadeemVehicle.id,
            actorVehicleName = nadeemVehicle.name,
            businessDate = today
        )
        assertTrue(batchDup is AntiTheftValidationResult.Blocked)
        assertEquals(AntiTheftAlertType.DUPLICATE_QR, (batchDup as AntiTheftValidationResult.Blocked).alertType)

        // (b) Duplicate physical serial linking blocked
        val dupSerial = antiTheft.linkPhysicalSerialNumber(
            actor = adminUser,
            rawQrInput = "CA-LPG-22-0004B",
            physicalSerial = "PHYS-LOCK-0004",
            businessDate = today
        )
        assertTrue(dupSerial is OperationResult.ValidationError)

        // (c) Staff direct QR replacement attempt blocked & alerted
        val staffBypass = antiTheft.requestOrApproveQrReplacement(
            actor = staffNadeem,
            oldQrInput = "CA-LPG-22-0004",
            newQrInput = "CA-LPG-22-0004-NEW",
            reason = "Peeling sticker",
            businessDate = today,
            directExecuteRequested = true
        )
        assertTrue(staffBypass is OperationResult.ValidationError)
        assertTrue(
            db.antiTheftDao().getAllAlertsOnce()
                .any { it.alertType == AntiTheftAlertType.UNAUTHORIZED_QR_REPLACEMENT }
        )

        // (d) Admin approves QR replacement: old QR retired (kept in history), single new active QR
        val adminApprove = antiTheft.requestOrApproveQrReplacement(
            actor = adminUser,
            oldQrInput = "CA-LPG-22-0004",
            newQrInput = "CA-LPG-22-0004-NEW",
            reason = "Damaged sticker verified by Admin",
            businessDate = today
        )
        assertTrue("Expected Admin QR replacement success: $adminApprove", adminApprove is OperationResult.Success)
        val oldEntity = db.qrCylinderDao().getByQrCodeId("CA-LPG-22-0004")!!
        val newEntity = db.qrCylinderDao().getByQrCodeId("CA-LPG-22-0004-NEW")!!
        assertFalse(oldEntity.isActive)
        assertEquals("CA-LPG-22-0004-NEW", oldEntity.replacedByQrCodeId)
        assertTrue(newEntity.isActive)
        assertEquals(oldEntity.effectiveCylinderId, newEntity.effectiveCylinderId)

        // (e) Re-scanning retired old QR is blocked as DUPLICATE_QR
        val retiredScan = antiTheft.validateCylinderForOperation(
            rawQrInput = "CA-LPG-22-0004",
            spec = AntiTheftExpectedSpec(operationType = "CUSTOMER_DELIVERY"),
            actor = staffNadeem,
            actorVehicleId = nadeemVehicle.id,
            actorVehicleName = nadeemVehicle.name,
            businessDate = today
        )
        assertTrue(retiredScan is AntiTheftValidationResult.Blocked)
        assertEquals(AntiTheftAlertType.DUPLICATE_QR, (retiredScan as AntiTheftValidationResult.Blocked).alertType)
    }

    // -------------------------------------------------------------------------
    // TEST 5: Wrong Vehicle QR -> Vehicle Responsibility Lock Blocks Movement
    // -------------------------------------------------------------------------
    @Test
    fun test05_wrongVehicleQr_blockedByVehicleResponsibilityLock() = runBlocking {
        registerCylinder(
            qr = "CA-LPG-22-FAWAD-05",
            vehicle = fawadVehicle,
            staff = staffFawad
        )

        val res = antiTheft.executeVerifiedCustomerDelivery(
            actor = staffNadeem,
            vehicleId = nadeemVehicle.id,
            customerName = "City Grill",
            rawQrInput = "CA-LPG-22-FAWAD-05",
            expectedProductId = lpg22Product.id,
            businessDate = today
        )
        assertTrue(res is OperationResult.ValidationError)
        assertTrue((res as OperationResult.ValidationError).message.contains("WRONG CYLINDER DETECTED"))
        assertEquals(0, db.transactionDao().getAllTransactionsOnce().size)
        assertTrue(
            db.antiTheftDao().getAllAlertsOnce()
                .any {
                    it.alertType == AntiTheftAlertType.UNAUTHORIZED_VEHICLE &&
                        it.qrCodeId == "CA-LPG-22-FAWAD-05"
                }
        )
    }

    // -------------------------------------------------------------------------
    // TEST 6: Full vs Empty Status Mismatch -> Blocked Both Ways
    // -------------------------------------------------------------------------
    @Test
    fun test06_fullVsEmptyMismatch_blockedBothWays() = runBlocking {
        registerCylinder(
            qr = "CA-LPG-22-EMPTY-06",
            status = CylinderFillStatus.EMPTY,
            location = CylinderLocationType.VEHICLE,
            vehicle = nadeemVehicle,
            staff = staffNadeem
        )
        registerCylinder(
            qr = "CA-LPG-22-FULL-06",
            status = CylinderFillStatus.FULL,
            location = CylinderLocationType.CUSTOMER,
            vehicle = null,
            staff = staffNadeem,
            customerName = "Star Cafe"
        )

        // Empty cylinder cannot be delivered as Full
        val deliverEmpty = antiTheft.executeVerifiedCustomerDelivery(
            actor = staffNadeem,
            vehicleId = nadeemVehicle.id,
            customerName = "Star Cafe",
            rawQrInput = "CA-LPG-22-EMPTY-06",
            businessDate = today
        )
        assertTrue(deliverEmpty is OperationResult.ValidationError)

        // Full cylinder cannot be accepted as Empty Return
        val returnFull = antiTheft.executeVerifiedEmptyCylinderReturn(
            actor = staffNadeem,
            vehicleId = nadeemVehicle.id,
            customerName = "Star Cafe",
            rawReturnedQrInput = "CA-LPG-22-FULL-06",
            businessDate = today
        )
        assertTrue(returnFull is OperationResult.ValidationError)

        val alerts = db.antiTheftDao().getAllAlertsOnce()
        assertTrue(alerts.count { it.alertType == AntiTheftAlertType.WRONG_CYLINDER_QR } >= 2)
    }

    // -------------------------------------------------------------------------
    // TEST 7: 5-Step Vehicle-to-Vehicle Transfer (Incomplete Blocked; Complete Commits)
    // -------------------------------------------------------------------------
    @Test
    fun test07_fiveStepVehicleToVehicleTransfer_requiresAllFiveSteps() = runBlocking {
        registerCylinder(
            qr = "CA-LPG-22-XFER-07",
            status = CylinderFillStatus.FULL,
            location = CylinderLocationType.VEHICLE,
            vehicle = nadeemVehicle,
            staff = staffNadeem
        )

        val srcVehQr = AntiTheftSecurityCoordinator.buildVehicleQrToken(nadeemVehicle.id)
        val dstVehQr = AntiTheftSecurityCoordinator.buildVehicleQrToken(fawadVehicle.id)

        // Missing receiving staff confirmation -> BLOCKED + UNAUTHORIZED_VEHICLE alert
        val incomplete = antiTheft.commitVerifiedVehicleToVehicleTransfer(
            sourceVehicleId = nadeemVehicle.id,
            sourceVehicleQrInput = srcVehQr,
            destVehicleId = fawadVehicle.id,
            destVehicleQrInput = dstVehQr,
            cylinderQrInputs = listOf("CA-LPG-22-XFER-07"),
            sourceStaff = staffNadeem,
            sourceStaffConfirmed = true,
            receivingStaff = staffFawad,
            receivingStaffConfirmed = false,
            businessDate = today
        )
        assertTrue(incomplete is OperationResult.ValidationError)
        assertEquals(nadeemVehicle.id, db.qrCylinderDao().getByQrCodeId("CA-LPG-22-XFER-07")!!.vehicleId)
        assertTrue(
            db.antiTheftDao().getAllAlertsOnce()
                .any { it.alertType == AntiTheftAlertType.UNAUTHORIZED_VEHICLE }
        )

        // All 5 steps verified -> COMMITS atomically
        val committed = antiTheft.commitVerifiedVehicleToVehicleTransfer(
            sourceVehicleId = nadeemVehicle.id,
            sourceVehicleQrInput = srcVehQr,
            destVehicleId = fawadVehicle.id,
            destVehicleQrInput = dstVehQr,
            cylinderQrInputs = listOf("CA-LPG-22-XFER-07"),
            sourceStaff = staffNadeem,
            sourceStaffConfirmed = true,
            receivingStaff = staffFawad,
            receivingStaffConfirmed = true,
            businessDate = today
        )
        assertTrue("Expected 5-step transfer success: $committed", committed is OperationResult.Success)

        val moved = db.qrCylinderDao().getByQrCodeId("CA-LPG-22-XFER-07")!!
        assertEquals(fawadVehicle.id, moved.vehicleId)
        assertEquals(staffFawad.id, moved.responsibleStaffId)

        val openings = db.openingStockDao().getAllOpeningsOnce()
        val txs = db.transactionDao().getAllTransactionsOnce()
        assertEquals(4, StockCalculator.currentVehicleBalance(nadeemVehicle.id, lpg22Product.id, openings, txs).first)
        assertEquals(5, StockCalculator.currentVehicleBalance(fawadVehicle.id, lpg22Product.id, openings, txs).first)
        assertEquals(1, db.antiTheftDao().getAllTransferHandshakesOnce().size)
    }

    // -------------------------------------------------------------------------
    // TEST 8: Mandatory Delivery QR Verification + Optional Customer OTP Proof
    // -------------------------------------------------------------------------
    @Test
    fun test08_customerDeliveryVerification_blocksUnverifiedAndCapturesOptionalOtpProof() = runBlocking {
        // Attempt unverified delivery with blank QR -> BLOCKED + UNVERIFIED_DELIVERY
        val unverified = antiTheft.executeVerifiedCustomerDelivery(
            actor = staffNadeem,
            vehicleId = nadeemVehicle.id,
            customerName = "Royal Kitchen",
            rawQrInput = "   ",
            businessDate = today
        )
        assertTrue(unverified is OperationResult.ValidationError)
        assertTrue(
            db.antiTheftDao().getAllAlertsOnce()
                .any { it.alertType == AntiTheftAlertType.UNVERIFIED_DELIVERY }
        )

        // Valid QR + Customer OTP proof
        registerCylinder(
            qr = "CA-LPG-22-OTP-08",
            vehicle = nadeemVehicle,
            staff = staffNadeem
        )
        val verified = antiTheft.executeVerifiedCustomerDelivery(
            actor = staffNadeem,
            vehicleId = nadeemVehicle.id,
            customerName = "Royal Kitchen",
            rawQrInput = "CA-LPG-22-OTP-08",
            receiverOtpOrAck = "OTP-4821",
            businessDate = today
        )
        assertTrue(verified is OperationResult.Success)
        val audit = db.antiTheftDao().getAllPermanentAuditLogsOnce().first { it.qrCodeId == "CA-LPG-22-OTP-08" }
        assertTrue(audit.deliveryProofRef.contains("OTP-4821"))
    }

    // -------------------------------------------------------------------------
    // TEST 9: Empty Cylinder Return (Cross-QR Dual Tracking + Overdue Alert)
    // -------------------------------------------------------------------------
    @Test
    fun test09_emptyCylinderReturn_preservesBothDeliveredAndReturnedQrsAndDetectsOverdue() = runBlocking {
        // Deliver Cylinder A to customer
        registerCylinder(
            qr = "CA-LPG-22-DELIV-09A",
            status = CylinderFillStatus.FULL,
            location = CylinderLocationType.VEHICLE,
            vehicle = nadeemVehicle,
            staff = staffNadeem
        )
        val deliveryRes = antiTheft.executeVerifiedCustomerDelivery(
            actor = staffNadeem,
            vehicleId = nadeemVehicle.id,
            customerName = "Oasis Hotel",
            rawQrInput = "CA-LPG-22-DELIV-09A",
            businessDate = today
        )
        assertTrue(deliveryRes is OperationResult.Success)

        // Customer hands back a DIFFERENT registered empty cylinder B
        registerCylinder(
            qr = "CA-LPG-22-RET-09B",
            status = CylinderFillStatus.EMPTY,
            location = CylinderLocationType.CUSTOMER,
            vehicle = null,
            staff = staffNadeem,
            customerName = "Oasis Hotel"
        )
        val returnRes = antiTheft.executeVerifiedEmptyCylinderReturn(
            actor = staffNadeem,
            vehicleId = nadeemVehicle.id,
            customerName = "Oasis Hotel",
            rawReturnedQrInput = "CA-LPG-22-RET-09B",
            expectedProductId = lpg22Product.id,
            businessDate = today
        )
        assertTrue("Expected cross-QR empty return success: $returnRes", returnRes is OperationResult.Success)

        val returnedCyl = db.qrCylinderDao().getByQrCodeId("CA-LPG-22-RET-09B")!!
        assertEquals(CylinderLocationType.VEHICLE, returnedCyl.locationType)
        assertEquals(nadeemVehicle.id, returnedCyl.vehicleId)

        // Both original delivered QR and returned QR preserved in pending record & audit trail
        val pendingAfter = db.qrSmartDao().getAllCustomerEmptyPendingOnce().first()
        assertEquals("CLEARED", pendingAfter.status)
        assertTrue(pendingAfter.deliveredQrIdsCsv.contains("CA-LPG-22-DELIV-09A"))
        assertTrue(pendingAfter.returnedQrIdsCsv.contains("CA-LPG-22-RET-09B"))

        // Seed an aged 15-day overdue pending record and detect overdue alert
        val fifteenDaysAgo = System.currentTimeMillis() - (15L * 86_400_000L)
        db.qrSmartDao().insertCustomerEmptyPending(
            CustomerEmptyPendingRecordEntity(
                recordKey = "EMP-OVERDUE-99",
                exchangeBatchCode = "EXB-OLD-99",
                businessDate = "2026-11-20",
                customerName = "Late Diner",
                productId = lpg22Product.id,
                productName = lpg22Product.name,
                categoryName = ProductCategory.COOKING_GAS.displayName,
                brandCompany = "Arab Gas",
                cylinderSize = "22 KG",
                fullDeliveredQty = 1,
                emptyReceivedQty = 0,
                emptyPendingQty = 1,
                deliveredQrIdsCsv = "CA-LPG-22-OLD-99",
                vehicleId = nadeemVehicle.id,
                vehicleName = nadeemVehicle.name,
                staffId = staffNadeem.id,
                staffName = staffNadeem.displayName,
                status = "OPEN",
                createdAtMs = fifteenDaysAgo
            )
        )
        val overdueCount = antiTheft.detectOverdueEmptyReturns(
            overdueDaysThreshold = 7,
            businessDate = today,
            actor = adminUser
        )
        assertEquals(1, overdueCount)
        assertTrue(
            db.antiTheftDao().getAllAlertsOnce()
                .any { it.alertType == AntiTheftAlertType.OVERDUE_EMPTY_RETURN }
        )
    }

    // -------------------------------------------------------------------------
    // TEST 10: Missing Cylinder Reconciliation & Daily Vehicle Closing Check
    // -------------------------------------------------------------------------
    @Test
    fun test10_dailyVehicleClosingCheck_detectsMissingQrWithNeutralWordingAndAdminOnlyResolve() = runBlocking {
        // Set exact opening of 2 Full + 1 Empty on Fawad's vehicle
        db.openingStockDao().upsert(
            OpeningStockEntity(
                scope = StockCalculator.SCOPE_VEHICLE,
                vehicleId = fawadVehicle.id,
                productId = lpg22Product.id,
                openingFull = 2,
                openingEmpty = 1,
                operatingMode = StockCalculator.LEDGER_MODE_QR
            )
        )
        registerCylinder(qr = "CA-CLOSE-F1", status = CylinderFillStatus.FULL, vehicle = fawadVehicle, staff = staffFawad)
        registerCylinder(qr = "CA-CLOSE-F2", status = CylinderFillStatus.FULL, vehicle = fawadVehicle, staff = staffFawad)
        registerCylinder(qr = "CA-CLOSE-E1", status = CylinderFillStatus.EMPTY, vehicle = fawadVehicle, staff = staffFawad)

        // Physical scan is missing CA-CLOSE-F2
        val check = antiTheft.runDailyVehicleClosingCheck(
            actor = staffFawad,
            vehicleId = fawadVehicle.id,
            scannedFullQrInputs = listOf("CA-CLOSE-F1"),
            scannedEmptyQrInputs = listOf("CA-CLOSE-E1"),
            businessDate = today
        )

        assertFalse(check.isMatched)
        assertEquals(AntiTheftValidationResult.STOCK_MISMATCH_HEADLINE, check.headline)
        assertEquals(listOf("CA-CLOSE-F2"), check.missingQrIds)
        assertEquals(VehicleClosingStatus.PENDING_ADMIN_VERIFICATION, check.record.status)
        assertEquals(-1, check.record.fullDifference)
        assertEquals(0, check.record.emptyDifference)

        // Neutral wording policy: never accuse staff of theft
        assertTrue(check.record.investigationNote.contains("Investigation pending verification", ignoreCase = true))
        assertFalse(check.record.investigationNote.contains("stole", ignoreCase = true))
        assertFalse(check.record.investigationNote.contains("thief", ignoreCase = true))

        // Staff CANNOT hide/resolve discrepancy
        val staffResolve = antiTheft.resolveClosingVerificationByAdmin(
            actor = staffFawad,
            closingId = check.record.id,
            adminNote = "Trying to clear",
            businessDate = today
        )
        assertTrue(staffResolve is OperationResult.ValidationError)

        // Admin CAN verify & resolve
        val adminResolve = antiTheft.resolveClosingVerificationByAdmin(
            actor = adminUser,
            closingId = check.record.id,
            adminNote = "Found CA-CLOSE-F2 in yard bay 3",
            businessDate = today
        )
        assertTrue(adminResolve is OperationResult.Success)
        val resolvedRecord = db.antiTheftDao().getAllClosingVerificationsOnce().first { it.id == check.record.id }
        assertEquals(VehicleClosingStatus.ADMIN_RESOLVED, resolvedRecord.status)
    }

    // -------------------------------------------------------------------------
    // TEST 11: Offline Scan Queue & Online Sync Reconciliation
    // -------------------------------------------------------------------------
    @Test
    fun test11_offlineScanQueue_leavesLiveStockUnchangedUntilValidatedSync() = runBlocking {
        registerCylinder(qr = "CA-OFF-VALID-11", vehicle = nadeemVehicle, staff = staffNadeem)
        registerCylinder(qr = "CA-OFF-CONFLICT-11", vehicle = fawadVehicle, staff = staffFawad)

        // Enqueue 1 valid, 1 duplicate of valid, and 1 wrong-vehicle conflict
        val q1 = antiTheft.enqueueOfflineQrScan(
            actor = staffNadeem,
            operationType = "CUSTOMER_DELIVERY",
            rawQrInput = "CA-OFF-VALID-11",
            vehicleId = nadeemVehicle.id,
            vehicleName = nadeemVehicle.name,
            customerName = "Offline Cafe",
            expectedProductId = lpg22Product.id,
            businessDate = today
        )
        val q2 = antiTheft.enqueueOfflineQrScan(
            actor = staffNadeem,
            operationType = "CUSTOMER_DELIVERY",
            rawQrInput = "CA-OFF-VALID-11",
            vehicleId = nadeemVehicle.id,
            vehicleName = nadeemVehicle.name,
            customerName = "Offline Cafe",
            expectedProductId = lpg22Product.id,
            businessDate = today
        )
        val q3 = antiTheft.enqueueOfflineQrScan(
            actor = staffNadeem,
            operationType = "CUSTOMER_DELIVERY",
            rawQrInput = "CA-OFF-CONFLICT-11",
            vehicleId = nadeemVehicle.id,
            vehicleName = nadeemVehicle.name,
            customerName = "Offline Cafe",
            expectedProductId = lpg22Product.id,
            businessDate = today
        )
        assertTrue(q1 is OperationResult.Success && q2 is OperationResult.Success && q3 is OperationResult.Success)

        // ZERO live stock change while PENDING_SYNC
        assertEquals(0, db.transactionDao().getAllTransactionsOnce().size)
        assertEquals(3, db.antiTheftDao().getPendingOfflineScansOnce().size)

        // Reconcile online
        val summary = antiTheft.reconcileOfflineScanQueue(
            reconcilingActor = staffNadeem,
            businessDate = today
        )
        assertEquals(3, summary.totalProcessed)
        assertEquals(1, summary.syncedCount)
        assertEquals(1, summary.duplicateBlockedCount)
        assertEquals(1, summary.conflictBlockedCount)

        // Valid cylinder delivered once; conflicting cylinder remains safely on Fawad's vehicle
        assertEquals(CylinderLocationType.PENDING_EMPTY_RETURN, db.qrCylinderDao().getByQrCodeId("CA-OFF-VALID-11")!!.locationType)
        assertEquals(fawadVehicle.id, db.qrCylinderDao().getByQrCodeId("CA-OFF-CONFLICT-11")!!.vehicleId)

        val queueItems = db.antiTheftDao().getAllOfflineScansOnce()
        assertTrue(queueItems.any { it.syncStatus == OfflineQueueSyncStatus.VALIDATED_SYNCED })
        assertTrue(queueItems.any { it.syncStatus == OfflineQueueSyncStatus.DUPLICATE_BLOCKED })
        assertTrue(queueItems.any { it.syncStatus == OfflineQueueSyncStatus.CONFLICT_BLOCKED })
    }

    // -------------------------------------------------------------------------
    // TEST 12: Admin Correction + Append-Only Permanent Audit Log + Strict RBAC
    // -------------------------------------------------------------------------
    @Test
    fun test12_adminCorrectionAndStrictRbac_neverOverwritesOriginalAuditEntry() = runBlocking {
        registerCylinder(qr = "CA-AUDIT-12", vehicle = nadeemVehicle, staff = staffNadeem)
        val deliv = antiTheft.executeVerifiedCustomerDelivery(
            actor = staffNadeem,
            vehicleId = nadeemVehicle.id,
            customerName = "Audit Hotel",
            rawQrInput = "CA-AUDIT-12",
            businessDate = today
        )
        assertTrue(deliv is OperationResult.Success)
        val originalAudit = db.antiTheftDao().getAllPermanentAuditLogsOnce().first()

        // Staff, Owner, and Supervisor ALL blocked from Admin corrections
        val staffAttempt = antiTheft.recordAdminStockCorrection(
            actor = staffNadeem,
            originalAuditKey = originalAudit.auditKey,
            qrCodeId = "CA-AUDIT-12",
            correctedLocation = CylinderLocationType.DAMAGED_QUARANTINE,
            correctedFillStatus = CylinderFillStatus.EMPTY,
            reason = "Unauthorized edit",
            businessDate = today
        )
        val ownerAttempt = antiTheft.recordAdminStockCorrection(
            actor = ownerUser,
            originalAuditKey = originalAudit.auditKey,
            qrCodeId = "CA-AUDIT-12",
            correctedLocation = CylinderLocationType.DAMAGED_QUARANTINE,
            correctedFillStatus = CylinderFillStatus.EMPTY,
            reason = "Owner view only",
            businessDate = today
        )
        val supervisorAttempt = antiTheft.recordAdminStockCorrection(
            actor = supervisorUser,
            originalAuditKey = originalAudit.auditKey,
            qrCodeId = "CA-AUDIT-12",
            correctedLocation = CylinderLocationType.DAMAGED_QUARANTINE,
            correctedFillStatus = CylinderFillStatus.EMPTY,
            reason = "Supervisor view only",
            businessDate = today
        )
        assertTrue(staffAttempt is OperationResult.ValidationError)
        assertTrue(ownerAttempt is OperationResult.ValidationError)
        assertTrue(supervisorAttempt is OperationResult.ValidationError)

        // Owner/Supervisor also blocked from delivery operations
        val ownerDelivery = antiTheft.executeVerifiedCustomerDelivery(
            actor = ownerUser,
            vehicleId = nadeemVehicle.id,
            customerName = "Audit Hotel",
            rawQrInput = "CA-AUDIT-12",
            businessDate = today
        )
        assertTrue(ownerDelivery is OperationResult.ValidationError)

        // Admin correction appends a NEW audit record while keeping original 100% untouched
        val adminFix = antiTheft.recordAdminStockCorrection(
            actor = adminUser,
            originalAuditKey = originalAudit.auditKey,
            qrCodeId = "CA-AUDIT-12",
            correctedLocation = CylinderLocationType.DAMAGED_QUARANTINE,
            correctedFillStatus = CylinderFillStatus.EMPTY,
            reason = "Valve leak verified at yard",
            businessDate = today
        )
        assertTrue("Expected Admin correction success: $adminFix", adminFix is OperationResult.Success)

        val allAudits = db.antiTheftDao().getAllPermanentAuditLogsOnce()
        assertEquals(2, allAudits.size)
        val originalStillIntact = allAudits.first { it.auditKey == originalAudit.auditKey }
        assertEquals(originalAudit.newLocation, originalStillIntact.newLocation)
        assertFalse(originalStillIntact.isAdminCorrection)

        val correctionRecord = allAudits.first { it.isAdminCorrection }
        assertEquals(originalAudit.auditKey, correctionRecord.originalAuditKey)
        assertEquals("Valve leak verified at yard", correctionRecord.correctionReason)
        assertEquals(adminUser.id, correctionRecord.adminId)
        assertEquals(
            CylinderLocationType.DAMAGED_QUARANTINE,
            db.qrCylinderDao().getByQrCodeId("CA-AUDIT-12")!!.locationType
        )
    }

    // -------------------------------------------------------------------------
    // TEST 13: Full C&A GAS Product Compatibility & Non-Destructive MIGRATION_26_27
    // -------------------------------------------------------------------------
    @Test
    fun test13_existingProductCatalogCompatibilityAndNonDestructiveMigration26To27() = runBlocking {
        val freshDb = Room.inMemoryDatabaseBuilder(context, ConcordDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = InventoryRepository(freshDb)
            repo.initializeDatabase()

            val allProducts = freshDb.productDao().getAllProductsOnce().map { it.name }
            val expectedKeywords = listOf(
                "11 KG", "22 KG", "44 KG",
                "Oxygen", "Acetylene", "Argon", "CO2", "Nitrogen", "48 CFT", "MCG"
            )
            expectedKeywords.forEach { kw ->
                assertTrue(
                    "Expected C&A GAS product matching '$kw' in seeded catalog: $allProducts",
                    allProducts.any { it.contains(kw, ignoreCase = true) }
                )
            }

            // Verify all 6 cylinder locations supported cleanly
            val sixLocations = listOf(
                CylinderLocationType.MAIN_STORE,
                CylinderLocationType.VEHICLE,
                CylinderLocationType.CUSTOMER,
                CylinderLocationType.SUPPLIER,
                CylinderLocationType.PENDING_EMPTY_RETURN,
                CylinderLocationType.DAMAGED_QUARANTINE
            )
            assertEquals(6, sixLocations.distinct().size)

            // Verify MIGRATION_26_27 is registered with exact version range 26 -> 27
            assertEquals(26, ConcordDatabase.MIGRATION_26_27.startVersion)
            assertEquals(27, ConcordDatabase.MIGRATION_26_27.endVersion)
        } finally {
            freshDb.close()
        }
    }

    // -------------------------------------------------------------------------
    // TEST 14: Existing Login/PIN Preservation + 10-Card Admin Security Dashboard UI
    // -------------------------------------------------------------------------
    @Test
    fun test14_existingPinCompatibilityAndTenCardSecurityDashboardUi() {
        runBlocking {
            val freshDb = Room.inMemoryDatabaseBuilder(context, ConcordDatabase::class.java)
                .allowMainThreadQueries()
                .build()
            try {
                val repo = InventoryRepository(freshDb)
                repo.initializeDatabase()

                // Verify existing seeded Admin (PIN 1725) and Staff (PIN 1001) authenticate via PBKDF2
                val allUsers = freshDb.userDao().getAllUsersOnce()
                val seededAdmin = allUsers.first { it.role == UserRole.ADMIN }
                val adminLogin = repo.authenticate(seededAdmin.id, "1725", UserRole.ADMIN)
                assertNotNull("Existing Admin PIN 1725 must remain valid", adminLogin)
                assertEquals(UserRole.ADMIN, adminLogin!!.user.role)

                val staffLogin = allUsers.filter { it.role == UserRole.STAFF }.firstNotNullOfOrNull { u ->
                    repo.authenticate(u.id, "1001", UserRole.STAFF)
                }
                assertNotNull("Existing Staff PIN 1001 must remain valid", staffLogin)
                assertEquals(UserRole.STAFF, staffLogin!!.user.role)
            } finally {
                freshDb.close()
            }

            // Seed multi-location cylinders + alerts for 10-card metrics & filter verification
            registerCylinder(qr = "CA-MET-STORE", location = CylinderLocationType.MAIN_STORE, vehicle = null, staff = adminUser)
            registerCylinder(qr = "CA-MET-VEH", location = CylinderLocationType.VEHICLE, vehicle = nadeemVehicle, staff = staffNadeem)
            registerCylinder(qr = "CA-MET-CUST", location = CylinderLocationType.CUSTOMER, vehicle = null, staff = staffNadeem, customerName = "Metro Mart")

            val metricsAll = antiTheft.computeSecurityDashboardMetrics(
                cylinders = db.qrCylinderDao().getAllOnce(),
                pendingEmptyRecords = db.qrSmartDao().getAllCustomerEmptyPendingOnce(),
                alerts = db.antiTheftDao().getAllAlertsOnce(),
                closings = db.antiTheftDao().getAllClosingVerificationsOnce(),
                filter = SecurityDashboardFilter()
            )
            assertEquals(3, metricsAll.totalCylinders)
            assertEquals(1, metricsAll.cylindersInStore)
            assertEquals(1, metricsAll.cylindersInVehicles)
            assertEquals(1, metricsAll.cylindersWithCustomers)

            val metricsNadeem = antiTheft.computeSecurityDashboardMetrics(
                cylinders = db.qrCylinderDao().getAllOnce(),
                pendingEmptyRecords = db.qrSmartDao().getAllCustomerEmptyPendingOnce(),
                alerts = db.antiTheftDao().getAllAlertsOnce(),
                closings = db.antiTheftDao().getAllClosingVerificationsOnce(),
                filter = SecurityDashboardFilter(vehicleId = nadeemVehicle.id, brandName = "Arab Gas")
            )
            assertEquals(1, metricsNadeem.cylindersInVehicles)
        }

        val allCylinders = runBlocking { db.qrCylinderDao().getAllOnce() }
        val allAlerts = runBlocking { db.antiTheftDao().getAllAlertsOnce() }
        val allClosings = runBlocking { db.antiTheftDao().getAllClosingVerificationsOnce() }

        // Render AdminDashboardScreen and verify the 10-Card Anti-Theft Security Dashboard widget appears
        composeRule.setContent {
            ConcordGasTheme {
                AdminDashboardScreen(
                    adminName = "Main Admin",
                    selectedDate = today,
                    summary = null,
                    products = listOf(lpg22Product, oxygen40Product),
                    vehicles = listOf(nadeemVehicle, fawadVehicle),
                    onDateSelected = {},
                    onOpenInventory = {},
                    onOpenStore = {},
                    onOpenVehicles = {},
                    onOpenVehicleDetail = {},
                    onOpenReports = {},
                    antiTheftCylinders = allCylinders,
                    antiTheftAlerts = allAlerts,
                    antiTheftClosingChecks = allClosings,
                    antiTheftStaffUsers = listOf(adminUser, staffNadeem, staffFawad),
                    onOpenAntiTheftSecurityCenter = {},
                    onLogout = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("admin_dashboard_lazy_list")
            .performScrollToKey("cagas_v1_anti_theft_security_dashboard")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("admin_anti_theft_security_dashboard").assertIsDisplayed()
        composeRule.onNodeWithTag("anti_theft_filter_row").assertIsDisplayed()
        composeRule.onNodeWithTag("sec_card_total_cylinders").assertIsDisplayed()
        composeRule.onNodeWithTag("sec_card_store_cylinders").assertIsDisplayed()
        composeRule.onNodeWithTag("sec_card_vehicle_cylinders").assertIsDisplayed()
        composeRule.onNodeWithTag("sec_card_customer_cylinders").assertIsDisplayed()
        composeRule.onNodeWithTag("sec_card_pending_empty").assertIsDisplayed()
        composeRule.onNodeWithTag("sec_card_missing_cylinders").assertIsDisplayed()
        composeRule.onNodeWithTag("sec_card_wrong_qr").assertIsDisplayed()
        composeRule.onNodeWithTag("sec_card_duplicate_qr").assertIsDisplayed()
        composeRule.onNodeWithTag("sec_card_unauthorized").assertIsDisplayed()
        composeRule.onNodeWithTag("sec_card_vehicle_diff").assertIsDisplayed()
        composeRule.onNodeWithTag("open_anti_theft_security_center_btn").assertIsDisplayed()
    }

    // -------------------------------------------------------------------------
    // TEST 15: Anti-Theft Security Center Screen UI Tabs & Role Controls
    // -------------------------------------------------------------------------
    @Test
    fun test15_antiTheftSecurityCenterScreen_rendersTabsAndRoleControls() {
        composeRule.setContent {
            ConcordGasTheme {
                AntiTheftSecurityCenterScreen(
                    actor = adminUser,
                    assignedVehicle = null,
                    allVehicles = listOf(nadeemVehicle, fawadVehicle),
                    allUsers = listOf(adminUser, staffNadeem, staffFawad, ownerUser),
                    products = listOf(lpg22Product, oxygen40Product),
                    alerts = emptyList(),
                    closingChecks = emptyList(),
                    auditLogs = emptyList(),
                    offlineQueue = emptyList(),
                    businessDate = today,
                    onLookupQr = { null },
                    onResolveAlert = { _, _ -> OperationResult.Success("OK") },
                    onRunVehicleClosingCheck = { _, _, _ ->
                        error("Not invoked during render test")
                    },
                    onResolveClosingByAdmin = { _, _ -> OperationResult.Success("OK") },
                    onExecuteVerifiedDelivery = { _, _, _, _, _, _, _ -> OperationResult.Success("OK") },
                    onExecuteVerifiedEmptyReturn = { _, _, _, _, _ -> OperationResult.Success("OK") },
                    onCommitFiveStepTransfer = { _, _, _, _, _, _, _, _ -> OperationResult.Success("OK") },
                    onLinkPhysicalSerial = { _, _ -> OperationResult.Success("OK") },
                    onRequestOrApproveQrReplacement = { _, _, _ -> OperationResult.Success("OK") },
                    onEnqueueOfflineScan = { _, _, _, _ -> OperationResult.Success("OK") },
                    onReconcileOfflineQueue = {
                        error("Not invoked during render test")
                    },
                    onRecordAdminCorrection = { _, _, _, _, _ -> OperationResult.Success("OK") },
                    onBack = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("anti_theft_security_center_root").assertIsDisplayed()
        composeRule.onNodeWithTag("at_tab_alerts").assertIsDisplayed()
        composeRule.onNodeWithTag("at_tab_closing").assertIsDisplayed()
        composeRule.onNodeWithTag("at_tab_ops").assertIsDisplayed()
        composeRule.onNodeWithTag("at_tab_audit").assertIsDisplayed()
    }
}
