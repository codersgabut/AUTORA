package com.sarama.autora

import com.sarama.autora.data.AuxAutoTrigger
import com.sarama.autora.data.AuxChannelConfig
import com.sarama.autora.data.AuxOutputMode
import com.sarama.autora.data.AuxPreset
import com.sarama.autora.network.MotorHttpClient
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
}
