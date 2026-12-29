package id.sarama.autora

import id.sarama.autora.network.MotorHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CarTelemetryTest {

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
    fun `car extras are parsed only when the module reports them`() {
        fun extras(map: Map<String, Any>) = id.sarama.autora.network.ModuleTelemetryParser.parseStatusPush(
            jsonObj = map,
            rawPayload = "",
            ip = "192.168.43.50",
            wsPort = 81
        ).statusPush.carExtras

        assertEquals(null, extras(mapOf("type" to "status", "vehicleType" to "car")))

        val base = mapOf("type" to "status", "vehicleType" to "car", "buka_rem_tangan" to true, "acc_tahan" to false, "servisInterval" to 0)
        val quiet = requireNotNull(extras(base))
        assertTrue(quiet.unlockOnHandbrake)
        assertFalse(quiet.retainedAcc)
        assertFalse(quiet.chargingWeak)
        assertFalse(quiet.serviceDue)

        val busy = requireNotNull(
            extras(base + mapOf("isi_lemah" to true, "servisInterval" to 250, "servisSisa" to 0, "jamMesin" to 251, "servisPerlu" to true))
        )
        assertTrue(busy.chargingWeak)
        assertTrue(busy.serviceDue)
        assertEquals(250, busy.serviceIntervalHours)
        assertEquals(251, busy.engineHours)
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
    }

    @Test
    fun `shared vehicle actions are not blocked in car mode`() {
        val shared = listOf(
            id.sarama.autora.data.MotorAction.FIND_VEHICLE,
            id.sarama.autora.data.MotorAction.VIBRATION_SENSOR_ON,
            id.sarama.autora.data.MotorAction.VIBRATION_SENSOR_OFF,
            id.sarama.autora.data.MotorAction.VIBRATION_LEVEL_HIGH,
            id.sarama.autora.data.MotorAction.REMOTE_OFF
        )
        shared.forEach {
            assertFalse(it.name, it.isMotorOnlyAction)
            assertFalse(it.name, it.isCarOnlyAction)
        }
    }

    @Test
    fun `armed brake alarm is not reported as ringing`() {
        fun parse(ringing: Boolean) = id.sarama.autora.network.MotorHttpClient.parseModuleResponse(
            """{"type":"status","vehicleType":"car","kontak":false,"terkunci":true,"alarm_rem":true,"alarm_rem_bunyi":$ringing,"vibrationSensor":false}"""
        )!!
        assertTrue(parse(false).alarmBrake)
        assertFalse(parse(false).alarmBrakeRinging)
        assertFalse(parse(false).triggerAlertVibration)
        assertTrue(parse(true).alarmBrakeRinging)
        assertTrue(parse(true).triggerAlertVibration)
    }

    @Test
    fun `remote pairing state is read from the Bluetooth status`() {
        val motor = id.sarama.autora.network.RfRemoteStateSnapshot.fromStatusJson(
            """{"type":"status","kontak":false,"modeAman":true,"remot":false,"rfMask":10,"rfLearn":3,"rfSaveSeq":4}"""
        )!!
        assertTrue(motor.modeAman)
        assertFalse(motor.remoteOn)
        assertEquals(3, motor.learningSlot)
        assertEquals(listOf(0L, 5L, 0L, 5L), listOf(motor.codeLockAman, motor.codeUnlockNormal, motor.codeFinderBeep, motor.codeStartStop))
        val car = id.sarama.autora.network.RfRemoteStateSnapshot.fromStatusJson(
            """{"type":"status","kontak":true,"mode_aman":false,"rf_aktif":true,"rfMask":15,"rfLearn":0,"rfSaveSeq":0}"""
        )!!
        assertTrue(car.kontakOn && car.remoteOn && car.codeLockAman > 0L)
        assertEquals(null, id.sarama.autora.network.RfRemoteStateSnapshot.fromStatusJson("""{"type":"status","kontak":true}"""))
    }

    @Test
    fun `only an unknown command counts as old firmware`() {
        fun failure(code: Int, message: String) = id.sarama.autora.network.MotorCommandResult.Failure(message, code)
        assertTrue(failure(404, "Kode ditolak").isUnknownCommand)
        assertTrue(failure(400, "Perintah tidak dikenali.").isUnknownCommand)
        assertFalse(failure(0, "Waktu habis").isUnknownCommand)
        assertFalse(failure(409, "Mode Aman aktif").isUnknownCommand)
    }
}
