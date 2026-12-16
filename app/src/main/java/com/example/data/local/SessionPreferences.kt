package com.example.data.local

import android.content.Context
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.audio.StartupSoundStyle
import com.example.data.model.AutoLogoutMode
import com.example.data.model.LowStockAlertState
import com.example.data.model.ThemePreset
import com.example.data.model.UserRole
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

data class AdminCredentialsState(
    val username: String = "",
    val passwordHash: String = "",
    val recoveryEmail: String = ""
) {
    val isConfigured: Boolean
        get() = username.isNotBlank() && passwordHash.isNotBlank()
}

data class AdminPinState(
    val pinHash: String = "",
    val configuredAtMs: Long = 0L,
    val failedAttempts: Int = 0,
    val lockoutUntilMs: Long = 0L
) {
    val isConfigured: Boolean
        get() = pinHash.isNotBlank()

    fun isLockedOut(nowMs: Long = System.currentTimeMillis()): Boolean =
        lockoutUntilMs > nowMs

    fun remainingLockoutSeconds(nowMs: Long = System.currentTimeMillis()): Long =
        ((lockoutUntilMs - nowMs).coerceAtLeast(0L) + 999L) / 1000L
}

data class BiometricUnlockState(
    val armed: Boolean = false,
    val userId: Long = 0L,
    val role: UserRole? = null,
    val displayName: String = "",
    val passwordRequiredAfterLogout: Boolean = false
) {
    val isReadyForBiometric: Boolean
        get() = armed && !passwordRequiredAfterLogout && role != null
}

data class NotificationPreferences(
    val lowStockAlertsEnabled: Boolean = true,
    val securityAlertsEnabled: Boolean = true,
    val pendingSyncAlertsEnabled: Boolean = true,
    val stockMismatchAlertsEnabled: Boolean = true,
    val operationalAlertsEnabled: Boolean = true,
    val muteAlertSounds: Boolean = false,
    val quickActionsNotificationEnabled: Boolean = false
)

private val Context.sessionDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "concord_session_prefs",
    corruptionHandler = ReplaceFileCorruptionHandler { ex ->
        Log.e("SessionPreferences", "Corrupted preferences detected; resetting to safe defaults", ex)
        emptyPreferences()
    }
)

class SessionPreferences(private val context: Context) {

    private val safeData: Flow<Preferences> = context.sessionDataStore.data
        .catch { error ->
            if (error is IOException) {
                Log.e("SessionPreferences", "Failed to read preferences; using safe defaults", error)
                emit(emptyPreferences())
            } else {
                throw error
            }
        }

    private val keyLoggedInUserId = longPreferencesKey("logged_in_local_user_id")
    private val keyAutoLoginEnabled = booleanPreferencesKey("auto_login_enabled")
    private val keyAutoLogoutMode = stringPreferencesKey("auto_logout_mode")
    private val keyThemePreset = stringPreferencesKey("theme_preset")
    private val keySoundEnabled = booleanPreferencesKey("sound_enabled")
    private val keyStartupSoundStyle = stringPreferencesKey("startup_sound_style")
    private val keyAutoDriveBackupEnabled = booleanPreferencesKey("auto_drive_backup_enabled")
    private val keyLastDriveBackupAtMs = longPreferencesKey("last_drive_backup_at_ms")
    private val keyLastDriveFileId = stringPreferencesKey("last_drive_file_id")
    private val keyLowStockThreshold = intPreferencesKey("low_stock_threshold")
    private val keyDarkModeEnabled = booleanPreferencesKey("dark_mode_enabled")
    private val keyAdminUsername = stringPreferencesKey("admin_login_username")
    private val keyAdminPasswordHash = stringPreferencesKey("admin_password_hash")
    private val keyAdminRecoveryEmail = stringPreferencesKey("admin_recovery_email")
    private val keyAdminPinHash = stringPreferencesKey("admin_security_pin_hash")
    private val keyAdminPinConfiguredAtMs = longPreferencesKey("admin_security_pin_configured_at_ms")
    private val keyAdminPinFailedAttempts = intPreferencesKey("admin_security_pin_failed_attempts")
    private val keyAdminPinLockoutUntilMs = longPreferencesKey("admin_security_pin_lockout_until_ms")
    private val keyOwnerViewPasswordHash = stringPreferencesKey("owner_view_password_hash")
    private val keyLoggedInRole = stringPreferencesKey("logged_in_user_role")
    private val keyBiometricArmed = booleanPreferencesKey("biometric_unlock_armed")
    private val keyBiometricUserId = longPreferencesKey("biometric_unlock_user_id")
    private val keyBiometricRole = stringPreferencesKey("biometric_unlock_role")
    private val keyBiometricDisplayName = stringPreferencesKey("biometric_unlock_display_name")
    private val keyBiometricRequiresPasswordAfterLogout = booleanPreferencesKey("biometric_requires_password_after_logout")

