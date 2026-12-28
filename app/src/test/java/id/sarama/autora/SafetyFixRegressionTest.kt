package id.sarama.autora

import id.sarama.autora.data.rejectStartIfIgnitionStayedOff
import id.sarama.autora.network.MotorBleClient
import id.sarama.autora.network.MotorCommandResult
import id.sarama.autora.network.MotorHttpClient
import id.sarama.autora.service.WarmUpTimerService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SafetyFixRegressionTest {

    private fun statusResult(json: String) = MotorCommandResult.Success(
        statusCode = 200,
        body = "Terhubung",
        parsedStatus = MotorHttpClient.parseModuleResponse(json),
        latencyMs = 5L,
        url = "",
        rawBody = json
    )

    @Test
    fun `start yang ditolak firmware lama tidak dilaporkan berhasil`() {
        val refused = rejectStartIfIgnitionStayedOff(
            statusResult("""{"type":"status","vehicleType":"car","kontak":false,"mesin":false,"mode_aman":false}""")
        )
        assertTrue(refused is MotorCommandResult.Failure)
        assertEquals(409, (refused as MotorCommandResult.Failure).statusCode)

        val accepted = rejectStartIfIgnitionStayedOff(
            statusResult("""{"type":"status","vehicleType":"car","kontak":true,"mesin":false,"mode_aman":false}""")
        )
        assertTrue(accepted is MotorCommandResult.Success)
    }

    @Test
    fun `timer pemanasan tidak mematikan kendaraan yang sudah diambil alih`() {
        assertTrue(WarmUpTimerService.isWarmUpTakenOver("""{"kontak":true,"remote_start":false}""", ignitionOn = true))
        assertTrue(WarmUpTimerService.isWarmUpTakenOver("""{"kontak":true,"warmup":false}""", ignitionOn = true))
        assertFalse(WarmUpTimerService.isWarmUpTakenOver("""{"kontak":true,"remote_start":true}""", ignitionOn = true))
        assertFalse(WarmUpTimerService.isWarmUpTakenOver("""{"kontak":false,"warmup":false}""", ignitionOn = false))
        // Firmware lama tanpa info pemanasan: tetap dimatikan seperti sebelumnya
        assertFalse(WarmUpTimerService.isWarmUpTakenOver("<title>10010</title>", ignitionOn = true))
    }

    @Test
    fun `BLE mendahulukan modul yang dikenal dan melewati yang baru menolak`() {
        val motor = MotorBleClient.Companion.BleCandidate("AA:01", -40, true)
        val mobil = MotorBleClient.Companion.BleCandidate("AA:02", -80, true)
        val asing = MotorBleClient.Companion.BleCandidate("AA:03", -60, true)
        val semua = listOf(motor, mobil, asing)

        assertEquals("AA:02", MotorBleClient.orderCandidates(semua, "AA:02", setOf("AA:01"), emptySet()).first().address)
        // Mobil di luar jangkauan: motor milik sendiri tidak boleh dicoba dengan Kode mobil
        assertTrue(MotorBleClient.orderCandidates(listOf(motor), "AA:02", setOf("AA:01"), emptySet()).isEmpty())
        assertEquals(
            listOf("AA:03", "AA:02", "AA:01"),
            MotorBleClient.orderCandidates(semua, null, setOf("AA:01"), emptySet()).map { it.address }
        )
        assertEquals(
            listOf("AA:03", "AA:02"),
            MotorBleClient.orderCandidates(semua, null, emptySet(), setOf("AA:01")).map { it.address }
        )
    }
}
