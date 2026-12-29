package id.sarama.autora

import id.sarama.autora.data.MotorAction
import id.sarama.autora.network.KeylessEvent
import id.sarama.autora.network.ModuleTelemetryParser
import id.sarama.autora.network.SimpleJsonParser
import id.sarama.autora.network.StandTest
import id.sarama.autora.ui.screens.standTestStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KeylessProtocolTest {

    private fun push(raw: String) = ModuleTelemetryParser.parseStatusPush(
        jsonObj = SimpleJsonParser.parse(raw) as Map<*, *>, rawPayload = raw, ip = "BLE", wsPort = 0
    ).statusPush

    @Test
    fun `stand test result follows the numbers sent by the firmware`() {
        fun result(field: String) = push("""{"type":"status","vehicleType":"motor","code":"10011","kontak":true$field}""").standTest

        assertEquals(StandTest.NOT_TESTED, result(""","standTest":0"""))
        assertEquals(StandTest.PASSED, result(""","standTest":1"""))
        assertEquals(StandTest.RUNNING, result(""","standTest":2"""))
        assertEquals(StandTest.AWAITING_ANSWER, result(""","standTest":3"""))
        assertEquals(StandTest.FAILED, result(""","standTest":4"""))
        assertNull("Nilai dari firmware yang lebih baru diabaikan", result(""","standTest":9"""))
        assertNull("Firmware lama tidak mengirimnya", result(""))
    }

    @Test
    fun `car reports a disabled engine limit so the app can turn it back on`() {
        fun limit(field: String) = push("""{"type":"status","vehicleType":"car","buka_rem_tangan":true$field}""").carExtras?.engineLimit

        assertEquals(false, limit(""","batas_mesin":false"""))
        assertEquals(true, limit(""))
    }

    @Test
    fun `stand test commands are motor only`() {
        assertEquals("fitur/standar/uji", MotorAction.MOTOR_STAND_TEST.encodedCommand)
        assertEquals("fitur/standar/lulus", MotorAction.MOTOR_STAND_PASS.encodedCommand)
        assertEquals("fitur/standar/gagal", MotorAction.MOTOR_STAND_FAIL.encodedCommand)
        listOf(MotorAction.MOTOR_STAND_TEST, MotorAction.MOTOR_STAND_PASS, MotorAction.MOTOR_STAND_FAIL).forEach {
            assertTrue(it.name, it.isMotorOnlyAction)
            assertFalse(it.name, it.isCarOnlyAction)
        }
    }

    @Test
    fun `an untested motor is never described as able to stop the engine`() {
        assertTrue(standTestStatus(StandTest.NOT_TESTED, keylessOn = true).startsWith("Belum aktif"))
        assertTrue(standTestStatus(StandTest.PASSED, keylessOn = true).startsWith("Aktif"))
        assertFalse(standTestStatus(StandTest.PASSED, keylessOn = false).startsWith("Aktif"))
    }

    @Test
    fun `an engine left running is a warning, not a routine notice`() {
        assertTrue(KeylessEvent.ENGINE_LEFT.isWarning)
        assertTrue(KeylessEvent.CAR_DOOR_OPEN.isWarning)
        assertFalse(KeylessEvent.TURNED_OFF.isWarning)
        assertEquals("NMAX masih menyala", KeylessEvent.ENGINE_LEFT.title("NMAX"))
    }
}
