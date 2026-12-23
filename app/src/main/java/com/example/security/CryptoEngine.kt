package com.example.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

data class EncryptedBlob(
    val ciphertextBase64: String,
    val ivBase64: String
)

/**
 * Dual-layer encryption engine for NotaVault:
 * 1. Android Keystore hardware-backed AES-256-GCM key for encrypting the local Room database
 *    and protecting stored passphrase material at rest.
 * 2. PBKDF2-HMAC-SHA256 + AES-256-GCM end-to-end encryption (E2EE) key for cloud Firestore sync
 *    and external `.txt` vault recovery blocks.
 */
object CryptoEngine {
    private const val TAG = "CryptoEngine"
    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val LOCAL_MASTER_ALIAS = "notavault_local_room_master_v1"
    private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128
    private const val GCM_IV_BYTES = 12
    private const val PBKDF2_ITERATIONS = 100_000
    private const val KEY_LENGTH_BITS = 256
    private const val VERIFY_MAGIC = "NOTAVAULT_E2EE_VERIFIED_V1"

    private val secureRandom = SecureRandom()

    @Volatile
    private var cachedLocalKey: SecretKey? = null

    private val derivedKeyCacheLock = Any()
    private val derivedKeyCache = object : LinkedHashMap<String, SecretKey>(4, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, SecretKey>?): Boolean = size > 4
    }

    fun clearSensitiveMemoryCaches() {
        synchronized(derivedKeyCacheLock) {
            derivedKeyCache.clear()
        }
    }

    @Synchronized
    private fun getOrCreateKeystoreKey(forceReload: Boolean = false): SecretKey {
        if (!forceReload) {
            cachedLocalKey?.let { return it }
        }
        val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        val existing = keyStore.getKey(LOCAL_MASTER_ALIAS, null) as? SecretKey
        if (existing != null) {
            cachedLocalKey = existing
            return existing
        }

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        val spec = KeyGenParameterSpec.Builder(
            LOCAL_MASTER_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(KEY_LENGTH_BITS)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey().also { cachedLocalKey = it }
    }

    /**
     * Encrypts plaintext using the hardware-backed Android Keystore master key (for local Room DB).
     */
    fun encryptLocal(plaintext: String): EncryptedBlob {
        return try {
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKeystoreKey())
            val iv = cipher.iv
            val cipherBytes = cipher.doFinal(plaintext.toByteArray(StandardCharsets.UTF_8))
            EncryptedBlob(
                ciphertextBase64 = Base64.encodeToString(cipherBytes, Base64.NO_WRAP),
                ivBase64 = Base64.encodeToString(iv, Base64.NO_WRAP)
            )
        } catch (e: Exception) {
            try {
                val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
                cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKeystoreKey(forceReload = true))
                val iv = cipher.iv
                val cipherBytes = cipher.doFinal(plaintext.toByteArray(StandardCharsets.UTF_8))
                EncryptedBlob(
                    ciphertextBase64 = Base64.encodeToString(cipherBytes, Base64.NO_WRAP),
                    ivBase64 = Base64.encodeToString(iv, Base64.NO_WRAP)
                )
            } catch (retryEx: Exception) {
                Log.e(TAG, "Local keystore encryption failed", retryEx)
                throw IllegalStateException("Local encryption failed", retryEx)
            }
        }
    }

    /**
     * Decrypts ciphertext using the hardware-backed Android Keystore master key.
     */
    fun decryptLocal(ciphertextBase64: String, ivBase64: String): String {
        if (ciphertextBase64.isBlank() || ivBase64.isBlank()) return ""
        return try {
            val iv = Base64.decode(ivBase64, Base64.NO_WRAP)
            if (iv.size != GCM_IV_BYTES) return ""
            val cipherBytes = Base64.decode(ciphertextBase64, Base64.NO_WRAP)
            if (cipherBytes.isEmpty()) return ""
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            val spec = GCMParameterSpec(GCM_TAG_BITS, iv)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKeystoreKey(), spec)
            String(cipher.doFinal(cipherBytes), StandardCharsets.UTF_8)
        } catch (e: Exception) {
            Log.w(TAG, "Local keystore decryption failed")
            ""
        }
    }

    /**
     * Generates a random 16-byte Base64 salt for a user's E2EE cloud vault.
     */
    fun generateSaltBase64(): String {
        val salt = ByteArray(16)
        secureRandom.nextBytes(salt)
        return Base64.encodeToString(salt, Base64.NO_WRAP)
    }

    /**
     * Derives a 256-bit AES E2EE key from the user's UID, optional custom passphrase, and vault salt.
     * Caches the derived SecretKey in memory under a SHA-256 fingerprint so 100,000-iteration PBKDF2
     * does not repeatedly burn CPU/battery across calls.
     */
    fun deriveE2eeKey(userId: String, passphrase: String, saltBase64: String): SecretKey {
        val fingerprintBytes = MessageDigest.getInstance("SHA-256")
            .digest("$userId|$passphrase|$saltBase64".toByteArray(StandardCharsets.UTF_8))
        val cacheKey = Base64.encodeToString(fingerprintBytes, Base64.NO_WRAP)
        synchronized(derivedKeyCacheLock) {
            derivedKeyCache[cacheKey]?.let { return it }
        }

        val saltBytes = try {
            Base64.decode(saltBase64, Base64.NO_WRAP)
        } catch (_: Exception) {
            saltBase64.toByteArray(StandardCharsets.UTF_8)
        }
        val secretChars = if (passphrase.isNotBlank()) {
            "$userId::$passphrase".toCharArray()
        } else {
            "notavault-default-e2ee::$userId".toCharArray()
        }
        val spec = PBEKeySpec(secretChars, saltBytes, PBKDF2_ITERATIONS, KEY_LENGTH_BITS)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val keyBytes = try {
            factory.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
            secretChars.fill('\u0000')
        }
        val derived = SecretKeySpec(keyBytes, "AES")
        synchronized(derivedKeyCacheLock) {
            derivedKeyCache[cacheKey] = derived
        }
        return derived
    }

    /**
     * Encrypts plaintext using the user's E2EE AES-256-GCM key with a fresh 96-bit random IV.
     */
    fun encryptE2ee(plaintext: String, key: SecretKey): EncryptedBlob {
        val iv = ByteArray(GCM_IV_BYTES)
        secureRandom.nextBytes(iv)
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val cipherBytes = cipher.doFinal(plaintext.toByteArray(StandardCharsets.UTF_8))
        return EncryptedBlob(
            ciphertextBase64 = Base64.encodeToString(cipherBytes, Base64.NO_WRAP),
            ivBase64 = Base64.encodeToString(iv, Base64.NO_WRAP)
        )
    }

    /**
     * Decrypts an E2EE AES-256-GCM ciphertext. Returns null if the key/passphrase does not match
     * or if integrity authentication fails.
     */
    fun decryptE2ee(ciphertextBase64: String, ivBase64: String, key: SecretKey): String? {
        if (ciphertextBase64.isBlank() || ivBase64.isBlank()) return null
        return try {
            val iv = Base64.decode(ivBase64, Base64.NO_WRAP)
            if (iv.size != GCM_IV_BYTES) return null
            val cipherBytes = Base64.decode(ciphertextBase64, Base64.NO_WRAP)
            if (cipherBytes.isEmpty()) return null
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(cipherBytes), StandardCharsets.UTF_8)
        } catch (e: Exception) {
            Log.w(TAG, "E2EE decryption failed (possible key mismatch or tampered data)")
            null
        }
    }

    /**
     * Creates a compact "iv.ciphertext" token encrypting a known marker so another device can
     * confirm the user entered the right E2EE passphrase.
     */
    fun createKeyCheckToken(key: SecretKey): String {
        val blob = encryptE2ee(VERIFY_MAGIC, key)
        return "${blob.ivBase64}.${blob.ciphertextBase64}"
    }

    fun verifyKeyCheckToken(token: String, key: SecretKey): Boolean {
        val parts = token.split(".", limit = 2)
        if (parts.size != 2) return false
        val decrypted = decryptE2ee(parts[1], parts[0], key)
        return decrypted == VERIFY_MAGIC
    }

    fun sha256Short(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(input.toByteArray(StandardCharsets.UTF_8))
        return digest.take(6).joinToString("") { "%02x".format(it) }
    }
}
