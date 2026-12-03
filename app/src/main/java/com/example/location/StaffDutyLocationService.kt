package com.example.location

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.ConcordGasApp
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Play-Policy & Android 14+ compliant Foreground Location Service (foregroundServiceType="location").
 * - Runs ONLY during authorized Staff duty hours (Morning Punch In -> Final Duty Close Out).
 * - Always shows a transparent persistent notification ("Live Duty Location Active").
 * - Uses adaptive interval, handles permission revocation, GPS disabled, and internet loss/recovery cleanly.
 * - Immediately stops itself when Final Duty Close Out is executed or when permission is revoked.
 */
class StaffDutyLocationService : Service(), LocationListener {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var locationManager: LocationManager? = null
    private var connectivityManager: ConnectivityManager? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    private var staffId: Long = 0L
    private var staffName: String = ""
    private var vehicleId: Long = 0L
    private var vehicleName: String = ""
    private var businessDate: String = ""
    private var intervalMs: Long = 30_000L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP_DUTY_TRACKING) {
            stopTrackingAndSelf()
            return START_NOT_STICKY
        }

        staffId = intent?.getLongExtra(EXTRA_STAFF_ID, 0L) ?: 0L
        staffName = intent?.getStringExtra(EXTRA_STAFF_NAME).orEmpty()
        vehicleId = intent?.getLongExtra(EXTRA_VEHICLE_ID, 0L) ?: 0L
        vehicleName = intent?.getStringExtra(EXTRA_VEHICLE_NAME).orEmpty()
        businessDate = intent?.getStringExtra(EXTRA_BUSINESS_DATE)
            ?: SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        intervalMs = ((intent?.getIntExtra(EXTRA_INTERVAL_SEC, 30) ?: 30).coerceIn(10, 600)) * 1000L

        if (staffId <= 0L) {
            stopSelf()
            return START_NOT_STICKY
        }

        ensureNotificationChannel()
        val notification = buildForegroundNotification(
            "Live Duty Location Active ($vehicleName)",
            "Transparent GPS sharing is ON during authorized duty hours."
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        startLocationUpdates()
        registerNetworkMonitor()
        return START_STICKY
    }

    private fun startLocationUpdates() {
        val hasFine = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!hasFine && !hasCoarse) {
            reportIssue("PERMISSION_REVOKED", "Location permission is disabled for $staffName.")
            stopTrackingAndSelf()
            return
        }

        val lm = getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        locationManager = lm
        if (lm == null) {
            reportIssue("GPS_DISABLED", "Location service unavailable on device.")
            return
        }
        val gpsEnabled = runCatching { lm.isProviderEnabled(LocationManager.GPS_PROVIDER) }.getOrDefault(false)
        val netEnabled = runCatching { lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) }.getOrDefault(false)
        if (!gpsEnabled && !netEnabled) {
            reportIssue("GPS_DISABLED", "Device GPS is turned off during active duty.")
            return
        }

        runCatching {
            if (gpsEnabled) {
                lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, intervalMs, 15f, this)
            }
            if (netEnabled) {
                lm.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, intervalMs * 2, 30f, this)
            }
        }.onFailure {
            reportIssue("UNEXPECTED_STOP", "Unable to start GPS updates: ${it.message}")
        }
    }

    private fun registerNetworkMonitor() {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        connectivityManager = cm
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onLost(network: Network) {
                reportIssue("INTERNET_OFFLINE", "Internet connection temporarily lost during active duty.")
            }

            override fun onAvailable(network: Network) {
                // Resume cleanly if duty session is still active
                startLocationUpdates()
            }
        }
        networkCallback = callback
        runCatching { cm.registerDefaultNetworkCallback(callback) }
    }

    override fun onLocationChanged(location: Location) {
        val app = application as? ConcordGasApp ?: return
        serviceScope.launch {
            val user = app.container.database.userDao().getUserById(staffId) ?: return@launch
            val result = app.container.nextUpdateCoordinator.recordStaffGpsFix(
                staff = user,
                vehicleId = vehicleId,
                vehicleName = vehicleName,
                businessDate = businessDate,
                latitude = location.latitude,
                longitude = location.longitude,
                accuracyMeters = location.accuracy,
                speedMps = location.speed,
                bearing = location.bearing,
                provider = location.provider ?: "GPS",
                nowMs = location.time.takeIf { it > 0L } ?: System.currentTimeMillis()
            )
            // If session was closed (Duty Close Out), immediately stop foreground service!
            if (result.isFailure && result.exceptionOrNull()?.message?.contains("active duty", ignoreCase = true) == true) {
                stopTrackingAndSelf()
            }
        }
    }

    override fun onProviderDisabled(provider: String) {
        if (provider == LocationManager.GPS_PROVIDER) {
            reportIssue("GPS_DISABLED", "GPS was disabled by user during active duty.")
        }
    }

    override fun onProviderEnabled(provider: String) {
        startLocationUpdates()
    }

    @Deprecated("Deprecated in API 29")
    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {
        // Handled via onProviderEnabled / onProviderDisabled on modern Android APIs
    }

    private fun reportIssue(alertType: String, message: String) {
        val app = application as? ConcordGasApp ?: return
        serviceScope.launch {
            app.container.nextUpdateCoordinator.reportGpsConnectivityIssue(
                staffId = staffId,
                staffName = staffName,
                vehicleName = vehicleName,
                businessDate = businessDate,
                alertType = alertType,
                message = message
            )
        }
    }

    private fun stopTrackingAndSelf() {
        runCatching { locationManager?.removeUpdates(this) }
        networkCallback?.let { cb -> runCatching { connectivityManager?.unregisterNetworkCallback(cb) } }
        networkCallback = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        runCatching { locationManager?.removeUpdates(this) }
        networkCallback?.let { cb -> runCatching { connectivityManager?.unregisterNetworkCallback(cb) } }
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java) ?: return
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "C&A GAS Live Duty Location",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Transparent indicator shown only while Staff duty GPS tracking is active."
                }
                nm.createNotificationChannel(channel)
            }
        }
    }

    private fun buildForegroundNotification(title: String, body: String): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    companion object {
        const val CHANNEL_ID = "ca_gas_duty_gps_channel"
        const val NOTIFICATION_ID = 4901
        const val ACTION_START_DUTY_TRACKING = "com.example.location.START_DUTY_TRACKING"
        const val ACTION_STOP_DUTY_TRACKING = "com.example.location.STOP_DUTY_TRACKING"
        const val EXTRA_STAFF_ID = "extra_staff_id"
        const val EXTRA_STAFF_NAME = "extra_staff_name"
        const val EXTRA_VEHICLE_ID = "extra_vehicle_id"
        const val EXTRA_VEHICLE_NAME = "extra_vehicle_name"
        const val EXTRA_BUSINESS_DATE = "extra_business_date"
        const val EXTRA_INTERVAL_SEC = "extra_interval_sec"

        fun hasLocationPermission(context: Context): Boolean {
            return ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        }

        fun isInternetConnected(context: Context): Boolean {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
            val net = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(net) ?: return false
            return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }

        fun startDutyTracking(
            context: Context,
            staffId: Long,
            staffName: String,
            vehicleId: Long,
            vehicleName: String,
            businessDate: String,
            intervalSeconds: Int = 30
        ) {
            if (!hasLocationPermission(context)) return
            val intent = Intent(context, StaffDutyLocationService::class.java).apply {
                action = ACTION_START_DUTY_TRACKING
                putExtra(EXTRA_STAFF_ID, staffId)
                putExtra(EXTRA_STAFF_NAME, staffName)
                putExtra(EXTRA_VEHICLE_ID, vehicleId)
                putExtra(EXTRA_VEHICLE_NAME, vehicleName)
                putExtra(EXTRA_BUSINESS_DATE, businessDate)
                putExtra(EXTRA_INTERVAL_SEC, intervalSeconds)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stopDutyTracking(context: Context) {
            val intent = Intent(context, StaffDutyLocationService::class.java).apply {
                action = ACTION_STOP_DUTY_TRACKING
            }
            runCatching { context.stopService(intent) }
        }
    }
}
