package com.example.security

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.vaultDataStore by preferencesDataStore(name = "notavault_prefs")

data class VaultSettings(
    val gridView: Boolean = true,
    val sortByNewest: Boolean = true,
    val themeMode: Int = 0, // 0 = System, 1 = Light, 2 = Dark
    val appColorTheme: Int = 0, // 0 = Terakota, 1 = Samudra, 2 = Zamrud, 3 = Amethyst, 4 = Amber Senja, 5 = Obsidian
    val hybridReadableTxt: Boolean = true, // true = readable UTF-8 + E2EE block; false = E2EE block only
    val hasCustomPassphrase: Boolean = false,
    val lastRecoveryMillis: Long = 0L,
    val autoSyncCloud: Boolean = true,
    val offlineAiOnly: Boolean = true,
    val ttsSpeechRate: Float = 1.0f,
    val offlineLocalSession: Boolean = false,
    // Full-Screen Frost Cover & Black Clock Screen Saver Settings
    val frostCoverEnabled: Boolean = true,
    val frostCoverTheme: Int = 0, // 0..10 (10 frost themes + id 5 Jam Layar Hitam AMOLED)
    val frostTimeoutSeconds: Int = 30, // 0 = Manual only, else 5..300 seconds
    val frostAnimSpeedMs: Int = 1100, // 600 = Cepat, 1100 = Normal, 2000 = Lambat
    val frostIntensity: Float = 0.78f, // 0.35f..1.0f
    val frostShowClock: Boolean = true,
    val frostShowSeconds: Boolean = true,
    val frostKeepScreenOn: Boolean = false,
    val privacyScreenLock: Boolean = false // FLAG_SECURE screenshot/recents protection
)

class VaultPreferences(private val context: Context) {
    private object Keys {
        val GRID_VIEW = booleanPreferencesKey("grid_view")
        val SORT_NEWEST = booleanPreferencesKey("sort_newest_top_default")
        val THEME_MODE = intPreferencesKey("theme_mode")
        val APP_COLOR_THEME = intPreferencesKey("app_color_theme")
        val HYBRID_TXT = booleanPreferencesKey("hybrid_readable_txt")
        val AUTO_SYNC = booleanPreferencesKey("auto_sync_cloud")
        val OFFLINE_AI_ONLY = booleanPreferencesKey("offline_ai_only")
        val TTS_SPEECH_RATE = floatPreferencesKey("tts_speech_rate")
        val OFFLINE_LOCAL_SESSION = booleanPreferencesKey("offline_local_session")
        val LAST_RECOVERY = longPreferencesKey("last_recovery_millis")
        val FROST_ENABLED = booleanPreferencesKey("frost_cover_enabled")
        val FROST_THEME = intPreferencesKey("frost_cover_theme")
        val FROST_TIMEOUT_SEC = intPreferencesKey("frost_timeout_seconds")
        val FROST_ANIM_SPEED_MS = intPreferencesKey("frost_anim_speed_ms")
        val FROST_INTENSITY = floatPreferencesKey("frost_intensity")
        val FROST_SHOW_CLOCK = booleanPreferencesKey("frost_show_clock")
        val FROST_SHOW_SECONDS = booleanPreferencesKey("frost_show_seconds")
        val FROST_KEEP_SCREEN_ON = booleanPreferencesKey("frost_keep_screen_on")
        val PRIVACY_SCREEN_LOCK = booleanPreferencesKey("privacy_screen_lock")
        fun wrappedPassphrase(uid: String) = stringPreferencesKey("wrapped_pass_$uid")
        fun wrappedPassIv(uid: String) = stringPreferencesKey("wrapped_pass_iv_$uid")
        fun vaultSalt(uid: String) = stringPreferencesKey("vault_salt_$uid")
        fun vaultProfileSynced(uid: String) = booleanPreferencesKey("vault_profile_synced_$uid")
    }

