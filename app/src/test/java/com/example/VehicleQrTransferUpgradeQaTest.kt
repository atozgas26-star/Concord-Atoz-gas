package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AuthorizedMobileEntity
import com.example.data.local.ConcordDatabase
import com.example.data.local.CylinderQrEntity
import com.example.data.local.OpeningStockEntity
import com.example.data.local.SmartQrCodeParser
import com.example.data.local.TransferStockType
import com.example.data.local.UserAccountEntity
import com.example.data.local.VehicleEntity
import com.example.data.local.VehicleQrScannedCylinder
import com.example.data.local.VehicleTransferBatchAggregator
import com.example.data.local.VehicleTransferEntryMode
import com.example.data.local.VehicleTransferProductLine
import com.example.data.local.VehicleTransferScanLeg
import com.example.data.local.VehicleTransferSyncStatus
import com.example.data.model.CylinderFillStatus
import com.example.data.model.CylinderLocationType
import com.example.data.model.OperationResult
import com.example.data.model.ProductCategory
import com.example.data.model.StaffFeaturePermission
import com.example.data.model.StockCalculator
import com.example.data.model.UserRole
import com.example.data.model.VehicleOverview
import com.example.data.repository.InventoryRepository
import com.example.ui.screens.VehicleStockTransferScreen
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

