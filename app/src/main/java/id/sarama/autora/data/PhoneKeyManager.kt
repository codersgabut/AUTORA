package id.sarama.autora.data

import android.content.Context
import id.sarama.autora.network.ProtocolAuthUtils
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale

data class PhoneIdentityKey(
    val phoneId: String,
    val phoneKeyHex: String,
    val enrolled: Boolean = false,
    val slot: Int = 0
)

/**
 * Manajemen identitas kriptografi per-ponsel (Anti-Kloning, 100% offline).
 *
 * - Kode Perangkat hanya dipakai untuk aktivasi awal / jendela ganti HP.
 * - Setelah Slot 1 (Ponsel Utama) terisi, koneksi harian WS, BLE, dan HTTP
 *   wajib membuktikan kepemilikan kunci acak 120-bit (30 hex chars) milik ponsel ini.
 * - Disimpan terenkripsi AES-256-GCM via Android Keystore ([LocalCryptoHelper]).
 */
object PhoneKeyManager {
    private const val PREFS_NAME = "autora_phone_keys"
    private const val PHONE_ID_BYTES = 4    // 8 hex chars
    private const val PHONE_KEY_BYTES = 15  // 30 hex chars (muat utuh di upperKey[32] firmware)
    private const val RECORD_VERSION = "v1"

    private val secureRandom = SecureRandom()
    private val memCache = java.util.concurrent.ConcurrentHashMap<String, PhoneIdentityKey>()
    private val missingKeys = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    private fun toHexUpper(bytes: ByteArray): String = buildString(bytes.size * 2) {
        for (b in bytes) append("%02X".format(Locale.US, b.toInt() and 0xFF))
    }

    private fun toHexLower(bytes: ByteArray): String = buildString(bytes.size * 2) {
        for (b in bytes) append("%02x".format(Locale.US, b.toInt() and 0xFF))
    }

    private fun hexToBytes(hex: String): ByteArray? {
        val clean = hex.trim()
        if (clean.length % 2 != 0) return null
        val out = ByteArray(clean.length / 2)
        for (i in out.indices) {
            val hi = clean[i * 2].digitToIntOrNull(16) ?: return null
            val lo = clean[i * 2 + 1].digitToIntOrNull(16) ?: return null
            out[i] = ((hi shl 4) or lo).toByte()
        }
        return out
    }

    internal fun storageKeyForSerial(serial: String): String {
        val norm = serial.trim().uppercase(Locale.US).toByteArray(Charsets.UTF_8)
        val digest = MessageDigest.getInstance("SHA-256").digest(norm)
        return buildString(16) {
            for (i in 0 until 8) append("%02x".format(Locale.US, digest[i].toInt() and 0xFF))
        }
    }

    internal fun encodeRecord(key: PhoneIdentityKey): String =
        "$RECORD_VERSION|${key.phoneId.uppercase(Locale.US)}|${key.phoneKeyHex.uppercase(Locale.US)}|${if (key.enrolled) 1 else 0}|${key.slot.coerceIn(0, 2)}"

    internal fun decodeRecord(raw: String?): PhoneIdentityKey? {
        if (raw.isNullOrBlank()) return null
        val parts = raw.split('|')
        if (parts.size != 5 || parts[0] != RECORD_VERSION) return null
        val id = parts[1].trim().uppercase(Locale.US)
        val keyHex = parts[2].trim().uppercase(Locale.US)
        if (id.length != PHONE_ID_BYTES * 2 || keyHex.length != PHONE_KEY_BYTES * 2) return null
        if (hexToBytes(id) == null || hexToBytes(keyHex) == null) return null
        val enrolled = parts[3] == "1"
        val slot = parts[4].toIntOrNull()?.coerceIn(0, 2) ?: 0
        return PhoneIdentityKey(phoneId = id, phoneKeyHex = keyHex, enrolled = enrolled, slot = slot)
    }

    @Synchronized
    fun getExisting(context: Context?, serial: String): PhoneIdentityKey? {
        if (context == null) return null
        val cleanSerial = serial.trim()
        if (cleanSerial.isEmpty()) return null
        val cacheKey = storageKeyForSerial(cleanSerial)
        memCache[cacheKey]?.let { return it }
        if (missingKeys.contains(cacheKey)) return null
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val stored = prefs.getString(cacheKey, null)
        if (stored == null) {
            missingKeys.add(cacheKey)
            return null
        }
        val decrypted = LocalCryptoHelper.decryptAtRestDetailed(stored)
        if (decrypted.failed || decrypted.value.isBlank()) return null
        val decoded = decodeRecord(decrypted.value)
        if (decoded != null) {
            missingKeys.remove(cacheKey)
            memCache[cacheKey] = decoded
        }
        return decoded
    }

