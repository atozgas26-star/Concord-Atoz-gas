package com.example.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest
import java.util.Locale

data class ApkArchiveMetadata(
    val packageName: String,
    val versionCode: Long,
    val versionName: String,
    val signerSha256Digests: Set<String>
)

sealed class ApkVerificationResult {
    data class Verified(
        val apkFile: File,
        val sha256Hex: String,
        val signerSha256Hex: String,
        val versionCode: Long,
        val versionName: String
    ) : ApkVerificationResult()

    data class Failed(val reason: String) : ApkVerificationResult()
}

sealed class InstallLaunchResult {
    data object Launched : InstallLaunchResult()
    data class NeedsUnknownSourcesPermission(val settingsIntent: Intent) : InstallLaunchResult()
    data class Failed(val reason: String) : InstallLaunchResult()
}

interface ApkSignatureInspector {
    fun getInstalledSigningCertSha256(context: Context): Set<String>
    fun inspectApkArchive(context: Context, apkFile: File): ApkArchiveMetadata?
}

object AndroidApkSignatureInspector : ApkSignatureInspector {

    override fun getInstalledSigningCertSha256(context: Context): Set<String> {
        val pm = context.packageManager
        val pkgName = context.packageName
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val info = pm.getPackageInfo(pkgName, PackageManager.GET_SIGNING_CERTIFICATES)
                extractSigningDigests(info)
            } else {
                @Suppress("DEPRECATION")
                val info = pm.getPackageInfo(pkgName, PackageManager.GET_SIGNATURES)
                extractLegacyDigests(info)
            }
        } catch (_: Exception) {
            emptySet()
        }
    }

    override fun inspectApkArchive(context: Context, apkFile: File): ApkArchiveMetadata? {
        if (!apkFile.exists() || apkFile.length() <= 0L) return null
        val pm = context.packageManager
        val path = apkFile.absolutePath
        return try {
            var info: PackageInfo? = null
            var digests: Set<String> = emptySet()

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                info = pm.getPackageArchiveInfo(path, PackageManager.GET_SIGNING_CERTIFICATES)
                if (info != null) {
                    digests = extractSigningDigests(info)
                }
            }
            if (info == null || digests.isEmpty()) {
                @Suppress("DEPRECATION")
                val legacyInfo = pm.getPackageArchiveInfo(path, PackageManager.GET_SIGNATURES)
                if (legacyInfo != null) {
                    if (info == null) info = legacyInfo
                    if (digests.isEmpty()) {
                        digests = extractLegacyDigests(legacyInfo)
                    }
                }
            }

            val resolved = info ?: return null
            val pkgName = resolved.packageName?.trim().orEmpty()
            if (pkgName.isBlank()) return null

            ApkArchiveMetadata(
                packageName = pkgName,
                versionCode = PackageInfoCompat.getLongVersionCode(resolved),
                versionName = resolved.versionName.orEmpty().trim(),
                signerSha256Digests = digests
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun extractSigningDigests(info: PackageInfo): Set<String> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return emptySet()
        val signingInfo = info.signingInfo ?: return emptySet()
        val rawSigners = if (signingInfo.hasMultipleSigners()) {
            signingInfo.apkContentsSigners
        } else {
            signingInfo.signingCertificateHistory
        }
        return rawSigners
            ?.mapNotNull { sig -> ApkInstallSecurity.sha256Hex(sig.toByteArray()) }
            ?.toSet()
            ?: emptySet()
    }

    @Suppress("DEPRECATION")
    private fun extractLegacyDigests(info: PackageInfo): Set<String> {
        return info.signatures
            ?.mapNotNull { sig -> ApkInstallSecurity.sha256Hex(sig.toByteArray()) }
            ?.toSet()
            ?: emptySet()
    }
}

object ApkInstallSecurity {

    private val hex64Regex = Regex("^[a-f0-9]{64}$")

    fun normalizeSha256(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val cleaned = raw.trim()
            .replace(":", "")
            .replace(" ", "")
            .lowercase(Locale.US)
        return cleaned.takeIf { hex64Regex.matches(it) }
    }

    fun parseSha256ChecksumText(rawText: String?): String? {
        if (rawText.isNullOrBlank()) return null
        val firstToken = rawText.trim()
            .lineSequence()
            .firstOrNull { it.isNotBlank() }
            ?.trim()
            ?.split(Regex("\\s+"))
            ?.firstOrNull()
        return normalizeSha256(firstToken)
    }

    fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(Locale.US, it) }
    }

    fun computeFileSha256Hex(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(8192)
        FileInputStream(file).use { input ->
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                md.update(buffer, 0, read)
            }
        }
        return md.digest().joinToString("") { "%02x".format(Locale.US, it) }
    }

    fun constantTimeHexEquals(expectedNormalizedHex: String, actualNormalizedHex: String): Boolean {
        return MessageDigest.isEqual(
            expectedNormalizedHex.lowercase(Locale.US).toByteArray(Charsets.UTF_8),
            actualNormalizedHex.lowercase(Locale.US).toByteArray(Charsets.UTF_8)
        )
    }

    fun verifyApkIntegrityAndSignature(
        context: Context,
        apkFile: File,
        expectedApkSha256: String?,
        installedVersionCode: Long,
        expectedCertSha256Hint: String? = null,
        signatureInspector: ApkSignatureInspector = AndroidApkSignatureInspector
    ): ApkVerificationResult {
        if (!apkFile.exists() || apkFile.length() <= 0L) {
            return ApkVerificationResult.Failed("Downloaded APK file is missing or empty.")
        }

        val normalizedExpectedSha = normalizeSha256(expectedApkSha256)
        if (normalizedExpectedSha == null) {
            apkFile.delete()
            return ApkVerificationResult.Failed(
                "Official SHA-256 checksum is missing for this release. Installation blocked for security."
            )
        }

        val actualSha = try {
            computeFileSha256Hex(apkFile)
        } catch (e: Exception) {
            apkFile.delete()
            return ApkVerificationResult.Failed("Failed to compute APK checksum: ${e.message ?: "I/O error"}")
        }

        if (!constantTimeHexEquals(normalizedExpectedSha, actualSha)) {
            apkFile.delete()
            return ApkVerificationResult.Failed(
                "APK SHA-256 checksum mismatch. The download may be corrupted or tampered."
            )
        }

        val archiveMeta = signatureInspector.inspectApkArchive(context, apkFile)
        if (archiveMeta == null) {
            apkFile.delete()
            return ApkVerificationResult.Failed("Downloaded file is not a valid Android APK package.")
        }

        if (archiveMeta.packageName != context.packageName) {
            apkFile.delete()
            return ApkVerificationResult.Failed(
                "APK package ID '${archiveMeta.packageName}' does not match '${context.packageName}'."
            )
        }

        if (archiveMeta.versionCode < installedVersionCode) {
            apkFile.delete()
            return ApkVerificationResult.Failed(
                "APK versionCode (${archiveMeta.versionCode}) is older than installed ($installedVersionCode)."
            )
        }

        val installedCerts = signatureInspector.getInstalledSigningCertSha256(context)
        if (installedCerts.isEmpty() || archiveMeta.signerSha256Digests.isEmpty()) {
            apkFile.delete()
            return ApkVerificationResult.Failed(
                "Unable to verify APK signing certificate. Installation blocked."
            )
        }

        val matchedSigner = archiveMeta.signerSha256Digests.firstOrNull { it in installedCerts }
        if (matchedSigner == null) {
            apkFile.delete()
            return ApkVerificationResult.Failed(
                "APK signing certificate does not match the trusted C&A GAS certificate."
            )
        }

        val normalizedCertHint = normalizeSha256(expectedCertSha256Hint)
        if (normalizedCertHint != null && !constantTimeHexEquals(normalizedCertHint, matchedSigner)) {
            apkFile.delete()
            return ApkVerificationResult.Failed(
                "APK signing certificate does not match the release certificate fingerprint."
            )
        }

        return ApkVerificationResult.Verified(
            apkFile = apkFile,
            sha256Hex = actualSha,
            signerSha256Hex = matchedSigner,
            versionCode = archiveMeta.versionCode,
            versionName = archiveMeta.versionName
        )
    }

    fun canRequestPackageInstalls(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun buildManageUnknownSourcesIntent(context: Context): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            Intent(Settings.ACTION_SECURITY_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
    }

    fun buildPackageInstallIntent(context: Context, verifiedApkFile: File): Intent {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            verifiedApkFile
        )
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun launchPackageInstaller(context: Context, verifiedApkFile: File): InstallLaunchResult {
        if (!verifiedApkFile.exists() || verifiedApkFile.length() <= 0L) {
            return InstallLaunchResult.Failed("Verified APK file is no longer available. Please download again.")
        }
        if (!canRequestPackageInstalls(context)) {
            return InstallLaunchResult.NeedsUnknownSourcesPermission(
                buildManageUnknownSourcesIntent(context)
            )
        }
        return try {
            val installIntent = buildPackageInstallIntent(context, verifiedApkFile)
            context.startActivity(installIntent)
            InstallLaunchResult.Launched
        } catch (e: Exception) {
            InstallLaunchResult.Failed(
                e.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "Unable to open Android package installer."
            )
        }
    }
}
