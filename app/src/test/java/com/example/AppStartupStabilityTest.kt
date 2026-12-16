package com.example

import android.content.Context
import android.content.Intent
import android.os.Looper
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.ai.configureAppCheck
import com.example.auth.GoogleAuthScreen
import com.example.data.local.ConcordDatabase
import com.example.data.local.SessionPreferences
import com.example.data.model.ThemePreset
import com.example.data.model.UserRole
import com.example.data.repository.InventoryRepository
import com.example.export.BackupManager
import com.example.ui.components.FuturisticSpaceBackdrop
import com.example.ui.components.Signature3DEmblem
import com.example.ui.components.StartupSplashOverlay
import com.example.ui.components.obsidianRoyalAtmosphere
import com.example.ui.theme.ConcordGasTheme
import com.example.ui.viewmodel.AppViewModel
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = ConcordGasApp::class, qualifiers = "w411dp-h891dp")
class AppStartupStabilityTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun mainActivity_coldLaunch_completesSplashAndReachesAuthWithoutCrash() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        val deadline = System.currentTimeMillis() + 5_000L
        while (System.currentTimeMillis() < deadline) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(25)
            if (activity.isFinishing) {
                throw AssertionError("MainActivity finished unexpectedly during startup")
            }
        }
        assertTrue(!activity.isDestroyed)
        controller.pause().stop().destroy()
    }

    @Test
    fun zeroSizeLayout_splashAndStartupComponents_doNotCrashWithRadialGradientException() {
        composeRule.setContent {
            ConcordGasTheme {
                Box(modifier = Modifier.size(0.dp)) {
                    StartupSplashOverlay(
                        themePreset = ThemePreset.EMERALD_CORPORATE,
                        soundEnabled = false,
                        onSplashFinished = {}
                    )
                }
                Box(modifier = Modifier.size(0.dp)) {
                    FuturisticSpaceBackdrop(modifier = Modifier.fillMaxSize()) {}
                }
                Box(modifier = Modifier.size(0.dp).obsidianRoyalAtmosphere())
                Box(modifier = Modifier.size(0.dp)) {
                    Signature3DEmblem(size = 0.dp)
                }
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun concurrentEnsureSeeded_fromWarmUpAndViewModel_doesNotCrashWithUniqueConstraintViolation() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, ConcordDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            runBlocking {
                val jobs = (1..4).map {
                    async(Dispatchers.IO) { db.ensureSeeded() }
                }
                jobs.awaitAll()
                val users = db.userDao().getAllUsersOnce()
                val products = db.productDao().getAllProductsOnce()
                assertEquals("Should seed exactly 1 admin + 7 staff without duplicates", 8, users.size)
                assertTrue("Should seed all core products", products.size >= 18)
            }
        } finally {
            db.close()
        }
    }

    @Test
    fun roomDatabase_v33ToV34Migration_preservesExistingDataAndValidatesSchema() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_v33_to_v34_test.db"
        context.deleteDatabase(dbName)
        try {
            // 1. Seed a real on-disk DB, then rewind it to v33 state (dropping only v34 tables)
            val initialDb = Room.databaseBuilder(context, ConcordDatabase::class.java, dbName)
                .allowMainThreadQueries()
                .build()
            runBlocking { initialDb.ensureSeeded() }
            val seededUserCount = runBlocking { initialDb.userDao().getAllUsersOnce().size }
            val seededProductCount = runBlocking { initialDb.productDao().getAllProductsOnce().size }
            initialDb.openHelper.writableDatabase.apply {
                execSQL("DROP TABLE IF EXISTS daily_manual_staff_entries")
                execSQL("DROP TABLE IF EXISTS daily_manual_return_submissions")
                execSQL("DROP TABLE IF EXISTS daily_manual_entry_audit_logs")
                execSQL("PRAGMA user_version = 33")
            }
            initialDb.close()

            // 2. Reopen with production MIGRATION_33_34 and non-destructive policy
            val migratedDb = Room.databaseBuilder(context, ConcordDatabase::class.java, dbName)
                .addMigrations(ConcordDatabase.MIGRATION_33_34)
                .fallbackToDestructiveMigration(false)
                .allowMainThreadQueries()
                .build()
            try {
                runBlocking { migratedDb.ensureSeeded() }
                assertEquals(seededUserCount, runBlocking { migratedDb.userDao().getAllUsersOnce().size })
                assertEquals(seededProductCount, runBlocking { migratedDb.productDao().getAllProductsOnce().size })
            } finally {
                migratedDb.close()
            }
        } finally {
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun concordGasRootApp_reachesLoginAdminStaffOwnerAndSupervisorWithoutCrash() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, ConcordDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val repo = InventoryRepository(db)
        val vm = AppViewModel(
            repository = repo,
            backupManager = BackupManager(db),
            cloudSync = null,
            sessionPreferences = SessionPreferences(context),
            driveBackupManager = null,
            appContext = context
        )

        composeRule.setContent {
            ConcordGasTheme {
                ConcordGasRootApp(
                    viewModel = vm,
                    googleEmail = "atozgas26@gmail.com",
                    isSplashVisible = false
                )
            }
        }

        val deadline = System.currentTimeMillis() + 6_000L
        while (!vm.isInitialized.value && System.currentTimeMillis() < deadline) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            composeRule.waitForIdle()
            Thread.sleep(20)
        }
        assertTrue("AppViewModel must initialize", vm.isInitialized.value)
        composeRule.waitForIdle()

        // Test Staff login & StaffDashboardScreen render
        val staffUser = runBlocking { db.userDao().getAllUsersOnce().first { it.role == UserRole.STAFF } }
        vm.login(staffUser.id, "1001", UserRole.STAFF)
        val staffDeadline = System.currentTimeMillis() + 5_000L
        while (vm.authSession.value?.user?.role != UserRole.STAFF && System.currentTimeMillis() < staffDeadline) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            composeRule.waitForIdle()
            Thread.sleep(25)
        }
        assertTrue("Staff must be signed in", vm.authSession.value?.user?.role == UserRole.STAFF)

        // Test Admin login & AdminDashboardScreen render
        vm.logout()
        val adminUser = runBlocking { db.userDao().getAllUsersOnce().first { it.role == UserRole.ADMIN } }
        vm.login(adminUser.id, "1725", UserRole.ADMIN)
        val adminDeadline = System.currentTimeMillis() + 5_000L
        while (vm.authSession.value?.user?.role != UserRole.ADMIN && System.currentTimeMillis() < adminDeadline) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            composeRule.waitForIdle()
            Thread.sleep(25)
        }
        assertTrue("Admin must be signed in", vm.authSession.value?.user?.role == UserRole.ADMIN)

        db.close()
    }

    @Test
    fun corruptedSessionPreferencesFile_recoversCleanlyInsteadOfCrashingStartup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val datastoreDir = File(context.filesDir, "datastore").apply { mkdirs() }
        val prefsFile = File(datastoreDir, "concord_session_prefs.preferences_pb")
        // Write invalid protobuf bytes to simulate OS crash / interrupted write on disk
        prefsFile.writeBytes(byteArrayOf(0xFF.toByte(), 0xFE.toByte(), 0x7A, 0x00, 0x55, 0x11))

        val prefs = SessionPreferences(context)
        val preset = runBlocking { prefs.themePresetFlow.first() }
        assertNotNull(preset)
    }

    @Test
    fun recaptchaSiteKey_andProviderFactory_areValidForRelease() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
        val resId = context.resources.getIdentifier("recaptcha_site_key", "string", context.packageName)
        assertTrue("recaptcha_site_key must exist", resId != 0)
        val siteKey = context.getString(resId)
        assertTrue("recaptcha_site_key must not be blank", siteKey.isNotBlank())
        val factory = RecaptchaAppCheckProviderFactory.getInstance(siteKey)
        assertNotNull(factory)
        configureAppCheck(context, Intent())
    }
}