    fun observeSettings(uid: String): Flow<VaultSettings> = context.vaultDataStore.data.map { prefs ->
        VaultSettings(
            gridView = prefs[Keys.GRID_VIEW] ?: true,
            sortByNewest = prefs[Keys.SORT_NEWEST] ?: true,
            themeMode = prefs[Keys.THEME_MODE] ?: 0,
            appColorTheme = (prefs[Keys.APP_COLOR_THEME] ?: 0).coerceIn(0, 11),
            hybridReadableTxt = prefs[Keys.HYBRID_TXT] ?: true,
            hasCustomPassphrase = !prefs[Keys.wrappedPassphrase(uid)].isNullOrBlank(),
            lastRecoveryMillis = prefs[Keys.LAST_RECOVERY] ?: 0L,
            autoSyncCloud = prefs[Keys.AUTO_SYNC] ?: true,
            offlineAiOnly = prefs[Keys.OFFLINE_AI_ONLY] ?: true,
            ttsSpeechRate = (prefs[Keys.TTS_SPEECH_RATE] ?: 1.0f).coerceIn(0.6f, 2.0f),
            offlineLocalSession = prefs[Keys.OFFLINE_LOCAL_SESSION] ?: false,
            frostCoverEnabled = prefs[Keys.FROST_ENABLED] ?: true,
            frostCoverTheme = (prefs[Keys.FROST_THEME] ?: 0).coerceIn(0, 10),
            frostTimeoutSeconds = (prefs[Keys.FROST_TIMEOUT_SEC] ?: 30).coerceIn(0, 300),
            frostAnimSpeedMs = (prefs[Keys.FROST_ANIM_SPEED_MS] ?: 1100).coerceIn(500, 2400),
            frostIntensity = (prefs[Keys.FROST_INTENSITY] ?: 0.78f).coerceIn(0.35f, 1.0f),
            frostShowClock = prefs[Keys.FROST_SHOW_CLOCK] ?: true,
            frostShowSeconds = prefs[Keys.FROST_SHOW_SECONDS] ?: true,
            frostKeepScreenOn = prefs[Keys.FROST_KEEP_SCREEN_ON] ?: false,
            privacyScreenLock = prefs[Keys.PRIVACY_SCREEN_LOCK] ?: false
        )
    }

    fun observeOfflineLocalSession(): Flow<Boolean> = context.vaultDataStore.data.map { prefs ->
        prefs[Keys.OFFLINE_LOCAL_SESSION] ?: false
    }

    suspend fun setOfflineLocalSession(enabled: Boolean) {
        context.vaultDataStore.edit { prefs ->
            prefs[Keys.OFFLINE_LOCAL_SESSION] = enabled
        }
    }

    suspend fun setOfflineAiOnly(enabled: Boolean) {
        context.vaultDataStore.edit { prefs ->
            prefs[Keys.OFFLINE_AI_ONLY] = enabled
        }
    }

    suspend fun setTtsSpeechRate(rate: Float) {
        context.vaultDataStore.edit { prefs ->
            prefs[Keys.TTS_SPEECH_RATE] = rate.coerceIn(0.6f, 2.0f)
        }
    }

    suspend fun toggleGridView() {
        context.vaultDataStore.edit { prefs ->
            prefs[Keys.GRID_VIEW] = !(prefs[Keys.GRID_VIEW] ?: true)
        }
    }

    suspend fun toggleSortOrder() {
        context.vaultDataStore.edit { prefs ->
            prefs[Keys.SORT_NEWEST] = !(prefs[Keys.SORT_NEWEST] ?: true)
        }
    }

