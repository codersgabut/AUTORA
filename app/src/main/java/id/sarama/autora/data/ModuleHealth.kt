package id.sarama.autora.data

/** Riwayat tegangan starter dan deteksi daya modul terputus. Murni agar bisa diuji tanpa perangkat. */
object ModuleHealth {
    const val CRANK_WEAK_V = 9.6f
    private const val CRANK_HISTORY_MAX = 10

    /** Modul mengulang angka starter terakhir di setiap status, jadi angka yang sama berurutan dicatat sekali. */
    fun addCrank(history: List<Float>, volts: Float): List<Float> =
        if (history.lastOrNull() == volts) history else (history + volts).takeLast(CRANK_HISTORY_MAX)

    /** Rata-rata tiga starter terakhir di bawah batas: aki melemah. */
    fun isBatteryWeak(history: List<Float>): Boolean =
        history.size >= 3 && history.takeLast(3).average() < CRANK_WEAK_V

    data class Seen(val bootCount: Int, val locked: Boolean)

    /** Terakhir terlihat terkunci, lalu modul hidup lagi dari mati total: aki atau kabel daya sempat diputus. */
    fun powerLostWhileLocked(previous: Seen?, bootCount: Int, resetReason: String?): Boolean =
        previous != null && previous.locked && bootCount != previous.bootCount && resetReason == "power_on"
}
