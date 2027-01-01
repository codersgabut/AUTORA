package id.sarama.autora

import id.sarama.autora.data.DiagnosticAction
import id.sarama.autora.data.DiagnosticInput
import id.sarama.autora.data.DiagnosticSeverity
import id.sarama.autora.data.SmartDiagnosticEngine
import id.sarama.autora.data.rejectStartIfIgnitionStayedOff
import id.sarama.autora.network.MotorCommandResult
import id.sarama.autora.network.MotorHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartDiagnosticEngineTest {

    private fun baseInput(
        isCar: Boolean = false,
        isLive: Boolean = true,
        hasBatteryAdc: Boolean = true
    ) = DiagnosticInput(
        isCar = isCar,
        isLive = isLive,
        hasBatteryAdc = hasBatteryAdc,
        batteryVolts = 12.6f,
        crankHistory = listOf(10.8f, 10.7f, 10.6f),
        chargingWeak = false,
        overcharge = false,
        parasiticDrainVolts = null,
        starterCooldownSeconds = 0,
        carHandbrakeOn = true,
        carRemoteStartAllowed = true,
        autoStartEnabled = true,
        isBatteryExempt = true,
        moduleTempHigh = false,
        moduleResetReason = "power_on"
    )

    @Test
    fun `returns single OK item when everything is healthy`() {
        val items = SmartDiagnosticEngine.diagnose(baseInput())
        assertEquals(1, items.size)
        assertEquals(DiagnosticSeverity.OK, items.first().severity)
    }

    @Test
    fun `reports critical overcharge and charging weak only when battery ADC exists`() {
        val esp32Items = SmartDiagnosticEngine.diagnose(
            baseInput(isCar = false, hasBatteryAdc = true).copy(overcharge = true, chargingWeak = true)
        )
        assertEquals(2, esp32Items.count { it.severity == DiagnosticSeverity.CRITICAL })

        val esp8266Items = SmartDiagnosticEngine.diagnose(
            baseInput(isCar = false, hasBatteryAdc = false).copy(
                overcharge = true,
                chargingWeak = true,
                parasiticDrainVolts = 0.6f,
                crankHistory = listOf(8.9f, 8.8f, 8.7f)
            )
        )
        assertEquals(1, esp8266Items.size)
        assertEquals(DiagnosticSeverity.OK, esp8266Items.first().severity)
    }

    @Test
    fun `reports parasitic drain, battery exemption action, handbrake info, and offline action`() {
        val items = SmartDiagnosticEngine.diagnose(
            baseInput(isCar = true, isLive = false).copy(
                parasiticDrainVolts = 0.38f,
                isBatteryExempt = false,
                moduleTempHigh = true,
                moduleResetReason = "brownout",
                starterCooldownSeconds = 4
            )
        )
        assertTrue(items.any { it.title.contains("Turun Saat Parkir") && it.severity == DiagnosticSeverity.WARNING })
        assertTrue(items.any { it.action == DiagnosticAction.OPEN_BATTERY_EXEMPTION })
        assertTrue(items.any { it.title.contains("Suhu Perangkat Tinggi") })
        assertTrue(items.any { it.title.contains("Restart Tidak Normal") })
        assertTrue(items.any { it.title.contains("Pendinginan Dinamo Starter") })
        assertTrue(items.any { it.action == DiagnosticAction.OPEN_SCAN_NETWORK })

        val handbrakeItems = SmartDiagnosticEngine.diagnose(
            baseInput(isCar = true, isLive = true).copy(carHandbrakeOn = false)
        )
        assertTrue(handbrakeItems.any { it.title.contains("Rem Tangan Belum Aktif") && it.severity == DiagnosticSeverity.INFO })
    }

    @Test
    fun `rejectStartIfIgnitionStayedOff explains exact rejection reason`() {
        fun statusResult(json: String) = MotorCommandResult.Success(
            statusCode = 200,
            body = "OK",
            parsedStatus = MotorHttpClient.parseModuleResponse(json),
            latencyMs = 5L,
            url = "",
            rawBody = json
        )

        val cooldown = rejectStartIfIgnitionStayedOff(
            statusResult("""{"type":"status","vehicleType":"motor","kontak":false,"modeAman":false,"starterCooldownSec":4}""")
        ) as MotorCommandResult.Failure
        assertTrue(cooldown.message.contains("pendinginan (4 detik)"))

        val modeAman = rejectStartIfIgnitionStayedOff(
            statusResult("""{"type":"status","vehicleType":"car","kontak":false,"mode_aman":true,"handbrake":false}""")
        ) as MotorCommandResult.Failure
        assertTrue(modeAman.message.contains("Mode Aman"))

        val remoteStartOff = rejectStartIfIgnitionStayedOff(
            statusResult("""{"type":"status","vehicleType":"car","kontak":false,"mode_aman":false,"remote_start_izin":false,"handbrake":true}""")
        ) as MotorCommandResult.Failure
        assertTrue(remoteStartOff.message.contains("Start Jarak Jauh"))

        val handbrakeOff = rejectStartIfIgnitionStayedOff(
            statusResult("""{"type":"status","vehicleType":"car","kontak":false,"mode_aman":false,"remote_start_izin":true,"handbrake":false}""")
        ) as MotorCommandResult.Failure
        assertTrue(handbrakeOff.message.contains("rem tangan belum aktif"))
    }
}
