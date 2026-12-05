package com.example

import android.app.Application
import com.example.auth.GmailVerificationManager
import com.example.data.local.ConcordDatabase
import com.example.data.remote.CloudSyncRepository
import com.example.data.repository.InventoryRepository
import com.example.export.BackupManager
import com.example.export.GoogleDriveBackupManager
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class AppContainer(private val application: Application) {
    val database: ConcordDatabase by lazy { ConcordDatabase.getInstance(application) }
    val firestore: FirebaseFirestore by lazy {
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

    /**
     * Pre-initializes bundled fonts, Room SQLite, Firestore, Auth, and managers off the main thread
     * in gentle staggered steps so MainActivity's SurfaceSyncGroup never stalls (>1000ms).
     */
    suspend fun warmUp() {
        runCatching { androidx.core.content.res.ResourcesCompat.getFont(application, R.font.cairo) }
        kotlinx.coroutines.yield()
        runCatching { androidx.core.content.res.ResourcesCompat.getFont(application, R.font.jetbrains_mono) }
        kotlinx.coroutines.yield()
        runCatching { androidx.core.content.res.ResourcesCompat.getFont(application, R.font.plus_jakarta_sans) }
        kotlinx.coroutines.yield()
        runCatching { sessionPreferences }
        kotlinx.coroutines.yield()
        runCatching { Firebase.auth }
        kotlinx.coroutines.yield()
        runCatching { database }
        kotlinx.coroutines.yield()
        runCatching { firestore }
        kotlinx.coroutines.yield()
        runCatching { cloudSyncRepository }
        kotlinx.coroutines.yield()
        runCatching { repository.initializeDatabase() }
        kotlinx.coroutines.yield()
        runCatching { smartFleetCoordinator }
        runCatching { smartFleetCloudSync }
        runCatching { enterprise4Coordinator }
        runCatching { enterprise4CloudSync }
        runCatching { backupManager }
        runCatching { driveBackupManager }
        runCatching { gmailVerificationManager }
    }
}

class ConcordGasApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
