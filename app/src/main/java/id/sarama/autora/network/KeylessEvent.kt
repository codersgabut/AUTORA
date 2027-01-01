package id.sarama.autora.network

/** Kejadian keyless yang perlu diketahui pemilik walau aplikasi sedang tidak dibuka. */
enum class KeylessEvent(val isWarning: Boolean, val body: String) {
    ENGINE_STARTED(false, "Mesin dihidupkan karena Anda mendekat."),
    TURNED_OFF(false, "Kontak dimatikan dan motor dikunci karena Anda menjauh."),
    ENGINE_LEFT(true, "Anda menjauh saat kontak masih menyala dan mesin mungkin masih hidup. Kembali ke motor, atau buka Autora untuk mematikannya."),
    CAR_DOOR_OPEN(true, "Mobil belum terkunci karena pintunya masih terbuka. Tutup pintu supaya mobil bisa terkunci."),
    CAR_AUTO_LOCK(false, "Pintu mobil dikunci otomatis karena Anda menjauh."),
    CAR_AUTO_UNLOCK(false, "Pintu mobil dibuka otomatis karena Anda mendekat.");

    fun title(vehicleName: String): String = when (this) {
        ENGINE_STARTED -> "$vehicleName dihidupkan"
        TURNED_OFF -> "$vehicleName dikunci"
        ENGINE_LEFT -> "$vehicleName masih menyala"
        CAR_DOOR_OPEN -> "Pintu $vehicleName terbuka"
        CAR_AUTO_LOCK -> "$vehicleName terkunci"
        CAR_AUTO_UNLOCK -> "$vehicleName terbuka"
    }
}
