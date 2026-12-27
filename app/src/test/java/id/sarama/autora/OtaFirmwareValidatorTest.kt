package id.sarama.autora

import id.sarama.autora.network.OtaFirmwareValidationResult
import id.sarama.autora.network.OtaFirmwareValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OtaFirmwareValidatorTest {

    private fun buildSampleFirmware(
        magic: Byte = 0xE9.toByte(),
        size: Int = 80_000,
        embeddedMarker: String = "BIKORA_SMARTKEY_ESP8266_V2|3.0.0-sarama-ota;"
    ): ByteArray {
        val buf = ByteArray(size) { 0x55 }
        if (buf.isNotEmpty()) buf[0] = magic
        val markerBytes = embeddedMarker.toByteArray(Charsets.US_ASCII)
        if (size > 1024 + markerBytes.size) {
            markerBytes.copyInto(buf, destinationOffset = 1024)
        }
        return buf
    }

    @Test
    fun validate_acceptsOfficialBikoraFirmwareAndExtractsVersion() {
        val bin = buildSampleFirmware()
        val result = OtaFirmwareValidator.validate(bin)
        assertTrue(result is OtaFirmwareValidationResult.Valid)
        val valid = result as OtaFirmwareValidationResult.Valid
        assertEquals("3.0.0-sarama-ota", valid.detectedVersion)
        assertEquals(32, valid.md5Hex.length)
        assertTrue(valid.hasOfficialMarker)
    }

    @Test
    fun acceptsOfficialEsp32C3FirmwareWithSignedMarker() {
        val bin = buildSampleFirmware(
            size = 900_000,
            embeddedMarker = "BIKORA_SMARTKEY_ESP32C3_V3|4.0.0-esp32c3-ble;"
        )
        val result = OtaFirmwareValidator.validate(bin)
        assertTrue(result is OtaFirmwareValidationResult.Valid)
        val valid = result as OtaFirmwareValidationResult.Valid
        assertEquals("4.0.0-esp32c3-ble", valid.detectedVersion)
        assertEquals(32, valid.md5Hex.length)
        assertTrue(valid.hasOfficialMarker)
    }

    @Test
    fun validate_acceptsLegacyOfficialFirmware() {
        val bin = buildSampleFirmware(
            embeddedMarker = "5.5.3-sarama-ota ... wsChallengeAuth"
        )
        val result = OtaFirmwareValidator.validate(bin)
        assertTrue(result is OtaFirmwareValidationResult.Valid)
        val valid = result as OtaFirmwareValidationResult.Valid
        assertEquals("5.5.3-sarama-ota", valid.detectedVersion)
        assertFalse(valid.hasOfficialMarker)
    }

    @Test
    fun validate_rejectsForeignEsp8266BinaryWithoutBikoraMarker() {
        val foreignBin = buildSampleFirmware(embeddedMarker = "GenericBlinkSketch_ESP8266")
        val result = OtaFirmwareValidator.validate(foreignBin)
        assertTrue(result is OtaFirmwareValidationResult.Invalid)
    }

    @Test
    fun validate_rejectsNonEsp8266MagicByte() {
        val fakeBin = buildSampleFirmware(magic = 0x47.toByte())
        val result = OtaFirmwareValidator.validate(fakeBin)
        assertTrue(result is OtaFirmwareValidationResult.Invalid)
    }

    @Test
    fun validate_rejectsTooSmallFile() {
        val tinyBin = buildSampleFirmware(size = 4096)
        val result = OtaFirmwareValidator.validate(tinyBin)
        assertTrue(result is OtaFirmwareValidationResult.Invalid)
    }

    @Test
    fun acceptsOfficialEsp32C3CarFirmwareWithSignedMarkerAndSha256() {
        val bin = buildSampleFirmware(
            size = 950_000,
            embeddedMarker = "SARAMA_CAR_SMARTKEY_ESP32C3_V4|4.1.1-esp32c3-car-sec;"
        )
        val result = OtaFirmwareValidator.validate(bin)
        assertTrue(result is OtaFirmwareValidationResult.Valid)
        val valid = result as OtaFirmwareValidationResult.Valid
        assertEquals("4.1.1-esp32c3-car-sec", valid.detectedVersion)
        assertEquals(id.sarama.autora.network.FirmwareHardwareVariant.ESP32C3_CAR, valid.targetVariant)
        assertEquals("ESP32-C3", valid.targetChip)
        assertEquals(32, valid.md5Hex.length)
        assertEquals(64, valid.sha256Hex.length)
        assertTrue(valid.hasOfficialMarker)
    }

    @Test
    fun distinguishesAllThreeHardwareVariantsUnambiguously() {
        val wemos = OtaFirmwareValidator.validate(
            buildSampleFirmware(embeddedMarker = "BIKORA_SMARTKEY_ESP8266_V2|3.0.0;")
        ) as OtaFirmwareValidationResult.Valid
        val motorC3 = OtaFirmwareValidator.validate(
            buildSampleFirmware(embeddedMarker = "BIKORA_SMARTKEY_ESP32C3_V3|4.0.0;")
        ) as OtaFirmwareValidationResult.Valid
        val carC3 = OtaFirmwareValidator.validate(
            buildSampleFirmware(embeddedMarker = "SARAMA_CAR_SMARTKEY_ESP32C3_V4|4.1.1;")
        ) as OtaFirmwareValidationResult.Valid

        assertEquals(id.sarama.autora.network.FirmwareHardwareVariant.ESP8266_MOTOR, wemos.targetVariant)
        assertEquals(id.sarama.autora.network.FirmwareHardwareVariant.ESP32C3_MOTOR, motorC3.targetVariant)
        assertEquals(id.sarama.autora.network.FirmwareHardwareVariant.ESP32C3_CAR, carC3.targetVariant)
    }

    @Test
    fun acceptsCarV43FirmwareStamp2618() {
        val bin = buildSampleFirmware(
            size = 980_000,
            embeddedMarker = "SARAMA_CAR_SMARTKEY_ESP32C3_V4|2.6.18;"
        )
        val result = OtaFirmwareValidator.validate(bin)
        assertTrue(result is OtaFirmwareValidationResult.Valid)
        val valid = result as OtaFirmwareValidationResult.Valid
        assertEquals("2.6.18", valid.detectedVersion)
        assertEquals(id.sarama.autora.network.FirmwareHardwareVariant.ESP32C3_CAR, valid.targetVariant)
        assertTrue(valid.hasOfficialMarker)
    }

    @Test
    fun rejectsMergedEsp32BinaryWithPartitionTableMagicAt0x8000() {
        val merged = buildSampleFirmware(
            size = 900_000,
            embeddedMarker = "BIKORA_SMARTKEY_ESP32C3_V3|3.0.20;"
        )
        merged[0x8000] = 0xAA.toByte()
        merged[0x8001] = 0x50.toByte()
        val result = OtaFirmwareValidator.validate(merged)
        assertTrue(result is OtaFirmwareValidationResult.Invalid)
    }

    @Test
    fun rejectsOversizedEsp32C3AndEsp8266Binaries() {
        val bigC3 = buildSampleFirmware(
            size = 1_966_081,
            embeddedMarker = "BIKORA_SMARTKEY_ESP32C3_V3|3.0.20;"
        )
        assertTrue(OtaFirmwareValidator.validate(bigC3) is OtaFirmwareValidationResult.Invalid)

        val big8266 = buildSampleFirmware(
            size = 1_048_577,
            embeddedMarker = "BIKORA_SMARTKEY_ESP8266_V2|3.0.18;"
        )
        assertTrue(OtaFirmwareValidator.validate(big8266) is OtaFirmwareValidationResult.Invalid)
    }
}