    @Synchronized
    fun getOrCreate(context: Context?, serial: String): PhoneIdentityKey? {
        if (context == null) return null
        val cleanSerial = serial.trim()
        if (cleanSerial.isEmpty()) return null
        getExisting(context, cleanSerial)?.let { return it }
        val fresh = generateRandomIdentity()
        save(context, cleanSerial, fresh)
        return fresh
    }

    @Synchronized
    fun save(context: Context, serial: String, key: PhoneIdentityKey) {
        val cleanSerial = serial.trim()
        if (cleanSerial.isEmpty()) return
        val encrypted = LocalCryptoHelper.encryptAtRest(encodeRecord(key))
        if (encrypted.isBlank()) return
        val cacheKey = storageKeyForSerial(cleanSerial)
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(cacheKey, encrypted)
            .apply()
        missingKeys.remove(cacheKey)
        memCache[cacheKey] = key
    }

    @Synchronized
    fun markEnrolled(context: Context?, serial: String, slot: Int) {
        if (context == null) return
        val cleanSerial = serial.trim()
        if (cleanSerial.isEmpty()) return
        val existing = getExisting(context, cleanSerial) ?: return
        save(context, cleanSerial, existing.copy(enrolled = true, slot = slot.coerceIn(1, 2)))
    }

    @Synchronized
    fun ensureEnrolledIfMissing(context: Context?, serial: String) {
        if (context == null) return
        val cleanSerial = serial.trim()
        if (cleanSerial.isEmpty()) return
        val existing = getExisting(context, cleanSerial) ?: return
        if (!existing.enrolled) {
            val safeSlot = if (existing.slot in 1..2) existing.slot else 1
            save(context, cleanSerial, existing.copy(enrolled = true, slot = safeSlot))
        }
    }

    @Synchronized
    fun markUnenrolled(context: Context?, serial: String) {
        if (context == null) return
        val cleanSerial = serial.trim()
        if (cleanSerial.isEmpty()) return
        val existing = getExisting(context, cleanSerial) ?: return
        if (existing.enrolled || existing.slot != 0) {
            save(context, cleanSerial, existing.copy(enrolled = false, slot = 0))
        }
    }

    @Synchronized
    fun clearForSerial(context: Context?, serial: String) {
        if (context == null) return
        val cleanSerial = serial.trim()
        if (cleanSerial.isEmpty()) return
        val cacheKey = storageKeyForSerial(cleanSerial)
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(cacheKey)
            .apply()
        memCache.remove(cacheKey)
        missingKeys.add(cacheKey)
    }

    internal data class ChallengeReplySelection(
        val replyCommand: String,
        val signingKey: String,
        val usedAuth2: Boolean
    )

    internal fun selectChallengeReplyDetailed(
        hasPhoneLockField: Boolean,
        phoneLock: Boolean,
        phonePairMode: Int,
        serial: String,
        nonce: String,
        existingKey: PhoneIdentityKey?,
        getOrCreateKey: () -> PhoneIdentityKey?
    ): ChallengeReplySelection {
        val legacyAuth = {
            ChallengeReplySelection(
                replyCommand = "auth:${ProtocolAuthUtils.computeHmacSha256HexUpperKey(serial, nonce)}",
                signingKey = serial,
                usedAuth2 = false
            )
        }
        return when {
            !hasPhoneLockField -> legacyAuth()
            !phoneLock -> {
                val key = getOrCreateKey()
                if (key != null) {
                    ChallengeReplySelection(
                        replyCommand = buildBindCommand(1, key, serial, nonce),
                        signingKey = key.phoneKeyHex,
                        usedAuth2 = false
                    )
                } else {
                    legacyAuth()
                }
            }
            existingKey != null && (existingKey.enrolled || phonePairMode == 0) -> {
                ChallengeReplySelection(
                    replyCommand = computeAuth2Command(existingKey, serial, nonce),
                    signingKey = existingKey.phoneKeyHex,
                    usedAuth2 = true
                )
            }
            phonePairMode == 1 || phonePairMode == 2 -> {
                val fresh = getOrCreateKey()
                if (fresh != null) {
                    ChallengeReplySelection(
                        replyCommand = buildBindCommand(phonePairMode, fresh, serial, nonce),
                        signingKey = fresh.phoneKeyHex,
                        usedAuth2 = false
                    )
                } else {
                    legacyAuth()
                }
            }
            else -> legacyAuth()
        }
    }

