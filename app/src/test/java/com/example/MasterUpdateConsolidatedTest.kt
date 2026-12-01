package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.ConcordDatabase
import com.example.data.local.RegisteredDeviceEntity
import com.example.data.local.StaffDutyScheduleEntity
import com.example.data.model.CylinderCoinLedgerStage
import com.example.data.model.CylinderFillStatus
import com.example.data.model.CylinderLocationType
import com.example.data.model.EmergencyStaffResponseStatus
import com.example.data.model.InvalidScanReviewStatus
import com.example.data.model.OperationResult
import com.example.data.model.ProductCategory
import com.example.data.model.QrOperationCategory
import com.example.data.model.QrPdfPageSize
import com.example.data.model.QrStickerPdfLayoutConfig
import com.example.data.model.QrStickerStatus
import com.example.data.model.StockCalculator
import com.example.data.model.TransactionType
import com.example.data.model.UserRole
import com.example.data.repository.BonusEmergencyCoordinator
import com.example.data.repository.InventoryRepository
import com.example.export.QrStickerPdfGenerator
import com.example.ui.components.StaffMyCoinsCard
import com.example.ui.theme.ConcordGasTheme
import kotlinx.coroutines.flow.first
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
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MasterUpdateConsolidatedTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: ConcordDatabase
    private lateinit var repository: InventoryRepository

    private val testDate = InventoryRepository.todayIsoDate()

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

    private fun testOwnerUser() = com.example.data.local.UserAccountEntity(
        id = -10L,
        username = "owner_view",
        displayName = "Owner View",
        role = UserRole.OWNER_VIEW,
        pin = ""
    )

    @Test
    fun roomMigration13To14_preservesAllExistingDataAndCreatesAll17NewTables() {
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(null)
                .callback(object : SupportSQLiteOpenHelper.Callback(13) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL("CREATE TABLE IF NOT EXISTS products (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL)")
                        db.execSQL("INSERT INTO products (id, name) VALUES (1, 'LPG 11KG')")
                        db.execSQL("CREATE TABLE IF NOT EXISTS users (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, username TEXT NOT NULL, pinHash TEXT NOT NULL)")
                        db.execSQL("INSERT INTO users (id, username, pinHash) VALUES (1, 'admin', 'existing_hash')")
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        val sqliteDb = helper.writableDatabase
        ConcordDatabase.MIGRATION_13_14.migrate(sqliteDb)

        // Existing data must be preserved untouched
        sqliteDb.query("SELECT name FROM products WHERE id = 1").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("LPG 11KG", c.getString(0))
        }
        sqliteDb.query("SELECT username, pinHash FROM users WHERE id = 1").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("admin", c.getString(0))
            assertEquals("existing_hash", c.getString(1))
        }

        // All 17 new tables must exist
        val expectedTables = listOf(
            "qr_serial_state",
            "qr_serial_batches",
            "qr_sticker_inventory",
            "qr_registration_requests",
            "pending_empty_returns",
            "invalid_qr_scan_alerts",
            "staff_duty_schedules",
            "emergency_orders",
            "emergency_order_responses",
            "emergency_delivery_claims",
            "bonus_rule_config",
            "product_bonus_rates",
            "bonus_rule_audit_logs",
            "cylinder_coin_ledger",
            "vehicle_coin_transactions",
            "monthly_reward_approvals",
            "notification_delivery_records"
        )
        for (table in expectedTables) {
            sqliteDb.query("SELECT name FROM sqlite_master WHERE type='table' AND name='$table'").use { c ->
                assertTrue("Expected table $table to exist after MIGRATION_13_14", c.moveToFirst())
            }
        }
        helper.close()
    }

    @Test
    fun continuousQrSerialGeneration_neverRestartsOrDuplicates_generatesExactMmPdf_andDamagedReprintUsesSameQrId() = runTest {
        val users = db.userDao().getAllUsersOnce()
        val admin = users.first { it.role == UserRole.ADMIN }
        val owner = testOwnerUser()
        val qrMaster = repository.qrMasterCoordinator

        // Owner View must be strictly blocked from generating batches
        val (ownerRes, _) = qrMaster.allocateContinuousQrBatch(owner, 10, QrStickerPdfLayoutConfig())
        assertTrue(ownerRes is OperationResult.ValidationError)

        val initialTxCount = db.transactionDao().getAllTransactionsOnce().size

        // Batch 1: CAG-0001..CAG-0100 with default 40×40 mm layout
        val layoutDefault = QrStickerPdfLayoutConfig()
        assertEquals(40f, layoutDefault.stickerWidthMm, 0.01f)
        assertEquals(40f, layoutDefault.stickerHeightMm, 0.01f)
        val (res1, batch1) = qrMaster.allocateContinuousQrBatch(admin, 100, layoutDefault)
        assertTrue("Batch 1 should succeed: $res1", res1 is OperationResult.Success)
        assertNotNull(batch1)
        assertEquals("CAG-0001", batch1!!.batch.startQrId)
        assertEquals("CAG-0100", batch1.batch.endQrId)
        assertEquals(100, batch1.qrIds.size)

        // Batch 2: continues at CAG-0101..CAG-0200 (never restarts!)
        val (res2, batch2) = qrMaster.allocateContinuousQrBatch(admin, 100, layoutDefault)
        assertTrue("Batch 2 should succeed", res2 is OperationResult.Success)
        assertEquals("CAG-0101", batch2!!.batch.startQrId)
        assertEquals("CAG-0200", batch2.batch.endQrId)
        assertEquals(200, (batch1.qrIds + batch2.qrIds).distinct().size)

        // Zero stock impact!
        assertEquals(initialTxCount, db.transactionDao().getAllTransactionsOnce().size)

        // Verify exact-mm PDF point conversions & grid layout calculations for A4 (40x40), A5 (30x30), and Custom
        assertEquals(72f / 25.4f * 40f, QrStickerPdfGenerator.mmToPoints(40f), 0.01f)
        val layoutA4 = QrStickerPdfLayoutConfig(stickerWidthMm = 40f, stickerHeightMm = 40f, pageSize = QrPdfPageSize.A4)
        assertEquals(210f, layoutA4.effectivePageWidthMm, 0.01f)
        assertEquals(297f, layoutA4.effectivePageHeightMm, 0.01f)
        assertEquals(4, layoutA4.effectiveCols())
        assertEquals(6, layoutA4.effectiveRows())

        val layoutA5 = QrStickerPdfLayoutConfig(stickerWidthMm = 30f, stickerHeightMm = 30f, pageSize = QrPdfPageSize.A5, rowsPerPage = 5, colsPerPage = 4)
        assertEquals(148f, layoutA5.effectivePageWidthMm, 0.01f)
        assertEquals(210f, layoutA5.effectivePageHeightMm, 0.01f)
        assertTrue(layoutA5.effectiveCols() >= 3)
        assertTrue(layoutA5.effectiveRows() >= 5)

        // Damaged sticker reprint MUST keep exact same QR ID & never consume a new serial!
        val statsBeforeReprint = qrMaster.computeQrSerialStats()
        assertEquals("CAG-0201", statsBeforeReprint.nextAvailableSerial)

        val (reprintRes, reprintBatch) = qrMaster.reprintDamagedStickerSameQrId(
            admin = admin,
            rawQrCodeId = "CAG-0015",
            layout = layoutDefault,
            markAsDamagedReason = "Water damaged sticker"
        )
        assertTrue("Damaged reprint must succeed", reprintRes is OperationResult.Success)
        assertTrue(reprintBatch!!.isReprint)
        assertEquals("CAG-0015", reprintBatch.reprintQrId)

        val statsAfterReprint = qrMaster.computeQrSerialStats()
        assertEquals("Next serial must stay CAG-0201 after reprint", "CAG-0201", statsAfterReprint.nextAvailableSerial)
        assertEquals(1, statsAfterReprint.totalReprinted)
    }

    @Test
    fun firstTimeOfficialQrRegistration_createsPendingAndAdminNotification_approvesAndRejectsWithZeroStockChange() = runTest {
        val users = db.userDao().getAllUsersOnce()
        val admin = users.first { it.role == UserRole.ADMIN }
        val staff = users.first { it.role == UserRole.STAFF }
        val product = db.productDao().getAllProductsOnce().first { it.name.contains("Oxygen", ignoreCase = true) }
        val qrMaster = repository.qrMasterCoordinator

        // Allocate official stickers CAG-0001..CAG-0005
        qrMaster.allocateContinuousQrBatch(admin, 5, QrStickerPdfLayoutConfig())
        val txBefore = db.transactionDao().getAllTransactionsOnce().size

        // External / unknown QR sticker must be rejected
        val unknownRes = qrMaster.submitFirstTimeQrRegistration(
            actor = staff,
            rawQrCodeId = "UNKNOWN-9999",
            productId = product.id,
            brandCompany = "C&A GAS",
            cylinderSizeOverride = "40L",
            physicalLocation = CylinderLocationType.MAIN_STORE,
            vehicleId = null
        )
        assertTrue(unknownRes is OperationResult.ValidationError)

        // Official unused sticker CAG-0001 -> PENDING + immediate Admin notification
        val submitRes = qrMaster.submitFirstTimeQrRegistration(
            actor = staff,
            rawQrCodeId = "CAG-0001",
            productId = product.id,
            brandCompany = "C&A GAS",
            cylinderSizeOverride = "40L",
            physicalLocation = CylinderLocationType.MAIN_STORE,
            vehicleId = null
        )
        assertTrue("First-time registration must succeed: $submitRes", submitRes is OperationResult.Success)
        val pendingReq = db.qrRegistrationRequestDao().getLatestForQrId("CAG-0001")
        assertNotNull(pendingReq)
        assertEquals("PENDING", pendingReq!!.status)
        assertEquals(QrStickerStatus.PENDING_REGISTRATION.name, db.qrSerialDao().getStickerByQrId("CAG-0001")?.status)

        val adminNotifs = db.appNotificationDao().observeAll().first()
        assertTrue(adminNotifs.any { it.title == "NEW CYLINDER QR REGISTRATION REQUEST" && it.message.contains("CAG-0001") })

        // Staff cannot self-approve
        val staffApproveAttempt = qrMaster.approveQrRegistration(staff, pendingReq.id, CylinderFillStatus.FULL, testDate)
        assertTrue(staffApproveAttempt is OperationResult.ValidationError)

        // Admin approves -> ASSIGNED + registered in cylinder_qr_registry + ZERO stock change
        val approveRes = qrMaster.approveQrRegistration(admin, pendingReq.id, CylinderFillStatus.FULL, testDate)
        assertTrue("Admin approval must succeed: $approveRes", approveRes is OperationResult.Success)
        assertEquals(QrStickerStatus.ASSIGNED.name, db.qrSerialDao().getStickerByQrId("CAG-0001")?.status)
        assertNotNull(db.qrCylinderDao().getByQrCodeId("CAG-0001"))
        assertEquals("Registration approval must not modify stock", txBefore, db.transactionDao().getAllTransactionsOnce().size)

        // Test Rejection on CAG-0002 -> returns to UNUSED + Staff notification
        qrMaster.submitFirstTimeQrRegistration(
            actor = staff,
            rawQrCodeId = "CAG-0002",
            productId = product.id,
            brandCompany = "C&A GAS",
            cylinderSizeOverride = "40L",
            physicalLocation = CylinderLocationType.MAIN_STORE,
            vehicleId = null
        )
        val req2 = db.qrRegistrationRequestDao().getLatestForQrId("CAG-0002")!!
        val rejectRes = qrMaster.rejectQrRegistration(admin, req2.id, "Wrong gas type selected")
        assertTrue(rejectRes is OperationResult.Success)
        assertEquals(QrStickerStatus.UNUSED.name, db.qrSerialDao().getStickerByQrId("CAG-0002")?.status)
        assertTrue(db.appNotificationDao().observeAll().first().any {
            it.targetStaffId == staff.id && it.message.contains("Wrong gas type selected")
        })
    }

    @Test
    fun directStoreFullIssue_andPendingHoldEmptyReturn_toPhysicalStoreReceiving_fullEndToEndCoinLifecycle() = runTest {
        val users = db.userDao().getAllUsersOnce()
        val admin = users.first { it.role == UserRole.ADMIN }
        val staff = users.first { it.role == UserRole.STAFF }
        val vehicle = db.vehicleDao().getAllVehiclesOnce().first { it.staffUserId == staff.id }
        val vehicleId = vehicle.id
        val oxygen = db.productDao().getAllProductsOnce().first { it.name.equals("Oxygen", ignoreCase = true) }
        val lpg = db.productDao().getAllProductsOnce().first { it.category == ProductCategory.COOKING_GAS }
        val qrMaster = repository.qrMasterCoordinator
        val bonusMaster = repository.bonusEmergencyCoordinator

        // Seed opening Store Full stock = 10 for Oxygen & LPG
        repository.setOpeningStockForDate(StockCalculator.SCOPE_STORE, 0L, oxygen.id, testDate, 10, 0, admin)
        repository.setOpeningStockForDate(StockCalculator.SCOPE_STORE, 0L, lpg.id, testDate, 10, 0, admin)

        // Allocate & approve 2 official QR stickers: CAG-0001 (Oxygen, 0.10) & CAG-0002 (LPG, 0.20)
        qrMaster.allocateContinuousQrBatch(admin, 5, QrStickerPdfLayoutConfig())
        qrMaster.submitFirstTimeQrRegistration(staff, "CAG-0001", oxygen.id, "C&A GAS", "", CylinderLocationType.MAIN_STORE, null)
        qrMaster.submitFirstTimeQrRegistration(staff, "CAG-0002", lpg.id, "C&A GAS", "", CylinderLocationType.MAIN_STORE, null)
        val req1 = db.qrRegistrationRequestDao().getLatestForQrId("CAG-0001")!!
        val req2 = db.qrRegistrationRequestDao().getLatestForQrId("CAG-0002")!!
        qrMaster.approveQrRegistration(admin, req1.id, CylinderFillStatus.FULL, testDate)
        qrMaster.approveQrRegistration(admin, req2.id, CylinderFillStatus.FULL, testDate)

        // PART 8: Direct Store Full Issue WITHOUT Admin Approval (Oxygen & LPG)
        val issueOxy = qrMaster.executeDirectStoreFullIssue(staff, "CAG-0001", vehicleId, testDate)
        assertTrue("Direct Full Issue Oxygen must succeed: $issueOxy", issueOxy is OperationResult.Success)
        val issueLpg = qrMaster.executeDirectStoreFullIssue(staff, "CAG-0002", vehicleId, testDate)
        assertTrue("Direct Full Issue LPG must succeed: $issueLpg", issueLpg is OperationResult.Success)

        // Verify immediate stock update: Main Store Full -1 (now 9), Vehicle Full +1 (now 1)
        val openings1 = db.openingStockDao().getAllOpeningsOnce()
        val txs1 = db.transactionDao().getAllTransactionsOnce()
        assertEquals(9, StockCalculator.currentStoreBalance(oxygen.id, openings1, txs1).first)
        assertEquals(1, StockCalculator.currentVehicleBalance(vehicleId, oxygen.id, openings1, txs1).first)
        assertEquals(CylinderLocationType.VEHICLE, db.qrCylinderDao().getByQrCodeId("CAG-0001")?.locationType)

        // Verify Stage 1 Provisional Negative Coin entries: -0.10 (Oxygen) and -0.20 (LPG)
        val oxyLedger = db.bonusAndCoinDao().getOpenLedgerByQr("CAG-0001")
        val lpgLedger = db.bonusAndCoinDao().getOpenLedgerByQr("CAG-0002")
        assertNotNull(oxyLedger)
        assertNotNull(lpgLedger)
        assertEquals(-0.10, oxyLedger!!.provisionalNegativeCoins, 0.001)
        assertEquals(-0.20, lpgLedger!!.provisionalNegativeCoins, 0.001)
        assertEquals(CylinderCoinLedgerStage.FULL_ISSUED_NEGATIVE_PENDING.name, oxyLedger.stage)

        // PART 10 Check: Scanning FULL cylinder CAG-0001 as Empty Return MUST be rejected globally!
        val invalidFullReturn = qrMaster.recordStaffEmptyReturnToHold(staff, "CAG-0001", vehicleId, "Al Noor", testDate)
        assertTrue(invalidFullReturn is OperationResult.ValidationError)
        assertTrue((invalidFullReturn as OperationResult.ValidationError).message.contains("INVALID EMPTY RETURN – FULL CYLINDER"))

        // Simulate customer sale & empty collection: transition cylinder fillStatus to EMPTY on customer delivery
        val oxyCyl = db.qrCylinderDao().getByQrCodeId("CAG-0001")!!
        db.qrCylinderDao().update(oxyCyl.copy(fillStatus = CylinderFillStatus.EMPTY, locationType = CylinderLocationType.CUSTOMER))
        val lpgCyl = db.qrCylinderDao().getByQrCodeId("CAG-0002")!!
        db.qrCylinderDao().update(lpgCyl.copy(fillStatus = CylinderFillStatus.EMPTY, locationType = CylinderLocationType.CUSTOMER))

        // PART 9: Staff scans Empty Return -> goes to PENDING / HOLD (ZERO Main Store Empty increase, ZERO Coins!)
        val holdOxy = qrMaster.recordStaffEmptyReturnToHold(staff, "CAG-0001", vehicleId, "Al Noor", testDate)
        assertTrue("Empty Return to Hold must succeed: $holdOxy", holdOxy is OperationResult.Success)
        val holdLpg = qrMaster.recordStaffEmptyReturnToHold(staff, "CAG-0002", vehicleId, "Al Noor", testDate)
        assertTrue("Empty Return LPG to Hold must succeed: $holdLpg", holdLpg is OperationResult.Success)

        val openingsHold = db.openingStockDao().getAllOpeningsOnce()
        val txsHold = db.transactionDao().getAllTransactionsOnce()
        assertEquals("Main Store Empty MUST still be 0 while in Hold", 0, StockCalculator.currentStoreBalance(oxygen.id, openingsHold, txsHold).second)
        assertEquals("Zero positive coin transactions while in Hold", 0, db.bonusAndCoinDao().getAllCoinTransactionsOnce().size)
        assertEquals(2, db.pendingEmptyReturnDao().observeActivePendingHolds().first().size)

        // PART 9 + 15 + 16 + 17: Authorized Store/Admin scans same QR in Hold -> Physical Store Receiving!
        val recvOxy = qrMaster.confirmStorePhysicalEmptyReceiving(admin, "CAG-0001", testDate)
        assertTrue("Physical Store receiving Oxygen must succeed: $recvOxy", recvOxy is OperationResult.Success)
        val recvLpg = qrMaster.confirmStorePhysicalEmptyReceiving(admin, "CAG-0002", testDate)
        assertTrue("Physical Store receiving LPG must succeed: $recvLpg", recvLpg is OperationResult.Success)

        // Duplicate physical receiving must be blocked!
        val dupRecv = qrMaster.confirmStorePhysicalEmptyReceiving(admin, "CAG-0001", testDate)
        assertTrue("Duplicate physical receiving must be blocked", dupRecv is OperationResult.ValidationError)

        // Verify Main Store Empty +1, Location = MAIN_STORE, Hold cleared
        val openingsRecv = db.openingStockDao().getAllOpeningsOnce()
        val txsRecv = db.transactionDao().getAllTransactionsOnce()
        assertEquals(1, StockCalculator.currentStoreBalance(oxygen.id, openingsRecv, txsRecv).second)
        assertEquals(1, StockCalculator.currentStoreBalance(lpg.id, openingsRecv, txsRecv).second)
        assertEquals(0, db.pendingEmptyReturnDao().observeActivePendingHolds().first().size)
        assertEquals(CylinderLocationType.MAIN_STORE, db.qrCylinderDao().getByQrCodeId("CAG-0001")?.locationType)

        // Verify Stage 5 BONUS_CREDITED_POSITIVE & BOTH separate Coin categories credited to Vehicle Account:
        // Oxygen: 0.10 (Full+Return) + 0.10 (Empty Collection) = 0.20
        // LPG:    0.20 (Full+Return) + 0.10 (Empty Collection) = 0.30
        // Total Vehicle Coins = 0.50 Coins -> AED 0.13 (0.50 * 0.25 = 0.125 -> 0.13)
        val settledOxy = db.bonusAndCoinDao().getAllCylinderCoinLedgerOnce().first { it.qrCodeId == "CAG-0001" }
        assertEquals(CylinderCoinLedgerStage.BONUS_CREDITED_POSITIVE.name, settledOxy.stage)
        assertEquals(0.10, settledOxy.settledPositiveCoins, 0.001)

        val adminAccounts = bonusMaster.computeVehicleCoinAccounts(UserRole.ADMIN, BonusEmergencyCoordinator.currentYearMonth())
        val vehAccount = adminAccounts.first { it.vehicleId == vehicleId }
        assertEquals(0.20, vehAccount.emptyCollectionCoins, 0.001)
        assertEquals(0.30, vehAccount.fullDeliveryEmptyReturnCoins, 0.001)
        assertEquals(0.50, vehAccount.currentMonthCoins, 0.001)
        assertEquals(0.0, vehAccount.pendingNegativeCoins, 0.001)
        assertEquals(0.13, vehAccount.aedEquivalent!!, 0.01)
    }

    @Test
    fun globalInvalidCylinderScanValidation_acrossExistingAndFutureProducts_alertsAdminAndOwner_immutableAudit() = runTest {
        val users = db.userDao().getAllUsersOnce()
        val admin = users.first { it.role == UserRole.ADMIN }
        val owner = testOwnerUser()
        val staff = users.first { it.role == UserRole.STAFF }
        val vehicle = db.vehicleDao().getAllVehiclesOnce().first { it.staffUserId == staff.id }
        val qrMaster = repository.qrMasterCoordinator

        // Dynamically add a brand-new future industrial gas product to Product Master
        val addRes = repository.addProduct(
            category = ProductCategory.INDUSTRIAL_GAS,
            name = "Helium Ultra 50L",
            cylinderSizeKg = "50"
        )
        assertTrue(addRes is OperationResult.Success)
        val futureProduct = db.productDao().getAllProductsOnce().first { it.name == "Helium Ultra 50L" }
        // Verify future product automatically gets default 0.20 Coin Full+Return rate!
        val (rate, eligible) = repository.bonusEmergencyCoordinator.resolveProductCoinRate(futureProduct)
        assertEquals(0.20, rate, 0.001)
        assertTrue(eligible)

        // Register FULL cylinder for this future product
        qrMaster.allocateContinuousQrBatch(admin, 2, QrStickerPdfLayoutConfig())
        qrMaster.submitFirstTimeQrRegistration(staff, "CAG-0001", futureProduct.id, "C&A GAS", "50L", CylinderLocationType.MAIN_STORE, null)
        val req = db.qrRegistrationRequestDao().getLatestForQrId("CAG-0001")!!
        qrMaster.approveQrRegistration(admin, req.id, CylinderFillStatus.FULL, testDate)

        val txBefore = db.transactionDao().getAllTransactionsOnce().size

        // Staff mistakenly scans FULL cylinder as Empty Return (also test simulateOffline queue)
        val outcome = qrMaster.validateScanGlobally(
            rawQrCodeId = "CAG-0001",
            operation = QrOperationCategory.STAFF_RETURN_EMPTY_TO_STORE,
            actor = staff,
            vehicleId = vehicle.id,
            recordAlertOnFailure = true,
            simulateOffline = true
        )
        assertFalse(outcome.isValid)
        assertEquals("INVALID EMPTY RETURN – FULL CYLINDER", outcome.alertTitle)
        assertEquals("Invalid scan MUST NOT change stock", txBefore, db.transactionDao().getAllTransactionsOnce().size)

        // Verify offline delivery queue flushes cleanly upon reconnect
        val queuedBefore = db.notificationDeliveryDao().getPendingOfflineDeliveries()
        assertTrue("Offline alert must be queued for delivery retry", queuedBefore.isNotEmpty())
        val flushed = repository.bonusEmergencyCoordinator.flushOfflineNotificationQueue()
        assertTrue("Offline queue must flush cleanly", flushed >= 1)

        // Verify immutable alert record + Admin AND Owner notifications
        val alerts = db.invalidQrScanAlertDao().getAllOnce()
        assertEquals(1, alerts.size)
        val alert = alerts.first()
        assertEquals("CAG-0001", alert.qrCodeId)
        assertEquals("Helium Ultra 50L", alert.productName)
        assertEquals("EMPTY", alert.expectedStatus)
        assertEquals("FULL", alert.actualStatus)
        assertEquals(InvalidScanReviewStatus.OPEN.name, alert.reviewStatus)

        val allNotifs = db.appNotificationDao().observeAll().first()
        assertTrue(allNotifs.any { it.targetScope == "ADMIN_OWNER" && it.title == "INVALID CYLINDER SCAN ALERT" })
        val deliveries = db.notificationDeliveryDao().observeAllDeliveryRecords().first()
        assertTrue(deliveries.any { it.recipientScope == "ADMIN" && it.title == "INVALID CYLINDER SCAN ALERT" })
        assertTrue(deliveries.any { it.recipientScope == "OWNER_VIEW" && it.title == "INVALID CYLINDER SCAN ALERT" })

        // Owner cannot change review status; Admin can mark RESOLVED without altering original audit facts
        val ownerReview = qrMaster.updateInvalidScanReviewStatus(owner, alert.id, InvalidScanReviewStatus.REVIEWED)
        assertTrue(ownerReview is OperationResult.ValidationError)

        val adminReview = qrMaster.updateInvalidScanReviewStatus(admin, alert.id, InvalidScanReviewStatus.RESOLVED)
        assertTrue(adminReview is OperationResult.Success)
        val updatedAlert = db.invalidQrScanAlertDao().getAllOnce().first { it.id == alert.id }
        assertEquals(InvalidScanReviewStatus.RESOLVED.name, updatedAlert.reviewStatus)
        assertEquals("CAG-0001", updatedAlert.qrCodeId)
        assertEquals("FULL", updatedAlert.actualStatus)
    }

    @Test
    fun staffPinLoginOptimization_fastVerification_andDeactivationRevokesDeviceWithoutDeletingHistory() = runTest {
        val users = db.userDao().getAllUsersOnce()
        val admin = users.first { it.role == UserRole.ADMIN }
        val staff = users.first { it.username == "nadeem" }

        // Ensure PIN login works quickly via single-PBKDF2 path (seeded nadeem PIN = 1001)
        val t0 = System.currentTimeMillis()
        val authRes = repository.authenticate(staff.id, "1001")
        val elapsedMs = System.currentTimeMillis() - t0
        assertNotNull("Staff PIN 1001 must authenticate", authRes)
        assertTrue("Optimized PIN authentication should finish well under 2500ms (was ${elapsedMs}ms)", elapsedMs < 2500L)

        // Register a device session for Staff
        db.registeredDeviceDao().upsert(
            RegisteredDeviceEntity(
                deviceId = "dev_staff_test_01",
                deviceLabel = "Test Pixel",
                phoneE164 = "+971501112233",
                userId = staff.id,
                displayName = staff.displayName,
                role = UserRole.STAFF,
                isRevoked = false
            )
        )

        // Deactivate Staff -> immediately revokes registered device sessions WITHOUT deleting user/history!
        val deactRes = repository.setUserActiveStatus(staff.id, false, admin)
        assertTrue(deactRes is OperationResult.Success)

        val revokedDev = db.registeredDeviceDao().getByDeviceId("dev_staff_test_01")
        assertNotNull(revokedDev)
        assertTrue("Deactivating Staff must revoke active device session immediately", revokedDev!!.isRevoked)

        // Deactivated Staff cannot authenticate with PIN
        assertNull(repository.authenticate(staff.id, "1001"))
        // Account record still preserved for historical integrity
        assertNotNull(db.userDao().getUserById(staff.id))
    }

    @Test
    fun individualStaffDutySchedule_evaluatesAllStates_andRemindersAreNotificationOnly() = runTest {
        val users = db.userDao().getAllUsersOnce()
        val admin = users.first { it.role == UserRole.ADMIN }
        val staff = users.first { it.role == UserRole.STAFF }
        val bonusMaster = repository.bonusEmergencyCoordinator
        val config = bonusMaster.getBonusConfigOrDefault()

        val schedule = StaffDutyScheduleEntity(
            staffUserId = staff.id,
            staffName = staff.displayName,
            dutyStartTime = "08:00",
            dutyEndTime = "18:00",
            breakStartTime = "13:00",
            breakEndTime = "14:00",
            weeklyOffDaysCsv = "SUNDAY",
            leaveDatesCsv = "2026-12-10",
            holidayDatesCsv = "2026-12-02",
            remindersEnabled = true
        )
        assertTrue(bonusMaster.saveStaffDutySchedule(admin, schedule) is OperationResult.Success)

        fun millisAt(year: Int, month1Based: Int, day: Int, hour: Int, min: Int): Long {
            return Calendar.getInstance().apply {
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, month1Based - 1)
                set(Calendar.DAY_OF_MONTH, day)
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, min)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        }

        // Monday 2026-11-30 10:00 -> On Duty (1 Coin)
        val onDuty = bonusMaster.evaluateDutyStatusPure(schedule, config, millisAt(2026, 11, 30, 10, 0))
        assertTrue(onDuty.isOnDuty)
        assertEquals(1.0, onDuty.emergencyRewardCoins, 0.001)

        // Monday 2026-11-30 13:30 -> Break (Off-Duty, 2 Coins)
        val onBreak = bonusMaster.evaluateDutyStatusPure(schedule, config, millisAt(2026, 11, 30, 13, 30))
        assertFalse(onBreak.isOnDuty)
        assertEquals(2.0, onBreak.emergencyRewardCoins, 0.001)

        // Monday 2026-11-30 20:00 -> Outside Shift (Off-Duty, 2 Coins)
        val outsideShift = bonusMaster.evaluateDutyStatusPure(schedule, config, millisAt(2026, 11, 30, 20, 0))
        assertFalse(outsideShift.isOnDuty)
        assertEquals(2.0, outsideShift.emergencyRewardCoins, 0.001)

        // Sunday 2026-12-06 10:00 -> Weekly Off (Off-Duty, 2 Coins)
        val weeklyOff = bonusMaster.evaluateDutyStatusPure(schedule, config, millisAt(2026, 12, 6, 10, 0))
        assertFalse(weeklyOff.isOnDuty)
        assertTrue(weeklyOff.statusLabel.contains("Weekly Off"))

        // Leave date 2026-12-10 10:00 -> Leave Day (Off-Duty, 2 Coins)
        val onLeave = bonusMaster.evaluateDutyStatusPure(schedule, config, millisAt(2026, 12, 10, 10, 0))
        assertFalse(onLeave.isOnDuty)
        assertTrue(onLeave.statusLabel.contains("Leave"))

        // Holiday 2026-12-02 10:00 -> Holiday (Off-Duty, 2 Coins)
        val holiday = bonusMaster.evaluateDutyStatusPure(schedule, config, millisAt(2026, 12, 2, 10, 0))
        assertFalse(holiday.isOnDuty)
        assertTrue(holiday.statusLabel.contains("Holiday"))

        // Reminders must never auto-punch attendance
        val reminders = bonusMaster.buildReminderLabels(schedule)
        assertTrue(reminders.isNotEmpty())
        assertTrue(db.staffAttendanceDao().observeAllAttendance().first().isEmpty())
    }

    @Test
    fun emergencyOrders_simultaneousActiveStaffFanOut_independentResponses_verifiedBillClaim_andDutyVsOffDutyCoins() = runTest {
        val users = db.userDao().getAllUsersOnce()
        val admin = users.first { it.role == UserRole.ADMIN }
        val owner = testOwnerUser()
        val allStaff = users.filter { it.role == UserRole.STAFF && it.isActive }
        assertTrue(allStaff.size >= 3)
        val staff1 = allStaff[0]
        val staff2 = allStaff[1]
        val staff3 = allStaff[2]
        val vehicle2 = db.vehicleDao().getAllVehiclesOnce().first { it.staffUserId == staff2.id }
        val bonusMaster = repository.bonusEmergencyCoordinator

        // Deactivate staff3 to verify deactivated Staff NEVER receives Emergency Orders
        repository.setUserActiveStatus(staff3.id, false, admin)

        // Configure staff1 as ON_DUTY (00:00–23:59) and staff2 as OFF_DUTY (00:00–00:01)
        bonusMaster.saveStaffDutySchedule(admin, StaffDutyScheduleEntity(staffUserId = staff1.id, staffName = staff1.displayName, dutyStartTime = "00:00", dutyEndTime = "23:59", weeklyOffDaysCsv = ""))
        bonusMaster.saveStaffDutySchedule(admin, StaffDutyScheduleEntity(staffUserId = staff2.id, staffName = staff2.displayName, dutyStartTime = "00:00", dutyEndTime = "00:01", weeklyOffDaysCsv = ""))

        // Owner View CAN create an Emergency Order (Part 13) -> broadcast simultaneously to ALL active Staff
        val orderRes = bonusMaster.createEmergencyOrder(owner, "Urgent 2x 44KG LPG to Umm Al Quwain Industrial Area")
        assertTrue("Owner creating Emergency Order must succeed: $orderRes", orderRes is OperationResult.Success)
        val order = db.emergencyOrderDao().getAllOrdersOnce().first()

        // Verify notifications fanned out to active staff1 & staff2, NOT to deactivated staff3
        val emergencyNotifs = db.appNotificationDao().observeAll().first().filter { it.title.startsWith("EMERGENCY ORDER") }
        assertTrue(emergencyNotifs.any { it.targetStaffId == staff1.id })
        assertTrue(emergencyNotifs.any { it.targetStaffId == staff2.id })
        assertFalse("Deactivated staff must NOT receive Emergency Orders", emergencyNotifs.any { it.targetStaffId == staff3.id })

        // Independent per-Staff responses (staff1 accepts; staff2 chooses Off-Duty next-shift option)
        assertTrue(
            bonusMaster.respondToEmergencyOrder(staff1, order.id, EmergencyStaffResponseStatus.ACCEPTED, "Heading now").isSuccess
        )
        assertTrue(
            bonusMaster.respondToEmergencyOrder(staff2, order.id, EmergencyStaffResponseStatus.OFF_DUTY_NEXT_SHIFT, "", "", "", isNextShiftOption = true).isSuccess
        )
        val responses = db.emergencyOrderDao().getResponsesForOrderOnce(order.id)
        assertEquals(
            "I can complete this delivery during my next shift.",
            responses.first { it.staffId == staff2.id }.staffMessage
        )

        // Missing bill photo must be rejected
        val missingPhoto = bonusMaster.submitEmergencyDeliveryClaim(staff2, order.id, "INV-9001", "", "Al Masa Bakery")
        assertTrue(missingPhoto is OperationResult.ValidationError)

        // Staff2 (Off-Duty) actually completes delivery with Bill # + Photo -> 2.00 Coins!
        val validClaim = bonusMaster.submitEmergencyDeliveryClaim(staff2, order.id, "INV-9001", "content://media/picker/bill_9001.jpg", "Al Masa Bakery")
        assertTrue("Valid claim must succeed: $validClaim", validClaim is OperationResult.Success)
        val claim = db.emergencyOrderDao().getClaimByOrderId(order.id)!!
        assertTrue(claim.isOffDutyCompletion)
        assertEquals(2.0, claim.calculatedRewardCoins, 0.001)

        // Duplicate order claim blocked!
        val dupOrderClaim = bonusMaster.submitEmergencyDeliveryClaim(staff1, order.id, "INV-9002", "content://media/picker/bill_9002.jpg", "Al Masa Bakery")
        assertTrue(dupOrderClaim is OperationResult.ValidationError)

        // Owner View CANNOT approve claims (strictly View-Only); Admin approves -> 2 Coins credited to staff2's Vehicle Account
        assertTrue(bonusMaster.reviewEmergencyDeliveryClaim(owner, claim.id, true) is OperationResult.ValidationError)
        assertTrue(bonusMaster.reviewEmergencyDeliveryClaim(admin, claim.id, true, "Original bill verified") is OperationResult.Success)

        val vehAccount2 = bonusMaster.computeVehicleCoinAccounts(UserRole.ADMIN, BonusEmergencyCoordinator.currentYearMonth())
            .first { it.vehicleId == vehicle2.id }
        assertEquals(2.0, vehAccount2.emergencyOrderCoins, 0.001)
        assertEquals(2.0, vehAccount2.currentMonthCoins, 0.001)
        assertEquals(0.50, vehAccount2.aedEquivalent!!, 0.001) // 2.00 * 0.25 = AED 0.50

        // Duplicate bill number on a second Emergency Order must be blocked!
        bonusMaster.createEmergencyOrder(admin, "Second urgent delivery")
        val order2 = db.emergencyOrderDao().getAllOrdersOnce().first { it.id != order.id }
        val dupBill = bonusMaster.submitEmergencyDeliveryClaim(staff1, order2.id, "inv-9001", "content://media/picker/bill2.jpg")
        assertTrue("Duplicate bill number must be rejected", dupBill is OperationResult.ValidationError)
    }

    @Test
    fun bonusRulesProspectiveOnly_ownerReadOnly_salesPerformanceZeroAutoCoins_andStrictStaffFinancialPrivacy() = runTest {
        val users = db.userDao().getAllUsersOnce()
        val admin = users.first { it.role == UserRole.ADMIN }
        val owner = testOwnerUser()
        val staff = users.first { it.role == UserRole.STAFF }
        val vehicle = db.vehicleDao().getAllVehiclesOnce().first { it.staffUserId == staff.id }
        val vehicleId = vehicle.id
        val lpg = db.productDao().getAllProductsOnce().first { it.category == ProductCategory.COOKING_GAS }
        val bonusMaster = repository.bonusEmergencyCoordinator

        // Record manual customer sales -> must appear in Staff Sales Performance with ZERO automatic coins!
        repository.setOpeningStockForDate(StockCalculator.SCOPE_VEHICLE, vehicleId, lpg.id, testDate, 10, 0, admin)
        repository.recordTransaction(
            businessDate = testDate,
            type = TransactionType.VEHICLE_CUSTOMER_SALE,
            productId = lpg.id,
            vehicleId = vehicleId,
            actor = staff,
            quantity = 3,
            notes = "Regular delivery",
            customerName = "Walk-in Cafe"
        )
        val perf = bonusMaster.computeStaffSalesPerformance().first { it.staffId == staff.id }
        assertEquals(3, perf.actualCustomerDeliveries)
        assertEquals("Normal sales must never create automatic coin transactions", 0, db.bonusAndCoinDao().getAllCoinTransactionsOnce().size)

        // Admin gives a manual coin adjustment of +4.00 Coins -> AED 1.00 at default 0.25 rate
        assertTrue(bonusMaster.addAdminManualCoinAdjustment(admin, vehicleId, 4.0, "Quarterly safety recognition") is OperationResult.Success)

        // Owner View must be strictly blocked from updating Bonus Config or approving Monthly Salary
        val cfg = bonusMaster.getBonusConfigOrDefault()
        assertTrue(bonusMaster.updateBonusConfig(owner, cfg.copy(coinToAedRate = 0.50), "Attempt") is OperationResult.ValidationError)
        assertTrue(bonusMaster.approveMonthlySalaryReward(owner, BonusEmergencyCoordinator.currentYearMonth(), vehicleId, true) is OperationResult.ValidationError)

        // Admin edits conversion rate to 0.50 -> immutable audit log recorded
        assertTrue(bonusMaster.updateBonusConfig(admin, cfg.copy(coinToAedRate = 0.50), "Approved management revision") is OperationResult.Success)
        val auditLogs = db.bonusAndCoinDao().observeBonusAuditLogs().first()
        assertTrue(auditLogs.any { it.ruleKey == "BONUS_RULE_CONFIG" && it.newValue.contains("AED=0.5") })

        // STRICT STAFF FINANCIAL PRIVACY CHECKS (Part 23):
        // 1. Staff VehicleCoinAccountSummary MUST strip AED (aedEquivalent == null) and restrict to own staff only
        val staffViewAccounts = bonusMaster.computeVehicleCoinAccounts(UserRole.STAFF, BonusEmergencyCoordinator.currentYearMonth(), restrictToStaffId = staff.id)
        assertEquals(1, staffViewAccounts.size)
        assertNull("Staff MUST NEVER receive aedEquivalent in DTO", staffViewAccounts.first().aedEquivalent)

        // 2. StaffPersonalCoinsSummary has strictly Coins-only fields & Compose UI renders ZERO AED/salary strings
        val personalSummary = bonusMaster.computeStaffPersonalCoins(staff.id, BonusEmergencyCoordinator.currentYearMonth())
        assertEquals(4.0, personalSummary.currentMonthCoins, 0.001)

        val staffOwnTxs = db.bonusAndCoinDao().getAllCoinTransactionsOnce().filter { it.vehicleId == vehicleId }
        composeTestRule.setContent {
            ConcordGasTheme(darkTheme = false) {
                StaffMyCoinsCard(
                    summary = personalSummary,
                    ownTransactions = staffOwnTxs,
                    ownLedgerEntries = emptyList()
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("staff_my_coins_card").assertIsDisplayed()
        // Expand card to verify even expanded breakdown contains ZERO AED / salary / rate leakage
        composeTestRule.onNodeWithTag("staff_my_coins_card").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("MY COINS & REWARDS").assertIsDisplayed()
        assertEquals(
            "Staff My Coins card MUST NEVER show AED",
            0,
            composeTestRule.onAllNodesWithText("AED", substring = true, ignoreCase = true).fetchSemanticsNodes().size
        )
        assertEquals(
            "Staff My Coins card MUST NEVER show Salary",
            0,
            composeTestRule.onAllNodesWithText("Salary", substring = true, ignoreCase = true).fetchSemanticsNodes().size
        )
        assertEquals(
            "Staff My Coins card MUST NEVER show conversion rate",
            0,
            composeTestRule.onAllNodesWithText("0.50", substring = true, ignoreCase = true).fetchSemanticsNodes().size
        )
    }

    private val OperationResult.isSuccess: Boolean
        get() = this is OperationResult.Success
}
