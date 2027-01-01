package id.sarama.autora.data

/** Riwayat tegangan starter, kesehatan aki, kebocoran arus, dan deteksi daya modul terputus. Murni agar bisa diuji tanpa perangkat. */
object ModuleHealth {
    const val CRANK_WEAK_V = 9.6f
    const val CRANK_WEAKENING_V = 10.2f
    const val REST_WEAKENING_V = 12.1f
    const val REST_LOW_V = 11.6f
    const val PARASITIC_MIN_PARK_MS = 2 * 60 * 60 * 1000L
    const val PARASITIC_WARN_DROP_V = 0.30f
    const val PARASITIC_CRITICAL_DROP_V = 0.45f
    private const val CRANK_HISTORY_MAX = 10

    enum class BatteryHealthLevel { HEALTHY, WEAKENING, CHECK_NOW }

    data class BatteryHealthSummary(
        val level: BatteryHealthLevel,
        val label: String,
        val detail: String
    )

    data class ParkedVoltage(
        val volts: Float,
        val timestampMs: Long
    )

    data class LastVehicleSnapshot(
        val locked: Boolean,
        val batteryVolts: Float?,
        val timestampMs: Long
    )

    fun formatOfflineSnapshot(snapshot: LastVehicleSnapshot?, nowMs: Long): String? {
        if (snapshot == null || snapshot.timestampMs <= 0L) return null
        val elapsedMs = (nowMs - snapshot.timestampMs).coerceAtLeast(0L)
        val ageText = when {
            elapsedMs < 60_000L -> "baru saja"
            elapsedMs < 3_600_000L -> "${elapsedMs / 60_000L} mnt lalu"
            elapsedMs < 86_400_000L -> "${elapsedMs / 3_600_000L} jam lalu"
            else -> "${elapsedMs / 86_400_000L} hari lalu"
        }
        val lockText = if (snapshot.locked) "Terkunci" else "Terbuka"
        val voltText = snapshot.batteryVolts
            ?.takeIf { it > 5.0f }
            ?.let { String.format(java.util.Locale.US, "%.1f V", it) }
        return if (voltText != null) {
            "Terakhir $ageText • $lockText • $voltText"
        } else {
            "Terakhir $ageText • $lockText"
        }
    }

    /** Menentukan apakah snapshot terakhir perlu ditulis ulang ke penyimpanan lokal (throttle). */
    fun shouldPersistSnapshot(
        prevKey: String,
        prev: LastVehicleSnapshot?,
        newKey: String,
        next: LastVehicleSnapshot,
        minIntervalMs: Long = 60_000L
    ): Boolean {
        if (prevKey != newKey || prev == null) return true
        if (prev.locked != next.locked) return true
        val voltChanged = when {
            prev.batteryVolts == null && next.batteryVolts == null -> false
            prev.batteryVolts == null || next.batteryVolts == null -> true
            else -> kotlin.math.abs(prev.batteryVolts - next.batteryVolts) >= 0.2f
        }
        return voltChanged || (next.timestampMs - prev.timestampMs) >= minIntervalMs
    }

    /** Modul mengulang angka starter terakhir di setiap status, jadi angka yang sama berurutan dicatat sekali. */
    fun addCrank(history: List<Float>, volts: Float): List<Float> =
        if (history.lastOrNull() == volts) history else (history + volts).takeLast(CRANK_HISTORY_MAX)

    /** Rata-rata tiga starter terakhir di bawah batas: aki melemah. */
    fun isBatteryWeak(history: List<Float>): Boolean =
        history.size >= 3 && history.takeLast(3).average() < CRANK_WEAK_V

    /**
     * Deteksi penurunan tegangan aki saat kendaraan diparkir minimal 2 jam (indikasi kebocoran arus / parasitic drain).
     * Mengembalikan besar penurunan (Volt) bila >= 0,30 V, atau null bila normal / belum cukup lama.
     */
    fun detectParasiticDrain(parked: ParkedVoltage?, currentVolts: Float, nowMs: Long): Float? {
        if (parked == null) return null
        if (nowMs - parked.timestampMs < PARASITIC_MIN_PARK_MS) return null
        if (parked.volts !in 11.5f..13.5f || currentVolts !in 5.0f..13.2f) return null
        val drop = parked.volts - currentVolts
        return if (drop >= PARASITIC_WARN_DROP_V) drop else null
    }