    suspend fun setThemeMode(mode: Int) {
        context.vaultDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.coerceIn(0, 2)
        }
    }

    suspend fun setAppColorTheme(themeId: Int) {
        context.vaultDataStore.edit { prefs ->
            prefs[Keys.APP_COLOR_THEME] = themeId.coerceIn(0, 11)
        }
    }

    suspend fun setFrostCoverEnabled(enabled: Boolean) {
        context.vaultDataStore.edit { prefs ->
            prefs[Keys.FROST_ENABLED] = enabled
        }
    }

    suspend fun setFrostCoverTheme(themeId: Int) {
        context.vaultDataStore.edit { prefs ->
            prefs[Keys.FROST_THEME] = themeId.coerceIn(0, 10)
        }
    }

    suspend fun setFrostTimeoutSeconds(seconds: Int) {
        context.vaultDataStore.edit { prefs ->
            prefs[Keys.FROST_TIMEOUT_SEC] = seconds.coerceIn(0, 300)
        }
    }

    suspend fun setFrostAnimSpeedMs(durationMs: Int) {
        context.vaultDataStore.edit { prefs ->
            prefs[Keys.FROST_ANIM_SPEED_MS] = durationMs.coerceIn(500, 2400)
        }
    }

    suspend fun setFrostIntensity(intensity: Float) {
        context.vaultDataStore.edit { prefs ->
            prefs[Keys.FROST_INTENSITY] = intensity.coerceIn(0.35f, 1.0f)
        }
    }

    suspend fun setFrostShowClock(show: Boolean) {
        context.vaultDataStore.edit { prefs ->
            prefs[Keys.FROST_SHOW_CLOCK] = show
        }
    }

    suspend fun setFrostShowSeconds(show: Boolean) {
        context.vaultDataStore.edit { prefs ->
            prefs[Keys.FROST_SHOW_SECONDS] = show
        }
    }

    suspend fun setFrostKeepScreenOn(keepOn: Boolean) {
        context.vaultDataStore.edit { prefs ->
            prefs[Keys.FROST_KEEP_SCREEN_ON] = keepOn
        }
    }

    suspend fun setPrivacyScreenLock(enabled: Boolean) {
        context.vaultDataStore.edit { prefs ->
            prefs[Keys.PRIVACY_SCREEN_LOCK] = enabled
        }
    }

    suspend fun setHybridReadableTxt(enabled: Boolean) {
        context.vaultDataStore.edit { prefs ->
            prefs[Keys.HYBRID_TXT] = enabled
        }
    }

    suspend fun setAutoSyncCloud(enabled: Boolean) {
        context.vaultDataStore.edit { prefs ->
            prefs[Keys.AUTO_SYNC] = enabled
        }
    }

    suspend fun recordRecoveryTimestamp(millis: Long) {
        context.vaultDataStore.edit { prefs ->
            prefs[Keys.LAST_RECOVERY] = millis
        }
    }

    suspend fun saveCustomPassphrase(uid: String, passphrase: String) {
        context.vaultDataStore.edit { prefs ->
            if (passphrase.isBlank()) {
                prefs.remove(Keys.wrappedPassphrase(uid))
                prefs.remove(Keys.wrappedPassIv(uid))
            } else {
                val encrypted = CryptoEngine.encryptLocal(passphrase)
                prefs[Keys.wrappedPassphrase(uid)] = encrypted.ciphertextBase64
                prefs[Keys.wrappedPassIv(uid)] = encrypted.ivBase64
            }
        }
    }

    suspend fun getCustomPassphrase(uid: String): String {
        val prefs = context.vaultDataStore.data.first()
        val cipher = prefs[Keys.wrappedPassphrase(uid)] ?: return ""
        val iv = prefs[Keys.wrappedPassIv(uid)] ?: return ""
        return CryptoEngine.decryptLocal(cipher, iv)
    }

    suspend fun getOrCreateLocalSalt(uid: String): String {
        val prefs = context.vaultDataStore.data.first()
        val existing = prefs[Keys.vaultSalt(uid)]
        if (!existing.isNullOrBlank()) return existing
        val newSalt = CryptoEngine.generateSaltBase64()
        context.vaultDataStore.edit { it[Keys.vaultSalt(uid)] = newSalt }
        return newSalt
    }

    suspend fun saveLocalSalt(uid: String, salt: String) {
        context.vaultDataStore.edit { it[Keys.vaultSalt(uid)] = salt }
    }

    suspend fun hasLocalSalt(uid: String): Boolean {
        val prefs = context.vaultDataStore.data.first()
        return !prefs[Keys.vaultSalt(uid)].isNullOrBlank()
    }

    suspend fun isVaultProfileSynced(uid: String): Boolean {
        val prefs = context.vaultDataStore.data.first()
        return prefs[Keys.vaultProfileSynced(uid)] == true && !prefs[Keys.vaultSalt(uid)].isNullOrBlank()
    }

    suspend fun setVaultProfileSynced(uid: String, synced: Boolean) {
        context.vaultDataStore.edit { it[Keys.vaultProfileSynced(uid)] = synced }
    }
}