    internal fun selectChallengeReply(
        hasPhoneLockField: Boolean,
        phoneLock: Boolean,
        phonePairMode: Int,
        serial: String,
        nonce: String,
        existingKey: PhoneIdentityKey?,
        getOrCreateKey: () -> PhoneIdentityKey?
    ): String = selectChallengeReplyDetailed(
        hasPhoneLockField = hasPhoneLockField,
        phoneLock = phoneLock,
        phonePairMode = phonePairMode,
        serial = serial,
        nonce = nonce,
        existingKey = existingKey,
        getOrCreateKey = getOrCreateKey
    ).replyCommand

    internal fun generateRandomIdentity(): PhoneIdentityKey {
        val idBytes = ByteArray(PHONE_ID_BYTES)
        val keyBytes = ByteArray(PHONE_KEY_BYTES)
        do {
            secureRandom.nextBytes(idBytes)
        } while (idBytes.all { it == 0.toByte() })
        do {
            secureRandom.nextBytes(keyBytes)
        } while (keyBytes.all { it == 0.toByte() })
        return PhoneIdentityKey(
            phoneId = toHexUpper(idBytes),
            phoneKeyHex = toHexUpper(keyBytes),
            enrolled = false,
            slot = 0
        )
    }

    /**
     * Format: `auth2:<phoneIdHex8>:<sigHex64>`
     * `sig = HMAC-SHA256(UPPER(phoneKeyHex), UPPER(serial) + ":" + nonce)`
     */
    fun computeAuth2Command(key: PhoneIdentityKey, serial: String, nonce: String): String {
        val serialUpper = serial.trim().uppercase(Locale.US)
        val msg = "$serialUpper:$nonce"
        val sig = ProtocolAuthUtils.computeHmacSha256HexUpperKey(key.phoneKeyHex, msg)
        return "auth2:${key.phoneId.uppercase(Locale.US)}:$sig"
    }

    /**
     * HTTP signature when `phoneLock == true`:
     * `sig = HMAC-SHA256(UPPER(phoneKeyHex), UPPER(serial) + ":" + LOWER(nonce) + ":" + LOWER(normCmd))`
     */
    fun computeHttpAuth2Signature(
        key: PhoneIdentityKey,
        serial: String,
        nonce: String,
        cmdPath: String
    ): String {
        val serialUpper = serial.trim().uppercase(Locale.US)
        val nonceLower = nonce.trim().lowercase(Locale.US)
        val normCmd = cmdPath.trim().removePrefix("/").lowercase(Locale.US)
        val msg = "$serialUpper:$nonceLower:$normCmd"
        return ProtocolAuthUtils.computeHmacSha256HexUpperKey(key.phoneKeyHex, msg)
    }

    /**
     * Format: `bind:<slotMode>:<phoneIdHex8>:<maskedKeyHex30>:<proofHex64>`
     * `mask = first 15 bytes of HMAC-SHA256(UPPER(serial), "bind:" + nonce)`
     * `proof = HMAC-SHA256(UPPER(serial), "bind:" + nonce + ":" + slotMode + ":" + UPPER(phoneId) + ":" + LOWER(maskedKeyHex))`
     */
    fun buildBindCommand(
        slotMode: Int,
        key: PhoneIdentityKey,
        serial: String,
        nonce: String
    ): String {
        require(slotMode == 1 || slotMode == 2) { "slotMode must be 1 or 2" }
        val rawKey = hexToBytes(key.phoneKeyHex)
            ?: error("Invalid phoneKeyHex length")
        require(rawKey.size == PHONE_KEY_BYTES) { "phoneKey must be $PHONE_KEY_BYTES bytes" }

        val maskHex = ProtocolAuthUtils.computeHmacSha256HexUpperKey(serial, "bind:$nonce")
        val maskBytes = hexToBytes(maskHex)
            ?: error("Invalid maskHex")
        val masked = ByteArray(PHONE_KEY_BYTES) { i ->
            (rawKey[i].toInt() xor maskBytes[i].toInt()).toByte()
        }
        val idUpper = key.phoneId.uppercase(Locale.US)
        val maskedLower = toHexLower(masked)
        val proofMsg = "bind:$nonce:$slotMode:$idUpper:$maskedLower"
        val proofHex = ProtocolAuthUtils.computeHmacSha256HexUpperKey(serial, proofMsg)
        return "bind:$slotMode:$idUpper:$maskedLower:$proofHex"
    }
}