    val autoLoginEnabledFlow: Flow<Boolean> = safeData
        .map { prefs -> prefs[keyAutoLoginEnabled] ?: true }

    val autoLogoutModeFlow: Flow<AutoLogoutMode> = safeData
        .map { prefs ->
            val raw = prefs[keyAutoLogoutMode]
            AutoLogoutMode.entries.firstOrNull { it.name == raw } ?: AutoLogoutMode.OFF
        }

    val themePresetFlow: Flow<ThemePreset> = safeData
        .map { prefs ->
            val raw = prefs[keyThemePreset]
            ThemePreset.entries.firstOrNull { it.name == raw } ?: ThemePreset.EMERALD_CORPORATE
        }

    val soundEnabledFlow: Flow<Boolean> = safeData
        .map { prefs -> prefs[keySoundEnabled] ?: true }

    val startupSoundStyleFlow: Flow<StartupSoundStyle> = safeData
        .map { prefs ->
            val raw = prefs[keyStartupSoundStyle]
            StartupSoundStyle.entries.firstOrNull { it.name == raw } ?: StartupSoundStyle.ROYAL_FANFARE
        }

    val autoDriveBackupEnabledFlow: Flow<Boolean> = safeData
        .map { prefs -> prefs[keyAutoDriveBackupEnabled] ?: false }

    val lastDriveBackupAtMsFlow: Flow<Long> = safeData
        .map { prefs -> prefs[keyLastDriveBackupAtMs] ?: 0L }

    val lastDriveFileIdFlow: Flow<String> = safeData
        .map { prefs -> prefs[keyLastDriveFileId] ?: "" }

    val lowStockThresholdFlow: Flow<Int> = safeData
        .map { prefs -> prefs[keyLowStockThreshold] ?: LowStockAlertState.DEFAULT_LOW_STOCK_THRESHOLD }

    val darkModeEnabledFlow: Flow<Boolean> = safeData
        .map { prefs -> prefs[keyDarkModeEnabled] ?: false }

    val adminCredentialsFlow: Flow<AdminCredentialsState> = safeData
        .map { prefs ->
            AdminCredentialsState(
                username = prefs[keyAdminUsername].orEmpty(),
                passwordHash = prefs[keyAdminPasswordHash].orEmpty(),
                recoveryEmail = prefs[keyAdminRecoveryEmail].orEmpty()
            )
        }

    val adminPinStateFlow: Flow<AdminPinState> = safeData
        .map { prefs ->
            AdminPinState(
                pinHash = prefs[keyAdminPinHash].orEmpty(),
                configuredAtMs = prefs[keyAdminPinConfiguredAtMs] ?: 0L,
                failedAttempts = prefs[keyAdminPinFailedAttempts] ?: 0,
                lockoutUntilMs = prefs[keyAdminPinLockoutUntilMs] ?: 0L
            )
        }

    val ownerViewPasswordHashFlow: Flow<String> = safeData
        .map { prefs -> prefs[keyOwnerViewPasswordHash].orEmpty() }

    val ownerViewConfiguredFlow: Flow<Boolean> = ownerViewPasswordHashFlow
        .map { it.isNotBlank() }

    val biometricUnlockStateFlow: Flow<BiometricUnlockState> = safeData
        .map { prefs ->
            val rawRole = prefs[keyBiometricRole]
            BiometricUnlockState(
                armed = prefs[keyBiometricArmed] ?: false,
                userId = prefs[keyBiometricUserId] ?: 0L,
                role = UserRole.entries.firstOrNull { it.name == rawRole },
                displayName = prefs[keyBiometricDisplayName].orEmpty(),
                passwordRequiredAfterLogout = prefs[keyBiometricRequiresPasswordAfterLogout] ?: false
            )
        }

    suspend fun getLoggedInUserId(): Long? {
        return safeData
            .map { prefs -> prefs[keyLoggedInUserId] }
            .first()
    }

    suspend fun getLoggedInRole(): UserRole? {
        val raw = safeData
            .map { prefs -> prefs[keyLoggedInRole] }
            .first()
        return UserRole.entries.firstOrNull { it.name == raw }
    }

    suspend fun saveLoggedInUserId(userId: Long, role: UserRole? = null) {
        context.sessionDataStore.edit { prefs ->
            prefs[keyLoggedInUserId] = userId
            if (role != null) {
                prefs[keyLoggedInRole] = role.name
            } else {
                prefs.remove(keyLoggedInRole)
            }
        }
    }

