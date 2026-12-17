package com.example.data.repository

import androidx.room.withTransaction
import com.example.auth.AdminCredentialCrypto
import com.example.data.local.ConcordDatabase
import com.example.data.local.ResetSnapshotBackupEntity
import com.example.data.local.SecurityAuditLogEntity
import com.example.data.local.UserAccountEntity
import com.example.data.model.OperationResult
import com.example.data.model.UserRole
import kotlinx.coroutines.flow.Flow
import org.json.JSONObject
import java.util.UUID

/**
 * Admin-only, multi-step verified Testing Data Reset coordinator.
 *
 * Strictly preserves:
 * - User accounts & PIN hashes (Admin, Owner, Supervisor, Staff)
 * - Vehicles, Suppliers, Report Folders
 * - Product Categories & Product Master catalog (all IDs, names, units, sizes, active/archive state)
 * - Operating Mode setting (`app_operating_mode_config`)
 * - Monotonic QR serial state (`qr_serial_state.lastAllocatedSerial` NEVER resets)
 * - Pre-reset snapshot backups (`reset_snapshot_backups`) & security audit log history
 *
 * Atomically clears ALL operational test ledgers in BOTH Manual and QR modes inside
 * [ConcordDatabase.withTransaction], rolling back automatically if any integrity check fails.
 */
