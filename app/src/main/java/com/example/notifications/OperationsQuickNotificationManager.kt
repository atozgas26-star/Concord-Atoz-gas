package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.model.SupervisorPermission
import com.example.data.model.UserRole

/**
 * Optional persistent "C&A GAS Operations" Android Quick Notification Actions.
 *
 * Security & Android Policy compliance:
 * - Strictly optional (never forced on; controlled by user preference).
 * - Uses VISIBILITY_PRIVATE so zero confidential stock/customer figures appear on the lock screen.
 * - Uses IMPORTANCE_LOW (silent) to avoid unnecessary notification sound alerts.
 * - Respects Android 13+ POST_NOTIFICATIONS runtime permission gracefully.
 * - Strictly role-gated: Owner (read-only) never receives stock modification actions;
 *   Supervisor only receives explicitly authorized actions; Staff only receives permitted operations.
 */
object OperationsQuickNotificationManager {
    const val CHANNEL_ID = "ca_gas_quick_operations_bar"
    private const val CHANNEL_NAME = "C&A GAS Quick Operations"
    private const val CHANNEL_DESCRIPTION = "Optional silent quick shortcuts for Store Stock, Vehicle Operations, Duty, and Reports"
    const val NOTIFICATION_ID = 4901

    const val EXTRA_QUICK_ACTION = "com.example.extra.QUICK_NOTIFICATION_ACTION"
    const val ACTION_START_DUTY = "START_DUTY"
    const val ACTION_STOCK_IN = "STOCK_IN"
    const val ACTION_STOCK_OUT = "STOCK_OUT"
    const val ACTION_OPEN_REPORTS = "OPEN_REPORTS"

    data class QuickActionSpec(
        val actionId: String,
        val label: String,
        val requestCode: Int
    )

    /**
     * Computes strictly role-authorized quick actions for the notification bar.
     * Enforces zero unauthorized stock mutation shortcuts for Owner and restricted Supervisors.
     */
    fun authorizedActionsForRole(
        role: UserRole,
        supervisorPermissions: Set<SupervisorPermission> = emptySet()
    ): List<QuickActionSpec> {
        return when (role) {
            UserRole.ADMIN -> listOf(
                QuickActionSpec(ACTION_STOCK_IN, "Store Stock In", 4912),
                QuickActionSpec(ACTION_STOCK_OUT, "Vehicle Ops", 4913),
                QuickActionSpec(ACTION_OPEN_REPORTS, "Reports", 4914)
            )
            UserRole.STAFF -> listOf(
                QuickActionSpec(ACTION_START_DUTY, "Start Duty", 4922),
                QuickActionSpec(ACTION_STOCK_OUT, "Vehicle Ops", 4923)
            )
            UserRole.SUPERVISOR -> buildList {
                if (SupervisorPermission.VIEW_INVENTORY_AND_STORE in supervisorPermissions) {
                    add(QuickActionSpec(ACTION_STOCK_IN, "Store Stock", 4932))
                }
                if (SupervisorPermission.VIEW_VEHICLES_AND_FLEET in supervisorPermissions) {
                    add(QuickActionSpec(ACTION_STOCK_OUT, "Vehicles", 4934))
                }
                if (SupervisorPermission.VIEW_REPORTS in supervisorPermissions) {
                    add(QuickActionSpec(ACTION_OPEN_REPORTS, "Reports", 4933))
                }
            }
            UserRole.OWNER_VIEW -> listOf(
                // Strictly view-only: never expose stock modification actions
                QuickActionSpec(ACTION_OPEN_REPORTS, "Business Reports", 4941)
            )
            UserRole.GUEST -> emptyList()
        }
    }

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = CHANNEL_DESCRIPTION
                    setSound(null, null)
                    enableVibration(false)
                    lockscreenVisibility = NotificationCompat.VISIBILITY_PRIVATE
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun showOrUpdateOperationsNotification(
        context: Context,
        role: UserRole,
        supervisorPermissions: Set<SupervisorPermission> = emptySet()
    ): Boolean {
        return try {
            ensureChannel(context)
            if (!hasNotificationPermission(context)) return false
            val actions = authorizedActionsForRole(role, supervisorPermissions)
            if (actions.isEmpty()) {
                dismissOperationsNotification(context)
                return false
            }

            val openAppIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openAppPending = PendingIntent.getActivity(
                context,
                NOTIFICATION_ID,
                openAppIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val largeLogo = runCatching {
                val opts = android.graphics.BitmapFactory.Options().apply {
                    inScaled = false
                    inSampleSize = 2
                }
                android.graphics.BitmapFactory.decodeResource(context.resources, R.drawable.ic_ca_gas_logo, opts)
            }.getOrNull()

            // Generic lock-screen safe public notification (never exposes confidential data)
            val publicVersion = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setLargeIcon(largeLogo)
                .setColor(0xFF1056C7.toInt())
                .setContentTitle("C&A GAS Operations")
                .setContentText("Unlock device to access quick actions")
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .build()

            val builder = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setLargeIcon(largeLogo)
                .setColor(0xFF1056C7.toInt())
                .setContentTitle("C&A GAS Operations")
                .setContentText("Smart Gas Management • Quick Actions")
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setSilent(true)
                .setOngoing(false) // User may dismiss anytime; never forced permanently
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setPublicVersion(publicVersion)
                .setContentIntent(openAppPending)

            actions.take(3).forEach { spec ->
                val actionIntent = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra(EXTRA_QUICK_ACTION, spec.actionId)
                }
                val actionPending = PendingIntent.getActivity(
                    context,
                    spec.requestCode,
                    actionIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                builder.addAction(0, spec.label, actionPending)
            }

            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, builder.build())
            true
        } catch (_: SecurityException) {
            false
        } catch (_: Exception) {
            false
        }
    }

    fun dismissOperationsNotification(context: Context) {
        try {
            NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
        } catch (_: Exception) {
        }
    }
}
