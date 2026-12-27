package id.sarama.autora.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MotorBleClientTest {

    @Test
    fun decodeBleCommand_replacesPercent20WithSpaces() {
        assertEquals("langsung hidup", MotorBleClient.decodeBleCommand("langsung%20hidup"))
        assertEquals("mesin hidup", MotorBleClient.decodeBleCommand("mesin%20hidup"))
        assertEquals("mode aman", MotorBleClient.decodeBleCommand("mode%20aman"))
        assertEquals("mode normal", MotorBleClient.decodeBleCommand("mode%20normal"))
        assertEquals("s1on", MotorBleClient.decodeBleCommand("s1on"))
        assertEquals("jok", MotorBleClient.decodeBleCommand(" jok "))
    }

    @Test
    fun computeHmacSha256HexUpperKey_normalizesSerialToUppercaseAndProduces64HexChars() {
        val lower = MotorBleClient.computeHmacSha256HexUpperKey("bikora1234", "0123456789abcdef")
        val upper = MotorBleClient.computeHmacSha256HexUpperKey("BIKORA1234", "0123456789abcdef")
        assertEquals(64, upper.length)
        assertEquals(upper, lower)
    }

    @Test
    fun shouldMatchBleStatusAck_enforcesStrictMatchOnV2AndAllowsNullOnLegacy() {
        // v2 firmware: unsolicited periodic push (null ackId) must NOT resolve pending command
        assertTrue(MotorBleClient.shouldMatchBleStatusAck("b7", "b7", supportsAckCorrelation = true))
        assertFalse(MotorBleClient.shouldMatchBleStatusAck("b7", null, supportsAckCorrelation = true))
        assertFalse(MotorBleClient.shouldMatchBleStatusAck("b7", "b6", supportsAckCorrelation = true))

        // Legacy v1 firmware: null ackId falls back gracefully, mismatched ack still rejected
        assertTrue(MotorBleClient.shouldMatchBleStatusAck("b7", null, supportsAckCorrelation = false))
        assertTrue(MotorBleClient.shouldMatchBleStatusAck("b7", "b7", supportsAckCorrelation = false))
        assertFalse(MotorBleClient.shouldMatchBleStatusAck("b7", "b6", supportsAckCorrelation = false))

        // No pending expected ack always matches
        assertTrue(MotorBleClient.shouldMatchBleStatusAck(null, null, supportsAckCorrelation = true))
    }

    @Test
    fun bleJsonFrameBuffer_reassemblesLargeMultiChunkV2StatusPayload() {
        val buffer = MotorBleClient.Companion.BleJsonFrameBuffer()
        val fullJson = buildString {
            append("""{"type":"status","protoVer":2,"stateSeq":99,"src":"ble","vehicleType":"motor","code":"10010",""")
            append("""alert":false,"kontak":true,"engineOn":true,"modeAman":false,"remot":true,"autoStart":false,"silent":false,""")
            append("""sein":false,"vibrationSensor":true,"vibLevel":2,"antiBegalKeySec":15,"rfAllowNoPhone":false,"emergPinSet":true,""")
            append("""physicalKeyOn":false,"bengkel":false,"warmup":true,"warmupRemSec":145,"rssi":-62,"rssiThreshold":-65,""")
            append("""starterCrankMs":1000,"fuelPumpDelayMs":2500,"battV":12.92,"batOffsetMv":0,"crankMinV":10.85,"tempC":41.5,""")
            append("""tempHigh":false,"lastAlarm":"none","battLow":false,"battHigh":false,"starterCooldownSec":0,"ble":true,""")
            append("""resetReason":"power_on","bootCount":42,"ackId":"b12","pad":"""")
            append("x".repeat(180))
            append(""""}""")
        }
        assertTrue("Expected payload > 600 bytes", fullJson.length > 600)

        val chunks = fullJson.chunked(240)
        assertTrue("Expected >= 3 chunks", chunks.size >= 3)

        val collected = mutableListOf<String>()
        for (i in 0 until chunks.size - 1) {
            collected.addAll(buffer.appendAndDrain(chunks[i]))
            assertTrue("Should not emit before final chunk", collected.isEmpty())
        }
        collected.addAll(buffer.appendAndDrain(chunks.last()))
        assertEquals(1, collected.size)
        assertEquals(fullJson, collected.first())
    }
}