class TestingDataResetCoordinator(
    private val db: ConcordDatabase
) {
    private val manualDao = db.manualOperationsDao()
    private val userDao = db.userDao()
    private val categoryDao = db.productCategoryDao()
    private val productDao = db.productDao()
    private val txDao = db.transactionDao()
    private val openingDao = db.openingStockDao()
    private val qrSerialDao = db.qrSerialDao()
    private val adminManualDao = db.adminManualSalesDao()
    private val securityAuditDao = db.securityAuditLogDao()

    val resetBackupsFlow: Flow<List<ResetSnapshotBackupEntity>> = manualDao.observeResetBackups()

    suspend fun verifyAdminPinForReset(
        actor: UserAccountEntity?,
        enteredPin: String
    ): OperationResult {
        if (actor == null || !actor.isActive || actor.role != UserRole.ADMIN) {
            actor?.let {
                securityAuditDao.insert(
                    SecurityAuditLogEntity(
                        eventType = "TESTING_DATA_RESET_UNAUTHORIZED",
                        role = it.role.name,
                        actorName = "${it.displayName} (ID:${it.id})",
                        deviceLabel = "Testing Reset Engine",
                        details = "Blocked non-Admin (${it.role.displayLabel}) attempt to access Testing Data Reset.",
                        isAlert = true
                    )
                )
            }
            return OperationResult.ValidationError("Access Denied: Only Admin can reset testing data.")
        }

        val cleanPin = enteredPin.trim()
        if (cleanPin.isBlank()) {
            return OperationResult.ValidationError("Enter your Admin PIN to verify reset authorization.")
        }

        val freshAdmin = userDao.getUserById(actor.id)
        if (freshAdmin == null || !freshAdmin.isActive || freshAdmin.role != UserRole.ADMIN) {
            return OperationResult.ValidationError("Active Admin account could not be verified.")
        }

        val pinMatches = if (freshAdmin.pinHash.isNotBlank()) {
            AdminCredentialCrypto.verifyPassword(cleanPin, freshAdmin.pinHash)
        } else {
            freshAdmin.pin.isNotBlank() && freshAdmin.pin == cleanPin
        }

        if (!pinMatches) {
            securityAuditDao.insert(
                SecurityAuditLogEntity(
                    eventType = "TESTING_DATA_RESET_BAD_PIN",
                    role = freshAdmin.role.name,
                    actorName = freshAdmin.displayName,
                    deviceLabel = "Testing Reset Engine",
                    details = "Incorrect Admin PIN entered during Testing Data Reset verification.",
                    isAlert = true
                )
            )
            return OperationResult.ValidationError("Incorrect Admin PIN. Testing data reset cancelled.")
        }

        return OperationResult.Success("Admin PIN verified.")
    }

    suspend fun executeResetTestingData(
        actor: UserAccountEntity?,
        adminPin: String,
        typedConfirmation: String,
        finalConfirmed: Boolean
    ): OperationResult {
        val pinCheck = verifyAdminPinForReset(actor, adminPin)
        if (pinCheck !is OperationResult.Success) return pinCheck
        val admin = actor!!

        if (!finalConfirmed) {
            return OperationResult.ValidationError("Final confirmation is required before resetting testing data.")
        }
        if (typedConfirmation.trim() != REQUIRED_RESET_PHRASE) {
            return OperationResult.ValidationError("Type $REQUIRED_RESET_PHRASE exactly to confirm Testing Data Reset.")
        }

        return try {
            val now = System.currentTimeMillis()
            val backupKey = "RST-${UUID.randomUUID().toString().take(12)}"

            // Pre-reset integrity checks & snapshot outside/before destructive SQL
            val usersBefore = userDao.getAllUsersOnce()
            val categoriesBefore = categoryDao.getAllOnce()
            val productsBefore = productDao.getAllProductsOnce()
            val modeBefore = adminManualDao.getOperatingModeOnce()?.operatingMode ?: "TEMPORARY_MANUAL_OPERATIONS"
            val serialBefore = qrSerialDao.getSerialStateOnce()

            if (usersBefore.none { it.isActive && it.role == UserRole.ADMIN }) {
                return OperationResult.ValidationError("Integrity abort: Active Admin account missing.")
            }
            if (categoriesBefore.isEmpty() || productsBefore.isEmpty()) {
                return OperationResult.ValidationError("Integrity abort: Product Master cannot be empty.")
            }

            val txsBefore = txDao.getAllTransactionsOnce()
            val openingsBefore = openingDao.getAllOpeningsOnce()
            val manualPurchasesBefore = manualDao.getAllPurchasesOnce()
            val manualTripsBefore = manualDao.getAllTripsOnce()
            val manualPendingsBefore = manualDao.getAllPendingsOnce()
            val manualClosingsBefore = manualDao.getAllClosingsOnce()

            val snapshotJson = JSONObject().apply {
                put("backupKey", backupKey)
                put("createdAtMs", now)
                put("actorAdmin", admin.displayName)
                put("operatingModePreserved", modeBefore)
                put("qrLastAllocatedSerialPreserved", serialBefore?.lastAllocatedSerial ?: 0L)
                put("preservedUsersCount", usersBefore.size)
                put("preservedCategoriesCount", categoriesBefore.size)
                put("preservedProductsCount", productsBefore.size)
                put("clearedTransactionsCount", txsBefore.size)
                put("clearedOpeningsCount", openingsBefore.size)
                put("clearedManualPurchasesCount", manualPurchasesBefore.size)
                put("clearedManualTripsCount", manualTripsBefore.size)
                put("clearedManualPendingsCount", manualPendingsBefore.size)
                put("clearedManualClosingsCount", manualClosingsBefore.size)
            }.toString()

            val totalRecordsToClear = txsBefore.size +
                openingsBefore.size +
                manualPurchasesBefore.size +
                manualTripsBefore.size +
                manualPendingsBefore.size +
                manualClosingsBefore.size

            db.withTransaction {
                val backupId = manualDao.insertResetBackup(
                    ResetSnapshotBackupEntity(
                        snapshotKey = backupKey,
                        createdAtMs = now,
                        createdByAdminId = admin.id,
                        createdByAdminName = admin.displayName,
                        recordCountSummary = "cleared=$totalRecordsToClear",
                        payloadJson = snapshotJson,
                        status = "BACKUP_CREATED"
                    )
                )

                val sqlite = db.openHelper.writableDatabase
                val existingTables = mutableSetOf<String>()
                sqlite.query("SELECT name FROM sqlite_master WHERE type='table'").use { cursor ->
                    val nameIdx = cursor.getColumnIndex("name")
                    while (cursor.moveToNext()) {
                        if (nameIdx >= 0) existingTables.add(cursor.getString(nameIdx))
                    }
                }

                // Clear every operational test ledger table across BOTH Manual and QR modes.
                // Preserved tables (user_accounts, vehicles, product_categories, products, suppliers,
                // report_folders, app_operating_mode_config, qr_serial_state, reset_snapshot_backups,
                // authorized_mobiles, registered_devices, security_audit_logs, configuration tables)
                // are NEVER touched.
                for (table in OPERATIONAL_TABLES_TO_CLEAR) {
                    if (table in existingTables && table !in PROTECTED_MASTER_TABLES) {
                        sqlite.execSQL("DELETE FROM `$table`")
                    }
                }

                // Post-reset integrity verification inside transaction (throws -> rolls back all deletes if violated)
                val usersAfter = userDao.getAllUsersOnce()
                val catsAfter = categoryDao.getAllOnce()
                val prodsAfter = productDao.getAllProductsOnce()
                val serialAfter = qrSerialDao.getSerialStateOnce()

                check(usersAfter.size == usersBefore.size && usersAfter.any { it.isActive && it.role == UserRole.ADMIN }) {
                    "Post-reset verification failed: user accounts altered."
                }
                check(catsAfter.size == categoriesBefore.size) {
                    "Post-reset verification failed: Product Categories altered."
                }
                check(prodsAfter.size == productsBefore.size) {
                    "Post-reset verification failed: Product Master altered."
                }
                check((serialAfter?.lastAllocatedSerial ?: 0L) == (serialBefore?.lastAllocatedSerial ?: 0L)) {
                    "Post-reset verification failed: monotonic QR serial counter altered."
                }
                check(txDao.getAllTransactionsOnce().isEmpty() && openingDao.getAllOpeningsOnce().isEmpty()) {
                    "Post-reset verification failed: operational stock ledgers were not completely cleared."
                }

                manualDao.updateResetBackupStatus(backupId, "RESET_COMPLETED")
                securityAuditDao.insert(
                    SecurityAuditLogEntity(
                        eventType = "TESTING_DATA_RESET_COMPLETED",
                        role = admin.role.name,
                        actorName = admin.displayName,
                        deviceLabel = "Testing Reset Engine",
                        details = "Reset completed ($backupKey). Snapshot archived; Manual & QR test ledgers cleared. Preserved ${usersAfter.size} accounts, ${prodsAfter.size} products, mode=$modeBefore, QR serial=${serialAfter?.lastAllocatedSerial ?: 0L}.",
                        isAlert = true,
                        timestampMs = now
                    )
                )
            }

            OperationResult.Success(SUCCESS_MESSAGE)
        } catch (e: Exception) {
            OperationResult.ValidationError("Testing Data Reset aborted safely (data rolled back): ${e.message ?: "Unknown error"}")
        }
    }

    companion object {
        const val REQUIRED_RESET_PHRASE = "RESET"
        const val SUCCESS_MESSAGE = "Testing Data Reset Successful. C&A GAS is ready for proper operational entries."

        val PROTECTED_MASTER_TABLES = setOf(
            "user_accounts",
            "vehicles",
            "product_categories",
            "products",
            "suppliers",
            "report_folders",
            "app_operating_mode_config",
            "qr_serial_state",
            "reset_snapshot_backups",
            "security_audit_logs",
            "authorized_mobiles",
            "registered_devices",
            "staff_duty_schedules",
            "supervisor_permissions",
            "bonus_rule_config",
            "product_bonus_rates",
            "enterprise_loyalty_config",
            "enterprise_vat_config",
            "fleet_settings",
            "gps_tracking_config",
            "sad_empty_reminder_config",
            "user_dashboard_layouts",
            "manual_stock_permissions",
            "smart_low_stock_thresholds",
            "accounting_accounts",
            "enterprise_notification_templates",
            "manual_allowed_exchange_combos",
            "room_master_table",
            "android_metadata",
            "sqlite_sequence"
        )

        val OPERATIONAL_TABLES_TO_CLEAR = listOf(
            // Core ledgers (both Manual & QR)
            "opening_stocks",
            "stock_transactions",
            // Manual operations ledger tables
            "manual_trip_items",
            "manual_trips",
            "manual_pending_clearances",
            "manual_customer_pendings",
            "manual_purchases",
            "manual_opening_snapshots",
            "manual_vehicle_transfers",
            "manual_customer_exchanges",
            "manual_complaint_replacements",
            "manual_quarantine_stock",
            "manual_vehicle_complaint_stock",
            "manual_old_empty_collections",
            "manual_final_closings",
            // Legacy & Daily manual entry tables
            "admin_manual_sale_items",
            "admin_manual_sales",
            "admin_manual_stock_adjustments",
            "admin_manual_sales_audit_logs",
            "daily_manual_staff_entries",
            "daily_manual_return_submissions",
            "daily_manual_entry_audit_logs",
            "manual_stock_audit_logs",
            // QR operational registries, scans, batches (qr_serial_state is EXCLUDED/PRESERVED!)
            "cylinder_qr_scan_logs",
            "cylinder_qr_registry",
            "qr_serial_batches",
            "qr_sticker_inventory",
            "qr_registration_requests",
            "purchase_qr_items",
            "purchase_qr_batches",
            "supplier_empty_return_items",
            "supplier_empty_return_batches",
            "vehicle_empty_return_items",
            "vehicle_empty_return_batches",
            "staff_qr_batch_entries",
            "vehicle_qr_transfers",
            "admin_store_op_batches",
            "sivan_purchase_items",
            "sivan_purchase_batches",
            "sivan_distribution_records",
            // Returns, pending, exchanges, complaints, anti-theft
            "customer_empty_pending_records",
            "old_empty_collections",
            "different_gas_returns",
            "pending_store_transfers",
            "pending_empty_returns",
            "qr_replacement_history",
            "jinu_refill_orders",
            "qr_smart_audit_events",
            "smart_exchange_direct_sales",
            "smart_qr_movement_ledger",
            "smart_qr_pending_full_returns",
            "smart_qr_offline_queue",
            "customer_merge_audit",
            "smart_qr_pending_empty_store_returns",
            "anti_theft_security_alerts",
            "vehicle_closing_verifications",
            "permanent_cylinder_audit_logs",
            "offline_qr_scan_queue",
            "vehicle_transfer_handshakes",
            "smart_anomaly_alerts",
            "daily_stock_reconciliations",
            "central_smart_audit_logs",
            "invalid_qr_scan_alerts",
            // Emergency, coins, attendance, notifications, enterprise operational logs
            "emergency_order_responses",
            "emergency_delivery_claims",
            "emergency_orders",
            "cylinder_coin_ledger",
            "vehicle_coin_transactions",
            "monthly_reward_approvals",
            "bonus_rule_audit_logs",
            "notification_delivery_records",
            "enterprise_order_items",
            "enterprise_orders",
            "enterprise_invoice_items",
            "enterprise_invoices",
            "enterprise_payments",
            "enterprise_expenses",
            "enterprise_supplier_payables",
            "accounting_entries",
            "accounting_journals",
            "enterprise_audit_logs",
            "enterprise_customer_feedback",
            "enterprise_notification_logs",
            "enterprise_loyalty_ledger",
            "fleet_geofence_events",
            "fleet_dispatch_assignments",
            "fleet_fuel_entries",
            "fleet_maintenance_records",
            "fleet_expenses",
            "fleet_incidents",
            "fleet_shift_handovers",
            "fleet_smart_notifications",
            "staff_attendance",
            "staff_gps_locations",
            "staff_tracking_sessions",
            "offline_gps_sync_queue",
            "gps_connectivity_alerts",
            "sad_empty_reminder_logs",
            "app_notifications",
            "chat_messages"
        )
    }
}
