package id.sarama.autora.service

import id.sarama.autora.viewmodel.WarmUpTimerState

/** Hasil akhir pemanasan yang perlu diberitahukan ke pengguna. */
enum class WarmUpOutcome {
    /** Kontak sudah OFF. */
    ENGINE_OFF,

    /** Modul selesai menghitung tetapi kontak tetap ON: kendaraan sedang dipakai, atau mesin tidak terbukti mati. */
    STILL_RUNNING,

    /** Waktu habis tetapi modul tidak terjangkau, jadi keputusannya belum diketahui. */
    UNKNOWN,

    /** Modul menerima perintah tetapi tidak menjalankan timer, misalnya karena kunci fisik sedang dipakai. */
    TIMER_NOT_ACTIVE,

    /** Hanya firmware lama: perintah mati dari aplikasi gagal terkirim. */
    SHUTDOWN_FAILED
}

/**
 * Mengikuti timer pemanasan yang berjalan di modul. Sisa waktu dari modul selalu menjadi acuan; di antara dua status,
 * aplikasi hanya memperkirakan angkanya. Bila [moduleTimed], modul yang memutuskan kapan mesin mati dan
 * aplikasi tidak pernah mengirim perintah mati saat waktu habis.
 *
 * Seluruh waktu memakai jam monotonik (elapsedRealtime) yang diberikan pemanggil.
 */
internal class WarmUpTracker(
    nowMs: Long,
    durationSec: Int,
    moduleTimed: Boolean,
    val motorName: String = ""
) {
    enum class Step { COUNTING, WAITING_RESULT, LEGACY_SHUTDOWN, FINISHED }

    private val startedAtMs = nowMs
    private var totalSec = durationSec.coerceAtLeast(1)
    private var moduleSeenRunning = false
    private var waitingSinceMs = 0L
    private var moduleEndedAtMs: Long? = null

    @get:Synchronized
    var endMs: Long = nowMs + durationSec * 1000L
        private set

    @get:Synchronized
    var step: Step = Step.COUNTING
        private set

    /** Null berarti selesai tanpa pemberitahuan (dibatalkan atau dimatikan lebih awal). */
    @get:Synchronized
    var outcome: WarmUpOutcome? = null
        private set

    @get:Synchronized
    var moduleTimed: Boolean = moduleTimed
        private set

    private val isOpen: Boolean get() = step == Step.COUNTING || step == Step.WAITING_RESULT

    @Synchronized
    fun remainingSec(nowMs: Long): Int = ((endMs - nowMs + 999L) / 1000L).toInt().coerceAtLeast(0)

    @Synchronized
    fun snapshot(nowMs: Long): WarmUpTimerState =
        if (!isOpen || moduleEndedAtMs != null) {
            WarmUpTimerState()
        } else {
            WarmUpTimerState(
                isRunning = true,
                totalSeconds = totalSec,
                remainingSeconds = remainingSec(nowMs),
                motorName = motorName
            )
        }

    /** Status dari modul. [warmupOn] null berarti status itu tidak memuat info pemanasan. */
    @Synchronized
    fun onStatus(nowMs: Long, warmupOn: Boolean?, warmupRemSec: Int?, ignitionOn: Boolean) {
        if (!isOpen) return
        if (warmupOn == true && warmupRemSec != null) moduleTimed = true
        val nearEnd = step == Step.WAITING_RESULT || endMs - nowMs <= NEAR_END_MS
        when {
            !ignitionOn -> finish(if (moduleTimed && nearEnd) WarmUpOutcome.ENGINE_OFF else null)
            !moduleTimed -> Unit
            warmupOn == true -> {
                moduleSeenRunning = true
                moduleEndedAtMs = null
                // Modul membulatkan ke atas: selisih 1 detik bukan koreksi, dan angka di layar tidak boleh naik turun
                if (warmupRemSec != null && kotlin.math.abs(warmupRemSec - remainingSec(nowMs)) > 1) {
                    moveEnd(nowMs, warmupRemSec)
                }
            }
            warmupOn == false && nearEnd -> {
                if (step == Step.COUNTING) startWaiting(nowMs)
                val endedAt = moduleEndedAtMs ?: nowMs.also { moduleEndedAtMs = it }
                if (nowMs - endedAt >= MODULE_DECISION_MS) finish(WarmUpOutcome.STILL_RUNNING)
            }
            warmupOn == false && moduleSeenRunning -> finish(null)
            warmupOn == false && nowMs - startedAtMs >= START_GRACE_MS -> finish(WarmUpOutcome.TIMER_NOT_ACTIVE)
        }
    }

    /** Dipanggil setelah modul menerima perubahan waktu (atau langsung, untuk firmware lama tanpa timer). */
    @Synchronized
    fun setRemaining(nowMs: Long, remainingSec: Int) {
        if (isOpen && remainingSec > 0) moveEnd(nowMs, remainingSec)
    }

    @Synchronized
    fun tick(nowMs: Long) {
        when (step) {
            Step.COUNTING -> if (nowMs >= endMs) {
                if (moduleTimed) startWaiting(nowMs) else step = Step.LEGACY_SHUTDOWN
            }
            Step.WAITING_RESULT -> {
                val since = maxOf(waitingSinceMs, moduleEndedAtMs ?: waitingSinceMs)
                if (nowMs - since >= RESULT_TIMEOUT_MS) finish(WarmUpOutcome.UNKNOWN)
            }
            else -> Unit
        }
    }

    /** Pengguna mematikan mesin, dan modul sudah menerimanya. */
    @Synchronized
    fun stopByUser() {
        if (isOpen) finish(null)
    }

    /** Modul menerima pembatalan timer. Bila waktunya sudah habis, modul mungkin tetap mematikan mesin, jadi hasilnya masih ditunggu. */
    @Synchronized
    fun timerCancelled() {
        if (step == Step.COUNTING) finish(null)
    }

    private fun moveEnd(nowMs: Long, remainingSec: Int) {
        val previous = remainingSec(nowMs)
        if (remainingSec > previous + 1) totalSec += remainingSec - previous
        endMs = nowMs + remainingSec * 1000L
        step = Step.COUNTING
        moduleEndedAtMs = null
    }

    private fun startWaiting(nowMs: Long) {
        step = Step.WAITING_RESULT
        waitingSinceMs = nowMs
    }

    private fun finish(result: WarmUpOutcome?) {
        outcome = result
        step = Step.FINISHED
    }

    companion object {
        /** Selisih wajar antara perkiraan aplikasi dan batas waktu di modul, termasuk jeda kirim perintah. */
        const val NEAR_END_MS = 5_000L

        /** Pompa bensin (4 dtk) + starter (2,5 dtk) sebelum modul melaporkan pemanasan aktif. */
        const val START_GRACE_MS = 10_000L

        /** Setelah waktu habis, motor memberi peringatan 5 dtk atau menguji mesin sampai 13 dtk sebelum hasilnya pasti. */
        const val MODULE_DECISION_MS = 15_000L

        const val RESULT_TIMEOUT_MS = 30_000L
    }
}
