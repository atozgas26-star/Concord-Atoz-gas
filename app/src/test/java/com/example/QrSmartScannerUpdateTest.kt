package com.example

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.ConcordDatabase
import com.example.data.local.UserAccountEntity
import com.example.data.model.BatchScanStatus
import com.example.data.model.CentralQrDashboardFilter
import com.example.data.model.CylinderFillStatus
import com.example.data.model.CylinderLocationType
import com.example.data.model.OperationResult
import com.example.data.model.QrStickerPdfLayoutConfig
import com.example.data.model.QrStickerStatus
import com.example.data.model.SmartQrBatchWorkflow
import com.example.data.model.SmartQrReportKind
import com.example.data.model.StockCalculator
import com.example.data.model.UserRole
import com.example.data.repository.InventoryRepository
import com.example.data.repository.QrSmartWorkflowCoordinator
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Comprehensive verification suite for the C&A GAS Complete QR Smart Scanner,
 * Cylinder Tracking & Stock Management Update (Sections 1–22).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class QrSmartScannerUpdateTest {

    private lateinit var context: Context
    private lateinit var db: ConcordDatabase
    private lateinit var repository: InventoryRepository

    private val testDate = "2026-11-30"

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

    private suspend fun staffUser(nameContains: String? = null): UserAccountEntity {
        val staff = db.userDao().getAllUsersOnce().filter { it.role == UserRole.STAFF }
        return if (nameContains == null) staff.first()
        else staff.firstOrNull { it.displayName.contains(nameContains, ignoreCase = true) || it.username.contains(nameContains, ignoreCase = true) }
            ?: staff.first()
    }

    private suspend fun ensureJinuStaff(): UserAccountEntity {
        val existing = db.userDao().getAllUsersOnce().firstOrNull {
            it.role == UserRole.STAFF && (it.displayName.contains("JINU", ignoreCase = true) || it.username.contains("jinu", ignoreCase = true))
        }
        if (existing != null) return existing
        repository.addStaffAndVehicle("JINU", "Vehicle JINU Refill", "4545")
        return db.userDao().getAllUsersOnce().first { it.displayName.contains("JINU", ignoreCase = true) }
    }

    private suspend fun firstLpgProductId(): Long {
        val all = db.productDao().getAllProductsOnce().filter { it.isActive }
        return all.firstOrNull { it.name.contains("22", ignoreCase = true) || it.name.contains("LPG", ignoreCase = true) }?.id
            ?: all.first().id
    }

    private suspend fun secondProductId(excludeId: Long): Long {
        val all = db.productDao().getAllProductsOnce().filter { it.isActive && it.id != excludeId }
        return all.first().id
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
        assertTrue("Opening stock update failed: $res", res is OperationResult.Success)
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

    // 1. Non-destructive DB MIGRATION_14_15 test
    @Test
    fun migration14To15_preservesExistingCylindersAndCreatesAllSmartQrTables() {
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(null) // in-memory SQLite
                .callback(object : SupportSQLiteOpenHelper.Callback(14) {
                    override fun onCreate(sqliteDb: SupportSQLiteDatabase) {
                        sqliteDb.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS cylinder_qr_registry (
                                qrCodeId TEXT NOT NULL PRIMARY KEY,
                                companyName TEXT NOT NULL,
                                productId INTEGER NOT NULL,
                                productName TEXT NOT NULL,
                                cylinderSize TEXT NOT NULL,
                                gasCategory TEXT NOT NULL,
                                fillStatus TEXT NOT NULL,
                                locationType TEXT NOT NULL,
                                vehicleId INTEGER,
                                vehicleName TEXT NOT NULL,
                                customerName TEXT NOT NULL,
                                supplierName TEXT NOT NULL,
                                isPendingEmptyReturn INTEGER NOT NULL,
                                isActive INTEGER NOT NULL,
                                createdAtMs INTEGER NOT NULL,
                                updatedAtMs INTEGER NOT NULL,
                                lastOperationSummary TEXT NOT NULL
                            )
                            """.trimIndent()
                        )
                        sqliteDb.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS qr_serial_batches (
                                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                                batchCode TEXT NOT NULL,
                                startSerial INTEGER NOT NULL,
                                endSerial INTEGER NOT NULL,
                                startQrId TEXT NOT NULL,
                                endQrId TEXT NOT NULL,
                                quantity INTEGER NOT NULL,
                                stickerWidthMm REAL NOT NULL,
                                stickerHeightMm REAL NOT NULL,
                                pageSize TEXT NOT NULL,
                                colsPerPage INTEGER NOT NULL,
                                rowsPerPage INTEGER NOT NULL,
                                createdByAdminId INTEGER NOT NULL,
                                createdByAdminName TEXT NOT NULL,
                                isReprint INTEGER NOT NULL,
                                reprintQrId TEXT NOT NULL,
                                pdfFileName TEXT NOT NULL,
                                notes TEXT NOT NULL,
                                createdAtMs INTEGER NOT NULL
                            )
                            """.trimIndent()
                        )
                        sqliteDb.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS qr_sticker_inventory (
                                qrCodeId TEXT NOT NULL PRIMARY KEY,
                                serialNumber INTEGER NOT NULL,
                                batchId INTEGER NOT NULL,
                                status TEXT NOT NULL,
                                assignedProductId INTEGER,
                                assignedProductName TEXT NOT NULL,
                                assignedByStaffName TEXT NOT NULL,
                                reprintCount INTEGER NOT NULL,
                                createdAtMs INTEGER NOT NULL,
                                updatedAtMs INTEGER NOT NULL
                            )
                            """.trimIndent()
                        )
                        sqliteDb.execSQL(
                            """
                            INSERT INTO cylinder_qr_registry VALUES (
                                'CAG-0001', 'Arab Gas', 1, 'LPG 22 KG', '22 KG', 'COOKING_GAS',
                                'FULL', 'MAIN_STORE', NULL, '', '', '', 0, 1, 1000, 1000, 'Seed'
                            )
                            """.trimIndent()
                        )
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        val sqlite = helper.writableDatabase
        ConcordDatabase.MIGRATION_14_15.migrate(sqlite)

        // Existing cylinder preserved & backfilled with permanent cylinderIdentityId
        sqlite.query("SELECT qrCodeId, cylinderIdentityId, replacedByQrCodeId FROM cylinder_qr_registry WHERE qrCodeId = 'CAG-0001'").use { cur ->
            assertTrue(cur.moveToFirst())
            assertEquals("CAG-0001", cur.getString(0))
            assertEquals("CAG-0001", cur.getString(1))
            assertEquals("", cur.getString(2))
        }

        // All 5 new v15 tables exist
        val expectedTables = listOf(
            "qr_replacement_history",
            "jinu_refill_orders",
            "customer_empty_pending_records",
            "old_empty_collections",
            "qr_smart_audit_events"
        )
        expectedTables.forEach { tbl ->
            sqlite.query("SELECT name FROM sqlite_master WHERE type='table' AND name='$tbl'").use { cur ->
                assertTrue("Expected table $tbl after MIGRATION_14_15", cur.moveToFirst())
            }
        }
        helper.close()
    }

    // 2. Global Continuous Serials + Staff-Wise A4 Allocation + 2 Automatic Extra Spares
    @Test
    fun globalContinuousSerials_staffA4Allocation_includesTwoExtraSparesAndZeroDuplicates() = runTest {
        val admin = adminUser()
        val staff1 = staffUser()
        val allStaff = db.userDao().getAllUsersOnce().filter { it.role == UserRole.STAFF }
        val staff2 = allStaff.firstOrNull { it.id != staff1.id } ?: run {
            repository.addStaffAndVehicle("ARUN", "Vehicle Arun", "3344")
            db.userDao().getAllUsersOnce().first { it.displayName == "ARUN" }
        }

        val (res1, alloc1) = repository.qrSmartCoordinator.allocateStaffQrSheetWithSpares(
            admin = admin,
            targetStaffId = staff1.id,
            standardQuantity = 10,
            includeExtraSpares = 2,
            layout = QrStickerPdfLayoutConfig(),
            businessDate = testDate
        )
        assertTrue(res1 is OperationResult.Success)
        assertNotNull(alloc1)
        assertEquals(10, alloc1!!.standardQrIds.size)
        assertEquals(2, alloc1.spareQrIds.size)
        assertEquals(12, alloc1.allQrIds.size)

        // Second allocation to Staff 2 continues the SAME global continuous sequence without overlap
        val (res2, alloc2) = repository.qrSmartCoordinator.allocateStaffQrSheetWithSpares(
            admin = admin,
            targetStaffId = staff2.id,
            standardQuantity = 5,
            includeExtraSpares = 2,
            layout = QrStickerPdfLayoutConfig(),
            businessDate = testDate
        )
        assertTrue(res2 is OperationResult.Success)
        assertNotNull(alloc2)
        assertEquals(7, alloc2!!.allQrIds.size)
        assertTrue("No serial overlap between Staff allocations", alloc1.allQrIds.intersect(alloc2.allQrIds.toSet()).isEmpty())

        val summaries = repository.qrSmartCoordinator.computeStaffQrAllocationSummaries()
        val s1 = summaries.first { it.staffId == staff1.id }
        val s2 = summaries.first { it.staffId == staff2.id }
        assertEquals(12, s1.totalAllocated)
        assertEquals(10, s1.standardAllocated)
        assertEquals(2, s1.spareAllocated)
        assertEquals(2, s1.unusedSpareCount)
        assertEquals(7, s2.totalAllocated)
        assertEquals(2, s2.unusedSpareCount)
    }

    // 3. QR Validation (Full/Empty mismatch, Duplicate, Retired, Wrong location) — ZERO stock change
    @Test
    fun qrValidation_blocksFullInEmpty_emptyInFull_duplicate_wrongLocation_withZeroStockChange() = runTest {
        val admin = adminUser()
        val prodId = firstLpgProductId()
        val veh = db.vehicleDao().getAllVehiclesOnce().first()
        setStoreOpening(prodId, full = 10, empty = 10, admin = admin)

        val fullQr = "CAG-VAL-F1"
        val emptyQr = "CAG-VAL-E1"
        seedCylinder(fullQr, prodId, "Arab Gas", CylinderFillStatus.FULL, CylinderLocationType.MAIN_STORE, null, "", admin)
        seedCylinder(emptyQr, prodId, "Emirates Gas", CylinderFillStatus.EMPTY, CylinderLocationType.MAIN_STORE, null, "", admin)

        val txCountBefore = db.transactionDao().getAllTransactionsOnce().size

        // Empty scanned in Full Dispatch workflow -> REJECTED
        val emptyInFull = repository.qrSmartCoordinator.validateBatchScanItem(
            rawQrCodeId = emptyQr,
            workflow = SmartQrBatchWorkflow.STORE_DISPATCH_TO_VEHICLE,
            actor = admin,
            alreadyAcceptedQrIds = emptySet(),
            sourceVehicleId = veh.id,
            businessDate = testDate
        )
        assertEquals(BatchScanStatus.INVALID, emptyInFull.status)

        // Full scanned in JINU Empty-Out workflow -> REJECTED
        val fullInEmpty = repository.qrSmartCoordinator.validateBatchScanItem(
            rawQrCodeId = fullQr,
            workflow = SmartQrBatchWorkflow.JINU_REFILL_EMPTY_OUT,
            actor = admin,
            alreadyAcceptedQrIds = emptySet(),
            businessDate = testDate
        )
        assertEquals(BatchScanStatus.INVALID, fullInEmpty.status)

        // Duplicate scan in same batch -> DUPLICATE
        val dupScan = repository.qrSmartCoordinator.validateBatchScanItem(
            rawQrCodeId = fullQr,
            workflow = SmartQrBatchWorkflow.STORE_DISPATCH_TO_VEHICLE,
            actor = admin,
            alreadyAcceptedQrIds = setOf(fullQr),
            sourceVehicleId = veh.id,
            businessDate = testDate
        )
        assertEquals(BatchScanStatus.DUPLICATE, dupScan.status)

        // Wrong location (Main Store cylinder scanned in Vehicle Full Return to Store) -> INVALID
        val wrongLoc = repository.qrSmartCoordinator.validateBatchScanItem(
            rawQrCodeId = fullQr,
            workflow = SmartQrBatchWorkflow.VEHICLE_FULL_RETURN_TO_STORE,
            actor = admin,
            alreadyAcceptedQrIds = emptySet(),
            sourceVehicleId = veh.id,
            businessDate = testDate
        )
        assertEquals(BatchScanStatus.INVALID, wrongLoc.status)

        // Zero stock change on all rejections
        assertEquals(txCountBefore, db.transactionDao().getAllTransactionsOnce().size)
    }

    // 4. Universal Multi-Product Batch Save + Atomic Complete Rollback on Single Invalid Item
    @Test
    fun universalBatchQr_atomicSaveAndFullRollbackOnSingleBadItem() = runTest {
        val admin = adminUser()
        val prod1 = firstLpgProductId()
        val prod2 = secondProductId(prod1)
        val veh = db.vehicleDao().getAllVehiclesOnce().first()
        setStoreOpening(prod1, full = 10, empty = 10, admin = admin)
        setStoreOpening(prod2, full = 10, empty = 10, admin = admin)

        val qr1 = "CAG-BAT-01"
        val qr2 = "CAG-BAT-02"
        val qrBadEmpty = "CAG-BAT-BAD"
        seedCylinder(qr1, prod1, "Arab Gas", CylinderFillStatus.FULL, CylinderLocationType.MAIN_STORE, null, "", admin)
        seedCylinder(qr2, prod2, "Emirates Gas", CylinderFillStatus.FULL, CylinderLocationType.MAIN_STORE, null, "", admin)
        seedCylinder(qrBadEmpty, prod1, "Arab Gas", CylinderFillStatus.EMPTY, CylinderLocationType.MAIN_STORE, null, "", admin)

        // Batch containing 2 valid Full + 1 invalid Empty -> ENTIRE batch MUST roll back (zero partial updates!)
        val failRes = repository.qrSmartCoordinator.commitSmartQrBatch(
            workflow = SmartQrBatchWorkflow.STORE_DISPATCH_TO_VEHICLE,
            actor = admin,
            qrCodeIds = listOf(qr1, qr2, qrBadEmpty),
            businessDate = testDate,
            sourceVehicleId = veh.id
        )
        assertTrue(failRes is OperationResult.ValidationError)
        assertEquals(CylinderLocationType.MAIN_STORE, db.qrCylinderDao().getByQrCodeId(qr1)!!.locationType)
        assertEquals(CylinderLocationType.MAIN_STORE, db.qrCylinderDao().getByQrCodeId(qr2)!!.locationType)

        // Now commit valid multi-product batch with ONE SAVE ENTRY
        val okRes = repository.qrSmartCoordinator.commitSmartQrBatch(
            workflow = SmartQrBatchWorkflow.STORE_DISPATCH_TO_VEHICLE,
            actor = admin,
            qrCodeIds = listOf(qr1, qr2),
            businessDate = testDate,
            sourceVehicleId = veh.id
        )
        assertTrue(okRes is OperationResult.Success)
        assertEquals(CylinderLocationType.VEHICLE, db.qrCylinderDao().getByQrCodeId(qr1)!!.locationType)
        assertEquals(CylinderLocationType.VEHICLE, db.qrCylinderDao().getByQrCodeId(qr2)!!.locationType)

        val openings = db.openingStockDao().getAllOpeningsOnce()
        val txs = db.transactionDao().getAllTransactionsOnce()
        assertEquals(9, StockCalculator.currentStoreBalance(prod1, openings, txs).first)
        assertEquals(9, StockCalculator.currentStoreBalance(prod2, openings, txs).first)
        assertEquals(1, StockCalculator.currentVehicleBalance(veh.id, prod1, openings, txs).first)
        assertEquals(1, StockCalculator.currentVehicleBalance(veh.id, prod2, openings, txs).first)
    }

    // 5. Damaged QR Sticker Replacement — BOTH Full & Empty, Readable & Unreadable+Admin Verify, Zero Stock Change
    @Test
    fun damagedQrReplacement_bothFullAndEmpty_preservesIdentityAndHistory_zeroStockChange_retiresOldQr() = runTest {
        val admin = adminUser()
        val staff = staffUser()
        val prodId = firstLpgProductId()
        setStoreOpening(prodId, full = 8, empty = 6, admin = admin)

        // Allocate sheet with 2 extra spares to Staff
        val (_, alloc) = repository.qrSmartCoordinator.allocateStaffQrSheetWithSpares(
            admin = admin,
            targetStaffId = staff.id,
            standardQuantity = 4,
            includeExtraSpares = 2,
            businessDate = testDate
        )
        val spare1 = alloc!!.spareQrIds[0]
        val spare2 = alloc.spareQrIds[1]

        // Register 1 Full and 1 Empty cylinder
        val oldFullQr = "CAG-DMG-FULL"
        val oldEmptyQr = "CAG-DMG-EMPTY"
        seedCylinder(oldFullQr, prodId, "Arab Gas", CylinderFillStatus.FULL, CylinderLocationType.MAIN_STORE, null, "", admin)
        seedCylinder(oldEmptyQr, prodId, "Emirates Gas", CylinderFillStatus.EMPTY, CylinderLocationType.MAIN_STORE, null, "", admin)

        val activeCountBefore = db.qrCylinderDao().countActive()
        val txCountBefore = db.transactionDao().getAllTransactionsOnce().size

        // A. Readable damaged Full cylinder QR replaced immediately using Staff's spare1
        val fullRepRes = repository.qrSmartCoordinator.submitDamagedQrReplacement(
            actor = staff,
            rawOldQrCodeId = oldFullQr,
            rawNewSpareQrCodeId = spare1,
            oldQrReadable = true,
            reason = "Torn sticker on Full cylinder",
            businessDate = testDate
        )
        assertTrue(fullRepRes is OperationResult.Success)
        assertEquals("Active cylinder count must NOT increase", activeCountBefore, db.qrCylinderDao().countActive())
        assertEquals("Zero stock transactions created on replacement", txCountBefore, db.transactionDao().getAllTransactionsOnce().size)

        val retiredFull = db.qrCylinderDao().getByQrCodeId(oldFullQr)!!
        val activeFull = db.qrCylinderDao().getByQrCodeId(spare1)!!
        assertFalse(retiredFull.isActive)
        assertEquals(spare1, retiredFull.replacedByQrCodeId)
        assertTrue(activeFull.isActive)
        assertEquals(retiredFull.effectiveCylinderId, activeFull.effectiveCylinderId)
        assertEquals(CylinderFillStatus.FULL, activeFull.fillStatus)
        assertEquals("Arab Gas", activeFull.companyName)

        // Old retired QR MUST be permanently rejected on future scans
        val scanRetired = repository.qrSmartCoordinator.validateBatchScanItem(
            rawQrCodeId = oldFullQr,
            workflow = SmartQrBatchWorkflow.STORE_DISPATCH_TO_VEHICLE,
            actor = staff,
            alreadyAcceptedQrIds = emptySet(),
            businessDate = testDate
        )
        assertEquals(BatchScanStatus.INVALID, scanRetired.status)

        // B. Unreadable damaged Empty cylinder QR requires Admin Verification before swap!
        val unreadRes = repository.qrSmartCoordinator.submitDamagedQrReplacement(
            actor = staff,
            rawOldQrCodeId = oldEmptyQr,
            rawNewSpareQrCodeId = spare2,
            oldQrReadable = false,
            reason = "Completely burnt unreadable Empty sticker",
            businessDate = testDate
        )
        assertTrue(unreadRes is OperationResult.Success)
        // Before Admin approval, oldEmptyQr is still active and spare2 is NOT yet active
        assertTrue(db.qrCylinderDao().getByQrCodeId(oldEmptyQr)!!.isActive)
        val pendingReq = db.qrSmartDao().getAllReplacementsOnce().first { it.oldQrCodeId == oldEmptyQr }
        assertEquals("PENDING_ADMIN_VERIFICATION", pendingReq.status)

        // Admin approves unreadable replacement
        val approveRes = repository.qrSmartCoordinator.approvePendingQrReplacement(admin, pendingReq.id, testDate)
        assertTrue(approveRes is OperationResult.Success)
        assertFalse(db.qrCylinderDao().getByQrCodeId(oldEmptyQr)!!.isActive)
        val activeEmpty = db.qrCylinderDao().getByQrCodeId(spare2)!!
        assertTrue(activeEmpty.isActive)
        assertEquals(CylinderFillStatus.EMPTY, activeEmpty.fillStatus)
        assertEquals(activeCountBefore, db.qrCylinderDao().countActive())
        assertEquals(txCountBefore, db.transactionDao().getAllTransactionsOnce().size)

        // Drill-down on new QR preserves lineage of old QR
        val drill = repository.qrSmartDashboardReportBuilder.loadCylinderFullDrilldown(spare1)
        assertNotNull(drill)
        assertTrue(oldFullQr in drill!!.previousQrIds)
        assertTrue(drill.replacements.isNotEmpty())
    }

    // 6. Old Empty Collector + New Old Empty Cylinder Registration with Staff Spare QR
    @Test
    fun oldEmptyCollector_newSpareRegistration_createsNewCylinder_separateFromUsableStoreStockUntilAdminMoves() = runTest {
        val admin = adminUser()
        val staff = staffUser()
        val prodId = firstLpgProductId()
        setStoreOpening(prodId, full = 10, empty = 5, admin = admin)

        val (_, alloc) = repository.qrSmartCoordinator.allocateStaffQrSheetWithSpares(
            admin = admin,
            targetStaffId = staff.id,
            standardQuantity = 2,
            includeExtraSpares = 2,
            businessDate = testDate
        )
        val spareQr = alloc!!.spareQrIds.first()
        val activeBefore = db.qrCylinderDao().countActive()

        // Staff registers a NEW Old Empty Cylinder using unused Spare QR
        val regRes = repository.qrSmartCoordinator.registerNewOldEmptyWithSpareQr(
            actor = staff,
            rawSpareQrCodeId = spareQr,
            productId = prodId,
            brandCompany = "Arab Gas",
            cylinderSizeOverride = "22 KG",
            sourceCustomerName = "Al Noor Restaurant",
            sourcePhone = "0501112222",
            notes = "Collected old unlabeled empty",
            businessDate = testDate
        )
        assertTrue(regRes is OperationResult.Success)

        // Must create NEW cylinder identity (count + 1), NOT a replacement, in OLD_EMPTY_COLLECTION
        assertEquals(activeBefore + 1, db.qrCylinderDao().countActive())
        assertEquals(0, db.qrSmartDao().getAllReplacementsOnce().size)
        val newCyl = db.qrCylinderDao().getByQrCodeId(spareQr)!!
        assertEquals(CylinderFillStatus.EMPTY, newCyl.fillStatus)
        assertEquals(CylinderLocationType.OLD_EMPTY_COLLECTION, newCyl.locationType)

        // Usable Store Empty Stock MUST remain UNCHANGED (still 5!)
        val storeEmptyBeforeAdmin = StockCalculator.currentStoreBalance(
            prodId,
            db.openingStockDao().getAllOpeningsOnce(),
            db.transactionDao().getAllTransactionsOnce()
        ).second
        assertEquals(5, storeEmptyBeforeAdmin)

        // Staff cannot move it to usable Store Stock
        val rec = db.qrSmartDao().getAllOldEmptyCollectionsOnce().first { it.qrCodeId == spareQr }
        val staffMoveAttempt = repository.qrSmartCoordinator.processOldEmptyCollection(staff, rec.id, moveToUsableStoreStock = true, businessDate = testDate)
        assertTrue(staffMoveAttempt is OperationResult.ValidationError)

        // Admin explicitly moves it into Usable Store Stock -> Store Empty becomes 6 and location becomes MAIN_STORE
        val adminMove = repository.qrSmartCoordinator.processOldEmptyCollection(admin, rec.id, moveToUsableStoreStock = true, businessDate = testDate)
        assertTrue(adminMove is OperationResult.Success)
        val storeEmptyAfterAdmin = StockCalculator.currentStoreBalance(
            prodId,
            db.openingStockDao().getAllOpeningsOnce(),
            db.transactionDao().getAllTransactionsOnce()
        ).second
        assertEquals(6, storeEmptyAfterAdmin)
        assertEquals(CylinderLocationType.MAIN_STORE, db.qrCylinderDao().getByQrCodeId(spareQr)!!.locationType)
    }

    // 7. Dedicated JINU – REFILLING Workflow (Empty Out, Full Return, Duplicate/Unissued/Role Guards)
    @Test
    fun jinuRefilling_endToEndCycle_andStrictRoleDuplicateUnissuedGuards() = runTest {
        val admin = adminUser()
        val jinu = ensureJinuStaff()
        val otherStaff = db.userDao().getAllUsersOnce().first { it.role == UserRole.STAFF && it.id != jinu.id }
        val prodId = firstLpgProductId()
        setStoreOpening(prodId, full = 4, empty = 6, admin = admin)

        val empQr1 = "CAG-JINU-01"
        val empQrUnissued = "CAG-JINU-UNISSUED"
        seedCylinder(empQr1, prodId, "Arab Gas", CylinderFillStatus.EMPTY, CylinderLocationType.MAIN_STORE, null, "", admin)
        seedCylinder(empQrUnissued, prodId, "Arab Gas", CylinderFillStatus.EMPTY, CylinderLocationType.MAIN_STORE, null, "", admin)

        // Other unauthorized staff CANNOT execute JINU Refilling
        assertFalse(QrSmartWorkflowCoordinator.canExecuteJinuRefillingWrite(otherStaff))
        val unauthOut = repository.qrSmartCoordinator.commitSmartQrBatch(
            workflow = SmartQrBatchWorkflow.JINU_REFILL_EMPTY_OUT,
            actor = otherStaff,
            qrCodeIds = listOf(empQr1),
            businessDate = testDate,
            supplierName = "Emirates Refill Plant"
        )
        assertTrue(unauthOut is OperationResult.ValidationError)

        // JINU takes Empty cylinder out for Refill
        assertTrue(QrSmartWorkflowCoordinator.canExecuteJinuRefillingWrite(jinu))
        val outRes = repository.qrSmartCoordinator.commitSmartQrBatch(
            workflow = SmartQrBatchWorkflow.JINU_REFILL_EMPTY_OUT,
            actor = jinu,
            qrCodeIds = listOf(empQr1),
            businessDate = testDate,
            supplierName = "Emirates Refill Plant"
        )
        assertTrue(outRes is OperationResult.Success)
        assertEquals(CylinderLocationType.REFILL_PLANT, db.qrCylinderDao().getByQrCodeId(empQr1)!!.locationType)
        assertEquals(5, StockCalculator.currentStoreBalance(prodId, db.openingStockDao().getAllOpeningsOnce(), db.transactionDao().getAllTransactionsOnce()).second)

        // Attempting to return an UNISSUED cylinder as refilled Full MUST be blocked
        val unissuedReturn = repository.qrSmartCoordinator.commitSmartQrBatch(
            workflow = SmartQrBatchWorkflow.JINU_REFILL_FULL_RETURN,
            actor = jinu,
            qrCodeIds = listOf(empQrUnissued),
            businessDate = testDate
        )
        assertTrue(unissuedReturn is OperationResult.ValidationError)

        // JINU returns the refilled Full cylinder to Main Store
        val returnRes = repository.qrSmartCoordinator.commitSmartQrBatch(
            workflow = SmartQrBatchWorkflow.JINU_REFILL_FULL_RETURN,
            actor = jinu,
            qrCodeIds = listOf(empQr1),
            businessDate = testDate
        )
        assertTrue(returnRes is OperationResult.Success)
        val afterCyl = db.qrCylinderDao().getByQrCodeId(empQr1)!!
        assertEquals(CylinderFillStatus.FULL, afterCyl.fillStatus)
        assertEquals(CylinderLocationType.MAIN_STORE, afterCyl.locationType)
        assertEquals(5, StockCalculator.currentStoreBalance(prodId, db.openingStockDao().getAllOpeningsOnce(), db.transactionDao().getAllTransactionsOnce()).first)

        // Duplicate return of the SAME cylinder MUST be blocked
        val dupReturn = repository.qrSmartCoordinator.commitSmartQrBatch(
            workflow = SmartQrBatchWorkflow.JINU_REFILL_FULL_RETURN,
            actor = jinu,
            qrCodeIds = listOf(empQr1),
            businessDate = testDate
        )
        assertTrue(dupReturn is OperationResult.ValidationError)
    }

    // 8. Customer Cylinder Exchange (5 Full - 3 Empty = 2 Pending) + Partial & Full Empty Pending Return
    @Test
    fun customerExchange_autoTracksEmptyPending_supportsPartialAndCompleteSettlement_unreturnedExcludedFromStoreStock() = runTest {
        val admin = adminUser()
        val staff = staffUser()
        val prodId = firstLpgProductId()
        val veh = db.vehicleDao().getVehicleByStaffUserId(staff.id) ?: db.vehicleDao().getAllVehiclesOnce().first()
        setStoreOpening(prodId, full = 20, empty = 10, admin = admin)

        // Dispatch 5 Full cylinders to Staff's vehicle first
        val fullQrs = (1..5).map { "CAG-EXC-F$it" }
        fullQrs.forEach { qr ->
            seedCylinder(qr, prodId, "Arab Gas", CylinderFillStatus.FULL, CylinderLocationType.MAIN_STORE, null, "", admin)
        }
        val dispRes = repository.qrSmartCoordinator.commitSmartQrBatch(
            workflow = SmartQrBatchWorkflow.STORE_DISPATCH_TO_VEHICLE,
            actor = admin,
            qrCodeIds = fullQrs,
            businessDate = testDate,
            sourceVehicleId = veh.id
        )
        assertTrue(dispRes is OperationResult.Success)

        // Register 5 Empty cylinders currently with customer "Al Madina Kitchen"
        val emptyQrs = (1..5).map { "CAG-EXC-E$it" }
        emptyQrs.forEach { qr ->
            seedCylinder(qr, prodId, "Arab Gas", CylinderFillStatus.EMPTY, CylinderLocationType.CUSTOMER, null, "Al Madina Kitchen", admin)
        }

        // Customer Exchange: 5 Full Delivered, only 3 Empty Returned -> 2 Empty Pending automatically recorded
        val exchangeRes = repository.qrSmartCoordinator.commitSmartQrBatch(
            workflow = SmartQrBatchWorkflow.CUSTOMER_CYLINDER_EXCHANGE,
            actor = staff,
            qrCodeIds = fullQrs + emptyQrs.take(3),
            businessDate = testDate,
            sourceVehicleId = veh.id,
            customerName = "Al Madina Kitchen"
        )
        assertTrue(exchangeRes is OperationResult.Success)

        val pendingRec1 = db.qrSmartDao().getAllCustomerEmptyPendingOnce().first { it.customerName == "Al Madina Kitchen" }
        assertEquals(5, pendingRec1.fullDeliveredQty)
        assertEquals(3, pendingRec1.emptyReceivedQty)
        assertEquals(2, pendingRec1.emptyPendingQty)
        assertEquals("PARTIAL", pendingRec1.status)

        // Unreturned 2 empties MUST NOT be counted in Store Stock (Store Empty stays 10)
        assertEquals(10, StockCalculator.currentStoreBalance(prodId, db.openingStockDao().getAllOpeningsOnce(), db.transactionDao().getAllTransactionsOnce()).second)

        // Partial Pending Return: Customer returns 1 Empty -> Remaining Pending = 1 (PARTIAL)
        val partialRet = repository.qrSmartCoordinator.commitSmartQrBatch(
            workflow = SmartQrBatchWorkflow.CUSTOMER_EMPTY_PENDING_RETURN,
            actor = staff,
            qrCodeIds = listOf(emptyQrs[3]),
            businessDate = testDate,
            sourceVehicleId = veh.id,
            customerName = "Al Madina Kitchen"
        )
        assertTrue(partialRet is OperationResult.Success)
        val pendingRec2 = db.qrSmartDao().getAllCustomerEmptyPendingOnce().first { it.id == pendingRec1.id }
        assertEquals(1, pendingRec2.emptyPendingQty)
        assertEquals("PARTIAL", pendingRec2.status)

        // Final Pending Return: Customer returns last 1 Empty -> Pending = 0 (CLEARED)
        val finalRet = repository.qrSmartCoordinator.commitSmartQrBatch(
            workflow = SmartQrBatchWorkflow.CUSTOMER_EMPTY_PENDING_RETURN,
            actor = staff,
            qrCodeIds = listOf(emptyQrs[4]),
            businessDate = testDate,
            sourceVehicleId = veh.id,
            customerName = "Al Madina Kitchen"
        )
        assertTrue(finalRet is OperationResult.Success)
        val pendingRec3 = db.qrSmartDao().getAllCustomerEmptyPendingOnce().first { it.id == pendingRec1.id }
        assertEquals(0, pendingRec3.emptyPendingQty)
        assertEquals("CLEARED", pendingRec3.status)
    }

    // 9. SUPERVISOR View-Only Role (Admin creates account+PIN, PIN login works, Read-Only enforced everywhere)
    @Test
    fun supervisorViewOnlyRole_pinLoginWorks_canViewAllDashboardsAndReports_blockedFromAllWrites() = runTest {
        val admin = adminUser()
        val prodId = firstLpgProductId()

        // Admin creates Supervisor account with 4-digit PIN (no mobile/OTP)
        val createRes = repository.addSupervisorAccount(admin, "SUPERVISOR ALI", "7788")
        assertTrue(createRes is OperationResult.Success)

        val supervisor = db.userDao().getAllUsersOnce().first { it.role == UserRole.SUPERVISOR }
        assertTrue(supervisor.role.isReadOnlyRole)

        // Supervisor signs in with 4-digit PIN
        val authRes = repository.authenticate(supervisor.id, "7788", UserRole.SUPERVISOR)
        assertNotNull(authRes)
        assertEquals(UserRole.SUPERVISOR, authRes!!.user.role)

        // Supervisor CAN view JINU Refilling (read-only), Central QR Dashboard metrics & all 14 reports
        assertTrue(QrSmartWorkflowCoordinator.canAccessJinuRefilling(supervisor))
        assertFalse(QrSmartWorkflowCoordinator.canExecuteJinuRefillingWrite(supervisor))

        val metrics = repository.qrSmartDashboardReportBuilder.computeCentralDashboardMetrics()
        assertNotNull(metrics)

        // Supervisor is strictly BLOCKED from ALL write operations
        val (allocRes, _) = repository.qrSmartCoordinator.allocateStaffQrSheetWithSpares(supervisor, admin.id, 10)
        assertTrue(allocRes is OperationResult.ValidationError)

        val batchWriteRes = repository.qrSmartCoordinator.commitSmartQrBatch(
            workflow = SmartQrBatchWorkflow.STORE_FULL_INWARD,
            actor = supervisor,
            qrCodeIds = listOf("CAG-TEST"),
            businessDate = testDate
        )
        assertTrue(batchWriteRes is OperationResult.ValidationError)

        val repWriteRes = repository.qrSmartCoordinator.submitDamagedQrReplacement(
            actor = supervisor,
            rawOldQrCodeId = "CAG-1",
            rawNewSpareQrCodeId = "CAG-2",
            oldQrReadable = true,
            reason = "Test",
            businessDate = testDate
        )
        assertTrue(repWriteRes is OperationResult.ValidationError)

        val manualStockRes = repository.recordTransaction(
            businessDate = testDate,
            type = com.example.data.model.TransactionType.STORE_FULL_INWARD,
            productId = prodId,
            vehicleId = null,
            quantity = 1,
            actor = supervisor,
            notes = "Should be blocked"
        )
        assertTrue(manualStockRes is OperationResult.ValidationError)
    }

    // 10. All 18 Central Dashboard KPIs, Multi-Criteria Filter & All 14 PDF/Excel Reports
    @Test
    fun centralQrDashboard_metricsFilteringAndAll14ReportsBuildCleanly() = runTest {
        val admin = adminUser()
        val prodId = firstLpgProductId()
        seedCylinder("CAG-RPT-1", prodId, "Arab Gas", CylinderFillStatus.FULL, CylinderLocationType.MAIN_STORE, null, "", admin)
        seedCylinder("CAG-RPT-2", prodId, "Emirates Gas", CylinderFillStatus.EMPTY, CylinderLocationType.MAIN_STORE, null, "", admin)

        val metrics = repository.qrSmartDashboardReportBuilder.computeCentralDashboardMetrics()
        assertEquals(2, metrics.totalActiveCylinders)
        assertEquals(1, metrics.totalFullCylinders)
        assertEquals(1, metrics.totalEmptyCylinders)
        assertEquals(2, metrics.cylindersInStore)

        val all = db.qrCylinderDao().getAllOnce()
        val onlyEmirates = repository.qrSmartDashboardReportBuilder.filterCylinders(
            all,
            CentralQrDashboardFilter(brandFilter = "Emirates", fillStatusFilter = CylinderFillStatus.EMPTY)
        )
        assertEquals(1, onlyEmirates.size)
        assertEquals("CAG-RPT-2", onlyEmirates.first().qrCodeId)

        // Verify ALL 14 Section 20 Reports build cleanly without errors
        assertEquals(14, SmartQrReportKind.entries.size)
        SmartQrReportKind.entries.forEach { kind ->
            val table = repository.qrSmartDashboardReportBuilder.buildSmartQrReportTable(
                kind = kind,
                generatedBy = "Admin Test",
                businessDate = testDate
            )
            assertEquals(kind.title, table.reportTitle)
            assertTrue("Report ${kind.name} must define headers", table.headers.isNotEmpty())
        }
    }
}