/**
 * Complete 14-Scenario QA Suite for:
 * C&A GAS – SMART QR SCANNING + VEHICLE-TO-VEHICLE CYLINDER TRANSFER + AUTOMATIC STOCK CALCULATION (v9.4.0)
 *
 * Covers every required scenario:
 *  1. Old/existing C&A GAS QR code scanning (registered physical sticker, PROD:<id>, legacy pipe format)
 *  2. New QR code scanning (JSON v2, cagas:// URI, KEY=VAL;) with auto-detected product, category, size, brand, stockType
 *  3. Multiple product batch scanning (LPG 11/22/44 KG, Arab Gas/Emirates Gas, Oxygen, Argon, CO2)
 *  4. Full-to-empty exchange with separate Full and Empty tracking
 *  5. Different full and empty quantities (independent asymmetric tracking, never assumes 1:1)
 *  6. Fawad-to-Fazal transfer (Fawad: Full -20, Empty +18; Fazal: Full +18, Empty -18)
 *  7. Fazal-to-Fawad reverse transfer (independent asymmetric calculation)
 *  8. Insufficient stock rejection (atomic rollback, zero negative stock) + Admin override with mandatory reason & audit
 *  9. Duplicate QR scans within same batch blocked + accidental scan removal
 * 10. Duplicate transaction submission (`transferKey` / `referenceNumber`) prevented idempotently
 * 11. Offline transfer queue (`PENDING` -> `FAILED` -> `SYNCED`, never silently discarded)
 * 12. Owner view-only permissions (UI Read-Only Monitor + zero write/scan controls + backend denial)
 * 13. Admin manual entry & audited correction (`correctedFromRef`, preserves original historical record)
 * 14. Staff QR-only permissions (UI hides Admin Manual & override; backend blocks MANUAL mode, 0 QRs, qty tampering, override)
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "w411dp-h891dp")
class VehicleQrTransferUpgradeQaTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var db: ConcordDatabase
    private lateinit var repo: InventoryRepository

    private lateinit var adminUser: UserAccountEntity
    private lateinit var ownerUser: UserAccountEntity
    private lateinit var fawadStaff: UserAccountEntity
    private lateinit var fawadVehicle: VehicleEntity
    private lateinit var fazalVehicle: VehicleEntity

    private var oxygenId: Long = 0L
    private var argonId: Long = 0L
    private var co2Id: Long = 0L
    private var lpg11Id: Long = 0L
    private var lpg22Id: Long = 0L
    private var lpg44Id: Long = 0L

    @Before
    fun setUp() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, ConcordDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = InventoryRepository(db)
        repo.initializeDatabase()

        val users = db.userDao().getAllUsersOnce()
        adminUser = users.first { it.role == UserRole.ADMIN }
        ownerUser = users.firstOrNull { it.role == UserRole.OWNER_VIEW } ?: run {
            val owner = UserAccountEntity(
                username = "owner_readonly",
                displayName = "Owner View",
                role = UserRole.OWNER_VIEW,
                pin = "",
                pinHash = ""
            )
            val id = db.userDao().insert(owner)
            db.userDao().getUserById(id) ?: owner.copy(id = id)
        }
        fawadStaff = users.firstOrNull { it.displayName.equals("Fawad", ignoreCase = true) }
            ?: users.first { it.role == UserRole.STAFF }

        // Ensure Fawad has QR + Vehicle Transfer permission enabled by Admin
        val existingMobile = db.authorizedMobileDao().getActiveByStaffUserId(fawadStaff.id)
        val permsCsv = setOf(
            StaffFeaturePermission.STAFF_QR_SCANNER,
            StaffFeaturePermission.VEHICLE_TRANSFER,
            StaffFeaturePermission.MY_VEHICLE_STOCK
        ).joinToString(",") { it.name }
        if (existingMobile != null) {
            db.authorizedMobileDao().upsert(existingMobile.copy(allowedFeaturesCsv = permsCsv, isActive = true))
        } else {
            db.authorizedMobileDao().upsert(
                AuthorizedMobileEntity(
                    phoneE164 = "+971509998877",
                    displayName = fawadStaff.displayName,
                    role = UserRole.STAFF,
                    staffUserId = fawadStaff.id,
                    allowedFeaturesCsv = permsCsv,
                    isActive = true
                )
            )
        }

        // Ensure vehicles named Fawad and Fazal exist
        val allVehicles = db.vehicleDao().getAllVehiclesOnce()
        fawadVehicle = allVehicles.firstOrNull { it.name.contains("Fawad", ignoreCase = true) }
            ?: run {
                val id = db.vehicleDao().insert(VehicleEntity(name = "Fawad", staffUserId = fawadStaff.id, isActive = true))
                db.vehicleDao().getVehicleById(id)!!
            }
        fazalVehicle = allVehicles.firstOrNull { it.name.contains("Fazal", ignoreCase = true) && it.id != fawadVehicle.id }
            ?: run {
                val id = db.vehicleDao().insert(VehicleEntity(name = "Fazal", staffUserId = fawadStaff.id, isActive = true))
                db.vehicleDao().getVehicleById(id)!!
            }

        val products = db.productDao().getAllProductsOnce().filter { it.isActive }
        oxygenId = products.first { it.name.contains("Oxygen", ignoreCase = true) }.id
        argonId = products.first { it.name.equals("Argon", ignoreCase = true) }.id
        co2Id = products.first { it.name.contains("CO2", ignoreCase = true) }.id
        lpg11Id = products.first { it.category == ProductCategory.COOKING_GAS && it.name.contains("11", ignoreCase = true) }.id
        lpg22Id = products.first { it.category == ProductCategory.COOKING_GAS && it.name.contains("22", ignoreCase = true) }.id
        lpg44Id = products.first { it.category == ProductCategory.COOKING_GAS && it.name.contains("44", ignoreCase = true) }.id

        // Seed opening stock on both Fawad and Fazal
        listOf(oxygenId, argonId, co2Id, lpg11Id, lpg22Id, lpg44Id).forEach { pid ->
            db.openingStockDao().upsert(
                OpeningStockEntity(scope = "VEHICLE", vehicleId = fawadVehicle.id, productId = pid, openingFull = 50, openingEmpty = 40)
            )
            db.openingStockDao().upsert(
                OpeningStockEntity(scope = "VEHICLE", vehicleId = fazalVehicle.id, productId = pid, openingFull = 30, openingEmpty = 35)
            )
        }
    }

    @After
    fun tearDown() {
        db.close()
    }

    private suspend fun vehicleBalance(vehicleId: Long, productId: Long): Pair<Int, Int> {
        return StockCalculator.currentVehicleBalance(
            vehicleId = vehicleId,
            productId = productId,
            openings = db.openingStockDao().getAllOpeningsOnce(),
            transactions = db.transactionDao().getAllTransactionsOnce()
        )
    }

    @Test
    fun scenario01_oldExistingCaGasQrCodes_resolveAndRemainCompatible() = runBlocking {
        // Register an existing/old physical C&A GAS cylinder QR sticker
        db.qrCylinderDao().insert(
            CylinderQrEntity(
                qrCodeId = "CAG-OLD-OXY-0001",
                companyName = "C&A GAS",
                productId = oxygenId,
                productName = "Oxygen",
                cylinderSize = "20 KG",
                gasCategory = ProductCategory.INDUSTRIAL_GAS,
                fillStatus = CylinderFillStatus.FULL,
                locationType = CylinderLocationType.VEHICLE,
                vehicleId = fawadVehicle.id,
                vehicleName = fawadVehicle.name
            )
        )

        val coord = repo.vehicleQrTransferCoordinator
        // 1A: Old registered sticker
        val (scan1, err1) = coord.resolveQrForTransfer(
            rawQrInput = "CAG-OLD-OXY-0001",
            fromVehicleId = fawadVehicle.id,
            toVehicleId = fazalVehicle.id,
            activeLeg = VehicleTransferScanLeg.LINKED_FULL_SEND,
            existingScans = emptyList()
        )
        assertNull(err1)
        assertNotNull(scan1)
        assertEquals(oxygenId, scan1!!.productId)
        assertEquals(TransferStockType.FULL, scan1.stockType)
        assertTrue(scan1.isLegacyFormat)
        assertEquals("CAG-OLD-OXY-0001", scan1.matchedCylinderQrId)

        // 1B: Legacy PROD:<id> QR
        val (scan2, err2) = coord.resolveQrForTransfer(
            rawQrInput = "PROD:$lpg22Id:EMPTY",
            fromVehicleId = fawadVehicle.id,
            toVehicleId = fazalVehicle.id,
            activeLeg = VehicleTransferScanLeg.LINKED_FULL_SEND,
            existingScans = listOf(scan1)
        )
        assertNull(err2)
        assertEquals(lpg22Id, scan2!!.productId)
        assertEquals(TransferStockType.EMPTY, scan2.stockType)
        assertEquals(VehicleTransferScanLeg.LINKED_EMPTY_RETURN, scan2.scanLeg)

        // 1C: Legacy pipe-delimited C&A GAS QR
        val (scan3, err3) = coord.resolveQrForTransfer(
            rawQrInput = "C&A|LPG 11 KG|FULL|ARAB GAS|OLD-PIPE-09",
            fromVehicleId = fawadVehicle.id,
            toVehicleId = fazalVehicle.id,
            activeLeg = VehicleTransferScanLeg.LINKED_FULL_SEND,
            existingScans = listOf(scan1, scan2)
        )
        assertNull(err3)
        assertEquals(lpg11Id, scan3!!.productId)
        assertEquals("Arab Gas", scan3.companyBrand)
        assertEquals(TransferStockType.FULL, scan3.stockType)
    }

    @Test
    fun scenario02_newSmartQrFormats_autoDetectCategorySizeBrandAndStockType() = runBlocking {
        val coord = repo.vehicleQrTransferCoordinator

        // 2A: New JSON v2 Smart QR
        val jsonQr = """{"v":2,"qr":"CAG2-OXY-901","productId":$oxygenId,"product":"Oxygen","size":"20 KG","category":"Industrial Gas","company":"C&A GAS","stockType":"FULL"}"""
        val (s1, e1) = coord.resolveQrForTransfer(jsonQr, fawadVehicle.id, fazalVehicle.id, VehicleTransferScanLeg.LINKED_FULL_SEND, emptyList())
        assertNull(e1)
        assertEquals("CAG2-OXY-901", s1!!.normalizedQrId)
        assertEquals("20 KG", s1.cylinderSize)
        assertEquals("C&A GAS", s1.companyBrand)
        assertEquals(TransferStockType.FULL, s1.stockType)
        assertFalse(s1.isLegacyFormat)

        // 2B: New cagas:// URI Smart QR with Emirates Gas brand
        val uriQr = "cagas://cyl?id=CAG2-LPG44-01&productId=$lpg44Id&size=44+KG&company=Emirates+Gas&type=EMPTY"
        val (s2, e2) = coord.resolveQrForTransfer(uriQr, fawadVehicle.id, fazalVehicle.id, VehicleTransferScanLeg.LINKED_FULL_SEND, listOf(s1))
        assertNull(e2)
        assertEquals(lpg44Id, s2!!.productId)
        assertEquals("Emirates Gas", s2.companyBrand)
        assertEquals("44 KG", s2.cylinderSize)
        assertEquals(TransferStockType.EMPTY, s2.stockType)

        // 2C: Semicolon key=value Smart QR
        val kvQr = "ID=CAG2-ARG-55;PROD=Argon;SIZE=50 L;BRAND=C&A GAS;TYPE=FULL"
        val (s3, e3) = coord.resolveQrForTransfer(kvQr, fawadVehicle.id, fazalVehicle.id, VehicleTransferScanLeg.LINKED_FULL_SEND, listOf(s1, s2))
        assertNull(e3)
        assertEquals(argonId, s3!!.productId)
        assertEquals("50 L", s3.cylinderSize)
        assertEquals(TransferStockType.FULL, s3.stockType)

        // 2D: Invalid QR code rejected cleanly
        val (bad, badErr) = coord.resolveQrForTransfer("TOTALLY-UNKNOWN-XYZ-9999", fawadVehicle.id, fazalVehicle.id, VehicleTransferScanLeg.LINKED_FULL_SEND, emptyList())
        assertNull(bad)
        assertNotNull(badErr)
        assertTrue(badErr!!.contains("Invalid", ignoreCase = true))
    }

    @Test
    fun scenario03_04_multipleProductBatchScanningAndFullEmptyExchange() = runBlocking {
        val coord = repo.vehicleQrTransferCoordinator
        val scans = mutableListOf<VehicleQrScannedCylinder>()

        val qrInputs = listOf(
            """{"v":2,"qr":"B-OXY-F1","productId":$oxygenId,"stockType":"FULL"}""",
            """{"v":2,"qr":"B-OXY-F2","productId":$oxygenId,"stockType":"FULL"}""",
            """{"v":2,"qr":"B-OXY-E1","productId":$oxygenId,"stockType":"EMPTY"}""",
            """{"v":2,"qr":"B-ARG-F1","productId":$argonId,"stockType":"FULL"}""",
            """{"v":2,"qr":"B-CO2-E1","productId":$co2Id,"stockType":"EMPTY"}""",
            """{"v":2,"qr":"B-LPG11-F1","productId":$lpg11Id,"company":"Arab Gas","stockType":"FULL"}""",
            """{"v":2,"qr":"B-LPG22-E1","productId":$lpg22Id,"company":"Emirates Gas","stockType":"EMPTY"}"""
        )

        qrInputs.forEach { raw ->
            val (resolved, err) = coord.resolveQrForTransfer(
                rawQrInput = raw,
                fromVehicleId = fawadVehicle.id,
                toVehicleId = fazalVehicle.id,
                activeLeg = VehicleTransferScanLeg.LINKED_FULL_SEND,
                existingScans = scans
            )
            assertNull("Unexpected error for $raw: $err", err)
            scans.add(resolved!!)
        }

        val lines = VehicleTransferBatchAggregator.aggregateScans(scans)
        assertEquals(5, lines.size)

        val result = coord.commitVehicleTransfer(
            businessDate = "2026-12-06",
            fromVehicleId = fawadVehicle.id,
            toVehicleId = fazalVehicle.id,
            lines = lines,
            actor = fawadStaff,
            entryMode = VehicleTransferEntryMode.QR_SCAN,
            scannedQrCount = scans.size
        )
        assertTrue(result is OperationResult.Success)

        // Verify Oxygen: Fawad -2 Full (50->48), +1 Empty (40->41); Fazal +2 Full (30->32), -1 Empty (35->34)
        assertEquals(48 to 41, vehicleBalance(fawadVehicle.id, oxygenId))
        assertEquals(32 to 34, vehicleBalance(fazalVehicle.id, oxygenId))
        // Verify LPG 11 KG: Fawad -1F (49/40), Fazal +1F (31/35)
        assertEquals(49 to 40, vehicleBalance(fawadVehicle.id, lpg11Id))
        assertEquals(31 to 35, vehicleBalance(fazalVehicle.id, lpg11Id))
        // Verify LPG 22 KG: Fawad +1E (50/41), Fazal -1E (30/34)
        assertEquals(50 to 41, vehicleBalance(fawadVehicle.id, lpg22Id))
        assertEquals(30 to 34, vehicleBalance(fazalVehicle.id, lpg22Id))
    }

    @Test
    fun scenario05_06_fawadToFazal_independentAsymmetricOxygenTransfer() = runBlocking {
        // Exact business scenario from prompt:
        // Fawad sends 20 Full Oxygen & receives 18 Empty Oxygen (Fawad: Full -20, Empty +18)
        // Fazal receives 18 Full Oxygen & sends 18 Empty Oxygen (Fazal: Full +18, Empty -18)
        val coord = repo.vehicleQrTransferCoordinator
        val scans = mutableListOf<VehicleQrScannedCylinder>()

        // 18 linked Full scans (count both Fawad -18F and Fazal +18F)
        repeat(18) { i ->
            val (s, err) = coord.resolveQrForTransfer(
                rawQrInput = """{"v":2,"qr":"FAW-OXY-F-${i + 1}","productId":$oxygenId,"size":"20 KG","stockType":"FULL"}""",
                fromVehicleId = fawadVehicle.id,
                toVehicleId = fazalVehicle.id,
                activeLeg = VehicleTransferScanLeg.LINKED_FULL_SEND,
                existingScans = scans
            )
            assertNull(err)
            scans.add(s!!)
        }
        // 2 independent FROM_FULL_SENT_ONLY scans (Fawad sent 20 Full total, Fazal received 18 Full)
        repeat(2) { i ->
            val (s, err) = coord.resolveQrForTransfer(
                rawQrInput = """{"v":2,"qr":"FAW-OXY-F-EXTRA-${i + 1}","productId":$oxygenId,"size":"20 KG","stockType":"FULL"}""",
                fromVehicleId = fawadVehicle.id,
                toVehicleId = fazalVehicle.id,
                activeLeg = VehicleTransferScanLeg.FROM_FULL_SENT_ONLY,
                existingScans = scans
            )
            assertNull(err)
            scans.add(s!!)
        }
        // 18 linked Empty return scans (Fawad +18E, Fazal -18E)
        repeat(18) { i ->
            val (s, err) = coord.resolveQrForTransfer(
                rawQrInput = """{"v":2,"qr":"FAZ-OXY-E-${i + 1}","productId":$oxygenId,"size":"20 KG","stockType":"EMPTY"}""",
                fromVehicleId = fawadVehicle.id,
                toVehicleId = fazalVehicle.id,
                activeLeg = VehicleTransferScanLeg.LINKED_EMPTY_RETURN,
                existingScans = scans
            )
            assertNull(err)
            scans.add(s!!)
        }

        val lines = VehicleTransferBatchAggregator.aggregateScans(scans)
        assertEquals(1, lines.size)
        val oxyLine = lines.first()
        assertEquals(20, oxyLine.fromFullSent)
        assertEquals(18, oxyLine.fromEmptyReceived)
        assertEquals(18, oxyLine.toFullReceived)
        assertEquals(18, oxyLine.toEmptySent)
        assertTrue(oxyLine.hasVariance)

        val result = coord.commitVehicleTransfer(
            businessDate = "2026-12-06",
            fromVehicleId = fawadVehicle.id,
            toVehicleId = fazalVehicle.id,
            lines = lines,
            actor = fawadStaff,
            entryMode = VehicleTransferEntryMode.QR_SCAN,
            scannedQrCount = scans.size
        )
        assertTrue(result is OperationResult.Success)

        // Fawad started 50F / 40E -> must now be 30F (-20) / 58E (+18)
        assertEquals(30 to 58, vehicleBalance(fawadVehicle.id, oxygenId))
        // Fazal started 30F / 35E -> must now be 48F (+18) / 17E (-18)
        assertEquals(48 to 17, vehicleBalance(fazalVehicle.id, oxygenId))

        // Verify linked transfer record saved with unique reference number & variance logged
        val savedTransfers = coord.getAllTransfersOnce()
        assertEquals(1, savedTransfers.size)
        val rec = savedTransfers.first()
        assertTrue(rec.referenceNumber.startsWith("VTF-"))
        assertEquals(20, rec.totalFromFullSent)
        assertEquals(18, rec.totalFromEmptyReceived)
        assertEquals(18, rec.totalToFullReceived)
        assertEquals(18, rec.totalToEmptySent)
        assertTrue(rec.hasVariance)
        assertEquals(VehicleTransferSyncStatus.PENDING, rec.parsedSyncStatus)
    }

    @Test
    fun scenario07_fazalToFawad_reverseDirectionAsymmetricTransfer() = runBlocking {
        val coord = repo.vehicleQrTransferCoordinator
        val line = VehicleTransferProductLine(
            productId = argonId,
            productName = "Argon",
            categoryName = "Industrial Gas",
            productCategory = ProductCategory.INDUSTRIAL_GAS,
            fromFullSent = 12,        // Fazal -12 Full (30 -> 18)
            fromEmptyReceived = 9,    // Fazal +9 Empty (35 -> 44)
            toFullReceived = 11,      // Fawad +11 Full (50 -> 61)
            toEmptySent = 10          // Fawad -10 Empty (40 -> 30)
        )

        val result = coord.commitVehicleTransfer(
            businessDate = "2026-12-06",
            fromVehicleId = fazalVehicle.id,
            toVehicleId = fawadVehicle.id,
            lines = listOf(line),
            actor = adminUser,
            entryMode = VehicleTransferEntryMode.MANUAL,
            scannedQrCount = 0
        )
        assertTrue(result is OperationResult.Success)

        assertEquals(18 to 44, vehicleBalance(fazalVehicle.id, argonId))
        assertEquals(61 to 30, vehicleBalance(fawadVehicle.id, argonId))
    }

    @Test
    fun scenario08_insufficientStockRejectedAtomically_adminOverrideAudited() = runBlocking {
        val coord = repo.vehicleQrTransferCoordinator
        val beforeFawad = vehicleBalance(fawadVehicle.id, oxygenId) // 50F / 40E
        val beforeFazal = vehicleBalance(fazalVehicle.id, oxygenId) // 30F / 35E

        // Try sending 60 Full from Fawad (only 50 available) without override -> MUST reject atomically
        val excessLine = VehicleTransferProductLine(
            productId = oxygenId,
            productName = "Oxygen",
            categoryName = "Industrial Gas",
            productCategory = ProductCategory.INDUSTRIAL_GAS,
            fromFullSent = 60,
            fromEmptyReceived = 10,
            toFullReceived = 60,
            toEmptySent = 10
        )
        val rejected = coord.commitVehicleTransfer(
            businessDate = "2026-12-06",
            fromVehicleId = fawadVehicle.id,
            toVehicleId = fazalVehicle.id,
            lines = listOf(excessLine),
            actor = adminUser,
            entryMode = VehicleTransferEntryMode.MANUAL,
            scannedQrCount = 0,
            allowAdminNegativeOverride = false
        )
        assertTrue(rejected is OperationResult.InsufficientStock)
        // Atomic rollback: zero stock change and zero transfer record
        assertEquals(beforeFawad, vehicleBalance(fawadVehicle.id, oxygenId))
        assertEquals(beforeFazal, vehicleBalance(fazalVehicle.id, oxygenId))
        assertEquals(0, coord.getAllTransfersOnce().size)

        // Admin override WITHOUT reason -> rejected
        val noReason = coord.commitVehicleTransfer(
            businessDate = "2026-12-06",
            fromVehicleId = fawadVehicle.id,
            toVehicleId = fazalVehicle.id,
            lines = listOf(excessLine),
            actor = adminUser,
            entryMode = VehicleTransferEntryMode.MANUAL,
            scannedQrCount = 0,
            allowAdminNegativeOverride = true,
            overrideReason = ""
        )
        assertTrue(noReason is OperationResult.ValidationError)

        // Admin override WITH mandatory audit reason -> succeeds & logs high-alert audit
        val overridden = coord.commitVehicleTransfer(
            businessDate = "2026-12-06",
            fromVehicleId = fawadVehicle.id,
            toVehicleId = fazalVehicle.id,
            lines = listOf(excessLine),
            actor = adminUser,
            entryMode = VehicleTransferEntryMode.MANUAL,
            scannedQrCount = 0,
            allowAdminNegativeOverride = true,
            overrideReason = "Verified urgent field stock adjustment by Admin"
        )
        assertTrue(overridden is OperationResult.Success)
        assertEquals(-10 to 50, vehicleBalance(fawadVehicle.id, oxygenId))
        val auditLogs = db.securityAuditLogDao().getRecentOnce()
        assertTrue(auditLogs.any { it.eventType == "ADMIN_NEGATIVE_STOCK_OVERRIDE" && it.isAlert })
    }

    @Test
    fun scenario09_duplicateQrBlockedInBatch_andAccidentalScanRemovalWorks() = runBlocking {
        val coord = repo.vehicleQrTransferCoordinator
        val qr = """{"v":2,"qr":"DUP-QR-777","productId":$oxygenId,"stockType":"FULL"}"""

        val (first, err1) = coord.resolveQrForTransfer(qr, fawadVehicle.id, fazalVehicle.id, VehicleTransferScanLeg.LINKED_FULL_SEND, emptyList())
        assertNull(err1)
        assertNotNull(first)

        // Second scan of same QR in same batch -> blocked
        val (dup, dupErr) = coord.resolveQrForTransfer(qr, fawadVehicle.id, fazalVehicle.id, VehicleTransferScanLeg.LINKED_FULL_SEND, listOf(first!!))
        assertNull(dup)
        assertNotNull(dupErr)
        assertTrue(dupErr!!.contains("Duplicate", ignoreCase = true))

        // Remove accidental scan -> batch becomes empty and QR can now be cleanly re-scanned if needed
        val afterRemove = VehicleTransferBatchAggregator.removeScan(listOf(first), first.scanKey)
        assertTrue(afterRemove.isEmpty())
        val (rescan, err3) = coord.resolveQrForTransfer(qr, fawadVehicle.id, fazalVehicle.id, VehicleTransferScanLeg.LINKED_FULL_SEND, afterRemove)
        assertNull(err3)
        assertNotNull(rescan)
    }

    @Test
    fun scenario10_duplicateTransactionSubmissionPreventedIdempotently() = runBlocking {
        val coord = repo.vehicleQrTransferCoordinator
        val line = VehicleTransferProductLine(
            productId = co2Id,
            productName = "CO2 20 KG",
            categoryName = "Industrial Gas",
            productCategory = ProductCategory.INDUSTRIAL_GAS,
            fromFullSent = 2,
            toFullReceived = 2,
            scannedQrCodes = listOf("CO2-IDEM-1", "CO2-IDEM-2")
        )

        val fixedKey = "VTFK-IDEM-TEST-001"
        val fixedRef = "VTF-20261206-IDEM01"

        val first = coord.commitVehicleTransfer(
            businessDate = "2026-12-06",
            fromVehicleId = fawadVehicle.id,
            toVehicleId = fazalVehicle.id,
            lines = listOf(line),
            actor = fawadStaff,
            entryMode = VehicleTransferEntryMode.QR_SCAN,
            scannedQrCount = 2,
            transferKey = fixedKey,
            referenceNumber = fixedRef
        )
        assertTrue(first is OperationResult.Success)
        val afterFirstFawad = vehicleBalance(fawadVehicle.id, co2Id)

        // Re-submit same transferKey -> blocked, stock unchanged
        val second = coord.commitVehicleTransfer(
            businessDate = "2026-12-06",
            fromVehicleId = fawadVehicle.id,
            toVehicleId = fazalVehicle.id,
            lines = listOf(line),
            actor = fawadStaff,
            entryMode = VehicleTransferEntryMode.QR_SCAN,
            scannedQrCount = 2,
            transferKey = fixedKey,
            referenceNumber = "VTF-20261206-IDEM02"
        )
        assertTrue(second is OperationResult.ValidationError)
        assertEquals(afterFirstFawad, vehicleBalance(fawadVehicle.id, co2Id))
        assertEquals(1, coord.getAllTransfersOnce().size)
    }

    @Test
    fun scenario11_offlineTransferQueueTransitionsPendingFailedSyncedNeverDiscarded() = runBlocking {
        val coord = repo.vehicleQrTransferCoordinator
        val line = VehicleTransferProductLine(
            productId = oxygenId,
            productName = "Oxygen",
            categoryName = "Industrial Gas",
            productCategory = ProductCategory.INDUSTRIAL_GAS,
            fromFullSent = 1,
            toFullReceived = 1,
            scannedQrCodes = listOf("OFFLINE-QR-1")
        )
        val key = "VTFK-OFFLINE-001"
        val save = coord.commitVehicleTransfer(
            businessDate = "2026-12-06",
            fromVehicleId = fawadVehicle.id,
            toVehicleId = fazalVehicle.id,
            lines = listOf(line),
            actor = fawadStaff,
            entryMode = VehicleTransferEntryMode.QR_SCAN,
            scannedQrCount = 1,
            transferKey = key
        )
        assertTrue(save is OperationResult.Success)

        // 1. Saved offline as PENDING
        val pending = coord.getPendingOrFailedTransfersOnce()
        assertEquals(1, pending.size)
        assertEquals(VehicleTransferSyncStatus.PENDING, pending.first().parsedSyncStatus)

        // 2. Network timeout marks FAILED but retains record in queue (never discarded)
        coord.markTransferSyncState(key, VehicleTransferSyncStatus.FAILED, "Network offline")
        val failed = coord.getPendingOrFailedTransfersOnce()
        assertEquals(1, failed.size)
        assertEquals(VehicleTransferSyncStatus.FAILED, failed.first().parsedSyncStatus)
        assertTrue(failed.first().syncError.contains("Network offline"))

        // 3. Reconnect sync marks SYNCED and removes from pending queue
        coord.markTransferSyncState(key, VehicleTransferSyncStatus.SYNCED, "", remoteId = key)
        assertTrue(coord.getPendingOrFailedTransfersOnce().isEmpty())
        assertEquals(VehicleTransferSyncStatus.SYNCED, coord.getAllTransfersOnce().first().parsedSyncStatus)
    }

    @Test
    fun scenario12_ownerViewOnly_strictReadOnlyUiAndBackendBlocked() = runBlocking {
        val coord = repo.vehicleQrTransferCoordinator
        val line = VehicleTransferProductLine(
            productId = oxygenId,
            productName = "Oxygen",
            categoryName = "Industrial Gas",
            productCategory = ProductCategory.INDUSTRIAL_GAS,
            fromFullSent = 1,
            toFullReceived = 1,
            scannedQrCodes = listOf("OWN-BLOCK-1")
        )

        // Backend blocks Owner write and logs security alert
        val res = coord.commitVehicleTransfer(
            businessDate = "2026-12-06",
            fromVehicleId = fawadVehicle.id,
            toVehicleId = fazalVehicle.id,
            lines = listOf(line),
            actor = ownerUser,
            entryMode = VehicleTransferEntryMode.QR_SCAN,
            scannedQrCount = 1
        )
        assertTrue(res is OperationResult.ValidationError)
        assertTrue((res as OperationResult.ValidationError).message.contains("view-only", ignoreCase = true))

        // Compose UI verifies Owner sees Read-Only Monitor with zero scanner/manual/save controls
        val products = db.productDao().getAllProductsOnce().filter { it.isActive }
        composeRule.setContent {
            ConcordGasTheme {
                VehicleStockTransferScreen(
                    role = UserRole.OWNER_VIEW,
                    canStaffScanQr = false,
                    defaultFromVehicleId = fawadVehicle.id,
                    vehicles = listOf(fawadVehicle, fazalVehicle),
                    products = products,
                    vehicleOverviews = listOf(
                        VehicleOverview(
                            vehicle = fawadVehicle,
                            totalOldFull = 50,
                            totalFullReceived = 0,
                            totalFull = 50,
                            totalCustomerSales = 0,
                            totalFullBalance = 50,
                            totalOldEmpty = 40,
                            totalCustomerEmptyReceived = 0,
                            totalEmptyReturnedToStore = 0,
                            totalEmptyBalance = 40
                        ),
                        VehicleOverview(
                            vehicle = fazalVehicle,
                            totalOldFull = 30,
                            totalFullReceived = 0,
                            totalFull = 30,
                            totalCustomerSales = 0,
                            totalFullBalance = 30,
                            totalOldEmpty = 35,
                            totalCustomerEmptyReceived = 0,
                            totalEmptyReturnedToStore = 0,
                            totalEmptyBalance = 35
                        )
                    ),
                    transfers = emptyList(),
                    onResolveQr = { _, _, _, _, _ -> null to null },
                    onCommitTransfer = { _, _, _, _, _, _, _, _ -> OperationResult.ValidationError("Blocked") },
                    onRecordAdminCorrection = { _, _, _, _, _, _ -> OperationResult.ValidationError("Blocked") },
                    onSyncPendingTransfers = { "Blocked" },
                    onBack = {}
                )
            }
        }
        composeRule.onNodeWithTag("vtf_owner_readonly_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("vtf_save_transfer_button").assertDoesNotExist()
        composeRule.onNodeWithTag("vtf_camera_scanner").assertDoesNotExist()
        composeRule.onNodeWithTag("vtf_tab_manual").assertDoesNotExist()
    }

    @Test
    fun scenario13_adminManualEntryAndAuditedCorrectionPreservesHistory() = runBlocking {
        val coord = repo.vehicleQrTransferCoordinator
        val origRef = "VTF-20261206-ORIG01"
        val origLine = VehicleTransferProductLine(
            productId = oxygenId,
            productName = "Oxygen",
            categoryName = "Industrial Gas",
            productCategory = ProductCategory.INDUSTRIAL_GAS,
            fromFullSent = 5,
            fromEmptyReceived = 5,
            toFullReceived = 5,
            toEmptySent = 5
        )
        val first = coord.commitVehicleTransfer(
            businessDate = "2026-12-06",
            fromVehicleId = fawadVehicle.id,
            toVehicleId = fazalVehicle.id,
            lines = listOf(origLine),
            actor = adminUser,
            entryMode = VehicleTransferEntryMode.MANUAL,
            scannedQrCount = 0,
            referenceNumber = origRef
        )
        assertTrue(first is OperationResult.Success)

        // Admin records audited correction linked to origRef
        val adjLine = origLine.copy(fromFullSent = 1, fromEmptyReceived = 0, toFullReceived = 1, toEmptySent = 0)
        val corr = coord.recordAdminTransferCorrection(
            businessDate = "2026-12-06",
            originalReferenceNumber = origRef,
            fromVehicleId = fawadVehicle.id,
            toVehicleId = fazalVehicle.id,
            adjustmentLines = listOf(adjLine),
            actor = adminUser,
            correctionReason = "1 additional Oxygen full cylinder confirmed on tally sheet"
        )
        assertTrue(corr is OperationResult.Success)

        // Both original and correction records exist (original never deleted)
        val all = coord.getAllTransfersOnce()
        assertEquals(2, all.size)
        assertTrue(all.any { it.referenceNumber == origRef })
        assertTrue(all.any { it.correctedFromRef == origRef })
        assertEquals(44 to 45, vehicleBalance(fawadVehicle.id, oxygenId))
        assertEquals(36 to 30, vehicleBalance(fazalVehicle.id, oxygenId))
    }

    @Test
    fun scenario14_staffQrOnly_enforcedInBackendAndUi() = runBlocking {
        val coord = repo.vehicleQrTransferCoordinator

        // 14A: Backend blocks Staff MANUAL mode
        val manualAttempt = coord.commitVehicleTransfer(
            businessDate = "2026-12-06",
            fromVehicleId = fawadVehicle.id,
            toVehicleId = fazalVehicle.id,
            lines = listOf(
                VehicleTransferProductLine(
                    productId = oxygenId,
                    productName = "Oxygen",
                    categoryName = "Industrial Gas",
                    productCategory = ProductCategory.INDUSTRIAL_GAS,
                    fromFullSent = 3,
                    toFullReceived = 3
                )
            ),
            actor = fawadStaff,
            entryMode = VehicleTransferEntryMode.MANUAL,
            scannedQrCount = 0
        )
        assertTrue(manualAttempt is OperationResult.ValidationError)

        // 14B: Backend blocks Staff submitting quantity exceeding scanned QR count (tamper protection)
        val tamperAttempt = coord.commitVehicleTransfer(
            businessDate = "2026-12-06",
            fromVehicleId = fawadVehicle.id,
            toVehicleId = fazalVehicle.id,
            lines = listOf(
                VehicleTransferProductLine(
                    productId = oxygenId,
                    productName = "Oxygen",
                    categoryName = "Industrial Gas",
                    productCategory = ProductCategory.INDUSTRIAL_GAS,
                    fromFullSent = 5,
                    toFullReceived = 5,
                    scannedQrCodes = listOf("ONLY-ONE-QR")
                )
            ),
            actor = fawadStaff,
            entryMode = VehicleTransferEntryMode.QR_SCAN,
            scannedQrCount = 1
        )
        assertTrue(tamperAttempt is OperationResult.ValidationError)

        // 14C: Backend blocks Staff negative-stock override & audited correction
        val overrideAttempt = coord.commitVehicleTransfer(
            businessDate = "2026-12-06",
            fromVehicleId = fawadVehicle.id,
            toVehicleId = fazalVehicle.id,
            lines = listOf(
                VehicleTransferProductLine(
                    productId = oxygenId,
                    productName = "Oxygen",
                    categoryName = "Industrial Gas",
                    productCategory = ProductCategory.INDUSTRIAL_GAS,
                    fromFullSent = 1,
                    toFullReceived = 1,
                    scannedQrCodes = listOf("QR-OVR-1")
                )
            ),
            actor = fawadStaff,
            entryMode = VehicleTransferEntryMode.QR_SCAN,
            scannedQrCount = 1,
            allowAdminNegativeOverride = true,
            overrideReason = "Staff override attempt"
        )
        assertTrue(overrideAttempt is OperationResult.ValidationError)

        // 14D: Compose UI verifies Staff sees QR Scan tab & SAVE TRANSFER, NEVER Admin Manual tab or override switch
        val products = db.productDao().getAllProductsOnce().filter { it.isActive }
        composeRule.setContent {
            ConcordGasTheme {
                VehicleStockTransferScreen(
                    role = UserRole.STAFF,
                    canStaffScanQr = true,
                    defaultFromVehicleId = fawadVehicle.id,
                    vehicles = listOf(fawadVehicle, fazalVehicle),
                    products = products,
                    vehicleOverviews = emptyList(),
                    transfers = emptyList(),
                    onResolveQr = { _, _, _, _, _ -> null to null },
                    onCommitTransfer = { _, _, _, _, _, _, _, _ -> OperationResult.Success("OK") },
                    onRecordAdminCorrection = { _, _, _, _, _, _ -> OperationResult.ValidationError("Blocked") },
                    onSyncPendingTransfers = { "OK" },
                    onBack = {}
                )
            }
        }
        composeRule.onNodeWithTag("vtf_tab_qr").assertIsDisplayed()
        composeRule.onNodeWithTag("vtf_save_transfer_button").assertIsDisplayed()
        composeRule.onNodeWithText("STAFF QR ONLY").assertIsDisplayed()
        composeRule.onNodeWithTag("vtf_tab_manual").assertDoesNotExist()
        composeRule.onNodeWithTag("vtf_admin_override_switch").assertDoesNotExist()
    }
}
