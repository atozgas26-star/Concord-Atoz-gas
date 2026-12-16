package com.example.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.BuildConfig
import com.example.data.local.AdminUpdatePolicy
import com.example.data.local.SystemUpdateMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.URI
import java.util.Locale
import java.util.concurrent.TimeUnit

enum class AppUpdateStatus {
    IDLE,
    UP_TO_DATE,
    UPDATE_AVAILABLE,
    ERROR
}

enum class AppDownloadStage {
    IDLE,
    DOWNLOADING,
    VERIFYING,
    READY_TO_INSTALL,
    NEEDS_INSTALL_PERMISSION,
    INSTALLING,
    VERIFICATION_FAILED,
    DOWNLOAD_ERROR
}

data class AppUpdateUiState(
    val currentVersion: String = BuildConfig.VERSION_NAME,
    val currentVersionCode: Int = BuildConfig.VERSION_CODE,
    val latestVersion: String = "",
    val latestVersionCode: Int = 0,
    val releaseTitle: String = "",
    val releaseNotes: String = "",
    val publishedAt: String = "",
    val downloadUrl: String = AppUpdateManager.DEFAULT_RELEASES_PAGE_URL,
    val sha256AssetUrl: String = "",
    val apkSha256: String = "",
    val expectedCertSha256: String = "",
    val isMandatoryRelease: Boolean = false,
    val releasePageUrl: String = AppUpdateManager.DEFAULT_RELEASES_PAGE_URL,
    val apkSizeMb: Double? = null,
    val isChecking: Boolean = false,
    val status: AppUpdateStatus = AppUpdateStatus.IDLE,
    val errorMessage: String? = null,
    val lastCheckedAtMs: Long = 0L,
    val bannerDismissed: Boolean = false,
    val adminPolicy: AdminUpdatePolicy = AdminUpdatePolicy(),
    val downloadStage: AppDownloadStage = AppDownloadStage.IDLE,
    val downloadProgressPct: Int = 0,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val verifiedApkPath: String? = null,
    val verifiedSha256: String = "",
    val verifiedSignerSha256: String = "",
    val downloadErrorMessage: String? = null
) {
    val isBelowMinSupportedVersion: Boolean
        get() = adminPolicy.minSupportedVersionCode > 0 &&
            currentVersionCode < adminPolicy.minSupportedVersionCode

    val isMandatoryEffective: Boolean
        get() = isBelowMinSupportedVersion ||
            (status == AppUpdateStatus.UPDATE_AVAILABLE &&
                (adminPolicy.mode == SystemUpdateMode.MANDATORY || isMandatoryRelease))

    val hasDownloadableApkAsset: Boolean
        get() = AppUpdateManager.isTrustedApkAssetUrl(downloadUrl)

    val shouldShowBanner: Boolean
        get() {
            if (isBelowMinSupportedVersion && status != AppUpdateStatus.UP_TO_DATE) return true
            if (status != AppUpdateStatus.UPDATE_AVAILABLE) return false
            if (isMandatoryEffective) return true
            return adminPolicy.notificationsEnabled && !bannerDismissed
        }
}

sealed class AppUpdateCheckResult {
    data class Success(
        val currentVersion: String,
        val currentVersionCode: Int,
        val latestVersion: String,
        val latestVersionCode: Int,
        val isUpdateAvailable: Boolean,
        val releaseTitle: String,
        val releaseNotes: String,
        val publishedAt: String,
        val downloadUrl: String,
        val sha256AssetUrl: String,
        val apkSha256: String,
        val expectedCertSha256: String,
        val isMandatoryRelease: Boolean,
        val releasePageUrl: String,
        val apkSizeMb: Double?
    ) : AppUpdateCheckResult()

    data class Error(val message: String) : AppUpdateCheckResult()
}

sealed class AppDownloadVerifyResult {
    data class Ready(
        val apkFile: File,
        val sha256Hex: String,
        val signerSha256Hex: String,
        val versionCode: Long,
        val versionName: String
    ) : AppDownloadVerifyResult()

    data class Failed(
        val message: String,
        val isSecurityFailure: Boolean = false
    ) : AppDownloadVerifyResult()
}

