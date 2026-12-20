package com.sarama.autora.network

import java.security.MessageDigest

enum class FirmwareHardwareVariant(
    val displayLabel: String,
    val chipName: String,
    val isCar: Boolean,
    val productSeries: String
) {
    ESP8266_MOTOR(
        displayLabel = "Autora - Motor",
        chipName = "ESP8266",
        isCar = false,
        productSeries = "Autora"
    ),
    ESP32C3_MOTOR(
        displayLabel = "Autora - Motor (BLE)",
        chipName = "ESP32-C3",
        isCar = false,
        productSeries = "Autora"
    ),
    ESP32C3_CAR(
        displayLabel = "Autora - Mobil",
        chipName = "ESP32-C3",
        isCar = true,
        productSeries = "Autora"
    );

    fun expectedAssetName(tagName: String): String = when (this) {
        ESP8266_MOTOR -> "Sarama_SmartKey-$tagName-ota.bin"
        ESP32C3_MOTOR -> "Sarama_SmartKey-ESP32C3-$tagName-ota.bin"
        ESP32C3_CAR -> "Sarama_CarSmartKey-ESP32C3-$tagName-ota.bin"
    }

    fun toHardwareTarget(): com.sarama.autora.data.HardwareTarget = when (this) {
        ESP8266_MOTOR -> com.sarama.autora.data.HardwareTarget.ESP8266_MOTOR
        ESP32C3_MOTOR -> com.sarama.autora.data.HardwareTarget.ESP32C3_MOTOR
        ESP32C3_CAR -> com.sarama.autora.data.HardwareTarget.ESP32C3_CAR
    }

    companion object {
        fun fromHardwareTarget(target: com.sarama.autora.data.HardwareTarget): FirmwareHardwareVariant? = when (target) {
            com.sarama.autora.data.HardwareTarget.ESP8266_MOTOR -> ESP8266_MOTOR
            com.sarama.autora.data.HardwareTarget.ESP32C3_MOTOR -> ESP32C3_MOTOR
            com.sarama.autora.data.HardwareTarget.ESP32C3_CAR -> ESP32C3_CAR
            com.sarama.autora.data.HardwareTarget.UNKNOWN -> null
        }
    }
}

sealed interface OtaFirmwareValidationResult {
    data class Valid(
        val detectedVersion: String?,
        val md5Hex: String,
        val sizeBytes: Int,
        val hasSignedMarker: Boolean,
        val targetChip: String? = null,
        val targetVariant: FirmwareHardwareVariant? = null,
        val sha256Hex: String = ""
    ) : OtaFirmwareValidationResult

    data class Invalid(val reason: String) : OtaFirmwareValidationResult
}

/**
 * Validates ESP8266 and ESP32-C3 (Motor & Car) OTA firmware binaries (.bin) before uploading.
 * Rejects renamed non-binary files, foreign projects, wrong vehicle/chip variants, and truncated files.
 */
object OtaFirmwareValidator {
    const val MIN_FIRMWARE_BYTES = 65_536
    const val MAX_FIRMWARE_BYTES = 1_966_080 // Matches ESP32-C3 min_spiffs dual-OTA app slot
    const val MAX_ESP8266_FIRMWARE_BYTES = 1_048_576
    private const val ESP_IMAGE_MAGIC_BYTE: Byte = 0xE9.toByte()
    private const val ESP32_PARTITION_TABLE_OFFSET = 0x8000
    private const val ESP32_PARTITION_MAGIC_0: Byte = 0xAA.toByte()
    private const val ESP32_PARTITION_MAGIC_1: Byte = 0x50.toByte()

