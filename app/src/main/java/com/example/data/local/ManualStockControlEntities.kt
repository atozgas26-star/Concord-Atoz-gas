package com.example.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * Admin-controlled Manual Stock Entry Authorization (Section 14).
 *
 * DEFAULT STATE: LOCKED for all users (no row or isUnlocked = false).
 * - targetUserId = specific Staff or Admin user ID (0L reserved for Admin self-override if needed).
 * - Staff CANNOT perform manual stock entry / adjustment unless Admin explicitly grants unlock.
 * - Admin can unlock/lock at any time with full audit traceability.
 */
@Entity(
    tableName = "manual_stock_permissions",
    indices = [
        Index(value = ["isUnlocked"]),
        Index(value = ["updatedAtMs"])
    ]
)
data class ManualStockPermissionEntity(
    @PrimaryKey val targetUserId: Long,
    val targetUserName: String = "",
    val targetUserRole: String = "STAFF",
    val isUnlocked: Boolean = false,
    val allowedOperationsCsv: String = "",
    val grantedByAdminId: Long = 0L,
    val grantedByAdminName: String = "",
    val grantReason: String = "",
    val grantedAtMs: Long = 0L,
    val expiresAtMs: Long = 0L, // 0L = active until Admin locks/revokes
    val revokedByAdminName: String = "",
    val revokedAtMs: Long = 0L,
    val deviceInfo: String = "Android",
    val updatedAtMs: Long = System.currentTimeMillis()
)

/**
 * Immutable Audit Log for every Manual Stock Entry / Adjustment & Permission Change (Section 14 & v9.5.0 Section 6/11).
 * Tracks who granted permission, who executed the change, old qty, new qty, reason, device info, date & time.
 */
@Entity(
    tableName = "manual_stock_audit_logs",
    indices = [
        Index(value = ["auditCode"], unique = true),
        Index(value = ["usedByUserId"]),
        Index(value = ["timestampMs"])
    ]
)
data class ManualStockAuditLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val auditCode: String,
    val eventKind: String = "MANUAL_STOCK_CHANGE", // PERMISSION_GRANTED, PERMISSION_REVOKED, MANUAL_STOCK_CHANGE, BLOCKED_ATTEMPT
    val grantedByAdminId: Long = 0L,
    val grantedByAdminName: String = "",
    val usedByUserId: Long,
    val usedByName: String,
    val usedByRole: String,
    val operationType: String,
    val productId: Long = 0L,
    val productName: String = "",
    val locationLabel: String = "",
    val oldQuantity: Int = 0,
    val newQuantity: Int = 0,
    val deltaQuantity: Int = 0,
    val reason: String = "",
    val deviceInfo: String = "Android",
    val businessDate: String = "",
    val timestampMs: Long = System.currentTimeMillis()
)

@Dao
interface ManualStockControlDao {
    @Query("SELECT * FROM manual_stock_permissions ORDER BY updatedAtMs DESC")
    fun observeAllPermissions(): Flow<List<ManualStockPermissionEntity>>

    @Query("SELECT * FROM manual_stock_permissions ORDER BY updatedAtMs DESC")
    suspend fun getAllPermissionsOnce(): List<ManualStockPermissionEntity>

    @Query("SELECT * FROM manual_stock_permissions WHERE targetUserId = :userId LIMIT 1")
    suspend fun getPermissionForUser(userId: Long): ManualStockPermissionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPermission(permission: ManualStockPermissionEntity)

    @Query("SELECT * FROM manual_stock_audit_logs ORDER BY timestampMs DESC LIMIT 300")
    fun observeRecentAuditLogs(): Flow<List<ManualStockAuditLogEntity>>

    @Query("SELECT * FROM manual_stock_audit_logs ORDER BY timestampMs DESC")
    suspend fun getAllAuditLogsOnce(): List<ManualStockAuditLogEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAuditLogIgnore(log: ManualStockAuditLogEntity): Long
}