/**
 * Automatic System Update manager for Concord & Atoz Gas Trading LLC (C&A GAS).
 * Integrates with official GitHub Releases (atozgas26-star/Concord-Atoz-gas),
 * compares versionCode & SemVer, enforces trusted HTTPS release/CDN URLs,
 * downloads the signed APK in-app, verifies SHA-256 + signing certificate,
 * and hands off to the official Android Package Installer.
 */
class AppUpdateManager(
    httpClient: OkHttpClient? = null,
    private val latestReleaseApiUrl: String = DEFAULT_LATEST_API_URL,
    private val signatureInspector: ApkSignatureInspector = AndroidApkSignatureInspector
) {
    private val resolvedHttpClient: OkHttpClient by lazy { httpClient ?: defaultClient() }

    suspend fun checkForUpdate(
        currentVersionName: String = BuildConfig.VERSION_NAME,
        currentVersionCode: Int = BuildConfig.VERSION_CODE
    ): AppUpdateCheckResult = withContext(Dispatchers.IO) {
        val currentClean = normalizeVersion(currentVersionName).ifBlank { "1.0.0" }
        try {
            val request = Request.Builder()
                .url(latestReleaseApiUrl)
                .header("Accept", "application/vnd.github+json")
                .header("X-GitHub-Api-Version", "2022-11-28")
                .header("User-Agent", "CA-Gas-Android/$currentClean")
                .get()
                .build()

            resolvedHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    val reason = when (response.code) {
                        404 -> "No published release found yet."
                        403, 429 -> "Update check rate limit reached. Please try again in a few minutes."
                        else -> "Update server returned HTTP ${response.code}."
                    }
                    return@withContext AppUpdateCheckResult.Error(reason)
                }

                val rawBody = response.body?.string().orEmpty()
                if (rawBody.isBlank()) {
                    return@withContext AppUpdateCheckResult.Error("Empty response from update server.")
                }

                val json = JSONObject(rawBody)
                val tagName = json.optString("tag_name", "").trim()
                if (tagName.isBlank()) {
                    return@withContext AppUpdateCheckResult.Error("Latest release tag is missing.")
                }

                val latestClean = normalizeVersion(tagName)
                val releaseTitle = json.optString("name", "").trim().ifBlank { "C&A GAS v$latestClean" }
                val releaseNotes = json.optString("body", "").trim()
                val publishedAt = json.optString("published_at", "").trim().take(10)

                val candidateHtmlUrl = json.optString("html_url", "").trim()
                val safeReleasePageUrl = if (isTrustedReleaseUrl(candidateHtmlUrl)) {
                    candidateHtmlUrl
                } else {
                    DEFAULT_RELEASES_PAGE_URL
                }

                var safeDownloadUrl = safeReleasePageUrl
                var safeSha256AssetUrl = ""
                var apkSizeMb: Double? = null
                val assets = json.optJSONArray("assets")
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val asset = assets.optJSONObject(i) ?: continue
                        val assetName = asset.optString("name", "").trim()
                        val lowerName = assetName.lowercase(Locale.US)
                        val candidateDownloadUrl = asset.optString("browser_download_url", "").trim()
                        if (!isTrustedReleaseUrl(candidateDownloadUrl)) continue

                        if (lowerName.endsWith(".apk") && !isTrustedApkAssetUrl(safeDownloadUrl)) {
                            safeDownloadUrl = candidateDownloadUrl
                            val bytes = asset.optLong("size", 0L)
                            if (bytes > 0L) {
                                apkSizeMb = (bytes.toDouble() / (1024.0 * 1024.0))
                            }
                        } else if (lowerName.endsWith(".sha256") || lowerName == "sha256sums.txt") {
                            safeSha256AssetUrl = candidateDownloadUrl
                        }
                    }
                }

                val parsedVersionCode = parseVersionCodeFromNotes(releaseNotes)
                val parsedApkSha256 = parseApkSha256FromNotes(releaseNotes).orEmpty()
                val parsedCertSha256 = parseCertificateSha256FromNotes(releaseNotes).orEmpty()
                val isMandatoryHint = releaseNotes.contains("[MANDATORY]", ignoreCase = true)

                val isUpdateAvailable = isNewerVersion(
                    remoteVersionCode = parsedVersionCode,
                    remoteVersionName = latestClean,
                    currentVersionCode = currentVersionCode,
                    currentVersionName = currentClean
                )

                AppUpdateCheckResult.Success(
                    currentVersion = currentClean,
                    currentVersionCode = currentVersionCode,
                    latestVersion = latestClean,
                    latestVersionCode = parsedVersionCode,
                    isUpdateAvailable = isUpdateAvailable,
                    releaseTitle = releaseTitle,
                    releaseNotes = releaseNotes,
                    publishedAt = publishedAt,
                    downloadUrl = safeDownloadUrl,
                    sha256AssetUrl = safeSha256AssetUrl,
                    apkSha256 = parsedApkSha256,
                    expectedCertSha256 = parsedCertSha256,
                    isMandatoryRelease = isMandatoryHint,
                    releasePageUrl = safeReleasePageUrl,
                    apkSizeMb = apkSizeMb
                )
            }
        } catch (e: Exception) {
            AppUpdateCheckResult.Error(
                e.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "Unable to reach update server. Check internet connection."
            )
        }
    }

    suspend fun downloadAndVerifyApk(
        context: Context,
        downloadUrl: String,
        sha256AssetUrl: String,
        expectedApkSha256Hint: String,
        expectedCertSha256Hint: String,
        currentVersionCode: Int = BuildConfig.VERSION_CODE,
        onProgress: (downloadedBytes: Long, totalBytes: Long, progressPct: Int) -> Unit = { _, _, _ -> }
    ): AppDownloadVerifyResult = withContext(Dispatchers.IO) {
        if (!isTrustedApkAssetUrl(downloadUrl)) {
            return@withContext AppDownloadVerifyResult.Failed(
                "APK download URL is not a trusted C&A GAS GitHub Release asset."
            )
        }

        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        updatesDir.listFiles()?.forEach { old ->
            if (old.name.endsWith(".tmp") || old.name.endsWith(".apk")) {
                old.delete()
            }
        }

        val tempApk = File(updatesDir, "CA-GAS-update.apk.tmp")
        val finalApk = File(updatesDir, "CA-GAS-update.apk")

        try {
            val resolvedSha256 = ApkInstallSecurity.normalizeSha256(expectedApkSha256Hint)
                ?: fetchSha256FromAsset(sha256AssetUrl)

            if (resolvedSha256 == null) {
                return@withContext AppDownloadVerifyResult.Failed(
                    message = "Published SHA-256 checksum is missing for this release. Update blocked for security.",
                    isSecurityFailure = true
                )
            }

            val req = Request.Builder()
                .url(downloadUrl.trim())
                .header("User-Agent", "CA-Gas-Android/${BuildConfig.VERSION_NAME}")
                .get()
                .build()

            executeWithTrustedRedirects(downloadUrl.trim(), req).use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext AppDownloadVerifyResult.Failed(
                        "Failed to download update APK (HTTP ${resp.code})."
                    )
                }
                val body = resp.body
                    ?: return@withContext AppDownloadVerifyResult.Failed("Empty APK download response.")
                val contentLength = body.contentLength()
                var bytesWritten = 0L
                val buffer = ByteArray(16 * 1024)

                body.byteStream().use { input ->
                    FileOutputStream(tempApk).use { out ->
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            out.write(buffer, 0, read)
                            bytesWritten += read
                            val pct = if (contentLength > 0L) {
                                ((bytesWritten * 100L) / contentLength).toInt().coerceIn(0, 100)
                            } else {
                                0
                            }
                            onProgress(bytesWritten, contentLength, pct)
                        }
                        out.flush()
                    }
                }
            }

            if (finalApk.exists()) finalApk.delete()
            if (!tempApk.renameTo(finalApk)) {
                tempApk.copyTo(finalApk, overwrite = true)
                tempApk.delete()
            }

            when (val verification = ApkInstallSecurity.verifyApkIntegrityAndSignature(
                context = context,
                apkFile = finalApk,
                expectedApkSha256 = resolvedSha256,
                installedVersionCode = currentVersionCode.toLong(),
                expectedCertSha256Hint = expectedCertSha256Hint,
                signatureInspector = signatureInspector
            )) {
                is ApkVerificationResult.Verified -> AppDownloadVerifyResult.Ready(
                    apkFile = verification.apkFile,
                    sha256Hex = verification.sha256Hex,
                    signerSha256Hex = verification.signerSha256Hex,
                    versionCode = verification.versionCode,
                    versionName = verification.versionName
                )
                is ApkVerificationResult.Failed -> AppDownloadVerifyResult.Failed(
                    message = verification.reason,
                    isSecurityFailure = true
                )
            }
        } catch (e: Exception) {
            tempApk.delete()
            finalApk.delete()
            AppDownloadVerifyResult.Failed(
                e.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "Download interrupted. Please check your connection and try again."
            )
        }
    }

    private fun fetchSha256FromAsset(sha256AssetUrl: String): String? {
        if (!isTrustedReleaseUrl(sha256AssetUrl)) return null
        return try {
            val req = Request.Builder()
                .url(sha256AssetUrl.trim())
                .header("User-Agent", "CA-Gas-Android/${BuildConfig.VERSION_NAME}")
                .get()
                .build()
            executeWithTrustedRedirects(sha256AssetUrl.trim(), req).use { resp ->
                if (!resp.isSuccessful) return null
                val raw = resp.body?.string().orEmpty()
                ApkInstallSecurity.parseSha256ChecksumText(raw)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun executeWithTrustedRedirects(
        initialUrl: String,
        initialRequest: Request
    ): okhttp3.Response {
        val noRedirectClient = resolvedHttpClient.newBuilder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .followRedirects(false)
            .followSslRedirects(false)
            .build()

        var currentRequest = initialRequest.newBuilder().url(initialUrl).build()
        repeat(5) {
            val response = noRedirectClient.newCall(currentRequest).execute()
            if (!response.isRedirect && response.code !in listOf(301, 302, 303, 307, 308)) {
                return response
            }
            val location = response.header("Location")?.trim().orEmpty()
            response.close()
            if (!isTrustedDownloadOrRedirectUrl(location)) {
                throw SecurityException("Blocked untrusted download redirect.")
            }
            currentRequest = currentRequest.newBuilder().url(location).build()
        }
        throw SecurityException("Too many redirects while downloading update.")
    }

    companion object {
        const val REPO_OWNER = "atozgas26-star"
        const val REPO_NAME = "Concord-Atoz-gas"
        const val DEFAULT_LATEST_API_URL =
            "https://api.github.com/repos/$REPO_OWNER/$REPO_NAME/releases/latest"
        const val DEFAULT_RELEASES_PAGE_URL =
            "https://github.com/$REPO_OWNER/$REPO_NAME/releases/latest"
        const val AUTO_CHECK_COOLDOWN_MS = 6L * 60L * 60L * 1000L
        private const val TRUSTED_RELEASES_PATH_PREFIX = "/$REPO_OWNER/$REPO_NAME/releases/"

        // Note: Android ICU4C regex treats `[:` / `[=` / `[.` inside `[...]` as POSIX bracket
        // expressions and throws PatternSyntaxException at class-init time (ExceptionInInitializerError).
        // Use non-capturing alternation groups instead of `[...]` starting with `:`.
        private val versionCodeRegex = Regex(
            pattern = """(?:versionCode|version\s*code)\s*(?::|=|#)?\s*(\d+)""",
            option = RegexOption.IGNORE_CASE
        )
        private val apkSha256Regex = Regex(
            pattern = """(?:APK\s+SHA-256|SHA-256\s+Checksum)\s*(?::|\uFF1A)?\s*`?([a-fA-F0-9]{64})`?""",
            option = RegexOption.IGNORE_CASE
        )
        private val certSha256Regex = Regex(
            pattern = """Certificate\s+SHA-256\s*(?::|\uFF1A)?\s*`?([a-fA-F0-9:]{64,95})`?""",
            option = RegexOption.IGNORE_CASE
        )

        private fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()

        fun shouldAutoCheck(
            lastCheckedAtMs: Long,
            nowMs: Long = System.currentTimeMillis(),
            cooldownMs: Long = AUTO_CHECK_COOLDOWN_MS
        ): Boolean {
            if (lastCheckedAtMs <= 0L) return true
            val elapsed = nowMs - lastCheckedAtMs
            return elapsed < 0L || elapsed >= cooldownMs
        }

        fun parseVersionCodeFromNotes(notes: String): Int {
            val match = versionCodeRegex.find(notes) ?: return 0
            return match.groupValues.getOrNull(1)?.toIntOrNull()?.coerceAtLeast(0) ?: 0
        }

        fun parseApkSha256FromNotes(notes: String): String? {
            val match = apkSha256Regex.find(notes) ?: return null
            return ApkInstallSecurity.normalizeSha256(match.groupValues.getOrNull(1))
        }

        fun parseCertificateSha256FromNotes(notes: String): String? {
            val match = certSha256Regex.find(notes) ?: return null
            return ApkInstallSecurity.normalizeSha256(match.groupValues.getOrNull(1))
        }

        fun isNewerVersion(
            remoteVersionCode: Int,
            remoteVersionName: String,
            currentVersionCode: Int,
            currentVersionName: String
        ): Boolean {
            if (remoteVersionCode > 0 && currentVersionCode > 0) {
                if (remoteVersionCode != currentVersionCode) {
                    return remoteVersionCode > currentVersionCode
                }
            }
            return compareSemVer(remoteVersionName, currentVersionName) > 0
        }

        fun normalizeVersion(raw: String): String {
            return raw.trim()
                .removePrefix("v")
                .removePrefix("V")
                .substringBefore("-")
                .substringBefore("+")
                .trim()
        }

        /**
         * Returns > 0 if [remote] is newer than [current], 0 if equal, < 0 if older.
         */
        fun compareSemVer(remote: String, current: String): Int {
            val remoteParts = normalizeVersion(remote).split(".").mapNotNull { it.toIntOrNull() }
            val currentParts = normalizeVersion(current).split(".").mapNotNull { it.toIntOrNull() }
            val maxLen = maxOf(remoteParts.size, currentParts.size)
            for (i in 0 until maxLen) {
                val r = remoteParts.getOrElse(i) { 0 }
                val c = currentParts.getOrElse(i) { 0 }
                if (r != c) return r.compareTo(c)
            }
            return 0
        }

        /**
         * Strictly validates that an external update URL uses HTTPS on github.com
         * within the official Concord-Atoz-gas repository releases path.
         */
        fun isTrustedReleaseUrl(rawUrl: String): Boolean {
            if (rawUrl.isBlank()) return false
            return try {
                val uri = URI(rawUrl.trim())
                val schemeOk = uri.scheme?.equals("https", ignoreCase = true) == true
                val hostOk = uri.host?.equals("github.com", ignoreCase = true) == true
                val userInfoAbsent = uri.userInfo == null
                val path = uri.normalize().path.orEmpty()
                val pathOk = path.startsWith(TRUSTED_RELEASES_PATH_PREFIX) && !path.contains("..")
                schemeOk && hostOk && userInfoAbsent && pathOk
            } catch (_: Exception) {
                false
            }
        }

        fun isTrustedApkAssetUrl(rawUrl: String): Boolean {
            return isTrustedReleaseUrl(rawUrl) &&
                rawUrl.trim().substringBefore("?").lowercase(Locale.US).endsWith(".apk")
        }

        fun isTrustedDownloadOrRedirectUrl(rawUrl: String): Boolean {
            if (isTrustedReleaseUrl(rawUrl)) return true
            if (rawUrl.isBlank()) return false
            return try {
                val uri = URI(rawUrl.trim())
                val schemeOk = uri.scheme?.equals("https", ignoreCase = true) == true
                val host = uri.host?.lowercase(Locale.US).orEmpty()
                val userInfoAbsent = uri.userInfo == null
                val hostOk = host == "objects.githubusercontent.com" ||
                    host == "release-assets.githubusercontent.com" ||
                    host == "github-releases.githubusercontent.com" ||
                    host.endsWith(".githubusercontent.com")
                schemeOk && userInfoAbsent && hostOk
            } catch (_: Exception) {
                false
            }
        }

        /**
         * Opens a verified official GitHub Release URL in the device's default browser.
         */
        fun openTrustedUpdateUrl(context: Context, rawUrl: String): Boolean {
            val targetUrl = if (isTrustedReleaseUrl(rawUrl)) rawUrl.trim() else DEFAULT_RELEASES_PAGE_URL
            return try {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                true
            } catch (_: Exception) {
                false
            }
        }
    }
}
