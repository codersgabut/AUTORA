package id.sarama.autora.network

/**
 * Setelan anti-begal terakhir yang dilaporkan modul. Dipakai untuk memberi tahu pengguna, saat sambungan putus,
 * apakah mesin akan mati sendiri.
 */
data class ModuleSafety(
    val isCar: Boolean = false,
    val antiBegalOn: Boolean = false,
    val cutoffSec: Int = 0,
    val loanMin: Int = 0,
    val pinSet: Boolean = false,
    val rfAllowNoPhone: Boolean = false,
    /** false = belum pernah menerima status modul. */
    val known: Boolean = false
) {
    /** Mesin bisa diputus modul bila HP tidak tersambung lagi. */
    val willCutEngine: Boolean get() = antiBegalOn && cutoffSec > 0 && loanMin == 0

    fun connectionLostReason(vehicleName: String, ignitionOn: Boolean): String = when {
        !ignitionOn -> "Sinyal $vehicleName terputus, Mode Aman belum dikunci!"
        willCutEngine && isCar ->
            "Koneksi ke $vehicleName terputus saat mesin menyala. Bila pintu sempat dibuka, mesin mati sekitar " +
                "${CAR_WARN_SEC + cutoffSec} detik lagi. Dekatkan ponsel atau segera menepi."
        willCutEngine ->
            "Koneksi ke $vehicleName terputus. Mesin mati sekitar ${MOTOR_DETECT_LEFT_SEC + cutoffSec} detik lagi " +
                "bila ponsel tidak terhubung. Segera menepi."
        else -> "Koneksi ke $vehicleName terputus saat kontak masih MENYALA dan Mode Aman belum aktif!"
    }

    /** Cara membuka kendaraan bila HP padam. Remote saja tidak cukup selama pilihannya "Wajib dengan HP". */
    fun lowBatteryAdvice(batteryPct: Int, ignitionOn: Boolean): String {
        val cut = if (ignitionOn && willCutEngine) {
            " Mesin akan dimatikan otomatis bila ponsel padam. Isi daya ponsel, atau nyalakan Mode Peminjaman di Setelan."
        } else {
            ""
        }
        val unlock = when {
            known && !pinSet -> " PIN Darurat belum dibuat. Buat sekarang di Setelan, Keamanan, selagi ponsel masih hidup."
            isCar -> " Bila ponsel mati, buka dengan PIN Darurat: injak rem, tahan tombol start 3 detik, lepas, lalu ketuk 4 angka PIN."
            else -> " Bila ponsel mati, buka dengan PIN Darurat: tahan tombol starter 4 detik, lalu ketuk 4 angka PIN."
        }
        val remote = if (rfAllowNoPhone) " Remote masih bisa dipakai tanpa ponsel." else ""
        return "Baterai ponsel tersisa $batteryPct%.$cut$unlock$remote"
    }

    companion object {
        private const val CAR_WARN_SEC = 30
        /** Modul menunggu 15 detik sebelum sirine; notifikasi muncul beberapa detik setelah putus. */
        private const val MOTOR_DETECT_LEFT_SEC = 10

        /** Pemilik yang hanya punya remote biasa tidak boleh diberi tahu bahwa remotenya cukup, bila izinnya tidak menyala. */
        private fun remoteWorksWithoutPhone(push: WsModuleEvent.StatusPush): Boolean {
            val allow = push.rfAllowNoPhone == true
            val pin = push.emergencyPinSet == true
            val onlyBasic = push.lending?.rollMask == 0
            val access = if (onlyBasic) basicRemoteAccess(allow, pin, push.lending) else remoteAccess(allow, pin, push.lending)
            return access != RemoteAccess.PHONE_REQUIRED
        }

        fun from(push: WsModuleEvent.StatusPush): ModuleSafety {
            val raw = push.rawPayload
            val isCar = push.parsedStatus?.vehicleType == "car"
            return ModuleSafety(
                isCar = isCar,
                antiBegalOn = if (isCar) raw.contains("\"anti_begal\":true") else (push.antiBegalKeySec ?: 0) > 0,
                cutoffSec = push.lending?.cutoffSec ?: 0,
                loanMin = push.lending?.loanMin ?: 0,
                pinSet = push.emergencyPinSet == true,
                rfAllowNoPhone = remoteWorksWithoutPhone(push),
                known = push.emergencyPinSet != null
            )
        }
    }
}
