package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.ConcordDatabase
import com.example.data.local.CylinderQrEntity
import com.example.data.local.OpeningStockEntity
import com.example.data.local.ProductEntity
import com.example.data.local.UserAccountEntity
import com.example.data.local.VehicleEmptyReturnBatchEntity
import com.example.data.local.VehicleEmptyReturnItemDecision
import com.example.data.local.VehicleEmptyReturnItemEntity
import com.example.data.local.VehicleEmptyReturnJsonHelper
import com.example.data.local.VehicleEmptyReturnStatus
import com.example.data.local.VehicleEmptyReturnSyncStatus
import com.example.data.local.VehicleEntity
import com.example.data.model.CylinderFillStatus
import com.example.data.model.CylinderLocationType
import com.example.data.model.OperationResult
import com.example.data.model.ProductCategory
import com.example.data.model.StockCalculator
import com.example.data.model.TransactionType
import com.example.data.model.UserRole
import com.example.data.remote.CloudVehicleEmptyReturnBatch
import com.example.data.repository.VehicleEmptyReturnCoordinator
import com.example.ui.components.SimpleInventoryOverviewCard
import com.example.ui.components.VehicleEmptyReturnsPendingDashboardSection
import com.example.ui.screens.VehicleEmptyReturnScreen
import com.example.ui.theme.ConcordGasTheme
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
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
@Config(sdk = [33], qualifiers = "w411dp-h891dp")
class VehicleToStoreEmptyReturnQaTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var db: ConcordDatabase
    private lateinit var coordinator: VehicleEmptyReturnCoordinator

    private lateinit var adminUser: UserAccountEntity
    private lateinit var staffNadeem: UserAccountEntity
    private lateinit var staffFawad: UserAccountEntity
    private lateinit var ownerUser: UserAccountEntity
    private lateinit var supervisorUser: UserAccountEntity

    private lateinit var nadeemVehicle: VehicleEntity
    private lateinit var fawadVehicle: VehicleEntity

    private lateinit var oxygenProduct: ProductEntity
    private lateinit var arabGasProduct: ProductEntity

    private val today = "2026-12-06"

    @Before
    fun setUp(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        db = Room.inMemoryDatabaseBuilder(context, ConcordDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        db.ensureSeeded()
        coordinator = VehicleEmptyReturnCoordinator(db)

        val allUsers = db.userDao().getAllUsersOnce()
        adminUser = allUsers.first { it.role == UserRole.ADMIN }
        staffNadeem = allUsers.first { it.role == UserRole.STAFF && it.username.equals("nadeem", ignoreCase = true) }
        staffFawad = allUsers.firstOrNull { it.role == UserRole.STAFF && it.id != staffNadeem.id }
            ?: run {
                val id = db.userDao().insert(
                    UserAccountEntity(
                        username = "fawad_qa",
                        displayName = "Fawad",
                        role = UserRole.STAFF,
                        pin = "4321",
                        isActive = true
                    )
                )
                db.userDao().getUserById(id)!!
            }

        val ownerId = db.userDao().insert(
            UserAccountEntity(
                username = "owner_ver_qa",
                displayName = "Executive Owner",
                role = UserRole.OWNER_VIEW,
                pin = "9001",
                isActive = true
            )
        )
        ownerUser = db.userDao().getUserById(ownerId)!!

        val supId = db.userDao().insert(
            UserAccountEntity(
                username = "sup_ver_qa",
                displayName = "Floor Supervisor",
                role = UserRole.SUPERVISOR,
                pin = "9002",
                isActive = true
            )
        )
        supervisorUser = db.userDao().getUserById(supId)!!

        val vehicles = db.vehicleDao().getAllVehiclesOnce()
        nadeemVehicle = vehicles.first { it.staffUserId == staffNadeem.id }
        fawadVehicle = vehicles.firstOrNull { it.id != nadeemVehicle.id }
            ?: run {
                val vid = db.vehicleDao().insert(
                    VehicleEntity(
                        name = "FAWAD",
                        staffUserId = staffFawad.id,
                        isActive = true
                    )
                )
                db.vehicleDao().getVehicleById(vid)!!
            }

        val products = db.productDao().getAllProductsOnce()
        oxygenProduct = products.first { it.name.contains("Oxygen", ignoreCase = true) }
        arabGasProduct = products.firstOrNull { it.name.contains("Arab Gas", ignoreCase = true) }
            ?: products.first { it.category != ProductCategory.INDUSTRIAL_GAS }

        // Seed deterministic opening balances:
        // Store Oxygen: 100 Full, 30 Empty
        // Nadeem Vehicle Oxygen: 20 Full, 50 Empty
        // Store Arab Gas: 60 Full, 15 Empty
        // Nadeem Vehicle Arab Gas: 15 Full, 25 Empty
        db.openingStockDao().upsert(
            OpeningStockEntity(
                scope = "STORE",
                vehicleId = 0L,
                productId = oxygenProduct.id,
                openingFull = 100,
                openingEmpty = 30,
                updatedBy = adminUser.displayName
            )
        )
        db.openingStockDao().upsert(
            OpeningStockEntity(
                scope = "VEHICLE",
                vehicleId = nadeemVehicle.id,
                productId = oxygenProduct.id,
                openingFull = 20,
                openingEmpty = 50,
                updatedBy = adminUser.displayName
            )
        )
        db.openingStockDao().upsert(
            OpeningStockEntity(
                scope = "STORE",
                vehicleId = 0L,
                productId = arabGasProduct.id,
                openingFull = 60,
                openingEmpty = 15,
                updatedBy = adminUser.displayName
            )
        )
        db.openingStockDao().upsert(
            OpeningStockEntity(
                scope = "VEHICLE",
                vehicleId = nadeemVehicle.id,
                productId = arabGasProduct.id,
                openingFull = 15,
                openingEmpty = 25,
                updatedBy = adminUser.displayName
            )
        )

        // Seed physical QR cylinders on Nadeem's vehicle:
        // 3 EMPTY Oxygen, 1 FULL Oxygen, 1 EMPTY Arab Gas
        listOf(
            CylinderQrEntity(
                qrCodeId = "CA-OXY-E001",
                companyName = "C&A GAS",
                productId = oxygenProduct.id,
                productName = oxygenProduct.name,
                cylinderSize = "47L",
                gasCategory = ProductCategory.INDUSTRIAL_GAS,
                fillStatus = CylinderFillStatus.EMPTY,
                locationType = CylinderLocationType.VEHICLE,
                vehicleId = nadeemVehicle.id,
                vehicleName = nadeemVehicle.name
            ),
            CylinderQrEntity(
                qrCodeId = "CA-OXY-E002",
                companyName = "C&A GAS",
                productId = oxygenProduct.id,
                productName = oxygenProduct.name,
                cylinderSize = "47L",
                gasCategory = ProductCategory.INDUSTRIAL_GAS,
                fillStatus = CylinderFillStatus.EMPTY,
                locationType = CylinderLocationType.VEHICLE,
                vehicleId = nadeemVehicle.id,
                vehicleName = nadeemVehicle.name
            ),
            CylinderQrEntity(
                qrCodeId = "CA-OXY-E003",
                companyName = "C&A GAS",
                productId = oxygenProduct.id,
                productName = oxygenProduct.name,
                cylinderSize = "47L",
                gasCategory = ProductCategory.INDUSTRIAL_GAS,
                fillStatus = CylinderFillStatus.EMPTY,
                locationType = CylinderLocationType.VEHICLE,
                vehicleId = nadeemVehicle.id,
                vehicleName = nadeemVehicle.name
            ),
            CylinderQrEntity(
                qrCodeId = "CA-OXY-F999",
                companyName = "C&A GAS",
                productId = oxygenProduct.id,
                productName = oxygenProduct.name,
                cylinderSize = "47L",
                gasCategory = ProductCategory.INDUSTRIAL_GAS,
                fillStatus = CylinderFillStatus.FULL,
                locationType = CylinderLocationType.VEHICLE,
                vehicleId = nadeemVehicle.id,
                vehicleName = nadeemVehicle.name
            ),
            CylinderQrEntity(
                qrCodeId = "CA-AG-E010",
                companyName = "Arab Gas",
                productId = arabGasProduct.id,
                productName = arabGasProduct.name,
                cylinderSize = "22KG",
                gasCategory = arabGasProduct.category,
                fillStatus = CylinderFillStatus.EMPTY,
                locationType = CylinderLocationType.VEHICLE,
                vehicleId = nadeemVehicle.id,
                vehicleName = nadeemVehicle.name
            )
        ).forEach { db.qrCylinderDao().insert(it) }
    }

    @After
    fun tearDown() {
        db.close()
    }

    private suspend fun getStoreEmptyBalance(productId: Long): Int =
        StockCalculator.currentStoreBalance(
            productId = productId,
            openings = db.openingStockDao().getAllOpeningsOnce(),
            transactions = db.transactionDao().getAllTransactionsOnce()
        ).second

    private suspend fun getVehicleEmptyBalance(vehicleId: Long, productId: Long): Int =
        StockCalculator.currentVehicleBalance(
            vehicleId = vehicleId,
            productId = productId,
            openings = db.openingStockDao().getAllOpeningsOnce(),
            transactions = db.transactionDao().getAllTransactionsOnce()
        ).second

    @Test
    fun t1_staffScansOnlyEmptyCylinders_fullAndDuplicatesStrictlyBlocked() = runBlocking {
        // 1. Scan valid EMPTY Oxygen cylinder
        val (draft1, err1) = coordinator.resolveEmptyCylinderQrForReturn(
            rawQrInput = "CA-OXY-E001",
            vehicleId = nadeemVehicle.id,
            existingScans = emptyList(),
            actor = staffNadeem
        )
        assertNull(err1)
        assertNotNull(draft1)
        assertEquals(oxygenProduct.id, draft1!!.productId)
        assertEquals("C&A GAS", draft1.brandName)
        assertEquals(50, draft1.vehicleEmptyAvailable)

        // 2. Duplicate QR in same active scan list is blocked
        val (dupDraft, dupErr) = coordinator.resolveEmptyCylinderQrForReturn(
            rawQrInput = "CA-OXY-E001",
            vehicleId = nadeemVehicle.id,
            existingScans = listOf(draft1),
            actor = staffNadeem
        )
        assertNull(dupDraft)
        assertTrue(dupErr!!.contains("Duplicate", ignoreCase = true))

        // 3. FULL cylinder QR is strictly rejected AND logged in SecurityAuditLog
        val (fullDraft, fullErr) = coordinator.resolveEmptyCylinderQrForReturn(
            rawQrInput = "CA-OXY-F999",
            vehicleId = nadeemVehicle.id,
            existingScans = listOf(draft1),
            actor = staffNadeem
        )
        assertNull(fullDraft)
        assertTrue(fullErr!!.contains("FULL", ignoreCase = true))
        val auditLogs = db.securityAuditLogDao().getRecentOnce()
        assertTrue(auditLogs.any { it.eventType == "VEHICLE_EMPTY_RETURN_FULL_BLOCKED" })

        // 4. Scan EMPTY Arab Gas LPG cylinder (brand preserved)
        val (draft2, err2) = coordinator.resolveEmptyCylinderQrForReturn(
            rawQrInput = "CA-AG-E010",
            vehicleId = nadeemVehicle.id,
            existingScans = listOf(draft1),
            actor = staffNadeem
        )
        assertNull(err2)
        assertNotNull(draft2)
        assertEquals("Arab Gas", draft2!!.brandName)
        assertEquals(25, draft2.vehicleEmptyAvailable)
    }

    @Test
    fun t2_twoPhaseStockCalculation_staffSubmitAndAdminAcceptAllConfirmStoreReceive() = runBlocking {
        val d1 = coordinator.resolveEmptyCylinderQrForReturn("CA-OXY-E001", nadeemVehicle.id, emptyList(), staffNadeem).first!!
        val d2 = coordinator.resolveEmptyCylinderQrForReturn("CA-OXY-E002", nadeemVehicle.id, listOf(d1), staffNadeem).first!!
        val d3 = coordinator.resolveEmptyCylinderQrForReturn("CA-OXY-E003", nadeemVehicle.id, listOf(d1, d2), staffNadeem).first!!

        val returnKey = "VERK-TEST-ACCEPT-ALL"
        val submitResult = coordinator.submitVehicleEmptyReturn(
            actor = staffNadeem,
            vehicleId = nadeemVehicle.id,
            assignedVehicleIdForStaff = nadeemVehicle.id,
            scannedItems = listOf(d1, d2, d3),
            businessDate = today,
            notes = "Afternoon route empties",
            returnKey = returnKey
        )
        assertTrue(submitResult is OperationResult.Success)

        // Phase 1 Check: Vehicle Empty drops 50 -> 47 immediately; Store Empty stays 30 (awaiting Admin confirm)
        assertEquals(47, getVehicleEmptyBalance(nadeemVehicle.id, oxygenProduct.id))
        assertEquals(30, getStoreEmptyBalance(oxygenProduct.id))

        // Already-pending QR cannot be re-scanned in another batch
        val (reScan, reErr) = coordinator.resolveEmptyCylinderQrForReturn("CA-OXY-E001", nadeemVehicle.id, emptyList(), staffNadeem)
        assertNull(reScan)
        assertTrue(reErr!!.contains("Pending", ignoreCase = true))

        // Admin QR verifies one cylinder inside Return Details
        val (verifiedOk, verifiedMsg) = coordinator.verifyReturnedCylinderByAdminQrScan(
            actor = adminUser,
            returnKey = returnKey,
            rawQrInput = "CA-OXY-E001"
        )
        assertTrue(verifiedOk)
        assertTrue(verifiedMsg.contains("Verified", ignoreCase = true))

        val items = coordinator.getItemsForBatchOnce(returnKey)
        assertEquals(3, items.size)
        assertTrue(items.first { it.qrCodeId == "CA-OXY-E001" }.verifiedByAdminQrScan)

        // Phase 2: Admin Confirms Store Receive (Accept All)
        val confirmResult = coordinator.confirmStoreReceive(
            actor = adminUser,
            returnKey = returnKey,
            acceptedItemIds = items.map { it.id }.toSet(),
            businessDate = today
        )
        assertTrue(confirmResult is OperationResult.Success)

        // Phase 2 Check: Store Empty increases 30 -> 33; Vehicle Empty stays 47 (no double deduction!)
        assertEquals(33, getStoreEmptyBalance(oxygenProduct.id))
        assertEquals(47, getVehicleEmptyBalance(nadeemVehicle.id, oxygenProduct.id))

        // Physical QR cylinder moved to MAIN_STORE
        val qr1 = db.qrCylinderDao().getByQrCodeId("CA-OXY-E001")!!
        assertEquals(CylinderLocationType.MAIN_STORE, qr1.locationType)
        assertEquals(CylinderFillStatus.EMPTY, qr1.fillStatus)

        // Batch header records Admin Receiver ID and CONFIRMED status
        val confirmedBatch = coordinator.getBatchByKeyOnce(returnKey)!!
        assertEquals(VehicleEmptyReturnStatus.CONFIRMED, confirmedBatch.parsedStatus)
        assertEquals(adminUser.id, confirmedBatch.adminReceiverId)
        assertEquals(3, confirmedBatch.acceptedQty)
        assertEquals(0, confirmedBatch.pendingQty)

        // Duplicate confirmation of already-confirmed items is prevented
        val dupConfirm = coordinator.confirmStoreReceive(
            actor = adminUser,
            returnKey = returnKey,
            acceptedItemIds = items.map { it.id }.toSet(),
            businessDate = today
        )
        assertTrue(dupConfirm is OperationResult.ValidationError)
    }

    @Test
    fun t3_adminPartialAccept_rejectIncorrectRestoresVehicle_rejectDamagedLogsDamage_historyPreserved() = runBlocking {
        val d1 = coordinator.resolveEmptyCylinderQrForReturn("CA-OXY-E001", nadeemVehicle.id, emptyList(), staffNadeem).first!!
        val d2 = coordinator.resolveEmptyCylinderQrForReturn("CA-OXY-E002", nadeemVehicle.id, listOf(d1), staffNadeem).first!!
        val d3 = coordinator.resolveEmptyCylinderQrForReturn("CA-OXY-E003", nadeemVehicle.id, listOf(d1, d2), staffNadeem).first!!

        val returnKey = "VERK-TEST-MIXED-DECISION"
        assertTrue(
            coordinator.submitVehicleEmptyReturn(
                actor = staffNadeem,
                vehicleId = nadeemVehicle.id,
                assignedVehicleIdForStaff = nadeemVehicle.id,
                scannedItems = listOf(d1, d2, d3),
                businessDate = today,
                returnKey = returnKey
            ) is OperationResult.Success
        )

        val items = coordinator.getItemsForBatchOnce(returnKey)
        val itemAccept = items[0]
        val itemIncorrect = items[1]
        val itemDamaged = items[2]

        // Accept 1, Reject 1 Incorrect (restores Vehicle Empty), Reject 1 Damaged (logs VEHICLE_DAMAGED_ADD)
        val confirm = coordinator.confirmStoreReceive(
            actor = adminUser,
            returnKey = returnKey,
            acceptedItemIds = setOf(itemAccept.id),
            rejectedIncorrectItemIds = setOf(itemIncorrect.id),
            rejectedDamagedItemIds = setOf(itemDamaged.id),
            rejectionReason = "Wrong cylinder & cracked valve",
            businessDate = today
        )
        assertTrue(confirm is OperationResult.Success)

        // Store Empty: 30 + 1 accepted = 31
        assertEquals(31, getStoreEmptyBalance(oxygenProduct.id))
        // Vehicle Empty: 50 - 3 dispatched + 1 incorrect restored = 48
        assertEquals(48, getVehicleEmptyBalance(nadeemVehicle.id, oxygenProduct.id))

        // Historical transactions preserved (never deleted)
        val allTxs = db.transactionDao().getAllTransactionsOnce()
        assertTrue(allTxs.any { it.type == TransactionType.VEHICLE_EMPTY_RETURN_DISPATCH && it.quantity == 3 })
        assertTrue(allTxs.any { it.type == TransactionType.STORE_EMPTY_INWARD && it.quantity == 1 })
        assertTrue(allTxs.any { it.type == TransactionType.VEHICLE_ADJUST_EMPTY_IN && it.quantity == 1 })
        assertTrue(allTxs.any { it.type == TransactionType.VEHICLE_DAMAGED_ADD && it.quantity == 1 })

        val damagedQr = db.qrCylinderDao().getByQrCodeId(itemDamaged.qrCodeId)!!
        assertEquals(CylinderFillStatus.DAMAGED, damagedQr.fillStatus)

        val updatedItems = coordinator.getItemsForBatchOnce(returnKey)
        assertEquals(VehicleEmptyReturnItemDecision.ACCEPTED, updatedItems.first { it.id == itemAccept.id }.parsedDecision)
        assertEquals(VehicleEmptyReturnItemDecision.REJECTED_INCORRECT, updatedItems.first { it.id == itemIncorrect.id }.parsedDecision)
        assertEquals(VehicleEmptyReturnItemDecision.REJECTED_DAMAGED, updatedItems.first { it.id == itemDamaged.id }.parsedDecision)
    }

    @Test
    fun t4_strictRolePermissions_ownerSupervisorViewOnly_staffCannotConfirmOrManual_adminManualAllowed() = runBlocking {
        val d1 = coordinator.resolveEmptyCylinderQrForReturn("CA-OXY-E001", nadeemVehicle.id, emptyList(), staffNadeem).first!!

        // Owner & Supervisor cannot scan or submit
        assertNull(coordinator.resolveEmptyCylinderQrForReturn("CA-OXY-E001", nadeemVehicle.id, emptyList(), ownerUser).first)
        assertNull(coordinator.resolveEmptyCylinderQrForReturn("CA-OXY-E001", nadeemVehicle.id, emptyList(), supervisorUser).first)
        assertTrue(
            coordinator.submitVehicleEmptyReturn(ownerUser, nadeemVehicle.id, null, listOf(d1), today) is OperationResult.ValidationError
        )
        assertTrue(
            coordinator.submitVehicleEmptyReturn(supervisorUser, nadeemVehicle.id, null, listOf(d1), today) is OperationResult.ValidationError
        )

        // Staff cannot submit for another vehicle
        assertTrue(
            coordinator.submitVehicleEmptyReturn(
                actor = staffNadeem,
                vehicleId = fawadVehicle.id,
                assignedVehicleIdForStaff = nadeemVehicle.id,
                scannedItems = listOf(d1),
                businessDate = today
            ) is OperationResult.ValidationError
        )

        // Staff cannot perform Admin manual entry
        assertTrue(
            coordinator.submitAdminManualEmptyReturn(
                actor = staffNadeem,
                vehicleId = nadeemVehicle.id,
                productId = oxygenProduct.id,
                brandName = "C&A GAS",
                quantity = 2,
                businessDate = today
            ) is OperationResult.ValidationError
        )

        // Staff submits valid QR return, then Staff & Owner are blocked from confirming Store Receive
        val key = "VERK-TEST-RBAC"
        assertTrue(
            coordinator.submitVehicleEmptyReturn(
                actor = staffNadeem,
                vehicleId = nadeemVehicle.id,
                assignedVehicleIdForStaff = nadeemVehicle.id,
                scannedItems = listOf(d1),
                businessDate = today,
                returnKey = key
            ) is OperationResult.Success
        )
        val itemIds = coordinator.getItemsForBatchOnce(key).map { it.id }.toSet()
        assertTrue(coordinator.confirmStoreReceive(staffNadeem, key, itemIds, businessDate = today) is OperationResult.ValidationError)
        assertTrue(coordinator.confirmStoreReceive(ownerUser, key, itemIds, businessDate = today) is OperationResult.ValidationError)
        assertTrue(coordinator.confirmStoreReceive(supervisorUser, key, itemIds, businessDate = today) is OperationResult.ValidationError)

        // Admin manual empty return succeeds
        val adminManual = coordinator.submitAdminManualEmptyReturn(
            actor = adminUser,
            vehicleId = nadeemVehicle.id,
            productId = arabGasProduct.id,
            brandName = "Arab Gas",
            quantity = 2,
            businessDate = today,
            notes = "Damaged QR sticker fallback"
        )
        assertTrue(adminManual is OperationResult.Success)
        assertEquals(23, getVehicleEmptyBalance(nadeemVehicle.id, arabGasProduct.id))
    }

    @Test
    fun t5_reportsSyncLifecycleAndCloudDtoMapping() = runBlocking {
        val d1 = coordinator.resolveEmptyCylinderQrForReturn("CA-OXY-E001", nadeemVehicle.id, emptyList(), staffNadeem).first!!
        val d2 = coordinator.resolveEmptyCylinderQrForReturn("CA-AG-E010", nadeemVehicle.id, listOf(d1), staffNadeem).first!!
        val key = "VERK-TEST-REPORTS"
        assertTrue(
            coordinator.submitVehicleEmptyReturn(
                actor = staffNadeem,
                vehicleId = nadeemVehicle.id,
                assignedVehicleIdForStaff = nadeemVehicle.id,
                scannedItems = listOf(d1, d2),
                businessDate = today,
                returnKey = key
            ) is OperationResult.Success
        )

        val batches = coordinator.getAllBatchesOnce()
        val staffReports = VehicleEmptyReturnCoordinator.buildStaffReports(batches)
        val vehicleReports = VehicleEmptyReturnCoordinator.buildVehicleReports(batches)
        assertEquals(1, staffReports.size)
        assertEquals(2, staffReports.first().totalSubmittedQty)
        assertEquals(2, staffReports.first().totalPendingQty)
        assertEquals(1, vehicleReports.size)
        assertEquals(nadeemVehicle.name, vehicleReports.first().vehicleName)

        // Sync lifecycle & Cloud DTO mapping
        coordinator.markBatchSyncState(key, VehicleEmptyReturnSyncStatus.FAILED, "Offline test")
        assertEquals(VehicleEmptyReturnSyncStatus.FAILED, coordinator.getBatchByKeyOnce(key)!!.parsedSyncStatus)
        coordinator.markBatchSyncState(key, VehicleEmptyReturnSyncStatus.SYNCED, "", key)
        val syncedBatch = coordinator.getBatchByKeyOnce(key)!!
        assertEquals(VehicleEmptyReturnSyncStatus.SYNCED, syncedBatch.parsedSyncStatus)

        val items = coordinator.getItemsForBatchOnce(key)
        val itemsJson = VehicleEmptyReturnJsonHelper.encodeItemsJson(items)
        val createMap = CloudVehicleEmptyReturnBatch.toCreateMap(syncedBatch, itemsJson, listOf("u1"), "u1")
        assertEquals(key, createMap["returnKey"])
        assertEquals("PENDING", createMap["status"])
        assertEquals(2, createMap["totalScannedQty"])

        val cloudDto = CloudVehicleEmptyReturnBatch(
            id = key,
            returnKey = key,
            referenceNumber = syncedBatch.referenceNumber,
            businessDate = today,
            submittedAtMs = syncedBatch.submittedAtMs,
            vehicleId = syncedBatch.vehicleId,
            vehicleName = syncedBatch.vehicleName,
            staffId = syncedBatch.staffId,
            staffName = syncedBatch.staffName,
            staffRole = syncedBatch.staffRole,
            entryMode = syncedBatch.entryMode,
            totalScannedQty = 2,
            acceptedQty = 2,
            rejectedQty = 0,
            pendingQty = 0,
            productSummary = syncedBatch.productSummary,
            brandSummary = syncedBatch.brandSummary,
            itemsJson = itemsJson,
            status = "CONFIRMED",
            adminReceiverId = adminUser.id,
            adminReceiverName = adminUser.displayName,
            confirmedAtMs = System.currentTimeMillis()
        )
        assertEquals(VehicleEmptyReturnStatus.CONFIRMED, cloudDto.toEntity().parsedStatus)
        assertEquals(2, cloudDto.decodeItems().size)
    }

    @Test
    fun t6_uiSimpleInventoryCardsAndRoleAwareVehicleEmptyReturnScreens() {
        val sampleBatch = VehicleEmptyReturnBatchEntity(
            id = 1L,
            returnKey = "VERK-UI-001",
            referenceNumber = "VER-20261206-UI001",
            businessDate = today,
            vehicleId = nadeemVehicle.id,
            vehicleName = nadeemVehicle.name,
            staffId = staffNadeem.id,
            staffName = staffNadeem.displayName,
            staffRole = "STAFF",
            entryMode = "QR_SCAN",
            totalScannedQty = 3,
            acceptedQty = 0,
            rejectedQty = 0,
            pendingQty = 3,
            productSummary = "Oxygen x3",
            brandSummary = "C&A GAS",
            status = VehicleEmptyReturnStatus.PENDING.name
        )
        val sampleItem = VehicleEmptyReturnItemEntity(
            id = 10L,
            returnKey = sampleBatch.returnKey,
            qrCodeId = "CA-OXY-E001",
            productId = oxygenProduct.id,
            productName = oxygenProduct.name,
            categoryName = "Industrial Gas",
            brandName = "C&A GAS",
            cylinderSize = "47L"
        )

        // 1. Simple Inventory Overview + Pending Vehicle Empty Returns dashboard cards
        composeRule.setContent {
            ConcordGasTheme {
                androidx.compose.foundation.layout.Column {
                    SimpleInventoryOverviewCard(
                        totalFullStock = 195,
                        totalEmptyStock = 120,
                        storeFullStock = 160,
                        storeEmptyStock = 45,
                        vehicleFullStock = 35,
                        vehicleEmptyStock = 75,
                        lowStockCount = 2,
                        onOpenStoreStock = {},
                        onOpenVehicleStock = {},
                        onOpenLowStock = {}
                    )
                    VehicleEmptyReturnsPendingDashboardSection(
                        batches = listOf(sampleBatch),
                        selectedDate = today,
                        vehicleEmptyStockTotal = 75,
                        storeEmptyStockTotal = 45,
                        isReadOnly = false,
                        onOpenVehicleEmptyReturns = {}
                    )
                }
            }
        }
        composeRule.onNodeWithTag("simple_inventory_overview_card").assertIsDisplayed()
        composeRule.onNodeWithTag("simple_low_stock_alert_chip").assertIsDisplayed()
        composeRule.onNodeWithTag("dashboard_vehicle_empty_returns_pending_card").assertIsDisplayed()
        composeRule.onNodeWithTag("dashboard_open_vehicle_empty_returns_btn").assertIsDisplayed()
        composeRule.onNodeWithText("Vehicle Empty Returns – Pending").assertIsDisplayed()
    }

    @Test
    fun t7_uiOwnerViewIsStrictlyReadOnlyAndHasZeroWriteButtons() {
        val sampleBatch = VehicleEmptyReturnBatchEntity(
            id = 2L,
            returnKey = "VERK-UI-RO",
            referenceNumber = "VER-20261206-RO01",
            businessDate = today,
            vehicleId = nadeemVehicle.id,
            vehicleName = nadeemVehicle.name,
            staffId = staffNadeem.id,
            staffName = staffNadeem.displayName,
            staffRole = "STAFF",
            entryMode = "QR_SCAN",
            totalScannedQty = 2,
            acceptedQty = 0,
            rejectedQty = 0,
            pendingQty = 2,
            productSummary = "Oxygen x2",
            brandSummary = "C&A GAS",
            status = VehicleEmptyReturnStatus.PENDING.name
        )

        composeRule.setContent {
            ConcordGasTheme {
                VehicleEmptyReturnScreen(
                    viewerRole = UserRole.OWNER_VIEW,
                    currentUserId = ownerUser.id,
                    selectedDate = today,
                    assignedVehicle = null,
                    vehicles = listOf(nadeemVehicle),
                    products = listOf(oxygenProduct, arabGasProduct),
                    batches = listOf(sampleBatch),
                    allItems = emptyList(),
                    vehicleEmptyStockTotal = 75,
                    storeEmptyStockTotal = 45,
                    onResolveQrForReturn = { _, _, _ -> null to "Blocked" },
                    onSubmitReturn = { _, _, _ -> OperationResult.ValidationError("Read-only") },
                    onSubmitAdminManualReturn = { _, _, _, _, _ -> OperationResult.ValidationError("Read-only") },
                    onVerifyItemByAdminQr = { _, _ -> false to "Read-only" },
                    onConfirmStoreReceive = { _, _, _, _, _ -> OperationResult.ValidationError("Read-only") },
                    onBack = {}
                )
            }
        }

        composeRule.onNodeWithTag("ver_readonly_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("ver_kpi_vehicle_empty").assertIsDisplayed()
        composeRule.onNodeWithTag("ver_kpi_pending").assertIsDisplayed()
        composeRule.onNodeWithTag("ver_kpi_store_empty").assertIsDisplayed()
        composeRule.onNodeWithTag("ver_kpi_today_returns").assertIsDisplayed()
        composeRule.onNodeWithTag("ver_admin_manual_button").assertDoesNotExist()
        composeRule.onNodeWithTag("ver_staff_submit_button").assertDoesNotExist()
        composeRule.onNodeWithTag("ver_admin_accept_all_confirm").assertDoesNotExist()
    }
}
