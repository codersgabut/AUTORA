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
        assertEquals("kontak/on", MotorBleClient.decodeBleCommand(" kontak/on "))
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

    @Test
    fun bleJsonFrameBuffer_lostChunkDoesNotHoldBackNextStatus() {
        val buffer = MotorBleClient.Companion.BleJsonFrameBuffer()
        val status = """{"type":"status","stateSeq":7,"kontak":true,"engineOn":true,"lastAlarm":"none"}"""
        // Potongan akhir status pertama hilang di udara
        assertTrue(buffer.appendAndDrain(status.take(40)).isEmpty())
        val next = status.replace(":7,", ":8,")
        val got = buffer.appendAndDrain(next.take(40)) + buffer.appendAndDrain(next.drop(40))
        assertEquals(listOf(next), got)
    }

    @Test
    fun alarmWhileEngineRuns_keepsRealButtonState() {
        val json = """{"type":"status","code":"2","alert":true,"kontak":true,"engineOn":true,"modeAman":false,"remot":true,"autoStart":true}"""
        val bits = MotorHttpClient.parseModuleResponse(json)!!
        assertTrue(bits.triggerAlertVibration)
        assertTrue("Status lengkap: kontak, mesin, dan kunci dipakai apa adanya", !bits.alarmHidesState)
        assertTrue(bits.ignitionOn && bits.engineRunning && bits.hasEngineField && !bits.lockModeAman)
        val legacy = MotorHttpClient.parseModuleResponse("2")!!
        assertTrue("Kode singkat lama tidak membawa kondisi", legacy.alarmHidesState)
        val snap = id.sarama.autora.data.computeUpdatedLiveSnapshot(
            id.sarama.autora.data.LiveMotorButtonSnapshot(),
            id.sarama.autora.data.MotorAction.STATUS,
            MotorCommandResult.Success(statusCode = 200, body = json, parsedStatus = bits, latencyMs = 5L, url = "")
        )
        assertTrue(snap.ignitionOn && snap.engineStartedInCycle && !snap.lockModeAman && snap.remoteFisikOn)
    }
}