    /** Ringkasan kesehatan aki sederhana: Sehat / Mulai Lemah / Perlu Cek Aki. */
    fun evaluateBatteryHealth(
        currentVolts: Float?,
        crankHistory: List<Float>,
        chargingWeak: Boolean,
        overcharge: Boolean,
        parasiticDrainVolts: Float?,
        isCar: Boolean
    ): BatteryHealthSummary {
        val chargingPart = if (isCar) "alternator dan sabuk kipas" else "kiprok dan spul pengisian"
        if (overcharge) {
            return BatteryHealthSummary(
                level = BatteryHealthLevel.CHECK_NOW,
                label = "Perlu Cek Aki",
                detail = "Tegangan pengisian berlebih. Segera periksa $chargingPart."
            )
        }
        if (chargingWeak) {
            return BatteryHealthSummary(
                level = BatteryHealthLevel.CHECK_NOW,
                label = "Perlu Cek Aki",
                detail = "Pengisian lemah saat mesin hidup. Periksa $chargingPart."
            )
        }
        if (currentVolts != null && currentVolts in 5.0f..REST_LOW_V) {
            return BatteryHealthSummary(
                level = BatteryHealthLevel.CHECK_NOW,
                label = "Perlu Cek Aki",
                detail = "Tegangan aki rendah (${String.format(java.util.Locale.US, "%.1f V", currentVolts)}). Segera isi atau periksa aki."
            )
        }
        if (isBatteryWeak(crankHistory)) {
            val avg = crankHistory.takeLast(3).average()
            return BatteryHealthSummary(
                level = BatteryHealthLevel.CHECK_NOW,
                label = "Perlu Cek Aki",
                detail = "Rata-rata tegangan starter drop ke ${String.format(java.util.Locale.US, "%.1f V", avg)}."
            )
        }
        if (parasiticDrainVolts != null && parasiticDrainVolts >= PARASITIC_CRITICAL_DROP_V) {
            return BatteryHealthSummary(
                level = BatteryHealthLevel.CHECK_NOW,
                label = "Perlu Cek Aki",
                detail = "Tegangan turun ${String.format(java.util.Locale.US, "%.2f V", parasiticDrainVolts)} saat parkir (indikasi kebocoran arus)."
            )
        }
        if (parasiticDrainVolts != null && parasiticDrainVolts >= PARASITIC_WARN_DROP_V) {
            return BatteryHealthSummary(
                level = BatteryHealthLevel.WEAKENING,
                label = "Mulai Lemah",
                detail = "Tegangan turun ${String.format(java.util.Locale.US, "%.2f V", parasiticDrainVolts)} saat parkir lama."
            )
        }
        val avgCrank = if (crankHistory.size >= 3) crankHistory.takeLast(3).average() else null
        if ((avgCrank != null && avgCrank < CRANK_WEAKENING_V) ||
            (currentVolts != null && currentVolts in 5.0f..REST_WEAKENING_V)
        ) {
            return BatteryHealthSummary(
                level = BatteryHealthLevel.WEAKENING,
                label = "Mulai Lemah",
                detail = "Performa aki mulai turun. Pantau tegangan starter sebelum perjalanan jauh."
            )
        }
        return BatteryHealthSummary(
            level = BatteryHealthLevel.HEALTHY,
            label = "Sehat",
            detail = if (currentVolts != null && currentVolts > 5.0f) {
                "Tegangan ${String.format(java.util.Locale.US, "%.1f V", currentVolts)} dalam batas normal."
            } else {
                "Belum ada tanda aki melemah atau kebocoran arus."
            }
        )
    }

    data class Seen(val bootCount: Int, val locked: Boolean)

    /** Terakhir terlihat terkunci, lalu modul hidup lagi dari mati total: aki atau kabel daya sempat diputus. */
    fun powerLostWhileLocked(previous: Seen?, bootCount: Int, resetReason: String?): Boolean =
        previous != null && previous.locked && bootCount != previous.bootCount && resetReason == "power_on"
}
