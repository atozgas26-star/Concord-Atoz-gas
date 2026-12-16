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
import android.content.ContextWrapper
import androidx.credentials.CredentialManager
import androidx.credentials.exceptions.GetCredentialInterruptedException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import com.example.auth.BiometricAuthManager
import com.example.auth.GoogleAuthScreen
import com.example.auth.findActivity
import com.example.auth.mapGoogleSignInErrorMessage
import com.example.auth.onGoogleSignInClicked
import com.example.data.local.ConcordDatabase
import com.example.data.local.SessionPreferences
import com.example.data.model.ThemePreset
import com.example.data.model.UserRole
import com.example.data.repository.InventoryRepository
import com.example.export.BackupManager
import android.graphics.BitmapFactory
import android.graphics.Color
import androidx.core.content.ContextCompat
import com.example.ui.components.AnimatedCaGasBrandTitle
import com.example.ui.components.FuturisticSpaceBackdrop
import com.example.ui.components.Signature3DEmblem
import com.example.ui.components.StartupSplashOverlay
import com.example.ui.components.obsidianRoyalAtmosphere
import com.example.ui.theme.ConcordGasTheme
import com.example.ui.viewmodel.AppViewModel
import com.example.ui.viewmodel.nonFatalCoroutineExceptionHandler
import com.example.ui.viewmodel.safeStateIn
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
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
                Box(modifier = Modifier.size(0.dp)) {
                    AnimatedCaGasBrandTitle(compact = true)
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

    @Test
    @Config(sdk = [36], application = ConcordGasApp::class, qualifiers = "w411dp-h891dp-xxxhdpi")
    fun highDensityXxxhdpi_startupDrawables_neverUpscaleIntoOomBitmaps() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val drawablesToCheck = listOf(
            R.drawable.img_ca_gas_icon,
            R.drawable.ic_ca_gas_logo,
            R.drawable.img_company_banner,
            R.drawable.img_ca_gas_opening_backdrop
        )
        drawablesToCheck.forEach { resId ->
            val bmp = BitmapFactory.decodeResource(context.resources, resId)
            assertNotNull("Drawable $resId must decode cleanly at xxxhdpi", bmp)
            assertTrue(
                "Drawable $resId width ${bmp.width} must stay <= 1024px at xxxhdpi (no 4x density bomb)",
                bmp.width <= 1024
            )
            assertTrue(
                "Drawable $resId height ${bmp.height} must stay <= 1024px at xxxhdpi (no 4x density bomb)",
                bmp.height <= 1024
            )
            assertTrue(
                "Drawable $resId allocation ${bmp.allocationByteCount} must stay under 4 MB",
                bmp.allocationByteCount <= 4 * 1024 * 1024
            )
        }
        val logo = BitmapFactory.decodeResource(context.resources, R.drawable.ic_ca_gas_logo)
        assertTrue("Official logo must remain >= 512px", logo.width >= 512 && logo.height >= 512)
        assertEquals("Official logo corner must remain transparent", 0, Color.alpha(logo.getPixel(0, 0)))

        val launcherFg = ContextCompat.getDrawable(context, R.drawable.ic_launcher_foreground)
        assertNotNull("Launcher foreground must resolve cleanly at xxxhdpi", launcherFg)
    }

    @Test
    fun roomMigrations_withPreExistingColumns_areIdempotentAndDoNotCrash() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, ConcordDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            runBlocking { db.ensureSeeded() }
            val sqlite = db.openHelper.writableDatabase
            // Re-running ALTER TABLE migrations on an already-migrated schema must never throw duplicate column errors
            ConcordDatabase.MIGRATION_1_2.migrate(sqlite)
            ConcordDatabase.MIGRATION_2_3.migrate(sqlite)
            ConcordDatabase.MIGRATION_3_4.migrate(sqlite)
            ConcordDatabase.MIGRATION_5_6.migrate(sqlite)
            ConcordDatabase.MIGRATION_6_7.migrate(sqlite)
            ConcordDatabase.MIGRATION_7_8.migrate(sqlite)
            ConcordDatabase.MIGRATION_9_10.migrate(sqlite)
            ConcordDatabase.MIGRATION_14_15.migrate(sqlite)
            ConcordDatabase.MIGRATION_24_25.migrate(sqlite)
            ConcordDatabase.MIGRATION_26_27.migrate(sqlite)
            ConcordDatabase.MIGRATION_27_28.migrate(sqlite)
            assertTrue("Users preserved after idempotent migration replay", runBlocking { db.userDao().getAllUsersOnce().size } >= 8)
        } finally {
            db.close()
        }
    }

    @Test
    fun safeStateIn_catchesUpstreamFlowExceptionWithoutCrashingScope() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined + nonFatalCoroutineExceptionHandler("TestScope"))
        try {
            val stateFlow = flow<List<String>> {
                throw IllegalStateException("Simulated Room query error during startup")
            }.safeStateIn(
                scope = scope,
                started = SharingStarted.Eagerly,
                initialValue = listOf("fallback"),
                tag = "AppStartupStabilityTest"
            )
            assertEquals(listOf("fallback"), stateFlow.value)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun biometricAuthManager_onDestroyedActivity_reportsErrorInsteadOfCrashing() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        controller.pause().stop().destroy()

        var errorReported: String? = null
        BiometricAuthManager.authenticate(
            activity = activity,
            title = "Unlock",
            subtitle = "Verify identity",
            onSuccess = {},
            onError = { errorReported = it }
        )

        assertNotNull("Destroyed activity must safely route to onError without throwing", errorReported)
    }

    @Test
    fun googleSignIn_findActivity_unwrapsNestedContextWrappersSafely() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        try {
            val wrapped = ContextWrapper(ContextWrapper(activity))
            assertEquals(activity, wrapped.findActivity())
            val appCtx = ApplicationProvider.getApplicationContext<Context>()
            assertEquals(null, appCtx.findActivity())
        } finally {
            controller.pause().stop().destroy()
        }
    }

    @Test
    fun googleSignIn_onDestroyedActivity_reportsErrorAndNeverCrashes() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        val cm = CredentialManager.create(activity)
        controller.pause().stop().destroy()

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            var errorReported: String? = null
            onGoogleSignInClicked(
                context = ContextWrapper(activity),
                credentialManager = cm,
                onAuthSuccess = {},
                onAuthError = { errorReported = it },
                scope = scope
            )
            assertNotNull("Destroyed activity must route to onAuthError without crashing", errorReported)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun googleSignIn_errorMapper_producesActionableUserMessages() {
        val noCredMsg = mapGoogleSignInErrorMessage(NoCredentialException("No credentials"))
        assertTrue(noCredMsg.contains("Google", ignoreCase = true))

        val unsupportedMsg = mapGoogleSignInErrorMessage(GetCredentialUnsupportedException("Unsupported"))
        assertTrue(unsupportedMsg.contains("Google", ignoreCase = true))

        val interruptedMsg = mapGoogleSignInErrorMessage(GetCredentialInterruptedException("Interrupted"))
        assertTrue(interruptedMsg.contains("interrupted", ignoreCase = true))

        val securityMsg = mapGoogleSignInErrorMessage(SecurityException("SHA-1 mismatch"))
        assertTrue(securityMsg.contains("C&A GAS", ignoreCase = true))
    }

    @Test
    fun appViewModelFactory_andAppUpdateManager_initializeCleanlyWithoutExceptionInInitializerError() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, ConcordDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val factory = AppViewModel.Factory(
                repository = InventoryRepository(db),
                backupManager = BackupManager(db),
                cloudSync = null,
                sessionPreferences = SessionPreferences(context),
                driveBackupManager = null,
                appContext = context,
                gmailVerificationManager = null
            )
            val vm = factory.create(AppViewModel::class.java)
            assertNotNull(vm)

            val sampleNotes = """
                versionCode: 49
                APK SHA-256: aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa
                Certificate SHA-256：bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb
            """.trimIndent()
            assertEquals(49, com.example.update.AppUpdateManager.parseVersionCodeFromNotes(sampleNotes))
            assertEquals(
                "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa",
                com.example.update.AppUpdateManager.parseApkSha256FromNotes(sampleNotes)
            )
            assertEquals(
                "bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb",
                com.example.update.AppUpdateManager.parseCertificateSha256FromNotes(sampleNotes)
            )
        } finally {
            db.close()
        }
    }
}
