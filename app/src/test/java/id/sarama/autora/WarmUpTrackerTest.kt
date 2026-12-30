package id.sarama.autora

import id.sarama.autora.network.MotorHttpClient
import id.sarama.autora.network.StandTest
import id.sarama.autora.network.WsModuleEvent
import id.sarama.autora.service.WarmUpOutcome
import id.sarama.autora.service.WarmUpTracker
import id.sarama.autora.service.WarmUpTracker.Step
import id.sarama.autora.ui.screens.warmUpCardHint
import id.sarama.autora.ui.screens.warmUpEndHint
import id.sarama.autora.viewmodel.WarmUpTimerState
import id.sarama.autora.viewmodel.canExtendWarmUp
import id.sarama.autora.viewmodel.moduleWarmUpTimer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WarmUpTrackerTest {

    private fun tracker(seconds: Int = 180, moduleTimed: Boolean = true) = WarmUpTracker(0L, seconds, moduleTimed, "Vario")

    private fun WarmUpTracker.running(atSec: Double, rem: Int?) =
        onStatus((atSec * 1000).toLong(), warmupOn = true, warmupRemSec = rem, ignitionOn = true)

    private fun WarmUpTracker.ended(atSec: Double, ignitionOn: Boolean = true) =
        onStatus((atSec * 1000).toLong(), warmupOn = false, warmupRemSec = 0, ignitionOn = ignitionOn)

    @Test
    fun `aplikasi tidak pernah mematikan mesin bila modul punya timer`() {
        val t = tracker(60)
        t.running(3.0, 57)
        for (sec in 0..200) {
            t.tick(sec * 1000L)
            assertFalse(t.step == Step.LEGACY_SHUTDOWN)
        }
        assertEquals(WarmUpOutcome.UNKNOWN, t.outcome)
    }

    @Test
    fun `waktu ditambah dan modul lebih lambat dua detik tetap ditunggu`() {
        val t = tracker(60)
        t.running(3.0, 57)
        t.setRemaining(30_000L, 90)
        t.tick(120_000L)
        assertEquals(Step.WAITING_RESULT, t.step)
        t.running(120.2, 2) // Celah lama: status ini dulu membuat aplikasi mengirim perintah mati
        assertEquals(Step.COUNTING, t.step)
        t.tick(122_300L)
        t.ended(122.5)
        assertEquals(Step.WAITING_RESULT, t.step)
        assertFalse(t.snapshot(122_500L).isRunning)
        t.ended(138.0)
        assertEquals(WarmUpOutcome.STILL_RUNNING, t.outcome)
    }

    @Test
    fun `modul mematikan mesin setelah pemeriksaannya selesai`() {
        val t = tracker(60)
        t.running(57.0, 3)
        t.ended(60.3)
        t.tick(65_000L)
        assertEquals(Step.WAITING_RESULT, t.step)
        assertNull(t.outcome)
        t.ended(73.0, ignitionOn = false)
        assertEquals(Step.FINISHED, t.step)
        assertEquals(WarmUpOutcome.ENGINE_OFF, t.outcome)
    }

    @Test
    fun `mobil melaporkan timer habis dan kontak mati sekaligus`() {
        val t = tracker(60)
        t.running(56.0, 4)
        t.ended(59.8, ignitionOn = false)
        assertEquals(WarmUpOutcome.ENGINE_OFF, t.outcome)
    }

    @Test
    fun `sambungan putus sebelum hasilnya pasti tidak dianggap masih menyala`() {
        val t = tracker(60)
        t.running(57.0, 3)
        t.ended(60.3)
        t.tick(75_000L)
        assertEquals(Step.WAITING_RESULT, t.step)
        t.tick(91_000L)
        assertEquals(WarmUpOutcome.UNKNOWN, t.outcome)
    }

    @Test
    fun `sisa waktu mengikuti modul dan tidak bergetar karena pembulatan`() {
        val t = tracker(180)
        t.running(3.5, 177)
        assertEquals(177, t.remainingSec(3_500L))
        t.running(7.0, 172) // Selisih satu detik diabaikan
        assertEquals(173, t.remainingSec(7_000L))
        t.running(10.0, 300) // Ditambah dari ponsel lain
        assertEquals(300, t.remainingSec(10_000L))
        assertEquals(290, t.snapshot(20_000L).remainingSeconds)
        assertTrue(t.snapshot(20_000L).totalSeconds >= 300)
    }

    @Test
    fun `dibatalkan atau dimatikan lebih awal berhenti tanpa pemberitahuan`() {
        val diambilAlih = tracker()
        diambilAlih.running(3.0, 177)
        diambilAlih.ended(40.0)
        assertEquals(Step.FINISHED, diambilAlih.step)
        assertNull(diambilAlih.outcome)

        val dimatikan = tracker()
        dimatikan.running(3.0, 177)
        dimatikan.ended(40.0, ignitionOn = false)
        assertEquals(Step.FINISHED, dimatikan.step)
        assertNull(dimatikan.outcome)

        val dibatalkan = tracker().apply { stopByUser() }
        assertEquals(Step.FINISHED, dibatalkan.step)
        assertNull(dibatalkan.outcome)
    }

    @Test
    fun `pembatalan setelah waktu habis tetap menunggu hasil sebenarnya`() {
        val sebelumHabis = tracker().apply { timerCancelled() }
        assertEquals(Step.FINISHED, sebelumHabis.step)
        assertNull(sebelumHabis.outcome)

        val sesudahHabis = tracker(60)
        sesudahHabis.running(57.0, 3)
        sesudahHabis.ended(60.3)
        sesudahHabis.timerCancelled()
        assertEquals(Step.WAITING_RESULT, sesudahHabis.step)
        sesudahHabis.ended(70.0, ignitionOn = false)
        assertEquals(WarmUpOutcome.ENGINE_OFF, sesudahHabis.outcome)
    }

    @Test
    fun `waktu tidak bisa ditambah di detik terakhir`() {
        assertTrue(canExtendWarmUp(6))
        assertFalse(canExtendWarmUp(5))
        assertFalse(canExtendWarmUp(0))
    }

    @Test
    fun `layar tidak menjanjikan mesin mati bila uji standar belum lulus`() {
        assertTrue(warmUpEndHint(isCar = true, standTest = null).contains("mati otomatis"))
        assertTrue(warmUpEndHint(isCar = false, standTest = StandTest.PASSED).contains("standar samping"))
        for (hasil in StandTest.entries - StandTest.PASSED) {
            assertTrue(warmUpEndHint(isCar = false, standTest = hasil).contains("mungkin tetap menyala"))
        }
        assertFalse(warmUpCardHint(isCar = false, standTest = null).contains("mati"))
    }

    @Test
    fun `timer yang tidak dijalankan modul diberitahukan setelah masa starter`() {
        val t = tracker()
        t.ended(4.0)
        assertEquals(Step.COUNTING, t.step)
        t.ended(11.0)
        assertEquals(WarmUpOutcome.TIMER_NOT_ACTIVE, t.outcome)
    }

    @Test
    fun `firmware lama tanpa timer tetap dimatikan aplikasi`() {
        val t = tracker(60, moduleTimed = false)
        t.onStatus(20_000L, warmupOn = null, warmupRemSec = null, ignitionOn = true)
        t.setRemaining(30_000L, 90)
        t.tick(119_000L)
        assertEquals(Step.COUNTING, t.step)
        t.tick(120_000L)
        assertEquals(Step.LEGACY_SHUTDOWN, t.step)
    }

    @Test
    fun `status motor dan mobil memuat keadaan timer modul`() {
        val motor = MotorHttpClient.parseModuleResponse("""{"type":"status","kontak":true,"mode_aman":false,"warmup":true,"warmupRemSec":42}""")
        assertEquals(true, motor?.warmupOn)
        assertEquals(42, motor?.warmupRemSec)
        val mobil = MotorHttpClient.parseModuleResponse("""{"type":"status","vehicleType":"car","kontak":true,"mode_aman":false,"remote_start":false,"warmupRemSec":0}""")
        assertEquals(false, mobil?.warmupOn)
        val lama = MotorHttpClient.parseModuleResponse("""{"type":"status","kontak":true,"mode_aman":false}""")
        assertNull(lama?.warmupOn)
    }

    @Test
    fun `angka di layar hanya punya satu sumber`() {
        val dariService = WarmUpTimerState(isRunning = true, totalSeconds = 180, remainingSeconds = 100, motorName = "Vario")
        val push = WsModuleEvent.StatusPush(
            ip = "",
            wsPort = 81,
            parsedStatus = null,
            rssi = null,
            silentMode = null,
            rawPayload = "",
            firmwareWarmupOn = true,
            warmupRemSec = 98
        )
        assertEquals(dariService, moduleWarmUpTimer(dariService, push, true, "Vario", serviceActive = true))
        assertEquals(98, moduleWarmUpTimer(dariService, push, true, "Vario", serviceActive = false).remainingSeconds)
        assertFalse(moduleWarmUpTimer(dariService, push, false, "Vario", serviceActive = true).isRunning)
    }
}