    suspend fun clearLoggedInUserId() {
        context.sessionDataStore.edit { prefs ->
            prefs.remove(keyLoggedInUserId)
            prefs.remove(keyLoggedInRole)
        }
    }

    suspend fun setAutoLoginEnabled(enabled: Boolean) {
        context.sessionDataStore.edit { prefs ->
            prefs[keyAutoLoginEnabled] = enabled
        }
    }

    suspend fun setAutoLogoutMode(mode: AutoLogoutMode) {
        context.sessionDataStore.edit { prefs ->
            prefs[keyAutoLogoutMode] = mode.name
        }
    }

    suspend fun setThemePreset(preset: ThemePreset) {
        context.sessionDataStore.edit { prefs ->
            prefs[keyThemePreset] = preset.name
        }
    }

    suspend fun setSoundEnabled(enabled: Boolean) {
        context.sessionDataStore.edit { prefs ->
            prefs[keySoundEnabled] = enabled
        }
    }

    suspend fun setStartupSoundStyle(style: StartupSoundStyle) {
        context.sessionDataStore.edit { prefs ->
            prefs[keyStartupSoundStyle] = style.name
        }
    }

    suspend fun setAutoDriveBackupEnabled(enabled: Boolean) {
        context.sessionDataStore.edit { prefs ->
            prefs[keyAutoDriveBackupEnabled] = enabled
        }
    }

    suspend fun saveDriveBackupReceipt(timestampMs: Long, fileId: String) {
        context.sessionDataStore.edit { prefs ->
            prefs[keyLastDriveBackupAtMs] = timestampMs
            prefs[keyLastDriveFileId] = fileId
        }
    }

    suspend fun setLowStockThreshold(threshold: Int) {
        val safeValue = threshold.coerceIn(0, 999)
        context.sessionDataStore.edit { prefs ->
            prefs[keyLowStockThreshold] = safeValue
        }
    }

    suspend fun setDarkModeEnabled(enabled: Boolean) {
        context.sessionDataStore.edit { prefs ->
            prefs[keyDarkModeEnabled] = enabled
        }
    }

    suspend fun saveAdminCredentials(
        username: String,
        passwordHash: String,
        recoveryEmail: String
    ) {
        context.sessionDataStore.edit { prefs ->
            prefs[keyAdminUsername] = username.trim()
            prefs[keyAdminPasswordHash] = passwordHash
            prefs[keyAdminRecoveryEmail] = recoveryEmail.trim().lowercase()
        }
    }

    suspend fun updateAdminPasswordHash(passwordHash: String) {
        context.sessionDataStore.edit { prefs ->
            prefs[keyAdminPasswordHash] = passwordHash
        }
    }

    suspend fun saveAdminPinHash(pinHash: String, configuredAtMs: Long = System.currentTimeMillis()) {
        context.sessionDataStore.edit { prefs ->
            prefs[keyAdminPinHash] = pinHash
            prefs[keyAdminPinConfiguredAtMs] = configuredAtMs
            prefs[keyAdminPinFailedAttempts] = 0
            prefs[keyAdminPinLockoutUntilMs] = 0L
        }
    }

    suspend fun recordAdminPinFailedAttempt(
        maxAttempts: Int = 5,
        lockoutDurationMs: Long = 5L * 60L * 1000L,
        nowMs: Long = System.currentTimeMillis()
    ): Pair<Int, Long> {
        var newAttempts = 0
        var newLockoutUntil = 0L
        context.sessionDataStore.edit { prefs ->
            val currentLockout = prefs[keyAdminPinLockoutUntilMs] ?: 0L
            val baseAttempts = if (currentLockout in 1..nowMs) 0 else (prefs[keyAdminPinFailedAttempts] ?: 0)
            newAttempts = baseAttempts + 1
            if (newAttempts >= maxAttempts) {
                newLockoutUntil = nowMs + lockoutDurationMs
                prefs[keyAdminPinFailedAttempts] = newAttempts
                prefs[keyAdminPinLockoutUntilMs] = newLockoutUntil
            } else {
                newLockoutUntil = 0L
                prefs[keyAdminPinFailedAttempts] = newAttempts
                prefs[keyAdminPinLockoutUntilMs] = 0L
            }
        }
        return newAttempts to newLockoutUntil
    }

    suspend fun resetAdminPinFailures() {
        context.sessionDataStore.edit { prefs ->
            prefs[keyAdminPinFailedAttempts] = 0
            prefs[keyAdminPinLockoutUntilMs] = 0L
        }
    }

