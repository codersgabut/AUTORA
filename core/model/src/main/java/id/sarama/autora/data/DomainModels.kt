package id.sarama.autora.data

import androidx.compose.runtime.Immutable

/**
 * Pure vehicle domain classification for strict Motor vs Car module separation.
 */
enum class VehicleType {
    MOTOR,
    CAR
}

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

enum class AuxOutputMode(val code: Int, val label: String, val shortLabel: String) {
    OFF(0, "Nonaktif (OFF)", "Nonaktif"),
    PULSE_SHORT(1, "Pulsa 0,8 dtk", "Pulsa 0,8 dtk"),
    PULSE_MED(2, "Pulsa 1,5 dtk", "Pulsa 1,5 dtk"),
    TIMER_15S(3, "Timer 15 dtk", "Timer 15 dtk"),
    TIMER_30S(4, "Timer 30 dtk", "Timer 30 dtk"),
    TOGGLE(5, "Sakelar ON/OFF", "Sakelar ON/OFF");

    companion object {
        fun fromCode(code: Int): AuxOutputMode = entries.firstOrNull { it.code == code } ?: OFF
    }
}

enum class AuxAutoTrigger(val code: Int, val label: String, val shortLabel: String) {
    MANUAL(0, "Manual Saja", "Manual"),
    ON_LOCK(1, "Otomatis saat Kunci Pintu", "Auto Kunci"),
    ON_UNLOCK(2, "Otomatis saat Buka Pintu", "Auto Buka"),
    ON_ENGINE_OFF(3, "Otomatis saat Mesin Mati", "Auto Mati");

    companion object {
        fun fromCode(code: Int): AuxAutoTrigger = entries.firstOrNull { it.code == code } ?: MANUAL
    }
}

@Immutable
data class AuxChannelConfig(
    val label: String,
    val mode: AuxOutputMode,
    val trigger: AuxAutoTrigger,
    val blockWhenIgnitionOn: Boolean
) {
    val isEnabled: Boolean get() = mode != AuxOutputMode.OFF

    fun summarySubtitle(channelTag: String): String {
        if (!isEnabled) return "$channelTag • Nonaktif"
        return "$channelTag • ${mode.shortLabel} • ${trigger.shortLabel}"
    }

    fun toStored(): String {
        val safeLabel = label.trim().replace("|", " ").take(24)
        return "$safeLabel|${mode.code}|${trigger.code}|${if (blockWhenIgnitionOn) 1 else 0}"
    }

    companion object {
        fun defaultAux1() = AuxChannelConfig(
            label = "Tutup Kaca",
            mode = AuxOutputMode.PULSE_MED,
            trigger = AuxAutoTrigger.ON_LOCK,
            blockWhenIgnitionOn = true
        )

        fun defaultAux2() = AuxChannelConfig(
            label = "Buka Kaca",
            mode = AuxOutputMode.PULSE_MED,
            trigger = AuxAutoTrigger.MANUAL,
            blockWhenIgnitionOn = true
        )

        fun fromStored(raw: String?, fallback: AuxChannelConfig): AuxChannelConfig {
            if (raw.isNullOrBlank()) return fallback
            val parts = raw.split('|')
            if (parts.size < 4) return fallback
            val lbl = parts[0].trim().ifBlank { fallback.label }
            val m = AuxOutputMode.fromCode(parts[1].toIntOrNull() ?: fallback.mode.code)
            val t = AuxAutoTrigger.fromCode(parts[2].toIntOrNull() ?: fallback.trigger.code)
            val b = (parts[3].toIntOrNull() ?: 0) != 0
            return AuxChannelConfig(label = lbl, mode = m, trigger = t, blockWhenIgnitionOn = b)
        }
    }
}

enum class AuxPreset(
    val title: String,
    val config: AuxChannelConfig
) {
    OFF("Nonaktif", AuxChannelConfig("Nonaktif", AuxOutputMode.OFF, AuxAutoTrigger.MANUAL, false)),
    TRUNK("Buka Bagasi", AuxChannelConfig("Buka Bagasi", AuxOutputMode.PULSE_SHORT, AuxAutoTrigger.MANUAL, true)),
    WINDOW_UP("Tutup Kaca Otomatis", AuxChannelConfig("Tutup Kaca", AuxOutputMode.PULSE_MED, AuxAutoTrigger.ON_LOCK, false)),
    RETRACT_MIRROR("Lipat Spion Otomatis", AuxChannelConfig("Lipat Spion", AuxOutputMode.PULSE_MED, AuxAutoTrigger.ON_LOCK, false)),
    WELCOME_LIGHT("Lampu Sambut", AuxChannelConfig("Lampu Sambut", AuxOutputMode.TIMER_15S, AuxAutoTrigger.ON_UNLOCK, false)),
    FOLLOW_ME_HOME("Follow Me Home", AuxChannelConfig("Follow Me Home", AuxOutputMode.TIMER_30S, AuxAutoTrigger.ON_ENGINE_OFF, false)),
    DOME_LIGHT("Lampu Kabin", AuxChannelConfig("Lampu Kabin", AuxOutputMode.TIMER_15S, AuxAutoTrigger.ON_UNLOCK, false)),
    ACCESSORY_SWITCH("Lampu / Aksesori", AuxChannelConfig("Aksesori", AuxOutputMode.TOGGLE, AuxAutoTrigger.MANUAL, false))
}
