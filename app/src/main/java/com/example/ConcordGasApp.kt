package com.example

import android.app.Application
import android.util.Log
import com.example.auth.GmailVerificationManager
import com.example.data.local.ConcordDatabase
import com.example.data.remote.CloudSyncRepository
import com.example.data.repository.InventoryRepository
import com.example.export.BackupManager
import com.example.export.GoogleDriveBackupManager
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException

private const val APP_TAG = "ConcordGasApp"

class AppContainer(private val application: Application) {
    val database: ConcordDatabase by lazy { ConcordDatabase.getInstance(application) }
    val firestore: FirebaseFirestore by lazy {
        if (FirebaseApp.getApps(application).isEmpty()) {
            runCatching { FirebaseApp.initializeApp(application) }
        }
        FirebaseFirestore.getInstance(application.getString(R.string.firestore_database_id))
    }
    val cloudSyncRepository: CloudSyncRepository by lazy {
        CloudSyncRepository(firestore, database)
    }
    val sessionPreferences: com.example.data.local.SessionPreferences by lazy {
        com.example.data.local.SessionPreferences(application)
    }
    val repository: InventoryRepository by lazy {
        InventoryRepository(database, cloudSyncRepository)
    }
    val nextUpdateCoordinator: com.example.data.repository.NextUpdateCoordinator by lazy {
        repository.nextUpdateCoordinator
    }
    val smartFleetCoordinator: com.example.data.repository.SmartFleetCoordinator by lazy {
        repository.smartFleetCoordinator
    }
    val smartFleetCloudSync: com.example.data.remote.SmartFleetCloudSync by lazy {
        com.example.data.remote.SmartFleetCloudSync(firestore, database, cloudSyncRepository)
    }
    val enterprise4Coordinator: com.example.data.repository.Enterprise4Coordinator by lazy {
        repository.enterprise4Coordinator
    }
    val enterprise4CloudSync: com.example.data.remote.Enterprise4CloudSync by lazy {
        com.example.data.remote.Enterprise4CloudSync(firestore, database, cloudSyncRepository)
    }
    val backupManager: BackupManager by lazy { BackupManager(database) }
    val driveBackupManager: GoogleDriveBackupManager by lazy { GoogleDriveBackupManager(application) }
    val gmailVerificationManager: GmailVerificationManager by lazy { GmailVerificationManager(application) }

    private suspend inline fun safeWarmStep(stepName: String, block: suspend () -> Unit) {
        try {
            block()
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Log.w(APP_TAG, "Non-fatal warm-up error in $stepName", t)
        }
    }

    private val warmUpStarted = java.util.concurrent.atomic.AtomicBoolean(false)

    /**
     * Pre-initializes bundled fonts, Room SQLite, Firestore, Auth, and managers off the main thread
     * in gentle staggered steps so MainActivity's SurfaceSyncGroup never stalls (>1000ms).
     */
    suspend fun warmUp() {
        if (!warmUpStarted.compareAndSet(false, true)) return
        val previousPriority = runCatching {
            android.os.Process.getThreadPriority(android.os.Process.myTid())
        }.getOrNull()
        runCatching {
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND)
        }
        try {
            safeWarmStep("font_cairo") { androidx.core.content.res.ResourcesCompat.getFont(application, R.font.cairo) }
            kotlinx.coroutines.delay(20)
            safeWarmStep("font_mono") { androidx.core.content.res.ResourcesCompat.getFont(application, R.font.jetbrains_mono) }
            kotlinx.coroutines.delay(20)
            safeWarmStep("font_jakarta") { androidx.core.content.res.ResourcesCompat.getFont(application, R.font.plus_jakarta_sans) }
            kotlinx.coroutines.delay(20)
            safeWarmStep("session_prefs") { sessionPreferences }
            kotlinx.coroutines.delay(20)
            safeWarmStep("firebase_auth") {
                if (FirebaseApp.getApps(application).isEmpty()) {
                    FirebaseApp.initializeApp(application)
                }
                Firebase.auth
            }
            kotlinx.coroutines.delay(25)
            safeWarmStep("database") { database }
            kotlinx.coroutines.delay(25)
            safeWarmStep("firestore") { firestore }
            kotlinx.coroutines.delay(25)
            safeWarmStep("cloud_sync") { cloudSyncRepository }
            kotlinx.coroutines.delay(25)
            safeWarmStep("init_db") { repository.initializeDatabase() }
            kotlinx.coroutines.delay(20)
            safeWarmStep("smart_fleet") { smartFleetCoordinator }
            safeWarmStep("smart_fleet_sync") { smartFleetCloudSync }
            safeWarmStep("enterprise4") { enterprise4Coordinator }
            safeWarmStep("enterprise4_sync") { enterprise4CloudSync }
            safeWarmStep("backup_manager") { backupManager }
            safeWarmStep("drive_backup") { driveBackupManager }
            safeWarmStep("gmail_verification") { gmailVerificationManager }
        } finally {
            if (previousPriority != null) {
                runCatching { android.os.Process.setThreadPriority(previousPriority) }
            }
        }
    }
}

class ConcordGasApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        try {
            if (FirebaseApp.getApps(this).isEmpty()) {
                FirebaseApp.initializeApp(this)
            }
        } catch (t: Throwable) {
            Log.e(APP_TAG, "Deferred FirebaseApp initialization failed in Application.onCreate", t)
        }
        container = AppContainer(this)
    }
}
