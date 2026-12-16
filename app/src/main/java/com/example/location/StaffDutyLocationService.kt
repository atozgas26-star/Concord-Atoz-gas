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
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.ConcordGasApp
import com.example.R
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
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
 * - Runs ONLY during authorized Staff duty hours (Start Shift -> End Shift).
 * - Uses Google Play Services FusedLocationProviderClient with automatic fallback to LocationManager.
 * - Adaptive interval switching: Moving (30–60s) vs Stationary (2–5 min) + immediate delivery capture.
 * - Captures device battery percentage when available and saves every GPS point to the offline queue
 *   so points survive disconnections and sync cleanly without duplicates on reconnect.
 */
class StaffDutyLocationService : Service(), LocationListener {

    private val locationExceptionHandler = CoroutineExceptionHandler { _, throwable ->
        if (throwable !is CancellationException) {
            Log.w("StaffDutyLocationSvc", "Non-fatal location service failure", throwable)
        }
    }
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO + locationExceptionHandler)
    private var fusedClient: FusedLocationProviderClient? = null
    private var fusedCallback: LocationCallback? = null
    private var locationManager: LocationManager? = null
    private var connectivityManager: ConnectivityManager? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    private var staffId: Long = 0L
    private var staffName: String = ""
    private var vehicleId: Long = 0L
    private var vehicleName: String = ""
    private var businessDate: String = ""
    private var movingIntervalMs: Long = 30_000L
    private var stationaryIntervalMs: Long = 180_000L
    private var currentlyMoving: Boolean = true

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP_DUTY_TRACKING -> {
                stopTrackingAndSelf()
                return START_NOT_STICKY
            }
            ACTION_CAPTURE_DELIVERY_FIX -> {
                captureImmediateEventFix("DELIVERY")
                return START_STICKY
            }
        }

        staffId = intent?.getLongExtra(EXTRA_STAFF_ID, 0L) ?: 0L
        staffName = intent?.getStringExtra(EXTRA_STAFF_NAME).orEmpty()
        vehicleId = intent?.getLongExtra(EXTRA_VEHICLE_ID, 0L) ?: 0L
        vehicleName = intent?.getStringExtra(EXTRA_VEHICLE_NAME).orEmpty()
        businessDate = intent?.getStringExtra(EXTRA_BUSINESS_DATE)
            ?: SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        movingIntervalMs = ((intent?.getIntExtra(EXTRA_INTERVAL_SEC, 30) ?: 30).coerceIn(15, 120)) * 1000L
        stationaryIntervalMs = ((intent?.getIntExtra(EXTRA_STATIONARY_INTERVAL_SEC, 180) ?: 180).coerceIn(60, 600)) * 1000L

        if (staffId <= 0L) {
            stopSelf()
            return START_NOT_STICKY
        }

        ensureNotificationChannel()
        val notification = buildForegroundNotification(
            "Live Duty Location Active ($vehicleName)",
            "Transparent C&A GAS fleet GPS sharing is ON during authorized duty hours."
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        startLocationUpdates(activeIntervalMs = movingIntervalMs)
        registerNetworkMonitor()
        return START_STICKY
    }

    private fun startLocationUpdates(activeIntervalMs: Long) {
        if (!hasLocationPermission(this)) {
            reportIssue("PERMISSION_REVOKED", "Location permission is disabled for $staffName.")
            stopTrackingAndSelf()
            return
        }

        val lm = getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        locationManager = lm
        val gpsEnabled = runCatching { lm?.isProviderEnabled(LocationManager.GPS_PROVIDER) == true }.getOrDefault(false)
        val netEnabled = runCatching { lm?.isProviderEnabled(LocationManager.NETWORK_PROVIDER) == true }.getOrDefault(false)
        if (!gpsEnabled && !netEnabled) {
            reportIssue("GPS_DISABLED", "Device GPS is turned off during active duty.")
            return
        }

        // Prefer FusedLocationProviderClient for battery-optimized accuracy; fall back to LocationManager
        val fusedStarted = runCatching {
            val client = fusedClient ?: LocationServices.getFusedLocationProviderClient(this).also { fusedClient = it }
            fusedCallback?.let { client.removeLocationUpdates(it) }
            val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, activeIntervalMs)
                .setMinUpdateIntervalMillis((activeIntervalMs / 2L).coerceAtLeast(10_000L))
                .setMinUpdateDistanceMeters(if (currentlyMoving) 12f else 25f)
                .build()
            val callback = object : LocationCallback() {
                override fun onLocationResult(result: LocationResult) {
                    val loc = result.lastLocation ?: return
                    handleIncomingLocation(loc, eventTrigger = "PERIODIC")
                }
            }
            fusedCallback = callback
            @Suppress("MissingPermission")
            client.requestLocationUpdates(request, callback, Looper.getMainLooper())
            true
        }.getOrDefault(false)

        if (!fusedStarted && lm != null) {
            runCatching {
                @Suppress("MissingPermission")
                if (gpsEnabled) {
                    lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, activeIntervalMs, 15f, this)
                }
                @Suppress("MissingPermission")
                if (netEnabled) {
                    lm.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, activeIntervalMs * 2, 30f, this)
                }
            }.onFailure {
                reportIssue("UNEXPECTED_STOP", "Unable to start GPS updates: ${it.message}")
            }
        }
    }

    private fun captureImmediateEventFix(trigger: String) {
        if (!hasLocationPermission(this)) return
        val client = fusedClient ?: runCatching { LocationServices.getFusedLocationProviderClient(this) }.getOrNull()
        if (client != null) {
            runCatching {
                @Suppress("MissingPermission")
                client.lastLocation.addOnSuccessListener { loc ->
                    if (loc != null) handleIncomingLocation(loc, eventTrigger = trigger)
                }
            }
        }
    }

    private fun registerNetworkMonitor() {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        connectivityManager = cm
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onLost(network: Network) {
                reportIssue("INTERNET_OFFLINE", "Internet connection temporarily lost. GPS fixes are queuing offline.")
            }

            override fun onAvailable(network: Network) {
                val app = application as? ConcordGasApp
                if (app != null) {
                    serviceScope.launch {
                        runCatching { app.container.smartFleetCloudSync.syncPendingOfflineGpsQueue() }
                    }
                }
                startLocationUpdates(if (currentlyMoving) movingIntervalMs else stationaryIntervalMs)
            }
        }
        networkCallback = callback
        runCatching { cm.registerDefaultNetworkCallback(callback) }
    }

    override fun onLocationChanged(location: Location) {
        handleIncomingLocation(location, eventTrigger = "PERIODIC")
    }

    private fun handleIncomingLocation(location: Location, eventTrigger: String) {
        val app = application as? ConcordGasApp ?: return
        val batteryPct = readBatteryPercent()
        val isMock = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            location.isMock
        } else {
            @Suppress("DEPRECATION")
            location.isFromMockProvider
        }

        // Adaptive moving vs stationary interval transition
        val detectedMoving = location.speed >= 1.2f
        if (detectedMoving != currentlyMoving) {
            currentlyMoving = detectedMoving
            startLocationUpdates(if (currentlyMoving) movingIntervalMs else stationaryIntervalMs)
        }

        serviceScope.launch {
            val user = app.container.database.userDao().getUserById(staffId) ?: return@launch
            val nowMs = location.time.takeIf { it > 0L } ?: System.currentTimeMillis()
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
                provider = location.provider ?: "FUSED_GPS",
                nowMs = nowMs
            )

            if (result.isSuccess) {
                app.container.smartFleetCoordinator.processIncomingTelemetryFix(
                    staff = user,
                    vehicleId = vehicleId,
                    vehicleName = vehicleName,
                    businessDate = businessDate,
                    latitude = location.latitude,
                    longitude = location.longitude,
                    accuracyMeters = location.accuracy,
                    speedMps = location.speed,
                    bearing = location.bearing,
                    batteryPercent = batteryPct,
                    isMockLocation = isMock,
                    eventTrigger = eventTrigger,
                    nowMs = nowMs
                )
                if (isInternetConnected(this@StaffDutyLocationService)) {
                    runCatching { app.container.smartFleetCloudSync.syncPendingOfflineGpsQueue() }
                }
            } else if (result.exceptionOrNull()?.message?.contains("active duty", ignoreCase = true) == true) {
                stopTrackingAndSelf()
            }
        }
    }

    private fun readBatteryPercent(): Int {
        return runCatching {
            val bm = getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
            bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)?.takeIf { it in 0..100 } ?: -1
        }.getOrDefault(-1)
    }

    override fun onProviderDisabled(provider: String) {
        if (provider == LocationManager.GPS_PROVIDER) {
            reportIssue("GPS_DISABLED", "GPS was disabled by user during active duty.")
        }
    }

    override fun onProviderEnabled(provider: String) {
        startLocationUpdates(if (currentlyMoving) movingIntervalMs else stationaryIntervalMs)
    }

    @Deprecated("Deprecated in API 29")
    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit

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
            app.container.smartFleetCoordinator.postSmartNotification(
                dedupeKey = "gps_issue_${staffId}_${alertType}_${System.currentTimeMillis() / 300_000L}",
                priority = if (alertType == "PERMISSION_REVOKED" || alertType == "UNEXPECTED_STOP") "HIGH" else "MEDIUM",
                category = "GPS_STOPPED",
                title = "GPS Tracking Alert: $staffName",
                message = message,
                targetRole = "ADMIN_OWNER",
                targetStaffId = staffId,
                vehicleId = vehicleId
            )
        }
    }

    private fun stopTrackingAndSelf() {
        fusedCallback?.let { cb -> runCatching { fusedClient?.removeLocationUpdates(cb) } }
        fusedCallback = null
        runCatching { locationManager?.removeUpdates(this) }
        networkCallback?.let { cb -> runCatching { connectivityManager?.unregisterNetworkCallback(cb) } }
        networkCallback = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        fusedCallback?.let { cb -> runCatching { fusedClient?.removeLocationUpdates(cb) } }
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
        val largeLogo = runCatching {
            val opts = android.graphics.BitmapFactory.Options().apply {
                inScaled = false
                inSampleSize = 2
            }
            android.graphics.BitmapFactory.decodeResource(resources, R.drawable.ic_ca_gas_logo, opts)
        }.getOrNull()
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setLargeIcon(largeLogo)
            .setColor(0xFF1056C7.toInt())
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
        const val ACTION_CAPTURE_DELIVERY_FIX = "com.example.location.CAPTURE_DELIVERY_FIX"
        const val EXTRA_STAFF_ID = "extra_staff_id"
        const val EXTRA_STAFF_NAME = "extra_staff_name"
        const val EXTRA_VEHICLE_ID = "extra_vehicle_id"
        const val EXTRA_VEHICLE_NAME = "extra_vehicle_name"
        const val EXTRA_BUSINESS_DATE = "extra_business_date"
        const val EXTRA_INTERVAL_SEC = "extra_interval_sec"
        const val EXTRA_STATIONARY_INTERVAL_SEC = "extra_stationary_interval_sec"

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
            intervalSeconds: Int = 30,
            stationaryIntervalSeconds: Int = 180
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
                putExtra(EXTRA_STATIONARY_INTERVAL_SEC, stationaryIntervalSeconds)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun captureDeliveryLocationEvent(context: Context) {
            if (!hasLocationPermission(context)) return
            val intent = Intent(context, StaffDutyLocationService::class.java).apply {
                action = ACTION_CAPTURE_DELIVERY_FIX
            }
            runCatching { context.startService(intent) }
        }

        fun stopDutyTracking(context: Context) {
            val intent = Intent(context, StaffDutyLocationService::class.java).apply {
                action = ACTION_STOP_DUTY_TRACKING
            }
            runCatching { context.stopService(intent) }
        }
    }
}
