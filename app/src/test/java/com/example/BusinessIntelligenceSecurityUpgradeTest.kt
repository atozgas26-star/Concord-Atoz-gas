package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AnomalyVerificationStatus
import com.example.data.local.AntiTheftAlertType
import com.example.data.local.AntiTheftSecurityAlertEntity
import com.example.data.local.ConcordDatabase
import com.example.data.local.CustomerEmptyPendingRecordEntity
import com.example.data.local.CustomerProfileEntity
import com.example.data.local.CylinderQrEntity
import com.example.data.local.LowStockThresholdScope
import com.example.data.local.ManualStockAuditLogEntity
import com.example.data.local.OpeningStockEntity
import com.example.data.local.ReconciliationVerificationStatus
import com.example.data.local.SivanCylinderSize
import com.example.data.local.SivanPurchaseBrand
import com.example.data.local.SmartAnomalyType
import com.example.data.local.StaffAttendanceEntity
import com.example.data.local.StaffGpsLocationEntity
import com.example.data.local.StaffTrackingSessionEntity
import com.example.data.local.StockTransactionEntity
import com.example.data.local.UserAccountEntity
import com.example.data.local.VehicleCoinTransactionEntity
import com.example.data.local.VehicleEntity
import com.example.data.model.CylinderFillStatus
import com.example.data.model.CylinderLocationType
import com.example.data.model.OperationResult
import com.example.data.model.ProductCategory
import com.example.data.model.TransactionType
import com.example.data.model.UserRole
import com.example.data.repository.BusinessIntelligenceAnalyticsEngine
import com.example.data.repository.BusinessIntelligenceSecurityCoordinator
import com.example.data.repository.SivanPurchaseCoordinator
import com.example.ui.screens.BusinessIntelligenceHubScreen
import com.example.ui.screens.StaffDashboardScreen
import com.example.ui.theme.ConcordGasTheme
import kotlinx.coroutines.runBlocking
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
class BusinessIntelligenceSecurityUpgradeTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: ConcordDatabase
    private lateinit var biSecurity: BusinessIntelligenceSecurityCoordinator
    private lateinit var biAnalytics: BusinessIntelligenceAnalyticsEngine
    private lateinit var sivanCoordinator: SivanPurchaseCoordinator

    private lateinit var adminUser: UserAccountEntity
    private lateinit var ownerUser: UserAccountEntity
    private lateinit var supervisorUser: UserAccountEntity
    private lateinit var nadeemStaff: UserAccountEntity
    private lateinit var sivanStaff: UserAccountEntity
    private lateinit var vehicleNadeem: VehicleEntity
    private lateinit var vehicleArafath: VehicleEntity

    private val testDate = "2026-12-09"

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, ConcordDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        runBlocking {
            db.ensureSeeded()
            val users = db.userDao().getAllUsersOnce()
            val vehicles = db.vehicleDao().getAllVehiclesOnce()
            adminUser = users.firstOrNull { it.role == UserRole.ADMIN }
                ?: UserAccountEntity(username = "admin", displayName = "Admin", pin = "1234", role = UserRole.ADMIN)
                    .let { it.copy(id = db.userDao().insert(it)) }
            ownerUser = users.firstOrNull { it.role == UserRole.OWNER_VIEW }
                ?: UserAccountEntity(username = "owner", displayName = "Owner", pin = "2222", role = UserRole.OWNER_VIEW)
                    .let { it.copy(id = db.userDao().insert(it)) }
            supervisorUser = users.firstOrNull { it.role == UserRole.SUPERVISOR }
                ?: UserAccountEntity(username = "supervisor", displayName = "Supervisor View", pin = "4444", role = UserRole.SUPERVISOR)
                    .let { it.copy(id = db.userDao().insert(it)) }
            nadeemStaff = users.firstOrNull {
                it.role == UserRole.STAFF && (it.username.contains("nadeem", ignoreCase = true) || it.displayName.contains("nadeem", ignoreCase = true))
            } ?: UserAccountEntity(username = "nadeem", displayName = "Nadeem", pin = "1111", role = UserRole.STAFF)
                .let { it.copy(id = db.userDao().insert(it)) }
            sivanStaff = users.firstOrNull {
                it.role == UserRole.STAFF && (it.username.contains("sivan", ignoreCase = true) || it.displayName.contains("sivan", ignoreCase = true))
            } ?: UserAccountEntity(username = "sivan", displayName = "Sivan", pin = "3333", role = UserRole.STAFF)
                .let { it.copy(id = db.userDao().insert(it)) }
            vehicleNadeem = vehicles.firstOrNull { it.name.contains("NADEEM", ignoreCase = true) }
                ?: VehicleEntity(name = "NADEEM", staffUserId = nadeemStaff.id)
                    .let { it.copy(id = db.vehicleDao().insert(it)) }
            vehicleArafath = vehicles.firstOrNull { it.name.contains("ARAFATH", ignoreCase = true) }
                ?: VehicleEntity(name = "ARAFATH", staffUserId = sivanStaff.id)
                    .let { it.copy(id = db.vehicleDao().insert(it)) }
        }
        biSecurity = BusinessIntelligenceSecurityCoordinator(db)
        biAnalytics = BusinessIntelligenceAnalyticsEngine(db)
        sivanCoordinator = SivanPurchaseCoordinator(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    // -------------------------------------------------------------------------
    // 1. SIVAN-ONLY ACCESS ENFORCEMENT (Coordinator + Staff Dashboard UI)
    // -------------------------------------------------------------------------

    @Test
    fun test01_sivanPurchaseExclusivelyAllowedForSivanAndAdminDeniedForOtherStaff() = runBlocking {
        assertTrue(SivanPurchaseCoordinator.isSivanAccount(sivanStaff))
        assertFalse(SivanPurchaseCoordinator.isSivanAccount(nadeemStaff))
        assertTrue(SivanPurchaseCoordinator.canScanPurchase(sivanStaff))
        assertTrue(SivanPurchaseCoordinator.canScanPurchase(adminUser))
        assertFalse(SivanPurchaseCoordinator.canScanPurchase(nadeemStaff))
        assertFalse(SivanPurchaseCoordinator.canScanPurchase(ownerUser))
        assertFalse(SivanPurchaseCoordinator.canScanPurchase(supervisorUser))

        // Coordinator rejects Nadeem QR validation & batch submission
        val nadeemScan = sivanCoordinator.validateSivanPurchaseQr(
            rawQrCodeId = "CAG-SIV-TEST-001",
            selectedBrand = SivanPurchaseBrand.ARAB_GAS,
            selectedSize = SivanCylinderSize.KG_22,
            actor = nadeemStaff,
            alreadyScannedQrIds = emptySet()
        )
        assertFalse("Other Staff must be blocked from Sivan Purchase scan", nadeemScan.accepted)

        val nadeemSubmit = sivanCoordinator.submitSivanPurchaseBatchAtomic(
            actor = nadeemStaff,
            brand = SivanPurchaseBrand.ARAB_GAS,
            cylinderSize = SivanCylinderSize.KG_22,
            qrCodeIds = listOf("CAG-SIV-TEST-001"),
            vehicleId = vehicleNadeem.id,
            vehicleName = vehicleNadeem.name,
            duplicateAttemptsCount = 0,
            businessDate = testDate
        )
        assertTrue("Other Staff must be blocked from submitting Sivan Purchase batch", nadeemSubmit is OperationResult.ValidationError)

        // Sivan CAN scan
        val sivanScan = sivanCoordinator.validateSivanPurchaseQr(
            rawQrCodeId = "CAG-SIV-TEST-002",
            selectedBrand = SivanPurchaseBrand.EMIRATES_GAS,
            selectedSize = SivanCylinderSize.KG_44,
            actor = sivanStaff,
            alreadyScannedQrIds = emptySet()
        )
        assertTrue("Sivan must be allowed to scan Sivan Purchase QR", sivanScan.accepted)
    }

    @Test
    fun test02_staffDashboardHidesSivanCardForNormalStaff() {
        composeRule.setContent {
            ConcordGasTheme {
                StaffDashboardScreen(
                    staffUser = nadeemStaff,
                    assignedVehicle = vehicleNadeem,
                    selectedDate = testDate,
                    vehicleRows = emptyList(),
                    storeRows = emptyList(),
                    products = emptyList(),
                    allTransactions = emptyList(),
                    onDateSelected = {},
                    onRecordTransaction = { _, _, _, _, _, _, _ -> },
                    onLogout = {}
                )
            }
        }
        composeRule.onNodeWithTag("staff_hero_smart_exchange_card").assertIsDisplayed()
        composeRule.onNodeWithTag("staff_hero_sivan_purchase_card").assertDoesNotExist()
    }

    // -------------------------------------------------------------------------
    // 2. SMART THEFT & ANOMALY DETECTION + MANDATORY DISCLAIMER + ROLE LOCK
    // -------------------------------------------------------------------------

    @Test
    fun test03_anomalyDetectionCatchesDuplicateMismatchUnauthorizedAndBlocksNonAdminVerification() = runBlocking {
        val now = System.currentTimeMillis()
        db.antiTheftDao().insertAlert(
            AntiTheftSecurityAlertEntity(
                alertKey = "AT-DUP-1",
                alertType = AntiTheftAlertType.DUPLICATE_QR,
                severity = "CRITICAL",
                businessDate = testDate,
                timestampMs = now - 5000L,
                staffId = nadeemStaff.id,
                staffName = nadeemStaff.displayName,
                vehicleId = vehicleNadeem.id,
                vehicleName = vehicleNadeem.name,
                qrCodeId = "CAG-9001",
                details = "Duplicate QR scanned twice"
            )
        )
        db.antiTheftDao().insertAlert(
            AntiTheftSecurityAlertEntity(
                alertKey = "AT-MIS-1",
                alertType = AntiTheftAlertType.WRONG_CYLINDER_QR,
                severity = "HIGH",
                businessDate = testDate,
                timestampMs = now - 4000L,
                staffId = nadeemStaff.id,
                staffName = nadeemStaff.displayName,
                vehicleId = vehicleNadeem.id,
                vehicleName = vehicleNadeem.name,
                qrCodeId = "CAG-9002",
                details = "Oxygen QR scanned as LPG"
            )
        )
        db.antiTheftDao().insertAlert(
            AntiTheftSecurityAlertEntity(
                alertKey = "AT-UNA-1",
                alertType = AntiTheftAlertType.UNAUTHORIZED_VEHICLE,
                severity = "CRITICAL",
                businessDate = testDate,
                timestampMs = now - 3000L,
                staffId = nadeemStaff.id,
                staffName = nadeemStaff.displayName,
                vehicleId = vehicleArafath.id,
                vehicleName = vehicleArafath.name,
                qrCodeId = "CAG-9003",
                details = "Unauthorized vehicle transfer attempt"
            )
        )
        db.manualStockControlDao().insertAuditLogIgnore(
            ManualStockAuditLogEntity(
                auditCode = "MAN-BLK-1",
                eventKind = "BLOCKED_ATTEMPT",
                usedByUserId = nadeemStaff.id,
                usedByName = nadeemStaff.displayName,
                usedByRole = UserRole.STAFF.name,
                operationType = "MANUAL_EDIT",
                reason = "Staff attempted manual stock entry without permission",
                businessDate = testDate,
                timestampMs = now - 2000L
            )
        )

        val created = biSecurity.runAnomalyDetectionScan(testDate)
        assertTrue("Must create multiple anomaly alerts across classes", created >= 4)

        val alerts = db.biSecurityDao().getAllAnomalyAlertsOnce()
        val types = alerts.map { it.alertType }.toSet()
        assertTrue(SmartAnomalyType.DUPLICATE_QR in types)
        assertTrue(SmartAnomalyType.QR_PRODUCT_MISMATCH in types)
        assertTrue(SmartAnomalyType.UNAUTHORIZED_TRANSFER in types)
        assertTrue(SmartAnomalyType.UNAUTHORIZED_MANUAL_ADJUSTMENT in types)
        assertTrue(SmartAnomalyType.REPEATED_SUSPICIOUS_OPS in types)

        assertTrue(BusinessIntelligenceSecurityCoordinator.ANOMALY_DISCLAIMER.contains("not proof of theft", ignoreCase = true))

        val firstAlert = alerts.first()
        assertTrue(biSecurity.verifyAnomalyAlertByAdmin(ownerUser, firstAlert.id, AnomalyVerificationStatus.CONFIRMED_ISSUE, "Owner try") is OperationResult.ValidationError)
        assertTrue(biSecurity.verifyAnomalyAlertByAdmin(supervisorUser, firstAlert.id, AnomalyVerificationStatus.CONFIRMED_ISSUE, "Sup try") is OperationResult.ValidationError)
        assertTrue(biSecurity.verifyAnomalyAlertByAdmin(nadeemStaff, firstAlert.id, AnomalyVerificationStatus.DISMISSED_FALSE_POSITIVE, "Staff try") is OperationResult.ValidationError)

        val adminVerify = biSecurity.verifyAnomalyAlertByAdmin(adminUser, firstAlert.id, AnomalyVerificationStatus.UNDER_INVESTIGATION, "Checking with Nadeem")
        assertTrue(adminVerify is OperationResult.Success)
        val refreshed = db.biSecurityDao().getAnomalyAlertById(firstAlert.id)!!
        assertEquals(AnomalyVerificationStatus.UNDER_INVESTIGATION, refreshed.verificationStatus)
    }

    // -------------------------------------------------------------------------
    // 3. DAILY STOCK RECONCILIATION FORMULA + NO AUTO-OVERWRITE
    // -------------------------------------------------------------------------

    @Test
    fun test04_dailyReconciliationExactFormulaAndNeverAutoOverwritesStockOrQr() = runBlocking {
        val products = db.productDao().getAllProductsOnce().filter { it.isActive }
        val arab22 = products.firstOrNull { it.name.contains("22", ignoreCase = true) && it.name.contains("Arab", ignoreCase = true) }
            ?: products.first { it.category == ProductCategory.COOKING_GAS }
        val oxygen = products.first { it.name.contains("Oxygen", ignoreCase = true) }
        val mcg = products.firstOrNull { it.category == ProductCategory.MCG_CUTTING_GAS } ?: products.last()

        db.openingStockDao().upsert(
            OpeningStockEntity(
                scope = "STORE",
                vehicleId = 0L,
                productId = arab22.id,
                openingFull = 20,
                openingEmpty = 10
            )
        )
        val cylBefore = CylinderQrEntity(
            qrCodeId = "CAG-PRESERVE-001",
            companyName = "Arab Gas",
            productId = arab22.id,
            productName = arab22.name,
            cylinderSize = "22 KG",
            gasCategory = arab22.category,
            fillStatus = CylinderFillStatus.FULL,
            locationType = CylinderLocationType.MAIN_STORE,
            vehicleId = null,
            vehicleName = "",
            isActive = true
        )
        db.qrCylinderDao().insert(cylBefore)

        db.transactionDao().insert(
            StockTransactionEntity(
                businessDate = testDate,
                timestamp = System.currentTimeMillis() - 10_000L,
                type = TransactionType.STORE_PURCHASE_FULL,
                productId = arab22.id,
                vehicleId = null,
                staffId = adminUser.id,
                staffName = adminUser.displayName,
                quantity = 5
            )
        )
        db.transactionDao().insert(
            StockTransactionEntity(
                businessDate = testDate,
                timestamp = System.currentTimeMillis() - 8_000L,
                type = TransactionType.VEHICLE_FULL_RECEIVED,
                productId = arab22.id,
                vehicleId = vehicleNadeem.id,
                staffId = adminUser.id,
                staffName = adminUser.displayName,
                quantity = 4
            )
        )
        db.transactionDao().insert(
            StockTransactionEntity(
                businessDate = testDate,
                timestamp = System.currentTimeMillis() - 6_000L,
                type = TransactionType.VEHICLE_CUSTOMER_SALE,
                productId = oxygen.id,
                vehicleId = vehicleArafath.id,
                staffId = nadeemStaff.id,
                staffName = nadeemStaff.displayName,
                quantity = 2,
                customerName = "Al Noor Restaurant"
            )
        )
        db.transactionDao().insert(
            StockTransactionEntity(
                businessDate = testDate,
                timestamp = System.currentTimeMillis() - 5_000L,
                type = TransactionType.STORE_PURCHASE_FULL,
                productId = mcg.id,
                vehicleId = null,
                staffId = adminUser.id,
                staffName = adminUser.displayName,
                quantity = 3
            )
        )

        assertTrue(biSecurity.saveDailyStockReconciliationSnapshot(ownerUser, testDate) is OperationResult.ValidationError)
        assertTrue(biSecurity.saveDailyStockReconciliationSnapshot(supervisorUser, testDate) is OperationResult.ValidationError)
        assertTrue(biSecurity.saveDailyStockReconciliationSnapshot(nadeemStaff, testDate) is OperationResult.ValidationError)

        val txCountBefore = db.transactionDao().getAllTransactionsOnce().size
        val saveRes = biSecurity.saveDailyStockReconciliationSnapshot(
            actor = adminUser,
            businessDate = testDate,
            recordedOverrides = mapOf("RECON_${testDate}_STORE_PROD_${arab22.id}" to Pair(19, 10))
        )
        assertTrue(saveRes is OperationResult.Success)

        val rows = db.biSecurityDao().getReconciliationsForDateOnce(testDate)
        assertTrue("Reconciliation must cover Main Store & Vehicles", rows.any { it.scope == "MAIN_STORE" } && rows.any { it.scope == "VEHICLE" })

        val storeArabRow = rows.first { it.reconciliationKey == "RECON_${testDate}_STORE_PROD_${arab22.id}" }
        // Formula: Opening(20) + Received(5) + TransfersIn(0) - Deliveries(0) - TransfersOut(4) = 21
        assertEquals(21, storeArabRow.expectedClosingFull)
        assertEquals(19, storeArabRow.recordedClosingFull)
        assertEquals(-2, storeArabRow.discrepancyFull)
        assertTrue(storeArabRow.hasDiscrepancy)

        // SAFEGUARD: Existing QR ownership & transaction ledger MUST NOT be auto-overwritten
        val cylAfter = db.qrCylinderDao().getByQrCodeId("CAG-PRESERVE-001")!!
        assertEquals(CylinderLocationType.MAIN_STORE, cylAfter.locationType)
        assertEquals(CylinderFillStatus.FULL, cylAfter.fillStatus)
        assertEquals(txCountBefore, db.transactionDao().getAllTransactionsOnce().size)

        assertTrue(biSecurity.verifyReconciliationByAdmin(ownerUser, storeArabRow.reconciliationKey, "Owner try") is OperationResult.ValidationError)
        val verifyRes = biSecurity.verifyReconciliationByAdmin(adminUser, storeArabRow.reconciliationKey, "Physical recount confirmed 2 missing")
        assertTrue(verifyRes is OperationResult.Success)
        val verifiedRow = db.biSecurityDao().getReconciliationByKey(storeArabRow.reconciliationKey)!!
        assertEquals(ReconciliationVerificationStatus.ADMIN_VERIFIED_DISCREPANCY, verifiedRow.verificationStatus)
    }

    // -------------------------------------------------------------------------
    // 4. SMART LOW STOCK ALERT (NEVER AUTO-PURCHASES)
    // -------------------------------------------------------------------------

    @Test
    fun test05_smartLowStockEvaluatesBrandsCategoriesAndNeverCreatesAutomaticPurchases() = runBlocking {
        val thresholds = db.biSecurityDao().getAllLowStockThresholdsOnce()
        assertTrue(thresholds.any { it.targetName.contains("Arab Gas", ignoreCase = true) })
        assertTrue(thresholds.any { it.targetName.contains("Emirates Gas", ignoreCase = true) })
        assertTrue(thresholds.any { it.targetName.contains("Industrial", ignoreCase = true) })
        assertTrue(thresholds.any { it.targetName.contains("48 CFT", ignoreCase = true) })
        assertTrue(thresholds.any { it.targetName.contains("MCG", ignoreCase = true) })

        assertTrue(
            biSecurity.upsertLowStockThresholdByAdmin(
                actor = ownerUser,
                thresholdKey = "BRAND_ARAB_GAS",
                scopeType = LowStockThresholdScope.BRAND,
                targetName = "Arab Gas",
                gasCategory = "LPG",
                minFullQty = 50,
                minEmptyQty = 20
            ) is OperationResult.ValidationError
        )
        val upd = biSecurity.upsertLowStockThresholdByAdmin(
            actor = adminUser,
            thresholdKey = "BRAND_ARAB_GAS",
            scopeType = LowStockThresholdScope.BRAND,
            targetName = "Arab Gas",
            gasCategory = "LPG",
            minFullQty = 50,
            minEmptyQty = 20
        )
        assertTrue(upd is OperationResult.Success)

        val purchasesBefore = db.purchaseAndSupplierReturnDao().getAllPurchaseQrBatchesOnce().size
        val sivanBefore = db.sivanPurchaseDao().getAllBatchesOnce().size
        val lowAlerts = biSecurity.evaluateSmartLowStockAlerts(testDate)
        assertTrue("Arab Gas low stock alert must trigger", lowAlerts.any { it.targetName.equals("Arab Gas", ignoreCase = true) && it.shortage > 0 })
        assertEquals(purchasesBefore, db.purchaseAndSupplierReturnDao().getAllPurchaseQrBatchesOnce().size)
        assertEquals(sivanBefore, db.sivanPurchaseDao().getAllBatchesOnce().size)
    }

    // -------------------------------------------------------------------------
    // 5. BONUS RULES PRESERVED + ROLE AED VISIBILITY + DUTY CLOSE STOPS GPS + NO FABRICATED PROFIT
    // -------------------------------------------------------------------------

    @Test
    fun test06_staffPerformancePreservesBonusRulesAndHidesAedFromStaffAndDutyCloseStopsTracking() = runBlocking {
        // Verify seeded product bonus rules are preserved: Oxygen/Nitrogen = 0.10, other gases = 0.20
        val bonusRates = db.bonusAndCoinDao().getAllProductRatesOnce()
        val oxygenRate = bonusRates.firstOrNull { it.productName.contains("Oxygen", ignoreCase = true) }
        val nitrogenRate = bonusRates.firstOrNull { it.productName.contains("Nitrogen", ignoreCase = true) }
        val otherRate = bonusRates.firstOrNull {
            !it.productName.contains("Oxygen", ignoreCase = true) && !it.productName.contains("Nitrogen", ignoreCase = true)
        }
        assertNotNull(oxygenRate)
        assertNotNull(nitrogenRate)
        assertNotNull(otherRate)
        assertEquals(0.10, oxygenRate!!.coinRate, 0.0001)
        assertEquals(0.10, nitrogenRate!!.coinRate, 0.0001)
        assertEquals(0.20, otherRate!!.coinRate, 0.0001)

        db.bonusAndCoinDao().insertCoinTransaction(
            VehicleCoinTransactionEntity(
                idempotencyKey = "COIN-OXY-1",
                vehicleId = vehicleNadeem.id,
                vehicleName = vehicleNadeem.name,
                staffId = nadeemStaff.id,
                staffName = nadeemStaff.displayName,
                rewardCategory = "CYLINDER_DELIVERY",
                coinsDelta = 0.10,
                productName = "Oxygen",
                businessDate = testDate,
                yearMonth = "2026-12"
            )
        )
        db.bonusAndCoinDao().insertCoinTransaction(
            VehicleCoinTransactionEntity(
                idempotencyKey = "COIN-LPG-1",
                vehicleId = vehicleNadeem.id,
                vehicleName = vehicleNadeem.name,
                staffId = nadeemStaff.id,
                staffName = nadeemStaff.displayName,
                rewardCategory = "CYLINDER_DELIVERY",
                coinsDelta = 0.20,
                productName = "Arab Gas 22KG",
                businessDate = testDate,
                yearMonth = "2026-12"
            )
        )

        db.nextUpdateDao().upsertTrackingSession(
            StaffTrackingSessionEntity(
                sessionKey = "TRK_${nadeemStaff.id}_$testDate",
                staffId = nadeemStaff.id,
                staffName = nadeemStaff.displayName,
                vehicleId = vehicleNadeem.id,
                vehicleName = vehicleNadeem.name,
                businessDate = testDate,
                isActive = true,
                startedAtMs = System.currentTimeMillis() - 60_000L
            )
        )
        db.nextUpdateDao().insertGpsLocationIgnore(
            StaffGpsLocationEntity(
                pointKey = "GPS_1",
                staffId = nadeemStaff.id,
                staffName = nadeemStaff.displayName,
                vehicleId = vehicleNadeem.id,
                vehicleName = vehicleNadeem.name,
                businessDate = testDate,
                latitude = 25.2048,
                longitude = 55.2708
            )
        )
        db.staffAttendanceDao().upsert(
            StaffAttendanceEntity(
                remoteId = "ATT_${nadeemStaff.id}_$testDate",
                businessDate = testDate,
                staffId = nadeemStaff.id,
                staffName = nadeemStaff.displayName,
                vehicleName = vehicleNadeem.name,
                dutyStartMs = System.currentTimeMillis() - 60_000L
            )
        )

        db.enterprise4Dao().insertCustomer(
            CustomerProfileEntity(
                customerCode = "CUST-101",
                name = "Al Noor Restaurant",
                mobileNumber = "+971501234567",
                normalizedMobile = "971501234567",
                referralCode = "REF101"
            )
        )
        db.qrSmartDao().insertCustomerEmptyPending(
            CustomerEmptyPendingRecordEntity(
                recordKey = "PEND-CUST-1",
                exchangeBatchCode = "EX-1",
                customerName = "Al Noor Restaurant",
                productId = 1L,
                productName = "Arab Gas 22KG",
                categoryName = "LPG",
                fullDeliveredQty = 4,
                emptyReceivedQty = 2,
                emptyPendingQty = 2,
                staffId = nadeemStaff.id,
                staffName = nadeemStaff.displayName,
                businessDate = testDate
            )
        )

        val adminSnap = biAnalytics.buildSnapshot(UserRole.ADMIN, testDate)
        val ownerSnap = biAnalytics.buildSnapshot(UserRole.OWNER_VIEW, testDate)
        val supSnap = biAnalytics.buildSnapshot(UserRole.SUPERVISOR, testDate)
        val staffSnap = biAnalytics.buildSnapshot(UserRole.STAFF, testDate)

        val adminNadeem = adminSnap.staffPerformance.first { it.staffId == nadeemStaff.id }
        val ownerNadeem = ownerSnap.staffPerformance.first { it.staffId == nadeemStaff.id }
        val supNadeem = supSnap.staffPerformance.first { it.staffId == nadeemStaff.id }
        val staffNadeem = staffSnap.staffPerformance.first { it.staffId == nadeemStaff.id }

        assertEquals(0.30, adminNadeem.bonusCoinBalance, 0.001)
        assertNotNull(adminNadeem.bonusValueAedVisible)
        assertNotNull(ownerNadeem.bonusValueAedVisible)
        assertNotNull(supNadeem.bonusValueAedVisible)
        assertEquals(0.30, staffNadeem.bonusCoinBalance, 0.001)
        assertNull("Staff MUST NOT see bonus monetary AED value", staffNadeem.bonusValueAedVisible)

        val alNoorRows = adminSnap.customerOutstanding.filter { it.customerName.equals("Al Noor Restaurant", ignoreCase = true) }
        assertEquals("Must not duplicate customer records", 1, alNoorRows.size)
        assertEquals(2, alNoorRows.first().pendingEmptyReturns)
        assertFalse(alNoorRows.first().hasPaymentRecords)

        assertFalse("BI must NOT calculate profit without both purchase cost and sales revenue", adminSnap.hasValidProfitData)

        val closed = biSecurity.closeActiveTrackingSessionOnDutyEnd(nadeemStaff.id, testDate)
        assertTrue(closed)
        val sessionAfter = db.nextUpdateDao().getTrackingSessionOnce(nadeemStaff.id, testDate)!!
        assertFalse(sessionAfter.isActive)
        assertEquals("DUTY_ENDED_AUTOMATICALLY", sessionAfter.stopReason)
    }

    // -------------------------------------------------------------------------
    // 6. STRICTLY APPEND-ONLY AUDIT LOG + CSV EXPORT + UNIFIED BI HUB UI (OWNER/SUPERVISOR VIEW-ONLY)
    // -------------------------------------------------------------------------

    @Test
    fun test07_appendOnlyAuditCsvExportAndBiHubViewOnlyForOwnerAndSupervisor() {
        val (snap, auditLogs) = runBlocking {
            biSecurity.appendCentralAudit(
                actor = adminUser,
                actionPerformed = "SMART_SECURITY_AUDIT_CHECK",
                qrSerialNumber = "CAG-5555",
                productName = "Arab Gas 22KG",
                gasCategory = "LPG",
                vehicleName = "NADEEM",
                customerName = "Al Noor Restaurant",
                previousValue = "Full=10",
                newValue = "Full=9",
                transactionRef = "TX-5555",
                businessDate = testDate
            )
            val feed = biSecurity.buildUnifiedAuditFeed(limit = 50)
            assertTrue(feed.any { it.actionPerformed == "SMART_SECURITY_AUDIT_CHECK" && it.qrSerialNumber == "CAG-5555" })
            val csv = biSecurity.exportAuditCsv(feed)
            assertTrue(csv.contains("Date,Timestamp,UserID,UserName,Role,Action,QRSerial"))
            assertTrue(csv.contains("SMART_SECURITY_AUDIT_CHECK"))

            biAnalytics.buildSnapshot(UserRole.SUPERVISOR, testDate) to db.biSecurityDao().getAllCentralAuditLogsOnce()
        }

        composeRule.setContent {
            ConcordGasTheme {
                BusinessIntelligenceHubScreen(
                    currentUser = supervisorUser,
                    initialTab = 1,
                    snapshot = snap,
                    anomalyAlerts = emptyList(),
                    reconciliationRows = emptyList(),
                    lowStockAlerts = emptyList(),
                    lowStockThresholds = emptyList(),
                    centralAuditLogs = auditLogs,
                    onRefresh = {},
                    onRunAnomalyScan = { OperationResult.ValidationError("Blocked") },
                    onVerifyAnomalyAlert = { _, _, _ -> OperationResult.ValidationError("Blocked") },
                    onComputeReconciliation = { OperationResult.ValidationError("Blocked") },
                    onVerifyReconciliation = { _, _ -> OperationResult.ValidationError("Blocked") },
                    onSaveLowStockThreshold = { _, _, _, _, _, _, _, _ -> OperationResult.ValidationError("Blocked") },
                    onExportAuditCsv = { Result.failure(SecurityException("Blocked")) },
                    onOpenLiveTracking = {},
                    onBack = {}
                )
            }
        }
        composeRule.onNodeWithTag("bi_readonly_executive_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("bi_anomaly_disclaimer_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("bi_run_anomaly_scan_button").assertDoesNotExist()
    }

    // -------------------------------------------------------------------------
    // 7. NON-DESTRUCTIVE ROOM MIGRATION 31 -> 32 VERIFICATION
    // -------------------------------------------------------------------------

    @Test
    fun test08_roomMigration31To32CreatesAllFourTablesNonDestructively() {
        val dbName = "migration_31_32_test_${System.currentTimeMillis()}.db"
        val factory = FrameworkSQLiteOpenHelperFactory()
        val helper = factory.create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(31) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL("CREATE TABLE IF NOT EXISTS legacy_preserved (id INTEGER PRIMARY KEY, qr TEXT NOT NULL)")
                        db.execSQL("INSERT INTO legacy_preserved (id, qr) VALUES (1, 'CAG-LEGACY-001')")
                    }
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
                })
                .build()
        )
        val sqLiteDb = helper.writableDatabase
        ConcordDatabase.MIGRATION_31_32.migrate(sqLiteDb)

        sqLiteDb.query("SELECT qr FROM legacy_preserved WHERE id = 1").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("CAG-LEGACY-001", c.getString(0))
        }
        val expectedTables = listOf(
            "smart_anomaly_alerts",
            "daily_stock_reconciliations",
            "smart_low_stock_thresholds",
            "central_smart_audit_logs"
        )
        for (tbl in expectedTables) {
            sqLiteDb.query("SELECT name FROM sqlite_master WHERE type='table' AND name='$tbl'").use { c ->
                assertTrue("Migration 31->32 must create table $tbl", c.moveToFirst())
            }
        }
        helper.close()
        context.deleteDatabase(dbName)
    }
}