    private val OFFICIAL_ESP8266_MARKER_BYTES = "BIKORA_SMARTKEY_ESP8266_V2".toByteArray(Charsets.US_ASCII)
    private val OFFICIAL_ESP8266_STAMP_PREFIX_BYTES = "BIKORA_SMARTKEY_ESP8266_V2|".toByteArray(Charsets.US_ASCII)
    private val OFFICIAL_ESP32C3_MARKER_BYTES = "BIKORA_SMARTKEY_ESP32C3_V3".toByteArray(Charsets.US_ASCII)
    private val OFFICIAL_ESP32C3_STAMP_PREFIX_BYTES = "BIKORA_SMARTKEY_ESP32C3_V3|".toByteArray(Charsets.US_ASCII)
    private val OFFICIAL_ESP32C3_CAR_MARKER_BYTES = "SARAMA_CAR_SMARTKEY_ESP32C3_V4".toByteArray(Charsets.US_ASCII)
    private val OFFICIAL_ESP32C3_CAR_STAMP_PREFIX_BYTES = "SARAMA_CAR_SMARTKEY_ESP32C3_V4|".toByteArray(Charsets.US_ASCII)
    private val LEGACY_VERSION_SUFFIX_BYTES = "-sarama-ota".toByteArray(Charsets.US_ASCII)
    private val LEGACY_PROTOCOL_MARKER_BYTES = "wsChallengeAuth".toByteArray(Charsets.US_ASCII)

    fun validate(bytes: ByteArray): OtaFirmwareValidationResult {
        if (bytes.size < MIN_FIRMWARE_BYTES) {
            return OtaFirmwareValidationResult.Invalid(
                "Berkas pembaruan terlalu kecil atau tidak lengkap (minimal 64 KB)."
            )
        }
        if (bytes.size > MAX_FIRMWARE_BYTES) {
            return OtaFirmwareValidationResult.Invalid(
                "Ukuran berkas melebihi batas partisi OTA (maksimal 1,875 MB). Pastikan bukan berkas merged.bin."
            )
        }
        if (bytes[0] != ESP_IMAGE_MAGIC_BYTE) {
            return OtaFirmwareValidationResult.Invalid(
                "Berkas ditolak: bukan berkas pembaruan resmi Autora yang valid."
            )
        }
        // Reject merged ESP32 binaries (bootloader + partition table at 0x8000)
        if (bytes.size > ESP32_PARTITION_TABLE_OFFSET + 2 &&
            bytes[ESP32_PARTITION_TABLE_OFFSET] == ESP32_PARTITION_MAGIC_0 &&
            bytes[ESP32_PARTITION_TABLE_OFFSET + 1] == ESP32_PARTITION_MAGIC_1
        ) {
            return OtaFirmwareValidationResult.Invalid(
                "Berkas ditolak: terdeteksi merged binary (bootloader + tabel partisi). Gunakan berkas *-ota.bin."
            )
        }

        val hasEsp8266Marker = indexOfBytes(bytes, OFFICIAL_ESP8266_MARKER_BYTES) >= 0
        val hasEsp32C3MotorMarker = indexOfBytes(bytes, OFFICIAL_ESP32C3_MARKER_BYTES) >= 0
        val hasEsp32C3CarMarker = indexOfBytes(bytes, OFFICIAL_ESP32C3_CAR_MARKER_BYTES) >= 0
        val hasOfficialMarker = hasEsp8266Marker || hasEsp32C3MotorMarker || hasEsp32C3CarMarker
        val hasLegacyMarkers = indexOfBytes(bytes, LEGACY_VERSION_SUFFIX_BYTES) >= 0 &&
            indexOfBytes(bytes, LEGACY_PROTOCOL_MARKER_BYTES) >= 0

        if (!hasOfficialMarker && !hasLegacyMarkers) {
            return OtaFirmwareValidationResult.Invalid(
                "Berkas ditolak: tidak ditemukan penanda resmi perangkat Autora."
            )
        }

        val detectedVersion = extractEmbeddedVersion(bytes)
        val md5Hex = computeHashHex(bytes, "MD5")
        val sha256Hex = computeHashHex(bytes, "SHA-256")
        val targetVariant = when {
            hasEsp32C3CarMarker -> FirmwareHardwareVariant.ESP32C3_CAR
            hasEsp32C3MotorMarker -> FirmwareHardwareVariant.ESP32C3_MOTOR
            hasEsp8266Marker || hasLegacyMarkers -> FirmwareHardwareVariant.ESP8266_MOTOR
            else -> null
        }
        if (targetVariant == FirmwareHardwareVariant.ESP8266_MOTOR && bytes.size > MAX_ESP8266_FIRMWARE_BYTES) {
            return OtaFirmwareValidationResult.Invalid(
                "Ukuran berkas ESP8266 melebihi batas aman partisi OTA (maksimal 1 MB)."
            )
        }
        val targetChip = targetVariant?.chipName

        return OtaFirmwareValidationResult.Valid(
            detectedVersion = detectedVersion,
            md5Hex = md5Hex,
            sizeBytes = bytes.size,
            hasSignedMarker = hasOfficialMarker,
            targetChip = targetChip,
            targetVariant = targetVariant,
            sha256Hex = sha256Hex
        )
    }