    suspend fun updateAdminUsername(username: String) {
        context.sessionDataStore.edit { prefs ->
            prefs[keyAdminUsername] = username.trim()
        }
    }

    suspend fun updateAdminRecoveryEmail(recoveryEmail: String) {
        context.sessionDataStore.edit { prefs ->
            prefs[keyAdminRecoveryEmail] = recoveryEmail.trim().lowercase()
        }
    }

    suspend fun clearAdminCredentials() {
        context.sessionDataStore.edit { prefs ->
            prefs.remove(keyAdminUsername)
            prefs.remove(keyAdminPasswordHash)
            prefs.remove(keyAdminRecoveryEmail)
        }
    }

    suspend fun saveOwnerViewPasswordHash(passwordHash: String) {
        context.sessionDataStore.edit { prefs ->
            prefs[keyOwnerViewPasswordHash] = passwordHash
        }
    }

    suspend fun clearOwnerViewPasswordHash() {
        context.sessionDataStore.edit { prefs ->
            prefs.remove(keyOwnerViewPasswordHash)
        }
    }

    suspend fun armBiometricUnlock(
        userId: Long,
        role: UserRole,
        displayName: String
    ) {
        context.sessionDataStore.edit { prefs ->
            prefs[keyBiometricArmed] = true
            prefs[keyBiometricUserId] = userId
            prefs[keyBiometricRole] = role.name
            prefs[keyBiometricDisplayName] = displayName.trim().take(100)
            prefs[keyBiometricRequiresPasswordAfterLogout] = false
        }
    }

    suspend fun disarmBiometricUnlockOnLogout() {
        context.sessionDataStore.edit { prefs ->
            prefs[keyBiometricArmed] = false
            prefs[keyBiometricRequiresPasswordAfterLogout] = true
            prefs.remove(keyLoggedInUserId)
            prefs.remove(keyLoggedInRole)
        }
    }

    private val keyLoginLanguage = stringPreferencesKey("login_selected_language")

    private fun userLanguageKey(userId: Long) = stringPreferencesKey("user_language_pref_$userId")

    val loginLanguageFlow: Flow<String> = safeData
        .map { prefs -> prefs[keyLoginLanguage] ?: "en" }

    fun userLanguageFlow(userId: Long): Flow<String> = safeData
        .map { prefs -> prefs[userLanguageKey(userId)] ?: prefs[keyLoginLanguage] ?: "en" }

    suspend fun setLoginLanguage(languageCode: String) {
        context.sessionDataStore.edit { prefs ->
            prefs[keyLoginLanguage] = languageCode.trim().lowercase()
        }
    }

    suspend fun setUserLanguage(userId: Long, languageCode: String) {
        val code = languageCode.trim().lowercase()
        context.sessionDataStore.edit { prefs ->
            prefs[userLanguageKey(userId)] = code
        }
    }

    private val keyNotifLowStock = booleanPreferencesKey("notif_pref_low_stock")
    private val keyNotifSecurity = booleanPreferencesKey("notif_pref_security")
    private val keyNotifPendingSync = booleanPreferencesKey("notif_pref_pending_sync")
    private val keyNotifStockMismatch = booleanPreferencesKey("notif_pref_stock_mismatch")
    private val keyNotifOperational = booleanPreferencesKey("notif_pref_operational")
    private val keyNotifMuteSound = booleanPreferencesKey("notif_pref_mute_sound")
    private val keyNotifQuickActions = booleanPreferencesKey("notif_pref_quick_actions")
    private val keyLastExpandedSection = stringPreferencesKey("last_expanded_dashboard_section")

    val notificationPreferencesFlow: Flow<NotificationPreferences> = safeData
        .map { prefs ->
            NotificationPreferences(
                lowStockAlertsEnabled = prefs[keyNotifLowStock] ?: true,
                securityAlertsEnabled = prefs[keyNotifSecurity] ?: true,
                pendingSyncAlertsEnabled = prefs[keyNotifPendingSync] ?: true,
                stockMismatchAlertsEnabled = prefs[keyNotifStockMismatch] ?: true,
                operationalAlertsEnabled = prefs[keyNotifOperational] ?: true,
                muteAlertSounds = prefs[keyNotifMuteSound] ?: false,
                quickActionsNotificationEnabled = prefs[keyNotifQuickActions] ?: false
            )
        }

    val lastExpandedSectionKeyFlow: Flow<String> = safeData
        .map { prefs -> prefs[keyLastExpandedSection].orEmpty() }

