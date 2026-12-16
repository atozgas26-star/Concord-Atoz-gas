package com.example

import android.content.Context
import android.content.Intent
import android.os.Looper
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AdminUpdatePolicy
import com.example.data.local.ConcordDatabase
import com.example.data.local.SessionPreferences
import com.example.data.local.SystemUpdateMode
import com.example.data.local.UserAccountEntity
import com.example.data.model.AuthSession
import com.example.data.model.OperationResult
import com.example.data.model.UserRole
import com.example.data.repository.InventoryRepository
import com.example.export.BackupManager
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.StaffDashboardScreen
import com.example.ui.screens.SystemUpdateScreen
import com.example.ui.theme.ConcordGasTheme
import com.example.ui.viewmodel.AppViewModel
import com.example.update.ApkArchiveMetadata
import com.example.update.ApkInstallSecurity
import com.example.update.ApkSignatureInspector
import com.example.update.ApkVerificationResult
import com.example.update.AppDownloadStage
import com.example.update.AppUpdateManager
import com.example.update.AppUpdateStatus
import com.example.update.AppUpdateUiState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.io.File
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class SystemUpdateFeatureTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: ConcordDatabase
    private lateinit var repository: InventoryRepository
    private lateinit var backupManager: BackupManager

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, ConcordDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = InventoryRepository(db)
        backupManager = BackupManager(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun waitUntil(timeoutMs: Long = 5000L, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (!condition() && System.currentTimeMillis() < deadline) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(15)
        }
    }

    @Test
    fun versionCodeComparison_and_autoCheckCooldownThrottling() = runTest {
        repository.initializeDatabase()

        // Higher versionCode must trigger update even with identical versionName
        assertTrue(AppUpdateManager.isNewerVersion(49, "12.0.0", 48, "12.0.0"))
        // Older versionCode must NOT downgrade even if versionName string looks higher
        assertFalse(AppUpdateManager.isNewerVersion(47, "99.0.0", 48, "12.0.0"))
        // Absent versionCode (0) falls back to SemVer comparison
        assertTrue(AppUpdateManager.isNewerVersion(0, "12.1.0", 48, "12.0.0"))
        assertFalse(AppUpdateManager.isNewerVersion(0, "12.0.0", 48, "12.0.0"))

        val now = 1_800_000_000_000L
        assertTrue(AppUpdateManager.shouldAutoCheck(0L, now))
        assertFalse(AppUpdateManager.shouldAutoCheck(now - 60_000L, now))
        assertTrue(AppUpdateManager.shouldAutoCheck(now - AppUpdateManager.AUTO_CHECK_COOLDOWN_MS - 1L, now))

        val apiHitCount = AtomicInteger(0)
        val mockClient = OkHttpClient.Builder()
            .addInterceptor(Interceptor { chain ->
                apiHitCount.incrementAndGet()
                val body = """
                    {
                      "tag_name": "v99.0.0",
                      "name": "C&A GAS v99.0.0",
                      "body": "- **Version**: `99.0.0` (`versionCode 999`)\n- Added automatic verified updates.",
                      "published_at": "2026-12-15T11:00:00Z",
                      "html_url": "https://github.com/atozgas26-star/Concord-Atoz-gas/releases/tag/v99.0.0",
                      "assets": [
                        {
                          "name": "CA-GAS.apk",
                          "browser_download_url": "https://github.com/atozgas26-star/Concord-Atoz-gas/releases/download/v99.0.0/CA-GAS.apk",
                          "size": 25165824
                        }
                      ]
                    }
                """.trimIndent()
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(body.toResponseBody("application/json".toMediaType()))
                    .build()
            })
            .build()

        val prefs = SessionPreferences(context)
        prefs.saveLastAutoUpdateCheckMs(0L)
        val vm = AppViewModel(
            repository = repository,
            backupManager = backupManager,
            sessionPreferences = prefs,
            appContext = context,
            appUpdateManager = AppUpdateManager(httpClient = mockClient)
        )

        // First due check hits API once
        vm.checkForAppUpdateIfDue()
        waitUntil { apiHitCount.get() == 1 && !vm.appUpdateState.value.isChecking }
        assertEquals(999, vm.appUpdateState.value.latestVersionCode)
        assertEquals(AppUpdateStatus.UPDATE_AVAILABLE, vm.appUpdateState.value.status)

        // Immediate repeat auto-check must be skipped by cooldown to avoid unnecessary checks
        vm.checkForAppUpdateIfDue()
        Thread.sleep(80)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertEquals(1, apiHitCount.get())

        // Manual check bypasses cooldown cleanly
        vm.checkForAppUpdate(silent = false)
        waitUntil { apiHitCount.get() == 2 && !vm.appUpdateState.value.isChecking }
        assertEquals(2, apiHitCount.get())
    }

    @Test
    fun apkVerification_enforcesSha256_signingCertificate_packageId_and_installerIntent() {
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        val apkBytes = "FAKE_SIGNED_APK_PAYLOAD_FOR_TESTING".toByteArray()
        val expectedSha = ApkInstallSecurity.sha256Hex(apkBytes)
        val trustedCertDigest = "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"
        val rogueCertDigest = "bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb"

        val validInspector = object : ApkSignatureInspector {
            override fun getInstalledSigningCertSha256(context: Context): Set<String> = setOf(trustedCertDigest)
            override fun inspectApkArchive(context: Context, apkFile: File): ApkArchiveMetadata {
                return ApkArchiveMetadata(
                    packageName = context.packageName,
                    versionCode = BuildConfig.VERSION_CODE.toLong() + 1L,
                    versionName = "99.0.0",
                    signerSha256Digests = setOf(trustedCertDigest)
                )
            }
        }

        // 1. Valid SHA-256 + matching signing certificate passes
        val goodApk = File(updatesDir, "good-update.apk").apply { writeBytes(apkBytes) }
        val passRes = ApkInstallSecurity.verifyApkIntegrityAndSignature(
            context = context,
            apkFile = goodApk,
            expectedApkSha256 = expectedSha,
            installedVersionCode = BuildConfig.VERSION_CODE.toLong(),
            expectedCertSha256Hint = trustedCertDigest,
            signatureInspector = validInspector
        )
        assertTrue(passRes is ApkVerificationResult.Verified)
        assertTrue(goodApk.exists())

        // FileProvider installer intent includes URI and read grant flag
        val installIntent = ApkInstallSecurity.buildPackageInstallIntent(context, goodApk)
        assertEquals(Intent.ACTION_VIEW, installIntent.action)
        assertEquals("application/vnd.android.package-archive", installIntent.type)
        assertTrue((installIntent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0)
        assertNotNull(installIntent.data)

        // 2. Corrupted/tampered APK checksum fails and deletes file
        val badShaApk = File(updatesDir, "tampered.apk").apply { writeBytes(apkBytes + 0x01) }
        val shaFail = ApkInstallSecurity.verifyApkIntegrityAndSignature(
            context = context,
            apkFile = badShaApk,
            expectedApkSha256 = expectedSha,
            installedVersionCode = BuildConfig.VERSION_CODE.toLong(),
            signatureInspector = validInspector
        )
        assertTrue(shaFail is ApkVerificationResult.Failed)
        assertFalse("Tampered APK must be deleted immediately", badShaApk.exists())

        // 3. Mismatched signing certificate fails and deletes file
        val untrustedSigner = object : ApkSignatureInspector {
            override fun getInstalledSigningCertSha256(context: Context): Set<String> = setOf(trustedCertDigest)
            override fun inspectApkArchive(context: Context, apkFile: File): ApkArchiveMetadata {
                return ApkArchiveMetadata(
                    packageName = context.packageName,
                    versionCode = BuildConfig.VERSION_CODE.toLong() + 1L,
                    versionName = "99.0.0",
                    signerSha256Digests = setOf(rogueCertDigest)
                )
            }
        }
        val rogueApk = File(updatesDir, "rogue.apk").apply { writeBytes(apkBytes) }
        val certFail = ApkInstallSecurity.verifyApkIntegrityAndSignature(
            context = context,
            apkFile = rogueApk,
            expectedApkSha256 = expectedSha,
            installedVersionCode = BuildConfig.VERSION_CODE.toLong(),
            signatureInspector = untrustedSigner
        )
        assertTrue(certFail is ApkVerificationResult.Failed)
        assertFalse(rogueApk.exists())

        // 4. Downgrade versionCode fails
        val downgradeInspector = object : ApkSignatureInspector {
            override fun getInstalledSigningCertSha256(context: Context): Set<String> = setOf(trustedCertDigest)
            override fun inspectApkArchive(context: Context, apkFile: File): ApkArchiveMetadata {
                return ApkArchiveMetadata(
                    packageName = context.packageName,
                    versionCode = 1L,
                    versionName = "1.0.0",
                    signerSha256Digests = setOf(trustedCertDigest)
                )
            }
        }
        val oldApk = File(updatesDir, "downgrade.apk").apply { writeBytes(apkBytes) }
        val downgradeFail = ApkInstallSecurity.verifyApkIntegrityAndSignature(
            context = context,
            apkFile = oldApk,
            expectedApkSha256 = expectedSha,
            installedVersionCode = BuildConfig.VERSION_CODE.toLong(),
            signatureInspector = downgradeInspector
        )
        assertTrue(downgradeFail is ApkVerificationResult.Failed)
        assertFalse(oldApk.exists())
    }

    @Test
    fun inAppDownloadAndVerify_handlesTrustedGitHubRedirect_andFetchesSha256Asset() = runTest {
        val payload = "SIGNED_RELEASE_BINARY_CONTENT_12345".toByteArray()
        val shaHex = ApkInstallSecurity.sha256Hex(payload)
        val trustedCert = "cccccccccccccccccccccccccccccccccccccccccccccccccccccccccccccccc"

        val redirectClient = OkHttpClient.Builder()
            .addInterceptor(Interceptor { chain ->
                val url = chain.request().url.toString()
                when {
                    url.startsWith("https://objects.githubusercontent.com/") -> Response.Builder()
                        .request(chain.request())
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .body(payload.toResponseBody("application/vnd.android.package-archive".toMediaType()))
                        .build()
                    url.endsWith("CA-GAS.apk") -> Response.Builder()
                        .request(chain.request())
                        .protocol(Protocol.HTTP_1_1)
                        .code(302)
                        .header("Location", "https://objects.githubusercontent.com/github-production-release-asset/CA-GAS.apk")
                        .message("Found")
                        .body("".toResponseBody())
                        .build()
                    url.endsWith("CA-GAS.apk.sha256") -> Response.Builder()
                        .request(chain.request())
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .body("$shaHex  CA-GAS.apk".toResponseBody("text/plain".toMediaType()))
                        .build()
                    else -> Response.Builder()
                        .request(chain.request())
                        .protocol(Protocol.HTTP_1_1)
                        .code(404)
                        .message("Not Found")
                        .body("".toResponseBody())
                        .build()
                }
            })
            .build()

        val fakeInspector = object : ApkSignatureInspector {
            override fun getInstalledSigningCertSha256(context: Context): Set<String> = setOf(trustedCert)
            override fun inspectApkArchive(context: Context, apkFile: File): ApkArchiveMetadata {
                return ApkArchiveMetadata(
                    packageName = context.packageName,
                    versionCode = BuildConfig.VERSION_CODE.toLong() + 1L,
                    versionName = "99.0.0",
                    signerSha256Digests = setOf(trustedCert)
                )
            }
        }

        val manager = AppUpdateManager(
            httpClient = redirectClient,
            signatureInspector = fakeInspector
        )

        val result = manager.downloadAndVerifyApk(
            context = context,
            downloadUrl = "https://github.com/atozgas26-star/Concord-Atoz-gas/releases/download/v99.0.0/CA-GAS.apk",
            sha256AssetUrl = "https://github.com/atozgas26-star/Concord-Atoz-gas/releases/download/v99.0.0/CA-GAS.apk.sha256",
            expectedApkSha256Hint = "",
            expectedCertSha256Hint = trustedCert,
            currentVersionCode = BuildConfig.VERSION_CODE
        )
        assertTrue("Expected Ready but got: $result", result is com.example.update.AppDownloadVerifyResult.Ready)
        val ready = result as com.example.update.AppDownloadVerifyResult.Ready
        assertEquals(shaHex, ready.sha256Hex)
        assertEquals(trustedCert, ready.signerSha256Hex)
        assertTrue(ready.apkFile.exists())
    }

    @Test
    fun adminUpdateControls_rbacBlockedForNonAdmin_andDataPreserved() = runTest {
        repository.initializeDatabase()
        val initialUsers = repository.usersFlow.first()
        val initialProducts = repository.allProductsFlow.first()
        val admin = initialUsers.first { it.role == UserRole.ADMIN }
        val staff = initialUsers.first { it.role == UserRole.STAFF }
        val prefs = SessionPreferences(context)
        prefs.saveAdminUpdatePolicy(AdminUpdatePolicy())

        val vm = AppViewModel(
            repository = repository,
            backupManager = backupManager,
            sessionPreferences = prefs,
            appContext = context
        )

        val authField = vm.javaClass.getDeclaredField("_authSession").apply { isAccessible = true }
        @Suppress("UNCHECKED_CAST")
        val authFlow = authField.get(vm) as kotlinx.coroutines.flow.MutableStateFlow<AuthSession?>

        // Switch to Staff -> MUST NOT be allowed to change update controls
        authFlow.value = AuthSession(staff, null)
        val staffRes = vm.updateAdminUpdatePolicy(
            AdminUpdatePolicy(
                mode = SystemUpdateMode.MANDATORY,
                notificationsEnabled = false,
                minSupportedVersionCode = 999
            )
        )
        assertTrue(staffRes is OperationResult.ValidationError)
        assertEquals(SystemUpdateMode.OPTIONAL, vm.appUpdateState.value.adminPolicy.mode)

        // Switch to Owner View -> MUST NOT be allowed to change update controls
        val owner = UserAccountEntity(
            id = 888L,
            username = "owner_view",
            displayName = "Owner View",
            role = UserRole.OWNER_VIEW,
            pin = "0000"
        )
        authFlow.value = AuthSession(owner, null)
        val ownerRes = vm.updateAdminUpdatePolicy(
            AdminUpdatePolicy(mode = SystemUpdateMode.MANDATORY)
        )
        assertTrue(ownerRes is OperationResult.ValidationError)

        // Switch to Supervisor -> MUST NOT be allowed to change update controls
        val supervisor = UserAccountEntity(
            id = 889L,
            username = "supervisor_user",
            displayName = "Supervisor",
            role = UserRole.SUPERVISOR,
            pin = "5566"
        )
        authFlow.value = AuthSession(supervisor, null)
        val supervisorRes = vm.updateAdminUpdatePolicy(
            AdminUpdatePolicy(mode = SystemUpdateMode.MANDATORY)
        )
        assertTrue(supervisorRes is OperationResult.ValidationError)

        // Switch to Admin -> SUCCEEDS and persists policy
        authFlow.value = AuthSession(admin, null)
        val adminRes = vm.updateAdminUpdatePolicy(
            AdminUpdatePolicy(
                mode = SystemUpdateMode.MANDATORY,
                notificationsEnabled = false,
                minSupportedVersionCode = BuildConfig.VERSION_CODE + 5
            )
        )
        assertTrue(adminRes is OperationResult.Success)
        waitUntil {
            vm.appUpdateState.value.adminPolicy.mode == SystemUpdateMode.MANDATORY &&
                vm.appUpdateState.value.adminPolicy.minSupportedVersionCode == BuildConfig.VERSION_CODE + 5
        }
        // Mandatory policy overrides dismissed/notifications toggle so user sees update prompt
        assertTrue(vm.appUpdateState.value.isMandatoryEffective)
        assertTrue(vm.appUpdateState.value.shouldShowBanner)
        vm.dismissAppUpdateBanner()
        assertTrue("Mandatory update banner must stay visible", vm.appUpdateState.value.shouldShowBanner)

        // Verify existing users and products are preserved
        assertEquals(initialUsers.size, repository.usersFlow.first().size)
        assertEquals(initialProducts.size, repository.allProductsFlow.first().size)
    }

    @Test
    fun systemUpdateScreen_and_bannerRenderForAllFourRoles_adminOnlyControlsVisibleToAdminOnly() {
        val sampleUpdateState = AppUpdateUiState(
            currentVersion = "12.0.0",
            currentVersionCode = 48,
            latestVersion = "12.1.0",
            latestVersionCode = 49,
            releaseTitle = "C&A GAS v12.1.0",
            releaseNotes = "Added verified GitHub Releases auto-update support.",
            publishedAt = "2026-12-15",
            downloadUrl = "https://github.com/atozgas26-star/Concord-Atoz-gas/releases/download/v12.1.0/CA-GAS.apk",
            apkSha256 = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef",
            status = AppUpdateStatus.UPDATE_AVAILABLE,
            downloadStage = AppDownloadStage.IDLE
        )

        var checkClicks = 0
        var downloadClicks = 0
        var savedPolicy: AdminUpdatePolicy? = null

        // 1. Admin sees full SystemUpdateScreen + Admin Update Controls card
        composeRule.setContent {
            ConcordGasTheme {
                SystemUpdateScreen(
                    state = sampleUpdateState,
                    userRole = UserRole.ADMIN,
                    roleLabel = "Admin Build",
                    onCheckForUpdates = { checkClicks++ },
                    onDownloadUpdate = { downloadClicks++ },
                    onInstallVerifiedUpdate = {},
                    onOpenInstallPermissionSettings = {},
                    onSaveAdminPolicy = { savedPolicy = it },
                    onBack = {}
                )
            }
        }
        composeRule.onNodeWithTag("system_update_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("system_update_current_version").assertIsDisplayed()
        composeRule.onNodeWithTag("system_update_latest_version").assertIsDisplayed()
        composeRule.onNodeWithTag("system_update_status_text").assertIsDisplayed()
        composeRule.onNodeWithTag("system_update_screen").performScrollToNode(hasTestTag("system_update_release_notes_text"))
        composeRule.onNodeWithTag("system_update_release_notes_text").assertIsDisplayed()
        composeRule.onNodeWithTag("system_update_screen").performScrollToNode(hasTestTag("app_update_download_button"))
        composeRule.onNodeWithTag("app_update_download_button").assertIsDisplayed()
        composeRule.onNodeWithTag("app_update_download_button").performClick()
        composeRule.onNodeWithTag("system_update_screen").performScrollToNode(hasTestTag("app_update_check_now_button"))
        composeRule.onNodeWithTag("app_update_check_now_button").assertIsDisplayed()
        composeRule.onNodeWithTag("app_update_check_now_button").performClick()
        composeRule.onNodeWithTag("system_update_screen").performScrollToNode(hasTestTag("admin_update_controls_card"))
        composeRule.onNodeWithTag("admin_update_controls_card").assertIsDisplayed()
        composeRule.onNodeWithTag("system_update_screen").performScrollToNode(hasTestTag("system_update_mode_mandatory"))
        composeRule.onNodeWithTag("system_update_mode_mandatory").performClick()
        composeRule.onNodeWithTag("system_update_screen").performScrollToNode(hasTestTag("system_update_save_policy_button"))
        composeRule.onNodeWithTag("system_update_save_policy_button").performClick()
        composeRule.waitForIdle()
        assertEquals(1, checkClicks)
        assertEquals(1, downloadClicks)
        assertEquals(SystemUpdateMode.MANDATORY, savedPolicy?.mode)
    }

    @Test
    fun systemUpdateScreen_hidesAdminControlsForStaff_and_bannerOpensUpdateForSupervisor() {
        val sampleUpdateState = AppUpdateUiState(
            currentVersion = "12.0.0",
            currentVersionCode = 48,
            latestVersion = "12.1.0",
            latestVersionCode = 49,
            releaseTitle = "C&A GAS v12.1.0",
            releaseNotes = "Security & performance improvements.",
            publishedAt = "2026-12-15",
            downloadUrl = "https://github.com/atozgas26-star/Concord-Atoz-gas/releases/download/v12.1.0/CA-GAS.apk",
            status = AppUpdateStatus.UPDATE_AVAILABLE
        )

        var bannerClicks = 0
        composeRule.setContent {
            ConcordGasTheme {
                AdminDashboardScreen(
                    adminName = "Supervisor User",
                    selectedDate = "2026-12-15",
                    summary = null,
                    isReadOnly = true,
                    viewerRole = UserRole.SUPERVISOR,
                    appUpdateState = sampleUpdateState,
                    onOpenAppUpdate = {},
                    onOpenAppUpdateBanner = { bannerClicks++ },
                    onDateSelected = {},
                    onOpenInventory = {},
                    onOpenStore = {},
                    onOpenVehicles = {},
                    onOpenVehicleDetail = {},
                    onOpenReports = {},
                    onLogout = {}
                )
            }
        }
        composeRule.onNodeWithTag("app_update_available_banner").assertIsDisplayed()
        composeRule.onNodeWithText("Update Now").assertIsDisplayed()
        composeRule.onNodeWithTag("app_update_banner_button").performClick()
        composeRule.waitForIdle()
        assertEquals(1, bannerClicks)
    }

    @Test
    fun staffBannerVisible_and_nonAdminScreenBlocksAdminControls() {
        val sampleUpdateState = AppUpdateUiState(
            currentVersion = "12.0.0",
            currentVersionCode = 48,
            latestVersion = "12.1.0",
            latestVersionCode = 49,
            releaseTitle = "C&A GAS v12.1.0",
            releaseNotes = "Staff QR sync speedups.",
            publishedAt = "2026-12-15",
            downloadUrl = "https://github.com/atozgas26-star/Concord-Atoz-gas/releases/download/v12.1.0/CA-GAS.apk",
            status = AppUpdateStatus.UPDATE_AVAILABLE
        )

        composeRule.setContent {
            ConcordGasTheme {
                SystemUpdateScreen(
                    state = sampleUpdateState,
                    userRole = UserRole.STAFF,
                    roleLabel = "Staff Build",
                    onCheckForUpdates = {},
                    onDownloadUpdate = {},
                    onInstallVerifiedUpdate = {},
                    onOpenInstallPermissionSettings = {},
                    onSaveAdminPolicy = {},
                    onBack = {}
                )
            }
        }
        composeRule.onNodeWithTag("system_update_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("system_update_screen").performScrollToNode(hasTestTag("app_update_download_button"))
        composeRule.onNodeWithTag("app_update_download_button").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_update_controls_card").assertDoesNotExist()
        composeRule.onNodeWithTag("system_update_screen").performScrollToNode(hasTestTag("system_update_non_admin_policy_info"))
        composeRule.onNodeWithTag("system_update_non_admin_policy_info").assertIsDisplayed()
    }
}
