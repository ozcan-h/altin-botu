package com.honeyday.app.settings

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore by preferencesDataStore(name = "honeyday_settings")

data class AppSettings(
    val userName: String = "Honey",
    val pinHash: String? = null,
    val pinSalt: String? = null,
    val pinLength: Int = 4,
    val biometricEnabled: Boolean = false,
    /** Uygulama arka plana alındıktan kaç saniye sonra kilitlensin. */
    val lockTimeoutSeconds: Int = 30,
    val secureScreen: Boolean = false,
    val lastBackupAt: Long? = null,
    val backupWarningDismissedAt: Long? = null,
    val onboardingDone: Boolean = false,
    val demoMode: Boolean = false,
    /** Alt menüdeki seçilebilir sekmeler (virgülle ayrılmış TabOption adları). */
    val bottomTabs: String? = null,
    /** Ana sayfa / kilit ekranı için kullanıcının seçtiği görselin sürümü (yoksa null). */
    val headerImageVersion: Long? = null,
) {
    val pinEnabled: Boolean get() = pinHash != null && pinSalt != null
}

@Singleton
class UserPreferences @Inject constructor(@ApplicationContext private val context: Context) {

    private object Keys {
        val USER_NAME = stringPreferencesKey("user_name")
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val PIN_SALT = stringPreferencesKey("pin_salt")
        val PIN_LENGTH = intPreferencesKey("pin_length")
        val BIOMETRIC = booleanPreferencesKey("biometric")
        val LOCK_TIMEOUT = intPreferencesKey("lock_timeout")
        val SECURE_SCREEN = booleanPreferencesKey("secure_screen")
        val LAST_BACKUP = longPreferencesKey("last_backup")
        val BACKUP_WARNING_DISMISSED = longPreferencesKey("backup_warning_dismissed")
        val ONBOARDING = booleanPreferencesKey("onboarding_done")
        val DEMO = booleanPreferencesKey("demo_mode")
        val BOTTOM_TABS = stringPreferencesKey("bottom_tabs")
        val HEADER_IMAGE = longPreferencesKey("header_image_version")
    }

    val settings: Flow<AppSettings> = context.dataStore.data.map { it.toSettings() }

    suspend fun current(): AppSettings = settings.first()

    private fun Preferences.toSettings() = AppSettings(
        userName = this[Keys.USER_NAME] ?: "Honey",
        pinHash = this[Keys.PIN_HASH],
        pinSalt = this[Keys.PIN_SALT],
        pinLength = this[Keys.PIN_LENGTH] ?: 4,
        biometricEnabled = this[Keys.BIOMETRIC] ?: false,
        lockTimeoutSeconds = this[Keys.LOCK_TIMEOUT] ?: 30,
        secureScreen = this[Keys.SECURE_SCREEN] ?: false,
        lastBackupAt = this[Keys.LAST_BACKUP],
        backupWarningDismissedAt = this[Keys.BACKUP_WARNING_DISMISSED],
        onboardingDone = this[Keys.ONBOARDING] ?: false,
        demoMode = this[Keys.DEMO] ?: false,
        bottomTabs = this[Keys.BOTTOM_TABS],
        headerImageVersion = this[Keys.HEADER_IMAGE],
    )

    suspend fun setUserName(name: String) = context.dataStore.edit { it[Keys.USER_NAME] = name.trim().ifBlank { "Honey" } }
    suspend fun setPin(hash: String, salt: String, length: Int) = context.dataStore.edit {
        it[Keys.PIN_HASH] = hash; it[Keys.PIN_SALT] = salt; it[Keys.PIN_LENGTH] = length
    }
    suspend fun clearPin() = context.dataStore.edit {
        it.remove(Keys.PIN_HASH); it.remove(Keys.PIN_SALT); it[Keys.BIOMETRIC] = false
    }
    suspend fun setBiometric(enabled: Boolean) = context.dataStore.edit { it[Keys.BIOMETRIC] = enabled }
    suspend fun setLockTimeout(seconds: Int) = context.dataStore.edit { it[Keys.LOCK_TIMEOUT] = seconds }
    suspend fun setSecureScreen(enabled: Boolean) = context.dataStore.edit { it[Keys.SECURE_SCREEN] = enabled }
    suspend fun setLastBackup(ts: Long) = context.dataStore.edit { it[Keys.LAST_BACKUP] = ts }
    suspend fun dismissBackupWarning(ts: Long) = context.dataStore.edit { it[Keys.BACKUP_WARNING_DISMISSED] = ts }
    suspend fun setOnboardingDone() = context.dataStore.edit { it[Keys.ONBOARDING] = true }
    suspend fun setDemoMode(enabled: Boolean) = context.dataStore.edit { it[Keys.DEMO] = enabled }
    suspend fun setBottomTabs(csv: String) = context.dataStore.edit { it[Keys.BOTTOM_TABS] = csv }
    suspend fun setHeaderImageVersion(v: Long?) = context.dataStore.edit { if (v == null) it.remove(Keys.HEADER_IMAGE) else it[Keys.HEADER_IMAGE] = v }
}