    suspend fun updateNotificationPreferences(updated: NotificationPreferences) {
        context.sessionDataStore.edit { prefs ->
            prefs[keyNotifLowStock] = updated.lowStockAlertsEnabled
            prefs[keyNotifSecurity] = updated.securityAlertsEnabled
            prefs[keyNotifPendingSync] = updated.pendingSyncAlertsEnabled
            prefs[keyNotifStockMismatch] = updated.stockMismatchAlertsEnabled
            prefs[keyNotifOperational] = updated.operationalAlertsEnabled
            prefs[keyNotifMuteSound] = updated.muteAlertSounds
            prefs[keyNotifQuickActions] = updated.quickActionsNotificationEnabled
        }
    }

    suspend fun setLastExpandedSectionKey(sectionKey: String) {
        context.sessionDataStore.edit { prefs ->
            prefs[keyLastExpandedSection] = sectionKey.trim()
        }
    }

    private val keyOperatingMode = stringPreferencesKey("app_operating_mode")
    private val keyUpdateMode = stringPreferencesKey("sys_update_mode")
    private val keyUpdateNotificationsEnabled = booleanPreferencesKey("sys_update_notifications_enabled")
    private val keyUpdateMinSupportedVersionCode = intPreferencesKey("sys_update_min_supported_version_code")
    private val keyUpdateLastAutoCheckMs = longPreferencesKey("sys_update_last_auto_check_ms")
    private val keyUpdateLastNotifiedVersionCode = intPreferencesKey("sys_update_last_notified_version_code")

    val operatingModeFlow: Flow<AppOperatingMode> = safeData
        .map { prefs -> AppOperatingMode.fromRaw(prefs[keyOperatingMode]) }

    val adminUpdatePolicyFlow: Flow<AdminUpdatePolicy> = safeData
        .map { prefs ->
            AdminUpdatePolicy(
                mode = SystemUpdateMode.fromRaw(prefs[keyUpdateMode]),
                notificationsEnabled = prefs[keyUpdateNotificationsEnabled] ?: true,
                minSupportedVersionCode = (prefs[keyUpdateMinSupportedVersionCode] ?: 0).coerceAtLeast(0)
            )
        }

    val lastAutoUpdateCheckMsFlow: Flow<Long> = safeData
        .map { prefs -> prefs[keyUpdateLastAutoCheckMs] ?: 0L }

    suspend fun setOperatingMode(mode: AppOperatingMode) {
        context.sessionDataStore.edit { prefs ->
            prefs[keyOperatingMode] = mode.name
        }
    }

    suspend fun saveAdminUpdatePolicy(policy: AdminUpdatePolicy) {
        context.sessionDataStore.edit { prefs ->
            prefs[keyUpdateMode] = policy.mode.name
            prefs[keyUpdateNotificationsEnabled] = policy.notificationsEnabled
            prefs[keyUpdateMinSupportedVersionCode] = policy.minSupportedVersionCode.coerceAtLeast(0)
        }
    }

    suspend fun getLastAutoUpdateCheckMs(): Long {
        return safeData
            .map { prefs -> prefs[keyUpdateLastAutoCheckMs] ?: 0L }
            .first()
    }

    suspend fun saveLastAutoUpdateCheckMs(timestampMs: Long) {
        context.sessionDataStore.edit { prefs ->
            prefs[keyUpdateLastAutoCheckMs] = timestampMs.coerceAtLeast(0L)
        }
    }

    suspend fun getLastNotifiedUpdateVersionCode(): Int {
        return safeData
            .map { prefs -> prefs[keyUpdateLastNotifiedVersionCode] ?: 0 }
            .first()
    }

    suspend fun saveLastNotifiedUpdateVersionCode(versionCode: Int) {
        context.sessionDataStore.edit { prefs ->
            prefs[keyUpdateLastNotifiedVersionCode] = versionCode.coerceAtLeast(0)
        }
    }

    suspend fun clearBiometricUnlockState() {
        context.sessionDataStore.edit { prefs ->
            prefs.remove(keyBiometricArmed)
            prefs.remove(keyBiometricUserId)
            prefs.remove(keyBiometricRole)
            prefs.remove(keyBiometricDisplayName)
            prefs.remove(keyBiometricRequiresPasswordAfterLogout)
        }
    }
}

enum class SystemUpdateMode {
    OPTIONAL,
    MANDATORY;

    companion object {
        fun fromRaw(raw: String?): SystemUpdateMode {
            return entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: OPTIONAL
        }
    }
}

data class AdminUpdatePolicy(
    val mode: SystemUpdateMode = SystemUpdateMode.OPTIONAL,
    val notificationsEnabled: Boolean = true,
    val minSupportedVersionCode: Int = 0
)
