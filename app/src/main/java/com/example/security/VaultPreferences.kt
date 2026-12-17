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
    val hybridReadableTxt: Boolean = true, // true = readable UTF-8 + E2EE block; false = E2EE block only
    val hasCustomPassphrase: Boolean = false,
    val lastRecoveryMillis: Long = 0L,
    val autoSyncCloud: Boolean = true,
    val offlineAiOnly: Boolean = true, // true = 100% On-Device Offline AI on all devices; false = Hybrid Gemini Cloud + Offline Fallback
    val ttsSpeechRate: Float = 1.0f,
    val offlineLocalSession: Boolean = false
)

class VaultPreferences(private val context: Context) {
    private object Keys {
        val GRID_VIEW = booleanPreferencesKey("grid_view")
        val SORT_NEWEST = booleanPreferencesKey("sort_newest")
        val THEME_MODE = intPreferencesKey("theme_mode")
        val HYBRID_TXT = booleanPreferencesKey("hybrid_readable_txt")
        val AUTO_SYNC = booleanPreferencesKey("auto_sync_cloud")
        val OFFLINE_AI_ONLY = booleanPreferencesKey("offline_ai_only")
        val TTS_SPEECH_RATE = floatPreferencesKey("tts_speech_rate")
        val OFFLINE_LOCAL_SESSION = booleanPreferencesKey("offline_local_session")
        val LAST_RECOVERY = longPreferencesKey("last_recovery_millis")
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
            hybridReadableTxt = prefs[Keys.HYBRID_TXT] ?: true,
            hasCustomPassphrase = !prefs[Keys.wrappedPassphrase(uid)].isNullOrBlank(),
            lastRecoveryMillis = prefs[Keys.LAST_RECOVERY] ?: 0L,
            autoSyncCloud = prefs[Keys.AUTO_SYNC] ?: true,
            offlineAiOnly = prefs[Keys.OFFLINE_AI_ONLY] ?: true,
            ttsSpeechRate = (prefs[Keys.TTS_SPEECH_RATE] ?: 1.0f).coerceIn(0.6f, 2.0f),
            offlineLocalSession = prefs[Keys.OFFLINE_LOCAL_SESSION] ?: false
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
