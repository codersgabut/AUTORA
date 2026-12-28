package id.sarama.autora.data

import androidx.compose.runtime.Immutable

enum class AccentTheme(
    val label: String,
    val previewColorHex: Long
) {
    DYNAMIC("Dinamis", 0xFF6750A4),
    AMBER("Oranye Sport", 0xFFFF6D00),
    RED("Merah Racing", 0xFFFF3B30),
    BLUE("Biru Elektrik", 0xFF2979FF),
    GREEN("Hijau Sport", 0xFF00E676),
    CYAN("Cyan Neon", 0xFF00E5FF);

    companion object {
        fun fromStored(value: String?): AccentTheme =
            entries.firstOrNull { it.name == value } ?: DYNAMIC
    }
}

@Immutable
data class ParkingSpot(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float,
    val savedAtMs: Long,
    val motorName: String,
    val note: String = ""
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
    val shortLabel: String,
    val description: String,
    val delayMs: Long
) {
    IMMEDIATE("Langsung", "Langsung mengunci saat keluar aplikasi", 0L),
    SECONDS_15("15 dtk", "Mengunci 15 detik setelah keluar aplikasi", 15_000L),
    SECONDS_30("30 dtk", "Mengunci 30 detik setelah keluar aplikasi", 30_000L),
    MINUTE_1("1 mnt", "Mengunci 1 menit setelah keluar aplikasi", 60_000L);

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

enum class NavMenuPosition(
    val label: String,
    val description: String
) {
    BOTTOM("Bawah", "Menu navigasi di bawah layar, nyaman untuk satu tangan"),
    TOP("Atas", "Menu ringkas di atas layar agar area kontrol bawah lebih lega"),
    SIDE_RAIL("Samping", "Rel navigasi di sisi kiri layar untuk akses cepat");

    companion object {
        fun fromStored(value: String?): NavMenuPosition =
            entries.firstOrNull { it.name == value } ?: BOTTOM
    }
}

enum class MenuLayoutStyle(
    val label: String,
    val badge: String,
    val description: String
) {
    CLASSIC(
        label = "Kokpit Utama",
        badge = "Standar",
        description = "Kokpit utama dengan tampilan kendaraan, tombol hidup/mati cincin LED, dan panel kendali lengkap"
    ),
    MODERN_COMPACT(
        label = "Kaca Melayang",
        badge = "Ringkas",
        description = "Tampilan minimalis melayang dengan bilah Kunci | Hidupkan | Buka dan kartu status cepat"
    ),
    SPORT_HUD(
        label = "Panel Informasi",
        badge = "Sport",
        description = "Panel informasi 3 kolom (Aki, Sinyal, Status), tampilan siku tegas, dan geser untuk menghidupkan mesin"
    ),
    MINIMAL_ZEN(
        label = "Satu Tangan",
        badge = "1 Jempol",
        description = "Tata letak ergonomis satu jempol: tampilan kendaraan bersih di atas, semua tombol utama di bawah"
    );

    val usesCompactFourTabs: Boolean
        get() = this != CLASSIC

    companion object {
        fun fromStored(value: String?): MenuLayoutStyle =
            entries.firstOrNull { it.name == value } ?: CLASSIC
    }
}

