package id.sarama.autora.data

import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets
import java.security.SecureRandom
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

data class GarageBackupVehicle(
    val name: String,
    val brandModel: String,
    val plateNumber: String,
    val category: String,
    val ipAddress: String,
    val port: Int,
    val serialNumber: String,
    val isManualTransmission: Boolean,
    val lastOilChangeDate: String,
    val lastOilChangeKm: Int,
    val oilIntervalKm: Int,
    val oilIntervalMonths: Int,
    val stnkDueDate: String,
    val serviceNotes: String,
    val isSelected: Boolean
)

data class GarageBackupPreferences(
    val vehicleMode: String,
    val themeMode: String,
    val motorTheme: String,
    val carTheme: String,
    val hapticEnabled: Boolean,
    val autoNightSilenceEnabled: Boolean
)

data class GarageBackupPayload(
    val schemaVersion: Int = GarageBackupCodec.SCHEMA_VERSION,
    val exportedAtMs: Long,
    val vehicles: List<GarageBackupVehicle>,
    val preferences: GarageBackupPreferences
)

sealed class GarageBackupDecodeResult {
    data class Success(val payload: GarageBackupPayload) : GarageBackupDecodeResult()
    data object InvalidFormat : GarageBackupDecodeResult()
    data object WrongPasswordOrCorrupted : GarageBackupDecodeResult()
}

/**
 * Pure JVM password-encrypted backup codec for `.autora` Garage files.
 *
 * Wire format:
 *   [8 bytes magic "AUTORA01"]
 *   [1 byte formatVersion = 1]
 *   [1 byte saltLength = 16]
 *   [1 byte ivLength = 12]
 *   [salt (16 bytes)]
 *   [iv (12 bytes)]
 *   [AES-256-GCM ciphertext + 128-bit tag]
 *
 * Security invariant: PhoneKey private keys, App PIN/Pattern hashes, local photo paths,
 * and handshake caches are strictly excluded from backup payloads.
 */
object GarageBackupCodec {
    const val SCHEMA_VERSION = 1
    const val MIN_PASSWORD_LENGTH = 6
    const val MAX_BACKUP_BYTES = 1_048_576 // 1 MiB safety limit

    private val MAGIC = "AUTORA01".toByteArray(StandardCharsets.US_ASCII)
    private const val FORMAT_VERSION: Byte = 1
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val KEY_BITS = 256
    private const val GCM_TAG_BITS = 128
    private const val PBKDF2_ITERATIONS = 100_000
    private const val PBKDF2_ALGO = "PBKDF2WithHmacSHA256"
    private const val AES_GCM = "AES/GCM/NoPadding"
    private val HEADER_SIZE = MAGIC.size + 3
    private val random = SecureRandom()

    fun hasValidMagicHeader(bytes: ByteArray): Boolean {
        if (bytes.size < HEADER_SIZE + SALT_BYTES + IV_BYTES + 16) return false
        for (i in MAGIC.indices) {
            if (bytes[i] != MAGIC[i]) return false
        }
        return bytes[MAGIC.size] == FORMAT_VERSION
    }

