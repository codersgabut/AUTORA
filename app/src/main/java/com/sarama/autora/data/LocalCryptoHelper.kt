package com.sarama.autora.data

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec

/**
 * Local cryptographic protection for Bikora settings:
 * - Salted PBKDF2-HMAC-SHA256 hashing for App PIN and Pattern (with seamless legacy verification).
 * - Android Keystore AES-256-GCM encryption at rest for deviceSerial and enrolled face templates.
 */
object LocalCryptoHelper {
    private const val PBKDF2_PREFIX = "pbkdf2_v1$"
    private const val PBKDF2_ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val PBKDF2_ITERATIONS = 65_536
    private const val PBKDF2_SALT_BYTES = 16
    private const val PBKDF2_KEY_BITS = 256

    private const val AES_GCM_PREFIX = "aesgcm_v1$"
    private const val ANDROID_KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val KEYSTORE_ALIAS = "bikora_local_settings_aes_v1"
    private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128

    private val secureRandom = SecureRandom()

    fun isHashedSecret(stored: String): Boolean =
        stored.startsWith(PBKDF2_PREFIX) && stored.split('$').size == 3

    fun isEncryptedAtRest(stored: String): Boolean =
        stored.startsWith(AES_GCM_PREFIX) && stored.split('$').size == 3

    fun isValidStoredPin(stored: String): Boolean {
        val clean = stored.trim()
        if (clean.isEmpty()) return false
        return isHashedSecret(clean) || (clean.length == 4 && clean.all { it.isDigit() })
    }

    fun isValidStoredPattern(stored: String): Boolean {
        val clean = stored.trim()
        if (clean.isEmpty()) return false
        return isHashedSecret(clean) || clean.split('-').count { it.isNotEmpty() } >= 4
    }

    fun hashSecret(plain: String): String {
        val salt = ByteArray(PBKDF2_SALT_BYTES).also { secureRandom.nextBytes(it) }
        val derived = derivePbkdf2(plain.toCharArray(), salt)
        val saltB64 = Base64.getEncoder().encodeToString(salt)
        val hashB64 = Base64.getEncoder().encodeToString(derived)
        return "$PBKDF2_PREFIX$saltB64$$hashB64"
    }

    fun hashPinIfNeeded(pinOrHash: String): String {
        val clean = pinOrHash.trim()
        if (clean.isEmpty()) return ""
        if (isHashedSecret(clean)) return clean
        val digits = clean.filter { it.isDigit() }.take(6)
        return if (digits.length >= 4) hashSecret(digits) else ""
    }

    fun hashPatternIfNeeded(patternOrHash: String): String {
        val clean = patternOrHash.trim()
        if (clean.isEmpty()) return ""
        if (isHashedSecret(clean)) return clean
        val valid = clean.split('-').count { it.isNotEmpty() } >= 4
        return if (valid) hashSecret(clean) else ""
    }

    /**
     * Constant-time verification of a plaintext PIN or Pattern against either a PBKDF2 hash
     * or a legacy plaintext stored value.
     */
    fun verifySecret(enteredPlain: String, storedValue: String): Boolean {
        val cleanEntered = enteredPlain.trim()
        val cleanStored = storedValue.trim()
        if (cleanEntered.isEmpty() || cleanStored.isEmpty()) return false

        if (isHashedSecret(cleanStored)) {
            val parts = cleanStored.split('$')
            if (parts.size != 3) return false
            val salt = runCatching { Base64.getDecoder().decode(parts[1]) }.getOrNull() ?: return false
            val expectedHash = runCatching { Base64.getDecoder().decode(parts[2]) }.getOrNull() ?: return false
            if (salt.isEmpty() || expectedHash.isEmpty()) return false
            val actualHash = derivePbkdf2(cleanEntered.toCharArray(), salt)
            return MessageDigest.isEqual(actualHash, expectedHash)
        }

        // Legacy plaintext comparison in constant time
        return MessageDigest.isEqual(
            cleanEntered.toByteArray(Charsets.UTF_8),
            cleanStored.toByteArray(Charsets.UTF_8)
        )
    }

    fun encryptAtRest(plain: String): String {
        if (plain.isEmpty()) return ""
        if (isEncryptedAtRest(plain)) return plain
        if (!isAndroidKeystoreAvailable()) return plain

        val firstKey = getOrCreateKeystoreSecretKey()
        if (firstKey != null) {
            encryptWithKey(plain, firstKey)?.let { return it }
        }

        // Retry once after deleting a potentially invalidated/corrupted Keystore alias.
        deleteKeystoreKeyQuietly()
        val freshKey = getOrCreateKeystoreSecretKey()
        if (freshKey != null) {
            encryptWithKey(plain, freshKey)?.let { return it }
        }
        // Fail closed on Android devices with AndroidKeyStore so secrets are never silently saved in plaintext.
        return ""
    }

    data class DecryptResult(
        val value: String,
        val failed: Boolean = false
    )

    fun decryptAtRestDetailed(stored: String): DecryptResult {
        if (stored.isEmpty()) return DecryptResult(value = "", failed = false)
        if (!isEncryptedAtRest(stored)) return DecryptResult(value = stored, failed = false)
        val key = getOrCreateKeystoreSecretKey() ?: return DecryptResult(value = "", failed = true)
        return runCatching {
            val parts = stored.split('$')
            if (parts.size != 3) return DecryptResult(value = "", failed = true)
            val iv = Base64.getDecoder().decode(parts[1])
            val cipherBytes = Base64.getDecoder().decode(parts[2])
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            DecryptResult(value = String(cipher.doFinal(cipherBytes), Charsets.UTF_8), failed = false)
        }.getOrElse {
            DecryptResult(value = "", failed = true)
        }
    }

    fun decryptAtRest(stored: String): String = decryptAtRestDetailed(stored).value

    private fun isAndroidKeystoreAvailable(): Boolean = runCatching {
        KeyStore.getInstance(ANDROID_KEYSTORE_PROVIDER)
        true
    }.getOrDefault(false)

    private fun encryptWithKey(plain: String, key: SecretKey): String? = runCatching {
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val iv = cipher.iv
        val cipherBytes = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        val ivB64 = Base64.getEncoder().encodeToString(iv)
        val ctB64 = Base64.getEncoder().encodeToString(cipherBytes)
        "$AES_GCM_PREFIX$ivB64$$ctB64"
    }.getOrNull()

    @Synchronized
    private fun deleteKeystoreKeyQuietly() {
        runCatching {
            val ks = KeyStore.getInstance(ANDROID_KEYSTORE_PROVIDER)
            ks.load(null)
            if (ks.containsAlias(KEYSTORE_ALIAS)) {
                ks.deleteEntry(KEYSTORE_ALIAS)
            }
        }
    }

    private fun derivePbkdf2(chars: CharArray, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(chars, salt, PBKDF2_ITERATIONS, PBKDF2_KEY_BITS)
        return try {
            SecretKeyFactory.getInstance(PBKDF2_ALGORITHM).generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    @Synchronized
    private fun getOrCreateKeystoreSecretKey(): SecretKey? {
        return runCatching {
            val ks = KeyStore.getInstance(ANDROID_KEYSTORE_PROVIDER)
            ks.load(null)
            (ks.getKey(KEYSTORE_ALIAS, null) as? SecretKey)?.let { return@runCatching it }

            val keyGenerator = KeyGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_AES,
                ANDROID_KEYSTORE_PROVIDER
            )
            val spec = KeyGenParameterSpec.Builder(
                KEYSTORE_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
            keyGenerator.init(spec)
            keyGenerator.generateKey()
        }.getOrNull()
    }
}
