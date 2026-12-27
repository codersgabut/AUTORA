package id.sarama.autora

import id.sarama.autora.data.AuxAutoTrigger
import id.sarama.autora.data.AuxChannelConfig
import id.sarama.autora.data.AuxOutputMode
import id.sarama.autora.data.AuxPreset
import id.sarama.autora.network.MotorHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgrammableAuxAndTelemetryTest {

    @Test
    fun `AuxChannelConfig round-trips cleanly via toStored and fromStored`() {
        val original = AuxChannelConfig(
            label = "Lampu Kabin VIP",
            mode = AuxOutputMode.TIMER_30S,
            trigger = AuxAutoTrigger.ON_UNLOCK,
            blockWhenIgnitionOn = true
        )
        val encoded = original.toStored()
        val decoded = AuxChannelConfig.fromStored(encoded, AuxChannelConfig.defaultAux1())

        assertEquals("Lampu Kabin VIP", decoded.label)
        assertEquals(AuxOutputMode.TIMER_30S, decoded.mode)
        assertEquals(AuxAutoTrigger.ON_UNLOCK, decoded.trigger)
        assertTrue(decoded.blockWhenIgnitionOn)
        assertTrue(decoded.isEnabled)
    }

    @Test
    fun `AuxChannelConfig sanitizes pipe characters and enforces 24-char label cap`() {
        val dirty = AuxChannelConfig(
            label = "Bagasi|Elektrik|SangatPanjangSekali12345",
            mode = AuxOutputMode.PULSE_SHORT,
            trigger = AuxAutoTrigger.MANUAL,
            blockWhenIgnitionOn = true
        )
        val encoded = dirty.toStored()
        val decoded = AuxChannelConfig.fromStored(encoded, AuxChannelConfig.defaultAux1())

        assertFalse(decoded.label.contains("|"))
        assertTrue(decoded.label.length <= 24)
        assertEquals(AuxOutputMode.PULSE_SHORT, decoded.mode)
        assertTrue(decoded.blockWhenIgnitionOn)
    }

    @Test
    fun `AuxChannelConfig fromStored falls back safely on blank or malformed strings`() {
        val fallback = AuxChannelConfig.defaultAux2()
        assertEquals(fallback, AuxChannelConfig.fromStored(null, fallback))
        assertEquals(fallback, AuxChannelConfig.fromStored("", fallback))
        assertEquals(fallback, AuxChannelConfig.fromStored("only|two", fallback))
    }

    @Test
    fun `AuxChannelConfig defaults and summarySubtitle match V4_3 X3 expectations`() {
        val aux1 = AuxChannelConfig.defaultAux1()
        val aux2 = AuxChannelConfig.defaultAux2()

        assertEquals("Tutup Kaca", aux1.label)
        assertEquals(AuxOutputMode.PULSE_MED, aux1.mode)
        assertEquals(AuxAutoTrigger.ON_LOCK, aux1.trigger)
        assertTrue(aux1.blockWhenIgnitionOn)

        assertEquals("Buka Kaca", aux2.label)
        assertEquals(AuxOutputMode.PULSE_MED, aux2.mode)
        assertEquals(AuxAutoTrigger.MANUAL, aux2.trigger)
        assertTrue(aux2.blockWhenIgnitionOn)

        val offConfig = AuxPreset.OFF.config
        assertFalse(offConfig.isEnabled)
        assertEquals("AUX 2 • Nonaktif", offConfig.summarySubtitle("AUX 2"))
    }

    @Test
    fun `parseModuleResponse extracts live Car AUX1, AUX2, handbrake, and battery telemetry`() {
        val payload = """
            {
              "type": "status",
              "vehicleType": "car",
              "kontak": true,
              "ac": true,
              "terkunci": false,
              "sein": false,
              "mesin": true,
              "mode_aman": false,
              "handbrake": true,
              "auto_lock_rem": true,
              "aux1On": true,
              "aux2On": false,
              "battV": 13.85
            }
        """.trimIndent()

        val parsed = MotorHttpClient.parseModuleResponse(payload)
        assertNotNull(parsed)
        requireNotNull(parsed)
        assertEquals("car", parsed.vehicleType)
        assertTrue(parsed.ignitionOn)
        assertTrue(parsed.acOn)
        assertFalse(parsed.doorsLocked)
        assertTrue(parsed.engineRunning)
        assertTrue(parsed.handbrakeOn)
        assertTrue(parsed.autoLockRemOn)
        assertTrue(parsed.aux1On)
        assertFalse(parsed.aux2On)
        assertEquals(13.85f, parsed.batteryVolts, 0.01f)
    }

    @Test
    fun `ModuleTelemetryParser extracts resetReason, bootCount, and Car starterCooldownSec`() {
        val jsonMap = mapOf(
            "type" to "status",
            "vehicleType" to "car",
            "code" to "00000",
            "resetReason" to "BROWNOUT",
            "bootCount" to 14,
            "starterCooldownSec" to 5
        )
        val parsed = id.sarama.autora.network.ModuleTelemetryParser.parseStatusPush(
            jsonObj = jsonMap,
            rawPayload = """{"type":"status","vehicleType":"car","resetReason":"brownout","bootCount":14,"starterCooldownSec":5}""",
            ip = "192.168.43.50",
            wsPort = 81
        )
        assertEquals("brownout", parsed.statusPush.resetReason)
        assertEquals(14, parsed.statusPush.bootCount)
        assertEquals(5, parsed.statusPush.starterCooldownSec)
    }

    @Test
    fun `ModuleTelemetryParser formats reset reasons and flags warning causes`() {
        assertEquals(
            "Drop Tegangan / Brownout",
            id.sarama.autora.network.ModuleTelemetryParser.formatResetReason("brownout")
        )
        assertEquals(
            "Watchdog (EMI / Hang)",
            id.sarama.autora.network.ModuleTelemetryParser.formatResetReason("wdt")
        )
        assertEquals(
            "Daya Hidup Normal",
            id.sarama.autora.network.ModuleTelemetryParser.formatResetReason("power_on")
        )
        assertEquals(
            "Restart Sistem / OTA",
            id.sarama.autora.network.ModuleTelemetryParser.formatResetReason("sw")
        )
        assertTrue(id.sarama.autora.network.ModuleTelemetryParser.isWarningResetReason("brownout"))
        assertTrue(id.sarama.autora.network.ModuleTelemetryParser.isWarningResetReason("wdt"))
        assertTrue(id.sarama.autora.network.ModuleTelemetryParser.isWarningResetReason("panic"))
        assertFalse(id.sarama.autora.network.ModuleTelemetryParser.isWarningResetReason("power_on"))
        assertFalse(id.sarama.autora.network.ModuleTelemetryParser.isWarningResetReason("sw"))
    }

    @Test
    fun `parseModuleResponse parses resetReason and bootCount from status JSON`() {
        val payload = """
            {
              "type": "status",
              "vehicleType": "motor",
              "kontak": false,
              "mode_aman": true,
              "resetReason": "wdt",
              "bootCount": 9
            }
        """.trimIndent()
        val parsed = MotorHttpClient.parseModuleResponse(payload)
        assertNotNull(parsed)
        requireNotNull(parsed)
        assertEquals("wdt", parsed.resetReason)
        assertEquals(9, parsed.bootCount)
    }

    @Test
    fun `parseStatusPush parses protoVer stateSeq src warmupRemSec and panic alarm reason`() {
        val rawMap = mapOf(
            "type" to "status",
            "protoVer" to 2,
            "stateSeq" to 42L,
            "src" to "rf_blocked",
            "vehicleType" to "motor",
            "code" to "10010",
            "kontak" to true,
            "modeAman" to false,
            "warmup" to true,
            "warmupRemSec" to 125,
            "lastAlarm" to "panic"
        )
        val parsed = id.sarama.autora.network.ModuleTelemetryParser.parseStatusPush(
            jsonObj = rawMap,
            rawPayload = "{\"type\":\"status\",\"protoVer\":2,\"stateSeq\":42,\"src\":\"rf_blocked\",\"kontak\":true,\"modeAman\":false,\"warmup\":true,\"warmupRemSec\":125,\"lastAlarm\":\"panic\"}",
            ip = "192.168.43.10",
            wsPort = 81
        )
        assertEquals(2, parsed.statusPush.protoVer)
        assertEquals(42L, parsed.statusPush.stateSeq)
        assertEquals("rf_blocked", parsed.statusPush.stateSource)
        assertEquals(125, parsed.statusPush.warmupRemSec)
        assertEquals("panic", parsed.statusPush.lastAlarmReason)
        assertEquals(42L, parsed.statusPush.parsedStatus?.stateSeq)
        assertEquals("rf_blocked", parsed.statusPush.parsedStatus?.stateSource)
        assertEquals(125, parsed.statusPush.parsedStatus?.warmupRemSec)
        assertEquals(
            "Tombol Panic Anti-Begal",
            id.sarama.autora.network.ModuleTelemetryParser.formatLastAlarmReason("panic")
        )
        assertEquals(
            "Remote RF Ditolak",
            id.sarama.autora.network.ModuleTelemetryParser.formatStateSource("rf_blocked")
        )
        assertEquals(
            "Remote RF",
            id.sarama.autora.network.ModuleTelemetryParser.formatStateSource("rf")
        )
    }
}