    fun encode(payload: GarageBackupPayload, password: String): ByteArray {
        require(password.length >= MIN_PASSWORD_LENGTH) {
            "Sandi cadangan minimal $MIN_PASSWORD_LENGTH karakter."
        }
        val plaintext = serializeJson(payload).toByteArray(StandardCharsets.UTF_8)
        val salt = ByteArray(SALT_BYTES).also { random.nextBytes(it) }
        val iv = ByteArray(IV_BYTES).also { random.nextBytes(it) }
        val keyBytes = deriveKey(password, salt)
        return try {
            val cipher = Cipher.getInstance(AES_GCM)
            val header = byteArrayOf(FORMAT_VERSION, SALT_BYTES.toByte(), IV_BYTES.toByte())
            val aad = MAGIC + header
            cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(keyBytes, "AES"), GCMParameterSpec(GCM_TAG_BITS, iv))
            cipher.updateAAD(aad)
            val ciphertext = cipher.doFinal(plaintext)
            ByteBuffer.allocate(aad.size + salt.size + iv.size + ciphertext.size)
                .put(aad)
                .put(salt)
                .put(iv)
                .put(ciphertext)
                .array()
        } finally {
            keyBytes.fill(0)
        }
    }

    fun decode(bytes: ByteArray, password: String): GarageBackupDecodeResult {
        if (bytes.size > MAX_BACKUP_BYTES || !hasValidMagicHeader(bytes)) {
            return GarageBackupDecodeResult.InvalidFormat
        }
        val saltLen = bytes[MAGIC.size + 1].toInt() and 0xFF
        val ivLen = bytes[MAGIC.size + 2].toInt() and 0xFF
        if (saltLen < 8 || saltLen > 64 || ivLen < 12 || ivLen > 16) {
            return GarageBackupDecodeResult.InvalidFormat
        }
        val ctStart = HEADER_SIZE + saltLen + ivLen
        if (bytes.size <= ctStart + 16) {
            return GarageBackupDecodeResult.InvalidFormat
        }
        val aad = bytes.copyOfRange(0, HEADER_SIZE)
        val salt = bytes.copyOfRange(HEADER_SIZE, HEADER_SIZE + saltLen)
        val iv = bytes.copyOfRange(HEADER_SIZE + saltLen, ctStart)
        val ciphertext = bytes.copyOfRange(ctStart, bytes.size)
        val keyBytes = deriveKey(password, salt)
        return try {
            val cipher = Cipher.getInstance(AES_GCM)
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(keyBytes, "AES"), GCMParameterSpec(GCM_TAG_BITS, iv))
            cipher.updateAAD(aad)
            val plaintext = cipher.doFinal(ciphertext)
            val parsed = parseJson(String(plaintext, StandardCharsets.UTF_8))
                ?: return GarageBackupDecodeResult.InvalidFormat
            GarageBackupDecodeResult.Success(parsed)
        } catch (_: AEADBadTagException) {
            GarageBackupDecodeResult.WrongPasswordOrCorrupted
        } catch (_: Exception) {
            GarageBackupDecodeResult.WrongPasswordOrCorrupted
        } finally {
            keyBytes.fill(0)
        }
    }

    private fun deriveKey(password: String, salt: ByteArray): ByteArray {
        val chars = password.toCharArray()
        val spec = PBEKeySpec(chars, salt, PBKDF2_ITERATIONS, KEY_BITS)
        return try {
            SecretKeyFactory.getInstance(PBKDF2_ALGO).generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
            chars.fill('\u0000')
        }
    }

    internal fun serializeJson(payload: GarageBackupPayload): String = buildString {
        append('{')
        append("\"schemaVersion\":").append(payload.schemaVersion).append(',')
        append("\"exportedAtMs\":").append(payload.exportedAtMs).append(',')
        append("\"preferences\":{")
        append("\"vehicleMode\":").append(jsonStr(payload.preferences.vehicleMode)).append(',')
        append("\"themeMode\":").append(jsonStr(payload.preferences.themeMode)).append(',')
        append("\"motorTheme\":").append(jsonStr(payload.preferences.motorTheme)).append(',')
        append("\"carTheme\":").append(jsonStr(payload.preferences.carTheme)).append(',')
        append("\"hapticEnabled\":").append(payload.preferences.hapticEnabled).append(',')
        append("\"autoNightSilenceEnabled\":").append(payload.preferences.autoNightSilenceEnabled)
        append("},")
        append("\"vehicles\":[")
        payload.vehicles.forEachIndexed { idx, v ->
            if (idx > 0) append(',')
            append('{')
            append("\"name\":").append(jsonStr(v.name)).append(',')
            append("\"brandModel\":").append(jsonStr(v.brandModel)).append(',')
            append("\"plateNumber\":").append(jsonStr(v.plateNumber)).append(',')
            append("\"category\":").append(jsonStr(v.category)).append(',')
            append("\"ipAddress\":").append(jsonStr(v.ipAddress)).append(',')
            append("\"port\":").append(v.port).append(',')
            append("\"serialNumber\":").append(jsonStr(v.serialNumber)).append(',')
            append("\"isManualTransmission\":").append(v.isManualTransmission).append(',')
            append("\"lastOilChangeDate\":").append(jsonStr(v.lastOilChangeDate)).append(',')
            append("\"lastOilChangeKm\":").append(v.lastOilChangeKm).append(',')
            append("\"oilIntervalKm\":").append(v.oilIntervalKm).append(',')
            append("\"oilIntervalMonths\":").append(v.oilIntervalMonths).append(',')
            append("\"stnkDueDate\":").append(jsonStr(v.stnkDueDate)).append(',')
            append("\"serviceNotes\":").append(jsonStr(v.serviceNotes)).append(',')
            append("\"isSelected\":").append(v.isSelected)
            append('}')
        }
        append("]}")
    }

    private fun jsonStr(value: String): String = buildString {
        append('"')
        for (ch in value) {
            when (ch) {
                '"' -> append("\\\"")
                '\\' -> append("\\\\")
                '\b' -> append("\\b")
                '\u000C' -> append("\\f")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> if (ch.code < 0x20) {
                    append(String.format("\\u%04x", ch.code))
                } else {
                    append(ch)
                }
            }
        }
        append('"')
    }

    @Suppress("UNCHECKED_CAST")
    internal fun parseJson(raw: String): GarageBackupPayload? = runCatching {
        val root = MiniJsonParser(raw).parseValue() as? Map<String, Any?> ?: return null
        val schemaVersion = (root["schemaVersion"] as? Number)?.toInt() ?: return null
        if (schemaVersion != SCHEMA_VERSION) return null
        val exportedAtMs = (root["exportedAtMs"] as? Number)?.toLong() ?: 0L
        val prefsMap = root["preferences"] as? Map<String, Any?> ?: emptyMap()
        val preferences = GarageBackupPreferences(
            vehicleMode = (prefsMap["vehicleMode"] as? String).orEmpty().ifBlank { VehicleMode.AUTO.name },
            themeMode = (prefsMap["themeMode"] as? String).orEmpty().ifBlank { AppThemeMode.SYSTEM.name },
            motorTheme = (prefsMap["motorTheme"] as? String).orEmpty(),
            carTheme = (prefsMap["carTheme"] as? String).orEmpty(),
            hapticEnabled = prefsMap["hapticEnabled"] as? Boolean ?: true,
            autoNightSilenceEnabled = prefsMap["autoNightSilenceEnabled"] as? Boolean ?: false
        )
        val rawVehicles = root["vehicles"] as? List<Any?> ?: return null
        val vehicles = rawVehicles.mapNotNull { item ->
            val m = item as? Map<String, Any?> ?: return@mapNotNull null
            val name = (m["name"] as? String)?.trim().orEmpty()
            if (name.isEmpty()) return@mapNotNull null
            GarageBackupVehicle(
                name = name,
                brandModel = (m["brandModel"] as? String).orEmpty(),
                plateNumber = (m["plateNumber"] as? String).orEmpty(),
                category = (m["category"] as? String).orEmpty().ifBlank { "Matic" },
                ipAddress = (m["ipAddress"] as? String).orEmpty().ifBlank { "192.168.43.100" },
                port = ((m["port"] as? Number)?.toInt() ?: 80).coerceIn(1, 65535),
                serialNumber = (m["serialNumber"] as? String).orEmpty().trim(),
                isManualTransmission = m["isManualTransmission"] as? Boolean ?: false,
                lastOilChangeDate = (m["lastOilChangeDate"] as? String).orEmpty().trim(),
                lastOilChangeKm = ((m["lastOilChangeKm"] as? Number)?.toInt() ?: 0).coerceAtLeast(0),
                oilIntervalKm = ((m["oilIntervalKm"] as? Number)?.toInt() ?: 2000).coerceAtLeast(0),
                oilIntervalMonths = ((m["oilIntervalMonths"] as? Number)?.toInt() ?: 2).coerceIn(1, 24),
                stnkDueDate = (m["stnkDueDate"] as? String).orEmpty().trim(),
                serviceNotes = (m["serviceNotes"] as? String).orEmpty().take(80),
                isSelected = m["isSelected"] as? Boolean ?: false
            )
        }
        GarageBackupPayload(
            schemaVersion = schemaVersion,
            exportedAtMs = exportedAtMs,
            vehicles = vehicles,
            preferences = preferences
        )
    }.getOrNull()

    private class MiniJsonParser(private val src: String) {
        private var pos = 0

        fun parseValue(): Any? {
            skipWs()
            if (pos >= src.length) error("Unexpected EOF")
            return when (src[pos]) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> parseString()
                't' -> expectLiteral("true", true)
                'f' -> expectLiteral("false", false)
                'n' -> expectLiteral("null", null)
                else -> parseNumber()
            }
        }

        private fun parseObject(): Map<String, Any?> {
            pos++ // '{'
            val map = LinkedHashMap<String, Any?>()
            skipWs()
            if (pos < src.length && src[pos] == '}') {
                pos++
                return map
            }
            while (true) {
                skipWs()
                val key = parseString()
                skipWs()
                require(pos < src.length && src[pos] == ':') { "Expected ':'" }
                pos++
                map[key] = parseValue()
                skipWs()
                when {
                    pos < src.length && src[pos] == ',' -> pos++
                    pos < src.length && src[pos] == '}' -> {
                        pos++
                        return map
                    }
                    else -> error("Expected ',' or '}'")
                }
            }
        }

        private fun parseArray(): List<Any?> {
            pos++ // '['
            val list = ArrayList<Any?>()
            skipWs()
            if (pos < src.length && src[pos] == ']') {
                pos++
                return list
            }
            while (true) {
                list.add(parseValue())
                skipWs()
                when {
                    pos < src.length && src[pos] == ',' -> pos++
                    pos < src.length && src[pos] == ']' -> {
                        pos++
                        return list
                    }
                    else -> error("Expected ',' or ']'")
                }
            }
        }

        private fun parseString(): String {
            require(pos < src.length && src[pos] == '"') { "Expected '\"'" }
            pos++
            val sb = StringBuilder()
            while (pos < src.length) {
                val ch = src[pos++]
                when (ch) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        require(pos < src.length) { "Truncated escape" }
                        when (val esc = src[pos++]) {
                            '"', '\\', '/' -> sb.append(esc)
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                require(pos + 4 <= src.length) { "Truncated unicode escape" }
                                val hex = src.substring(pos, pos + 4)
                                sb.append(hex.toInt(16).toChar())
                                pos += 4
                            }
                            else -> error("Invalid escape \\$esc")
                        }
                    }
                    else -> sb.append(ch)
                }
            }
            error("Unterminated string")
        }

        private fun expectLiteral(lit: String, value: Any?): Any? {
            require(src.startsWith(lit, pos)) { "Expected $lit" }
            pos += lit.length
            return value
        }

        private fun parseNumber(): Number {
            val start = pos
            if (pos < src.length && src[pos] == '-') pos++
            while (pos < src.length && src[pos].isDigit()) pos++
            var isFloat = false
            if (pos < src.length && src[pos] == '.') {
                isFloat = true
                pos++
                while (pos < src.length && src[pos].isDigit()) pos++
            }
            if (pos < src.length && (src[pos] == 'e' || src[pos] == 'E')) {
                isFloat = true
                pos++
                if (pos < src.length && (src[pos] == '+' || src[pos] == '-')) pos++
                while (pos < src.length && src[pos].isDigit()) pos++
            }
            val token = src.substring(start, pos)
            return if (isFloat) token.toDouble() else token.toLong()
        }

        private fun skipWs() {
            while (pos < src.length && src[pos] <= ' ') pos++
        }
    }
}
