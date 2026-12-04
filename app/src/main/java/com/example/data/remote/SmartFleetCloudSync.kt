package com.example.data.remote

import com.example.data.local.ConcordDatabase
import com.example.data.local.FleetDispatchAssignmentEntity
import com.example.data.local.FleetExpenseEntity
import com.example.data.local.FleetGeofenceEventEntity
import com.example.data.local.FleetIncidentEntity
import com.example.data.local.FleetMaintenanceEntity
import com.example.data.local.FleetSettingsEntity
import com.example.data.local.FleetShiftHandoverEntity
import com.example.data.local.OfflineGpsSyncQueueEntity
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

/**
 * Cloud synchronization bridge for C&A GAS Smart Fleet & Staff Management 3.0.
 * Uses the existing named Firestore database instance (`R.string.firestore_database_id`)
 * and existing company workspace path (`/workspaces/{workspaceId}/...`).
 * - Never calls signInAnonymously() or parameterless Firebase.firestore.
 * - Preserves timestamps via FieldValue.serverTimestamp() + recordedAtMs.
 * - Deduplicates GPS history uploads using pointKey as the Firestore document ID.
 */
class SmartFleetCloudSync(
    private val db: FirebaseFirestore,
    private val localDb: ConcordDatabase,
    private val cloudSyncRepository: CloudSyncRepository,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        check(!uid.isNullOrBlank()) { "Google Sign-In is required to synchronize Smart Fleet data." }
        return uid
    }

    private fun currentWorkspaceId(): String? {
        val state = cloudSyncRepository.connectionState.value
        return (state as? WorkspaceConnectionState.Connected)?.workspaceId?.takeIf { it.isNotBlank() }
    }

    private fun sanitizeDocId(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120).ifBlank { "doc_${System.currentTimeMillis()}" }

    suspend fun syncPendingOfflineGpsQueue(): Result<Int> {
        val uid = auth.currentUser?.uid?.takeIf { it.isNotBlank() } ?: return Result.success(0)
        val workspaceId = currentWorkspaceId() ?: return Result.success(0)
        val pending = localDb.smartFleetDao().getPendingOfflineGpsOnce()
        if (pending.isEmpty()) return Result.success(0)

        val syncedKeys = mutableListOf<String>()
        val latestByStaff = linkedMapOf<Long, OfflineGpsSyncQueueEntity>()
        val latestByVehicle = linkedMapOf<Long, OfflineGpsSyncQueueEntity>()

        for (item in pending) {
            val docId = sanitizeDocId(item.pointKey)
            val historyPath = "workspaces/$workspaceId/staff_location_history/$docId"
            try {
                val payload = mapOf(
                    "pointKey" to docId,
                    "ownerUid" to uid,
                    "staffId" to item.staffId,
                    "staffName" to item.staffName.take(100),
                    "vehicleId" to item.vehicleId,
                    "vehicleName" to item.vehicleName.take(64),
                    "businessDate" to item.businessDate,
                    "latitude" to item.latitude,
                    "longitude" to item.longitude,
                    "accuracyMeters" to item.accuracyMeters.toDouble(),
                    "speedMps" to item.speedMps.toDouble(),
                    "bearing" to item.bearing.toDouble(),
                    "batteryPercent" to item.batteryPercent,
                    "mockFlagged" to item.isMockLocation,
                    "eventTrigger" to item.eventTrigger,
                    "recordedAtMs" to item.recordedAtMs,
                    "createdAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }

                db.document(historyPath).set(payload).await()
                syncedKeys.add(item.pointKey)
                latestByStaff[item.staffId] = item
                if (item.vehicleId > 0L) latestByVehicle[item.vehicleId] = item
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.WRITE, historyPath)
                return Result.failure(e)
            }
        }

        // Update live staff & vehicle snapshots
        latestByStaff.values.forEach { latest ->
            val staffDocId = "staff_${latest.staffId}"
            val livePath = "workspaces/$workspaceId/staff_live_locations/$staffDocId"
            try {
                val livePayload = mapOf(
                    "staffDocId" to staffDocId,
                    "ownerUid" to uid,
                    "staffId" to latest.staffId,
                    "staffName" to latest.staffName.take(100),
                    "vehicleId" to latest.vehicleId,
                    "vehicleName" to latest.vehicleName.take(64),
                    "latitude" to latest.latitude,
                    "longitude" to latest.longitude,
                    "accuracyMeters" to latest.accuracyMeters.toDouble(),
                    "speedMps" to latest.speedMps.toDouble(),
                    "batteryPercent" to latest.batteryPercent,
                    "status" to if (latest.speedMps >= 1.2f) "MOVING" else "STATIONARY",
                    "recordedAtMs" to latest.recordedAtMs,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                db.document(livePath).set(livePayload, SetOptions.merge()).await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.WRITE, livePath)
            }
        }

        latestByVehicle.values.forEach { latest ->
            val vDocId = "veh_${latest.vehicleId}"
            val vPath = "workspaces/$workspaceId/vehicle_live_locations/$vDocId"
            try {
                val vPayload = mapOf(
                    "vehicleDocId" to vDocId,
                    "ownerUid" to uid,
                    "vehicleId" to latest.vehicleId,
                    "vehicleName" to latest.vehicleName.take(64),
                    "staffId" to latest.staffId,
                    "staffName" to latest.staffName.take(100),
                    "latitude" to latest.latitude,
                    "longitude" to latest.longitude,
                    "accuracyMeters" to latest.accuracyMeters.toDouble(),
                    "speedMps" to latest.speedMps.toDouble(),
                    "status" to if (latest.speedMps >= 1.2f) "MOVING" else "STATIONARY",
                    "recordedAtMs" to latest.recordedAtMs,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                db.document(vPath).set(vPayload, SetOptions.merge()).await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.WRITE, vPath)
            }
        }

        if (syncedKeys.isNotEmpty()) {
            localDb.smartFleetDao().markOfflineGpsSynced(syncedKeys, System.currentTimeMillis())
        }
        return Result.success(syncedKeys.size)
    }

    suspend fun pushDispatchRecord(record: FleetDispatchAssignmentEntity): Result<Unit> {
        val workspaceId = currentWorkspaceId() ?: return Result.success(Unit)
        val docId = sanitizeDocId(record.assignmentKey)
        val path = "workspaces/$workspaceId/fleet_dispatch_records/$docId"
        return try {
            val uid = requireUserId()
            val normStatus = when (record.status) {
                "IN_TRANSIT" -> "EN_ROUTE"
                "RETURN_TO_STORE" -> "ARRIVED"
                "PENDING", "EN_ROUTE", "ARRIVED", "COMPLETED", "FAILED", "CANCELLED" -> record.status
                else -> "PENDING"
            }
            val normPriority = if (record.priority in listOf("LOW", "NORMAL", "HIGH", "URGENT")) record.priority else "NORMAL"
            val payload = mapOf(
                "assignmentKey" to docId,
                "ownerUid" to uid,
                "businessDate" to record.businessDate,
                "customerName" to record.customerName.take(120),
                "productSummary" to record.productSummary.take(240),
                "priority" to normPriority,
                "sequenceOrder" to record.sequenceOrder,
                "assignedStaffId" to record.assignedStaffId,
                "assignedStaffName" to record.assignedStaffName.take(100),
                "vehicleId" to record.vehicleId,
                "vehicleName" to record.vehicleName.take(64),
                "status" to normStatus,
                "customerOtpVerified" to record.customerOtpVerified,
                "failedReason" to record.failedReason.take(240),
                "customerFeedback" to record.customerFeedback.take(300),
                "customerRating" to record.customerRating,
                "updatedAtMs" to record.updatedAtMs,
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            db.document(path).set(payload, SetOptions.merge()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun pushIncident(incident: FleetIncidentEntity): Result<Unit> {
        val workspaceId = currentWorkspaceId() ?: return Result.success(Unit)
        val docId = sanitizeDocId(incident.incidentKey)
        val path = "workspaces/$workspaceId/fleet_incidents/$docId"
        return try {
            val uid = requireUserId()
            val normType = when (incident.incidentType) {
                "SOS_EMERGENCY" -> "SOS"
                "SAFETY_CHECKIN", "SPEED_ALERT" -> "SAFETY_CHECK"
                "SOS", "BREAKDOWN", "ACCIDENT", "GAS_LEAK", "SAFETY_CHECK" -> incident.incidentType
                else -> "SOS"
            }
            val payload = mapOf(
                "incidentKey" to docId,
                "ownerUid" to uid,
                "businessDate" to incident.businessDate,
                "incidentType" to normType,
                "severity" to incident.severity,
                "staffId" to incident.staffId,
                "staffName" to incident.staffName.take(100),
                "vehicleId" to incident.vehicleId,
                "vehicleName" to incident.vehicleName.take(64),
                "notes" to incident.notes.take(400),
                "status" to incident.status,
                "createdAtMs" to incident.createdAtMs,
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            db.document(path).set(payload, SetOptions.merge()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun pushExpense(expense: FleetExpenseEntity): Result<Unit> {
        val workspaceId = currentWorkspaceId() ?: return Result.success(Unit)
        val docId = sanitizeDocId(expense.expenseKey)
        val path = "workspaces/$workspaceId/fleet_expenses/$docId"
        return try {
            val uid = requireUserId()
            val normCategory = when (expense.category) {
                "MAINTENANCE" -> "SERVICE"
                "FUEL", "REPAIR", "TYRE", "SERVICE", "TOLL_PARKING", "EMERGENCY", "INSURANCE", "OTHER" -> expense.category
                else -> "OTHER"
            }
            val payload = mapOf(
                "expenseKey" to docId,
                "ownerUid" to uid,
                "businessDate" to expense.businessDate,
                "vehicleId" to expense.vehicleId,
                "vehicleName" to expense.vehicleName.take(64),
                "category" to normCategory,
                "amountAed" to expense.amountAed,
                "description" to expense.description.take(300),
                "recordedBy" to expense.recordedBy.take(100),
                "recordedAtMs" to expense.recordedAtMs,
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            db.document(path).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun pushMaintenanceOrInspection(record: FleetMaintenanceEntity): Result<Unit> {
        val workspaceId = currentWorkspaceId() ?: return Result.success(Unit)
        val docId = sanitizeDocId(record.recordKey)
        val collectionName = if (record.recordType == "INSPECTION") "vehicle_inspections" else "vehicle_maintenance"
        val path = "workspaces/$workspaceId/$collectionName/$docId"
        return try {
            val uid = requireUserId()
            val normType = when (record.recordType) {
                "SCHEDULED_SERVICE" -> "SERVICE"
                "OIL_CHANGE", "TYRE", "REPAIR", "INSPECTION", "BREAKDOWN", "SERVICE" -> record.recordType
                else -> "SERVICE"
            }
            val normStatus = when (record.status) {
                "OPEN" -> "SCHEDULED"
                "SCHEDULED", "IN_PROGRESS", "COMPLETED", "OVERDUE" -> record.status
                else -> "SCHEDULED"
            }
            val payload = mapOf(
                "recordKey" to docId,
                "ownerUid" to uid,
                "businessDate" to record.businessDate,
                "vehicleId" to record.vehicleId,
                "vehicleName" to record.vehicleName.take(64),
                "recordType" to normType,
                "title" to record.title.take(120),
                "notes" to record.notes.take(400),
                "costAed" to record.costAed,
                "odometerKm" to record.odometerKm,
                "status" to normStatus,
                "checklistPassed" to record.checklistPassed,
                "recordedBy" to record.recordedBy.take(100),
                "recordedAtMs" to record.recordedAtMs,
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            db.document(path).set(payload, SetOptions.merge()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun pushFleetSettings(settings: FleetSettingsEntity): Result<Unit> {
        val workspaceId = currentWorkspaceId() ?: return Result.success(Unit)
        val path = "workspaces/$workspaceId/fleet_tracking_settings/default_settings"
        return try {
            val uid = requireUserId()
            val payload = mapOf(
                "settingId" to "default_settings",
                "storeName" to settings.storeName.take(120),
                "storeLat" to settings.storeLat,
                "storeLng" to settings.storeLng,
                "movingIntervalSeconds" to settings.movingIntervalSeconds,
                "stationaryIntervalSeconds" to settings.stationaryIntervalSeconds,
                "prolongedStopMinutes" to settings.prolongedStopMinutes,
                "routeDeviationMeters" to settings.routeDeviationMeters,
                "speedAlertKmh" to settings.speedAlertKmh,
                "geofenceCooldownMinutes" to settings.geofenceCooldownMinutes,
                "requireCustomerOtp" to settings.requireCustomerOtp,
                "retentionDays" to settings.retentionDays,
                "updatedByUid" to uid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.document(path).set(payload, SetOptions.merge()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun pushShiftHandover(handover: FleetShiftHandoverEntity): Result<Unit> {
        val workspaceId = currentWorkspaceId() ?: return Result.success(Unit)
        val docId = sanitizeDocId(handover.handoverKey)
        val path = "workspaces/$workspaceId/staff_shift_tracking/$docId"
        return try {
            val uid = requireUserId()
            val payload = mapOf(
                "handoverKey" to docId,
                "ownerUid" to uid,
                "businessDate" to handover.businessDate,
                "staffId" to handover.staffId,
                "staffName" to handover.staffName.take(100),
                "vehicleId" to handover.vehicleId,
                "vehicleName" to handover.vehicleName.take(64),
                "vehicleHandoverConfirmed" to handover.vehicleHandoverConfirmed,
                "driverSafetyChecklistPassed" to handover.driverSafetyChecklistPassed,
                "cylinderLoadSafetyPassed" to handover.cylinderLoadSafetyPassed,
                "updatedAtMs" to handover.updatedAtMs,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.document(path).set(payload, SetOptions.merge()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun pushGeofenceEvent(event: FleetGeofenceEventEntity): Result<Unit> {
        val workspaceId = currentWorkspaceId() ?: return Result.success(Unit)
        val docId = sanitizeDocId(event.eventKey)
        val path = "workspaces/$workspaceId/staff_geofence_events/$docId"
        return try {
            val uid = requireUserId()
            val normZoneType = when (event.zoneType) {
                "AUTHORIZED_DELIVERY" -> "SERVICE_ZONE"
                "RESTRICTED" -> "CUSTOM"
                "STORE", "CUSTOMER", "INDUSTRIAL", "SERVICE_ZONE", "CUSTOM" -> event.zoneType
                else -> "CUSTOM"
            }
            val payload = mapOf(
                "eventKey" to docId,
                "ownerUid" to uid,
                "geofenceId" to event.geofenceId,
                "geofenceName" to event.geofenceName.take(120),
                "zoneType" to normZoneType,
                "staffId" to event.staffId,
                "staffName" to event.staffName.take(100),
                "vehicleId" to event.vehicleId,
                "eventType" to event.eventType,
                "latitude" to event.latitude,
                "longitude" to event.longitude,
                "accuracyMeters" to event.accuracyMeters.toDouble(),
                "recordedAtMs" to event.recordedAtMs,
                "createdAt" to FieldValue.serverTimestamp()
            )
            db.document(path).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }
}
