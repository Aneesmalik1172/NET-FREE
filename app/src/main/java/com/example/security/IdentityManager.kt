package com.example.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.DnsPreset
import com.example.model.SupportedGame
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private val Context.netFastDataStore: DataStore<Preferences> by preferencesDataStore(name = "netfast_prefs")

/**
 * Generates and persists the installation's cryptographically random Guest ID (NETFAST-XXXXXXXXXXXX).
 * Never uses IMEI or invasive device fingerprinting.
 */
class IdentityManager(private val context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val secureRandom = SecureRandom()

    fun getOrCreateGuestUserId(): String {
        val existing = readDecryptedUserId()
        if (existing != null && USER_ID_REGEX.matches(existing)) {
            return existing
        }
        val freshId = generateSecureUserId(secureRandom)
        saveEncryptedUserId(freshId)
        return freshId
    }

    private fun readDecryptedUserId(): String? {
        val encrypted = prefs.getString(KEY_ENC_USER_ID, null)
        val ivB64 = prefs.getString(KEY_ENC_IV, null)
        if (!encrypted.isNullOrBlank() && !ivB64.isNullOrBlank()) {
            return try {
                val key = getOrCreateAesKey() ?: return prefs.getString(KEY_FALLBACK_USER_ID, null)
                val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
                val iv = Base64.decode(ivB64, Base64.NO_WRAP)
                cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
                val plainBytes = cipher.doFinal(Base64.decode(encrypted, Base64.NO_WRAP))
                String(plainBytes, Charsets.UTF_8)
            } catch (_: Exception) {
                prefs.getString(KEY_FALLBACK_USER_ID, null)
            }
        }
        return prefs.getString(KEY_FALLBACK_USER_ID, null)
    }

    private fun saveEncryptedUserId(userId: String) {
        try {
            val key = getOrCreateAesKey()
            if (key != null) {
                val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
                cipher.init(Cipher.ENCRYPT_MODE, key)
                val encrypted = cipher.doFinal(userId.toByteArray(Charsets.UTF_8))
                prefs.edit()
                    .putString(KEY_ENC_USER_ID, Base64.encodeToString(encrypted, Base64.NO_WRAP))
                    .putString(KEY_ENC_IV, Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
                    .remove(KEY_FALLBACK_USER_ID)
                    .apply()
                return
            }
        } catch (_: Exception) {
            // Fallback for headless JVM/Robolectric tests where AndroidKeyStore provider is absent
        }
        prefs.edit().putString(KEY_FALLBACK_USER_ID, userId).apply()
    }

    private fun getOrCreateAesKey(): SecretKey? {
        return try {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val existing = keyStore.getKey(KEYSTORE_ALIAS, null) as? SecretKey
            if (existing != null) return existing
            val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
            val spec = KeyGenParameterSpec.Builder(
                KEYSTORE_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
            keyGen.init(spec)
            keyGen.generateKey()
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        private const val PREFS_NAME = "netfast_identity_vault"
        private const val KEY_ENC_USER_ID = "enc_user_id"
        private const val KEY_ENC_IV = "enc_iv"
        private const val KEY_FALLBACK_USER_ID = "fallback_user_id"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEYSTORE_ALIAS = "netfast_identity_aes_key"
        private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
        private const val ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val USER_ID_REGEX = Regex("^NETFAST-[A-Z0-9]{12}$")

        fun generateSecureUserId(random: SecureRandom = SecureRandom()): String {
            val sb = StringBuilder("NETFAST-")
            repeat(12) {
                sb.append(ALPHABET[random.nextInt(ALPHABET.length)])
            }
            return sb.toString()
        }
    }
}

data class UserAppPreferences(
    val darkTheme: Boolean = false,
    val languageCode: String = "en",
    val notificationsEnabled: Boolean = true,
    val gamingModeEnabled: Boolean = false,
    val selectedGame: SupportedGame = SupportedGame.PUBG_MOBILE,
    val selectedGameId: String = selectedGame.id,
    val dnsPreset: DnsPreset = DnsPreset.CLOUDFLARE,
    val customDnsPrimary: String = "1.1.1.1",
    val customDnsSecondary: String = "1.0.0.1",
    val backgroundMonitoringEnabled: Boolean = true,
    val autoDnsBenchmark: Boolean = true,
    val stabilityAlertsEnabled: Boolean = true,
    val voiceGuidanceEnabled: Boolean = true,
)

class UserPreferencesStore(private val context: Context) {

    private object Keys {
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val LANGUAGE = stringPreferencesKey("language_code")
        val NOTIFICATIONS = booleanPreferencesKey("notifications_enabled")
        val GAMING_MODE = booleanPreferencesKey("gaming_mode_enabled")
        val SELECTED_GAME = stringPreferencesKey("selected_game")
        val SELECTED_GAME_ID = stringPreferencesKey("selected_game_id")
        val DNS_PRESET = stringPreferencesKey("dns_preset")
        val CUSTOM_DNS_PRIMARY = stringPreferencesKey("custom_dns_primary")
        val CUSTOM_DNS_SECONDARY = stringPreferencesKey("custom_dns_secondary")
        val BACKGROUND_MONITORING = booleanPreferencesKey("background_monitoring_enabled")
        val AUTO_DNS_BENCHMARK = booleanPreferencesKey("auto_dns_benchmark")
        val STABILITY_ALERTS = booleanPreferencesKey("stability_alerts_enabled")
        val VOICE_GUIDANCE = booleanPreferencesKey("voice_guidance_enabled")
    }

    val preferencesFlow: Flow<UserAppPreferences> = context.netFastDataStore.data.map { prefs ->
        val rawSelectedId = prefs[Keys.SELECTED_GAME_ID] ?: prefs[Keys.SELECTED_GAME] ?: SupportedGame.PUBG_MOBILE.id
        UserAppPreferences(
            darkTheme = prefs[Keys.DARK_THEME] ?: false,
            languageCode = prefs[Keys.LANGUAGE] ?: "en",
            notificationsEnabled = prefs[Keys.NOTIFICATIONS] ?: true,
            gamingModeEnabled = prefs[Keys.GAMING_MODE] ?: false,
            selectedGame = SupportedGame.fromId(rawSelectedId),
            selectedGameId = rawSelectedId,
            dnsPreset = DnsPreset.fromId(prefs[Keys.DNS_PRESET]),
            customDnsPrimary = prefs[Keys.CUSTOM_DNS_PRIMARY] ?: "1.1.1.1",
            customDnsSecondary = prefs[Keys.CUSTOM_DNS_SECONDARY] ?: "1.0.0.1",
            backgroundMonitoringEnabled = prefs[Keys.BACKGROUND_MONITORING] ?: true,
            autoDnsBenchmark = prefs[Keys.AUTO_DNS_BENCHMARK] ?: true,
            stabilityAlertsEnabled = prefs[Keys.STABILITY_ALERTS] ?: true,
            voiceGuidanceEnabled = prefs[Keys.VOICE_GUIDANCE] ?: true,
        )
    }

    suspend fun setDarkTheme(enabled: Boolean) = update { it[Keys.DARK_THEME] = enabled }
    suspend fun setLanguage(code: String) = update { it[Keys.LANGUAGE] = code }
    suspend fun setNotifications(enabled: Boolean) = update { it[Keys.NOTIFICATIONS] = enabled }
    suspend fun setGamingMode(enabled: Boolean) = update { it[Keys.GAMING_MODE] = enabled }
    suspend fun setSelectedGame(game: SupportedGame) = update {
        it[Keys.SELECTED_GAME] = game.id
        it[Keys.SELECTED_GAME_ID] = game.id
    }
    suspend fun setSelectedGameId(gameId: String) = update {
        it[Keys.SELECTED_GAME_ID] = gameId
        SupportedGame.entries.firstOrNull { g -> g.id == gameId }?.let { match ->
            it[Keys.SELECTED_GAME] = match.id
        }
    }
    suspend fun setDnsPreset(preset: DnsPreset) = update { it[Keys.DNS_PRESET] = preset.id }
    suspend fun setCustomDns(primary: String, secondary: String) = update {
        it[Keys.CUSTOM_DNS_PRIMARY] = primary.trim()
        it[Keys.CUSTOM_DNS_SECONDARY] = secondary.trim()
    }
    suspend fun setBackgroundMonitoring(enabled: Boolean) = update { it[Keys.BACKGROUND_MONITORING] = enabled }
    suspend fun setAutoDnsBenchmark(enabled: Boolean) = update { it[Keys.AUTO_DNS_BENCHMARK] = enabled }
    suspend fun setStabilityAlerts(enabled: Boolean) = update { it[Keys.STABILITY_ALERTS] = enabled }
    suspend fun setVoiceGuidance(enabled: Boolean) = update { it[Keys.VOICE_GUIDANCE] = enabled }

    private suspend fun update(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.netFastDataStore.edit { block(it) }
    }
}
