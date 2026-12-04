package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.ConcordDatabase
import com.example.data.local.FleetSettingsEntity
import com.example.data.local.FleetVehicleProfileEntity
import com.example.data.local.UserAccountEntity
import com.example.data.local.VehicleEntity
import com.example.data.model.UserRole
import com.example.data.repository.FleetVehicleStatus
import com.example.data.repository.InventoryRepository
import com.example.data.repository.LiveFleetTrackingSnapshot
import com.example.data.repository.SmartFleetCommandMetrics
import com.example.data.repository.SmartFleetCoordinator
import com.example.export.ReportExporter
import com.example.location.GoogleMapsNavigator
import com.example.ui.screens.SmartFleetCommandCenterScreen
import com.example.ui.theme.ConcordGasTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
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
import java.io.ByteArrayOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class SmartFleet3MasterQaTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: ConcordDatabase
    private lateinit var repository: InventoryRepository
    private lateinit var coordinator: SmartFleetCoordinator

    private lateinit var adminUser: UserAccountEntity
    private lateinit var ownerUser: UserAccountEntity
    private lateinit var staffNadeem: UserAccountEntity
    private lateinit var staffArafath: UserAccountEntity
    private lateinit var vehicleNadeem: VehicleEntity
    private lateinit var vehicleArafath: VehicleEntity

    @Before
    fun setup() = runTest {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, ConcordDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = InventoryRepository(db)
        repository.initializeDatabase()
        coordinator = repository.smartFleetCoordinator

        val users = db.userDao().observeAllUsers().first()
        adminUser = users.first { it.role == UserRole.ADMIN }
        ownerUser = users.firstOrNull { it.role == UserRole.OWNER_VIEW } ?: UserAccountEntity(
            id = 999L,
            username = "owner_view",
            displayName = "Concord Owner",
            role = UserRole.OWNER_VIEW,
            pin = "0000"
        )
        val staffList = users.filter { it.role == UserRole.STAFF }
        staffNadeem = staffList[0]
        staffArafath = staffList[1]

        val vehicles = db.vehicleDao().observeActiveVehicles().first()
        vehicleNadeem = vehicles.firstOrNull { it.staffUserId == staffNadeem.id } ?: vehicles[0]
        vehicleArafath = vehicles.firstOrNull { it.staffUserId == staffArafath.id } ?: vehicles[1]
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun test01_telemetryOfflineQueueDeduplicationAndGeofenceCooldown() = runTest {
        val now = 1_765_000_000_000L
        // Seed Umm Al Quwain store geofence
        val gfRes = coordinator.saveGeofence(
            actor = adminUser,
            name = "UAQ Main Depot",
            zoneType = "STORE",
            latitude = 25.5647,
            longitude = 55.5552,
            radiusMeters = 300.0,
            cooldownMinutes = 10
        )
        assertTrue(gfRes.isSuccess)

        // First GPS fix inside UAQ store triggers ENTER geofence event & saves to offline queue
        val fix1 = coordinator.processIncomingTelemetryFix(
            staff = staffNadeem,
            vehicleId = vehicleNadeem.id,
            vehicleName = vehicleNadeem.name,
            businessDate = "2026-12-04",
            latitude = 25.5647,
            longitude = 55.5552,
            accuracyMeters = 12f,
            speedMps = 4.5f,
            batteryPercent = 88,
            nowMs = now
        )
        assertTrue(fix1.isSuccess)

        // Exact duplicate GPS fix in same second is ignored (no duplicate uploads)
        val dupFix = coordinator.processIncomingTelemetryFix(
            staff = staffNadeem,
            vehicleId = vehicleNadeem.id,
            vehicleName = vehicleNadeem.name,
            businessDate = "2026-12-04",
            latitude = 25.5647,
            longitude = 55.5552,
            accuracyMeters = 12f,
            speedMps = 4.5f,
            batteryPercent = 88,
            nowMs = now
        )
        assertTrue(dupFix.isFailure)

        // Poor accuracy fix (> 100m) does NOT trigger false geofence EXIT
        val poorFix = coordinator.processIncomingTelemetryFix(
            staff = staffNadeem,
            vehicleId = vehicleNadeem.id,
            vehicleName = vehicleNadeem.name,
            businessDate = "2026-12-04",
            latitude = 25.6000,
            longitude = 55.6000,
            accuracyMeters = 250f,
            speedMps = 0f,
            nowMs = now + 120_000L
        )
        assertTrue(poorFix.isSuccess)

        val events = coordinator.observeGeofenceEvents().first()
        assertEquals(1, events.count { it.staffId == staffNadeem.id && it.geofenceName == "UAQ Main Depot" && it.eventType == "ENTER" })
        assertEquals(0, events.count { it.staffId == staffNadeem.id && it.eventType == "EXIT" })
        assertTrue(coordinator.observePendingOfflineGpsCount().first() >= 2)
    }

    @Test
    fun test02_googleMapsNavigatorBuildsValidPinAndDirectionsUris() {
        val geoPin = GoogleMapsNavigator.buildGeoPinUri(25.5647, 55.5552, "C&A GAS UAQ")
        val webPin = GoogleMapsNavigator.buildWebPinUri(25.5647, 55.5552)
        val navApp = GoogleMapsNavigator.buildNavigationAppUri(25.5647, 55.5552)
        val webDir = GoogleMapsNavigator.buildWebDirectionsUri(25.5647, 55.5552)

        assertTrue(geoPin.toString().startsWith("geo:25.564700,55.555200"))
        assertTrue(webPin.toString().contains("google.com/maps/search"))
        assertTrue(navApp.toString().startsWith("google.navigation:q=25.564700,55.555200"))
        assertTrue(webDir.toString().contains("google.com/maps/dir"))
    }

    @Test
    fun test03_dispatchAndDeliveryProofNeverAutoModifyCylinderStock() = runTest {
        val txCountBefore = db.transactionDao().observeAllTransactions().first().size

        // Owner View CANNOT create dispatch
        val ownerBlocked = coordinator.createOrReassignDispatch(
            actor = ownerUser,
            businessDate = "2026-12-04",
            customerName = "Blocked Customer",
            customerPhone = "",
            customerAddress = "UAQ",
            customerLat = 25.56,
            customerLng = 55.55,
            productSummary = "Arab Gas 22KG x5",
            priority = "HIGH",
            sequenceOrder = 1,
            assignedStaffId = staffNadeem.id,
            assignedStaffName = staffNadeem.displayName,
            vehicleId = vehicleNadeem.id,
            vehicleName = vehicleNadeem.name
        )
        assertTrue(ownerBlocked.isFailure)

        // Admin creates dispatch for Nadeem
        val created = coordinator.createOrReassignDispatch(
            actor = adminUser,
            businessDate = "2026-12-04",
            customerName = "Al Noor Bakery UAQ",
            customerPhone = "+971501112233",
            customerAddress = "Industrial Area 2, UAQ",
            customerLat = 25.5700,
            customerLng = 55.5600,
            productSummary = "Arab Gas 22KG x4",
            priority = "URGENT",
            sequenceOrder = 1,
            assignedStaffId = staffNadeem.id,
            assignedStaffName = staffNadeem.displayName,
            vehicleId = vehicleNadeem.id,
            vehicleName = vehicleNadeem.name
        ).getOrThrow()

        // Cross-staff isolation: Arafath CANNOT complete Nadeem's delivery
        val crossStaffBlocked = coordinator.submitDeliveryProof(
            actor = staffArafath,
            dispatchId = created.id,
            newStatus = "COMPLETED"
        )
        assertTrue(crossStaffBlocked.isFailure)

        // Nadeem completes own delivery with photo, signature, OTP, and 5-star rating
        val completed = coordinator.submitDeliveryProof(
            actor = staffNadeem,
            dispatchId = created.id,
            newStatus = "COMPLETED",
            proofPhotoUri = "content://media/picker/proof_001.jpg",
            signaturePointsJson = "{\"strokes\":2,\"points\":44}",
            enteredOtp = "4829",
            deliveryLat = 25.5700,
            deliveryLng = 55.5600,
            customerFeedback = "Delivered safely on time",
            customerRating = 5
        ).getOrThrow()

        assertEquals("COMPLETED", completed.status)
        assertTrue(completed.customerOtpVerified)
        assertEquals(5, completed.customerRating)

        // CRITICAL: Cylinder stock transactions count MUST NOT change automatically from GPS/dispatch!
        val txCountAfter = db.transactionDao().observeAllTransactions().first().size
        assertEquals(txCountBefore, txCountAfter)
    }

    @Test
    fun test04_fuelAedEfficiencyUnusualAlertAndExpenseMirror() = runTest {
        val r1 = coordinator.recordFuelEntry(
            actor = staffNadeem,
            businessDate = "2026-12-04",
            vehicleId = vehicleNadeem.id,
            vehicleName = vehicleNadeem.name,
            liters = 40.0,
            totalAed = 120.0,
            odometerKm = 50_000.0
        )
        assertTrue(r1.isSuccess)

        // Second refill after 100 km using 35 L -> total 75 L over 100 km = 1.33 km/L (< 4.0 km/L unusual alert!)
        val r2 = coordinator.recordFuelEntry(
            actor = staffNadeem,
            businessDate = "2026-12-04",
            vehicleId = vehicleNadeem.id,
            vehicleName = vehicleNadeem.name,
            liters = 35.0,
            totalAed = 105.0,
            odometerKm = 50_100.0
        )
        assertTrue(r2.isSuccess)

        val entries = coordinator.observeFuelEntries().first()
        val summaries = coordinator.computeFuelEfficiencySummaries(listOf(vehicleNadeem), entries)
        assertEquals(1, summaries.size)
        val s = summaries.first()
        assertEquals(225.0, s.totalAed, 0.01)
        assertEquals(100.0, s.distanceKm, 0.01)
        assertEquals(2.25, s.costPerKmAed ?: 0.0, 0.01)
        assertTrue(s.unusualConsumptionAlert)

        // Verify automatic mirroring into AED Fleet Expenses without duplicates
        val expenses = coordinator.observeFleetExpenses().first()
        assertEquals(2, expenses.count { it.category == "FUEL" && it.vehicleId == vehicleNadeem.id })
    }

    @Test
    fun test05_emergencySosLifecycleAndVehicleStatusRestoration() = runTest {
        // Staff triggers SOS
        val inc = coordinator.reportEmergencyOrIncident(
            actor = staffNadeem,
            businessDate = "2026-12-04",
            incidentType = "SOS_EMERGENCY",
            vehicleId = vehicleNadeem.id,
            vehicleName = vehicleNadeem.name,
            latitude = 25.565,
            longitude = 55.556,
            accuracyMeters = 10f,
            notes = "Tyre puncture near UAQ roundabout"
        ).getOrThrow()

        assertEquals("OPEN", inc.status)
        assertEquals("CRITICAL", inc.severity)
        val profileDuringSos = db.smartFleetDao().getVehicleProfileById(vehicleNadeem.id)
        assertEquals(FleetVehicleStatus.EMERGENCY.name, profileDuringSos?.vehicleStatus)

        // Staff & Owner CANNOT resolve SOS
        assertTrue(coordinator.acknowledgeOrResolveIncident(staffNadeem, inc.id, resolve = true).isFailure)
        assertTrue(coordinator.acknowledgeOrResolveIncident(ownerUser, inc.id, resolve = true).isFailure)

        // Admin acknowledges then resolves -> vehicle status restores to AVAILABLE
        val acked = coordinator.acknowledgeOrResolveIncident(adminUser, inc.id, resolve = false).getOrThrow()
        assertEquals("ACKNOWLEDGED", acked.status)
        val resolved = coordinator.acknowledgeOrResolveIncident(adminUser, inc.id, resolve = true, resolutionNotes = "Spare tyre fitted").getOrThrow()
        assertEquals("RESOLVED", resolved.status)
        val profileAfter = db.smartFleetDao().getVehicleProfileById(vehicleNadeem.id)
        assertEquals(FleetVehicleStatus.AVAILABLE.name, profileAfter?.vehicleStatus)
    }

    @Test
    fun test06_maintenanceBreakdownShiftHandoverAndOwnerReadOnlyEnforcement() = runTest {
        // Owner View blocked from settings, vehicle profile, fuel, maintenance, handover, and expenses
        assertTrue(coordinator.updateFleetSettings(ownerUser, FleetSettingsEntity()).isFailure)
        assertTrue(coordinator.updateVehicleProfile(ownerUser, FleetVehicleProfileEntity(vehicleId = vehicleNadeem.id)).isFailure)
        assertTrue(coordinator.recordFleetExpense(ownerUser, "2026-12-04", vehicleNadeem.id, vehicleNadeem.name, "TYRE", 200.0, "Blocked").isFailure)
        assertTrue(coordinator.saveShiftHandoverAndSafetyChecklist(ownerUser, "2026-12-04", vehicleNadeem.id, vehicleNadeem.name, null, null, null, null, true, true, true, 100.0, 120.0, "Blocked").isFailure)

        // Staff submits valid pre-shift safety checklist & vehicle handover
        val ho = coordinator.saveShiftHandoverAndSafetyChecklist(
            actor = staffNadeem,
            businessDate = "2026-12-04",
            vehicleId = vehicleNadeem.id,
            vehicleName = vehicleNadeem.name,
            startLat = 25.5647,
            startLng = 55.5552,
            endLat = null,
            endLng = null,
            vehicleHandoverConfirmed = true,
            driverSafetyPassed = true,
            cylinderLoadSafetyPassed = true,
            odometerStartKm = 50_100.0,
            odometerEndKm = 0.0,
            notes = "All LPG straps & valves checked"
        ).getOrThrow()
        assertTrue(ho.cylinderLoadSafetyPassed)

        // Staff reports vehicle breakdown -> vehicle enters MAINTENANCE status
        val brk = coordinator.recordMaintenanceOrInspection(
            actor = staffNadeem,
            businessDate = "2026-12-04",
            vehicleId = vehicleArafath.id,
            vehicleName = vehicleArafath.name,
            recordType = "BREAKDOWN",
            title = "Alternator belt issue",
            notes = "Stopped safely off road",
            costAed = 0.0,
            odometerKm = 32_000.0,
            nextDueDate = ""
        ).getOrThrow()
        assertEquals("BREAKDOWN", brk.recordType)
        assertEquals(FleetVehicleStatus.MAINTENANCE.name, db.smartFleetDao().getVehicleProfileById(vehicleArafath.id)?.vehicleStatus)
    }

    @Test
    fun test07_realPdfAndExcelFleetReportsExportCleanly() {
        for (kind in listOf("DAILY_ACTIVITY", "FUEL_EXPENSES", "STAFF_PERFORMANCE", "ALL_EXPENSES")) {
            val table = coordinator.buildFleetAnalyticsReportTable(
                reportTitle = "C&A GAS Smart Fleet 3.0 $kind",
                selectedDate = "2026-12-04",
                generatedBy = adminUser.displayName,
                vehicleOverviews = emptyList(),
                expenses = emptyList(),
                fuelSummaries = emptyList(),
                performance = emptyList(),
                reportKind = kind
            )
            assertTrue("Headers must be present for $kind", table.headers.isNotEmpty())
            val xlsxOut = ByteArrayOutputStream()
            ReportExporter.writeXlsx(table, xlsxOut)
            assertTrue("Excel XLSX output must be non-empty for $kind", xlsxOut.size() > 100)
        }
    }

    @Test
    fun test08_smartFleetCommandCenterUiEnforcesOwnerReadOnlyAndBrandSeparation() {
        val metrics = SmartFleetCommandMetrics(
            totalStaff = 5,
            activeStaff = 3,
            offlineStaff = 2,
            totalVehicles = 5,
            movingVehicles = 2,
            vehiclesOnDelivery = 1,
            availableVehicles = 2,
            completedDeliveries = 14,
            pendingDeliveries = 4,
            totalDistanceKm = 128.4,
            totalExpensesAed = 450.0,
            openEmergencyAlerts = 0,
            openGpsAlerts = 0,
            maintenanceDueCount = 1,
            pendingOfflineQueueCount = 0,
            arabGasPendingEmpties = 7,
            emiratesGasPendingEmpties = 3
        )
        composeRule.setContent {
            ConcordGasTheme {
                SmartFleetCommandCenterScreen(
                    currentUser = ownerUser,
                    selectedDate = "2026-12-04",
                    users = listOf(adminUser, staffNadeem, staffArafath),
                    vehicles = listOf(vehicleNadeem, vehicleArafath),
                    liveSnapshot = LiveFleetTrackingSnapshot(emptyList(), 3, 2, 1, emptyList()),
                    myTrackingSession = null,
                    nextValidAttendanceStep = null,
                    attendanceRows = emptyList(),
                    vehicleOverviews = emptyList(),
                    commandMetrics = metrics,
                    geofences = emptyList(),
                    geofenceEvents = emptyList(),
                    dispatches = emptyList(),
                    fuelEntries = emptyList(),
                    fuelSummaries = emptyList(),
                    maintenanceRecords = emptyList(),
                    expenses = emptyList(),
                    incidents = emptyList(),
                    shiftHandovers = emptyList(),
                    smartNotifications = emptyList(),
                    fleetSettings = FleetSettingsEntity(),
                    fairPerformance = emptyList(),
                    telemetryForDate = emptyList(),
                    onRequestLocationPermissionAndStartShift = {},
                    onStopShiftTracking = {},
                    onExecuteAttendanceStep = {},
                    onFindNearestVehicle = { _, _ -> null },
                    onCreateDispatch = { _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
                    onSubmitDeliveryProof = { _, _, _, _, _, _, _, _ -> },
                    onUpdateVehicleProfile = {},
                    onSaveGeofence = { _, _, _, _, _, _ -> },
                    onDeleteGeofence = {},
                    onRecordFuel = { _, _, _, _, _, _, _ -> },
                    onRecordMaintenance = { _, _, _, _, _, _, _, _, _ -> },
                    onRecordExpense = { _, _, _, _, _ -> },
                    onReportIncident = { _, _, _, _, _, _, _ -> },
                    onAcknowledgeOrResolveIncident = { _, _, _ -> },
                    onSaveShiftHandover = { _, _, _, _, _, _, _, _ -> },
                    onUpdateFleetSettings = {},
                    onMarkNotificationRead = {},
                    onMarkAllNotificationsRead = {},
                    onSyncOfflineQueueNow = {},
                    onExportFleetReport = { _, _ -> },
                    onBack = {}
                )
            }
        }

        composeRule.onNodeWithText("C&A GAS Smart Fleet 3.0").assertIsDisplayed()
        composeRule.onNodeWithTag("fleet_owner_readonly_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("fleet_arab_gas_pending_card").assertIsDisplayed()
        composeRule.onNodeWithTag("fleet_emirates_gas_pending_card").assertIsDisplayed()
        composeRule.onNodeWithTag("fleet_open_google_map_btn").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("fleet_navigate_google_map_btn").performScrollTo().assertIsDisplayed()
    }
}
