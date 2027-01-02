package id.sarama.autora.data

import androidx.compose.runtime.Immutable

@Immutable
data class ParkingSpot(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float,
    val savedAtMs: Long,
    val motorName: String,
    val note: String = "",
    val photoPath: String = ""
)

enum class AppLockMethod(
    val label: String,
    val shortLabel: String
) {
    PIN("PIN 4 Digit", "PIN"),
    PATTERN("Pola (3×3)", "Pola");

    companion object {
        fun fromStored(value: String?): AppLockMethod =
            entries.firstOrNull { it.name == value } ?: PIN
    }
}

enum class AutoLockDelay(
    val label: String,
    val description: String,
    val delayMs: Long
) {
    IMMEDIATE("Langsung", "Langsung mengunci saat keluar aplikasi", 0L),
    SECONDS_15("15 detik", "Mengunci 15 detik setelah keluar aplikasi", 15_000L),
    SECONDS_30("30 detik", "Mengunci 30 detik setelah keluar aplikasi", 30_000L),
    MINUTE_1("1 menit", "Mengunci 1 menit setelah keluar aplikasi", 60_000L);

    companion object {
        fun fromStored(value: String?): AutoLockDelay =
            entries.firstOrNull { it.name == value } ?: SECONDS_30
    }
}

enum class AppThemeMode(
    val label: String,
    val description: String
) {
    SYSTEM("Sistem", "Ikuti tema perangkat secara otomatis"),
    LIGHT("Terang", "Tampilan terang bersih untuk siang hari"),
    DARK("Gelap", "Tampilan gelap nyaman dan hemat daya");

    fun resolveIsDark(systemInDark: Boolean): Boolean = when (this) {
        SYSTEM -> systemInDark
        LIGHT -> false
        DARK -> true
    }

    companion object {
        fun fromStored(value: String?): AppThemeMode =
            entries.firstOrNull { it.name == value } ?: SYSTEM
    }
}