    internal fun extractEmbeddedVersion(bytes: ByteArray): String? {
        for (
            prefix in listOf(
                OFFICIAL_ESP32C3_CAR_STAMP_PREFIX_BYTES,
                OFFICIAL_ESP32C3_STAMP_PREFIX_BYTES,
                OFFICIAL_ESP8266_STAMP_PREFIX_BYTES
            )
        ) {
            val stampIdx = indexOfBytes(bytes, prefix)
            if (stampIdx >= 0) {
                val start = stampIdx + prefix.size
                val end = (start until minOf(bytes.size, start + 40))
                    .firstOrNull { bytes[it] == ';'.code.toByte() || bytes[it] == 0.toByte() }
                    ?: minOf(bytes.size, start + 32)
                if (end > start) {
                    val ver = String(bytes, start, end - start, Charsets.US_ASCII).trim()
                    if (ver.isNotBlank()) return ver
                }
            }
        }

        val legacyIdx = indexOfBytes(bytes, LEGACY_VERSION_SUFFIX_BYTES)
        if (legacyIdx > 0) {
            var start = legacyIdx
            while (start > 0 && (legacyIdx - start) < 16) {
                val c = bytes[start - 1].toInt().toChar()
                if (c.isDigit() || c == '.') {
                    start--
                } else {
                    break
                }
            }
            if (start < legacyIdx) {
                val ver = String(
                    bytes,
                    start,
                    (legacyIdx + LEGACY_VERSION_SUFFIX_BYTES.size) - start,
                    Charsets.US_ASCII
                ).trim()
                if (ver.isNotBlank()) return ver
            }
        }
        return null
    }

    internal fun computeMd5Hex(bytes: ByteArray): String = computeHashHex(bytes, "MD5")

    internal fun computeSha256Hex(bytes: ByteArray): String = computeHashHex(bytes, "SHA-256")

    private fun computeHashHex(bytes: ByteArray, algorithm: String): String {
        val digest = MessageDigest.getInstance(algorithm).digest(bytes)
        return buildString(digest.size * 2) {
            for (b in digest) {
                val v = b.toInt() and 0xFF
                append("0123456789abcdef"[v ushr 4])
                append("0123456789abcdef"[v and 0x0F])
            }
        }
    }

    private fun indexOfBytes(haystack: ByteArray, needle: ByteArray): Int {
        if (needle.isEmpty() || haystack.size < needle.size) return -1
        val first = needle[0]
        val maxStart = haystack.size - needle.size
        var i = 0
        while (i <= maxStart) {
            if (haystack[i] == first) {
                var matched = true
                for (j in 1 until needle.size) {
                    if (haystack[i + j] != needle[j]) {
                        matched = false
                        break
                    }
                }
                if (matched) return i
            }
            i++
        }
        return -1
    }
}
