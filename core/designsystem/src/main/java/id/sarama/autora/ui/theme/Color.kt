package id.sarama.autora.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

// ============================================================================
// 1. CENTRALIZED SEMANTIC STATUS & HERO OVERLAY TOKENS (WCAG AA+ LIGHT & DARK)
// ============================================================================
val EmeraldContainer = Color(0xFF062C20)
val CrimsonContainer = Color(0xFF380C17)

val StatusOnline = Color(0xFF10B981)
val StatusOnlineBright = Color(0xFF34D399)
val StatusOnlineLight = Color(0xFF047857)
val StatusInfo = Color(0xFF38BDF8)
val StatusInfoLight = Color(0xFF0369A1)
val StatusWarning = Color(0xFFF59E0B)
val StatusWarningLight = Color(0xFFB45309)
val StatusWarningBright = Color(0xFFFDE68A)
val StatusWarningContainerDark = Color(0xFF2D1B04)
val StatusWarningContainerLight = Color(0xFFFEF3C7)
val StatusWarningOnLight = Color(0xFF78350F)
val StatusDanger = Color(0xFFF43F5E)
val StatusDangerSoft = Color(0xFFFDA4AF)
val StatusDangerLight = Color(0xFFDC2626)

// ============================================================================
// 2. MULTI-VEHICLE 6-THEME ADAPTIVE PALETTE ENUMS (6 MOTOR + 6 CAR)
// ============================================================================
enum class MotorCockpitTheme(
    val title: String,
    val subtitle: String,
    val previewHex: Long,
    val secondaryHex: Long,
    val defaultDensity: CockpitDensity
) {
    MOTOSPORT_CYAN(
        title = "Cyber Halo",
        subtitle = "Busur ganda Mode Aman/Normal, sayap Cari/Panaskan, dial neon 1-tombol + switch Auto-Start",
        previewHex = 0xFF00E5FF,
        secondaryHex = 0xFFFF9800,
        defaultDensity = CockpitDensity.STANDARD
    ),
    BIKORA_RACING_AMBER(
        title = "Turbine Wing",
        subtitle = "Konsol sayap metalik 3-pod + jembatan carbon, panel shield 2×2 & tombol Sensor Getar merah",
        previewHex = 0xFFFF9800,
        secondaryHex = 0xFF00E5FF,
        defaultDensity = CockpitDensity.STANDARD
    ),
    NMAX_TOURING_SLATE(
        title = "Quadrant Gauge",
        subtitle = "4 kuadran berlekuk mengelilingi dial tick-mark amber/cyan + grid utilitas 2×2",
        previewHex = 0xFF00E5FF,
        secondaryHex = 0xFFFF9800,
        defaultDensity = CockpitDensity.STANDARD
    ),
    STEALTH_NIGHT_OPS(
        title = "Carbon Console",
        subtitle = "Dek carbon-fiber ber-LED bar, sayap diagonal, dial metalik + kartu Mode Sistem",
        previewHex = 0xFF00D8FF,
        secondaryHex = 0xFF10E88A,
        defaultDensity = CockpitDensity.ESSENTIAL
    ),
    GLOVE_TACTILE_HIGH_VIS(
        title = "Tactical Crown",
        subtitle = "Mahkota 6 tombol neon biru/cyan dengan busur pengapit dial + kartu perisai besar",
        previewHex = 0xFF2979FF,
        secondaryHex = 0xFFFF9800,
        defaultDensity = CockpitDensity.STANDARD
    ),
    RETRO_STREET_VOLT(
        title = "Stealth Hex",
        subtitle = "Konsol heksagonal titanium dengan dial reaktor oktagonal + panel taktis simetris",
        previewHex = 0xFFFACC15,
        secondaryHex = 0xFF00E5FF,
        defaultDensity = CockpitDensity.FULL_TACTICAL
    );

    companion object {
        fun fromStored(value: String?): MotorCockpitTheme =
            entries.firstOrNull { it.name == value } ?: MOTOSPORT_CYAN
    }
}

enum class CarCockpitTheme(
    val title: String,
    val subtitle: String,
    val previewHex: Long,
    val secondaryHex: Long,
    val defaultDensity: CockpitDensity
) {
    EXECUTIVE_CHAMPAGNE(
        title = "Executive Champagne",
        subtitle = "Kabin obsidian/ivory dengan aksen champagne gold berkelas",
        previewHex = 0xFFE6C280,
        secondaryHex = 0xFFC59B5F,
        defaultDensity = CockpitDensity.STANDARD
    ),
    NORDIC_CABIN_MIST(
        title = "Nordic Cabin Mist",
        subtitle = "Nordic slate & frost yang tenang, bersih & minim lelah mata",
        previewHex = 0xFF93C5FD,
        secondaryHex = 0xFF64748B,
        defaultDensity = CockpitDensity.ESSENTIAL
    ),
    GT_GRAND_TOURER(
        title = "GT Grand Tourer",
        subtitle = "Nuansa grand tourer emerald & crimson halus dengan tipografi tegas",
        previewHex = 0xFF34D399,
        secondaryHex = 0xFFF43F5E,
        defaultDensity = CockpitDensity.FULL_TACTICAL
    ),
    MIDNIGHT_LOUNGE(
        title = "Midnight Lounge",
        subtitle = "Kabin malam warm charcoal & amber lembut tanpa menyilaukan",
        previewHex = 0xFFF59E0B,
        secondaryHex = 0xFFD97706,
        defaultDensity = CockpitDensity.ESSENTIAL
    ),
    DAYLIGHT_CRYSTAL(
        title = "Daylight Crystal",
        subtitle = "Alabaster jernih & deep navy optimal untuk kabin terang siang hari",
        previewHex = 0xFF1E3A8A,
        secondaryHex = 0xFF3B82F6,
        defaultDensity = CockpitDensity.STANDARD
    ),
    URBAN_EV_MINIMAL(
        title = "Urban EV Minimal",
        subtitle = "Minimalis modern aksen ice teal dengan permukaan bersih",
        previewHex = 0xFF2DD4BF,
        secondaryHex = 0xFF06B6D4,
        defaultDensity = CockpitDensity.ESSENTIAL
    );

    companion object {
        fun fromStored(value: String?): CarCockpitTheme =
            entries.firstOrNull { it.name == value } ?: EXECUTIVE_CHAMPAGNE
    }
}

enum class CockpitDensity(
    val label: String,
    val description: String
) {
    ESSENTIAL("Ringkas (Essential)", "Hanya tombol inti terpenting agar layar bersih & cepat"),
    STANDARD("Standar Kokpit", "Tombol utama + utilitas harian kendaraan"),
    FULL_TACTICAL("Lengkap / Taktis", "Seluruh kontrol aktif dengan target sentuh lega");
}

@Immutable
data class CockpitPalettePair(
    val dark: ColorScheme,
    val light: ColorScheme,
    val accentGlowDark: Color,
    val accentGlowLight: Color
)

// ============================================================================
// 3. 6 MOTOR COLOR SCHEMES (LIGHT & DARK)
// ============================================================================
fun motorPaletteFor(theme: MotorCockpitTheme): CockpitPalettePair = when (theme) {
    MotorCockpitTheme.MOTOSPORT_CYAN -> CockpitPalettePair(
        dark = darkColorScheme(
            primary = Color(0xFF00D2FF), onPrimary = Color(0xFF00363D),
            primaryContainer = Color(0xFF004F58), onPrimaryContainer = Color(0xFFB4F7FF),
            secondary = Color(0xFF38BDF8), onSecondary = Color(0xFF003349),
            secondaryContainer = Color(0xFF084B63), onSecondaryContainer = Color(0xFFE0F7FF),
            tertiary = Color(0xFF34D399), onTertiary = Color(0xFF003824),
            tertiaryContainer = Color(0xFF064E3B), onTertiaryContainer = Color(0xFFA7F3D0),
            error = Color(0xFFE74C3C), onError = Color(0xFF5C0011),
            errorContainer = Color(0xFF7F1D1D), onErrorContainer = Color(0xFFFFDAD6),
            background = Color(0xFF07121B), onBackground = Color(0xFFE5EFF5),
            surface = Color(0xFF07121B), onSurface = Color(0xFFE5EFF5),
            surfaceVariant = Color(0xFF162535), onSurfaceVariant = Color(0xFFA9C0D2),
            surfaceContainerLowest = Color(0xFF040B11),
            surfaceContainerLow = Color(0xFF091622),
            surfaceContainer = Color(0xFF0C1B28),
            surfaceContainerHigh = Color(0xFF122434),
            surfaceContainerHighest = Color(0xFF1A3044),
            outline = Color(0xFF3E5972), outlineVariant = Color(0xFF1F3346)
        ),
        light = lightColorScheme(
            primary = Color(0xFF006B7D), onPrimary = Color.White,
            primaryContainer = Color(0xFFB4F7FF), onPrimaryContainer = Color(0xFF002026),
            secondary = Color(0xFF0369A1), onSecondary = Color.White,
            secondaryContainer = Color(0xFFE0F2FE), onSecondaryContainer = Color(0xFF082F49),
            tertiary = Color(0xFF047857), onTertiary = Color.White,
            tertiaryContainer = Color(0xFFD1FAE5), onTertiaryContainer = Color(0xFF022C22),
            error = Color(0xFFDC2626), onError = Color.White,
            errorContainer = Color(0xFFFEE2E2), onErrorContainer = Color(0xFF450A0A),
            background = Color(0xFFF2F7FA), onBackground = Color(0xFF0A141E),
            surface = Color(0xFFF2F7FA), onSurface = Color(0xFF0A141E),
            surfaceVariant = Color(0xFFDDE7EE), onSurfaceVariant = Color(0xFF334E68),
            surfaceContainerLowest = Color(0xFFFFFFFF),
            surfaceContainerLow = Color(0xFFF7FAFC),
            surfaceContainer = Color(0xFFEDF3F8),
            surfaceContainerHigh = Color(0xFFE3ECF3),
            surfaceContainerHighest = Color(0xFFD7E4EE),
            outline = Color(0xFF647D92), outlineVariant = Color(0xFFC2D2DF)
        ),
        accentGlowDark = Color(0xFF00D2FF),
        accentGlowLight = Color(0xFF006B7D)
    )

    MotorCockpitTheme.BIKORA_RACING_AMBER -> CockpitPalettePair(
        dark = darkColorScheme(
            primary = Color(0xFFFF9800), onPrimary = Color(0xFF3D1E00),
            primaryContainer = Color(0xFF4D2B00), onPrimaryContainer = Color(0xFFFFE0B2),
            secondary = Color(0xFF00E5FF), onSecondary = Color(0xFF00363D),
            secondaryContainer = Color(0xFF004F58), onSecondaryContainer = Color(0xFFB4F7FF),
            tertiary = Color(0xFF10E88A), onTertiary = Color(0xFF003824),
            tertiaryContainer = Color(0xFF064E3B), onTertiaryContainer = Color(0xFFA7F3D0),
            error = Color(0xFFE74C3C), onError = Color(0xFF5A0008),
            errorContainer = Color(0xFF7F1D1D), onErrorContainer = Color(0xFFFFDAD6),
            background = Color(0xFF080F17), onBackground = Color(0xFFE8F0F7),
            surface = Color(0xFF080F17), onSurface = Color(0xFFE8F0F7),
            surfaceVariant = Color(0xFF162332), onSurfaceVariant = Color(0xFFA8BACB),
            surfaceContainerLowest = Color(0xFF050A10),
            surfaceContainerLow = Color(0xFF0B131D),
            surfaceContainer = Color(0xFF0E1824),
            surfaceContainerHigh = Color(0xFF162332),
            surfaceContainerHighest = Color(0xFF1E2F42),
            outline = Color(0xFF4C6278), outlineVariant = Color(0xFF213142)
        ),
        light = lightColorScheme(
            primary = Color(0xFFB45309), onPrimary = Color.White,
            primaryContainer = Color(0xFFFFEDD5), onPrimaryContainer = Color(0xFF431407),
            secondary = Color(0xFF0369A1), onSecondary = Color.White,
            secondaryContainer = Color(0xFFE0F2FE), onSecondaryContainer = Color(0xFF082F49),
            tertiary = Color(0xFF047857), onTertiary = Color.White,
            tertiaryContainer = Color(0xFFD1FAE5), onTertiaryContainer = Color(0xFF022C22),
            error = Color(0xFFDC2626), onError = Color.White,
            errorContainer = Color(0xFFFEE2E2), onErrorContainer = Color(0xFF450A0A),
            background = Color(0xFFF2F5F8), onBackground = Color(0xFF0D1722),
            surface = Color(0xFFF2F5F8), onSurface = Color(0xFF0D1722),
            surfaceVariant = Color(0xFFE0E7EE), onSurfaceVariant = Color(0xFF3E4F61),
            surfaceContainerLowest = Color(0xFFFFFFFF),
            surfaceContainerLow = Color(0xFFF6F8FB),
            surfaceContainer = Color(0xFFECEFF4),
            surfaceContainerHigh = Color(0xFFE2E7EE),
            surfaceContainerHighest = Color(0xFFD6DEE7),
            outline = Color(0xFF6B7F93), outlineVariant = Color(0xFFC5D0DC)
        ),
        accentGlowDark = Color(0xFFFF9800),
        accentGlowLight = Color(0xFFB45309)
    )

    MotorCockpitTheme.NMAX_TOURING_SLATE -> CockpitPalettePair(
        dark = darkColorScheme(
            primary = Color(0xFF00E5FF), onPrimary = Color(0xFF00363D),
            primaryContainer = Color(0xFF004F58), onPrimaryContainer = Color(0xFFB4F7FF),
            secondary = Color(0xFFFF9800), onSecondary = Color(0xFF3D1E00),
            secondaryContainer = Color(0xFF4D2B00), onSecondaryContainer = Color(0xFFFFE0B2),
            tertiary = Color(0xFF10E88A), onTertiary = Color(0xFF003824),
            tertiaryContainer = Color(0xFF064E3B), onTertiaryContainer = Color(0xFFA7F3D0),
            error = Color(0xFFF43F5E), onError = Color(0xFF5A0909),
            errorContainer = Color(0xFF7F1D1D), onErrorContainer = Color(0xFFFEE2E2),
            background = Color(0xFF07141F), onBackground = Color(0xFFE6F0F8),
            surface = Color(0xFF07141F), onSurface = Color(0xFFE6F0F8),
            surfaceVariant = Color(0xFF132A3E), onSurfaceVariant = Color(0xFF9EB9CE),
            surfaceContainerLowest = Color(0xFF040D14),
            surfaceContainerLow = Color(0xFF091926),
            surfaceContainer = Color(0xFF0C1E2E),
            surfaceContainerHigh = Color(0xFF132A3E),
            surfaceContainerHighest = Color(0xFF1A354E),
            outline = Color(0xFF3B607D), outlineVariant = Color(0xFF1D384F)
        ),
        light = lightColorScheme(
            primary = Color(0xFF0284C7), onPrimary = Color.White,
            primaryContainer = Color(0xFFE0F2FE), onPrimaryContainer = Color(0xFF082F49),
            secondary = Color(0xFFB45309), onSecondary = Color.White,
            secondaryContainer = Color(0xFFFFEDD5), onSecondaryContainer = Color(0xFF431407),
            tertiary = Color(0xFF047857), onTertiary = Color.White,
            tertiaryContainer = Color(0xFFD1FAE5), onTertiaryContainer = Color(0xFF022C22),
            error = Color(0xFFDC2626), onError = Color.White,
            errorContainer = Color(0xFFFEE2E2), onErrorContainer = Color(0xFF450A0A),
            background = Color(0xFFF1F6FA), onBackground = Color(0xFF0B1622),
            surface = Color(0xFFF1F6FA), onSurface = Color(0xFF0B1622),
            surfaceVariant = Color(0xFFDDE7F0), onSurfaceVariant = Color(0xFF354B60),
            surfaceContainerLowest = Color(0xFFFFFFFF),
            surfaceContainerLow = Color(0xFFF6F9FC),
            surfaceContainer = Color(0xFFECF2F8),
            surfaceContainerHigh = Color(0xFFE2EBF3),
            surfaceContainerHighest = Color(0xFFD5E1EC),
            outline = Color(0xFF647D94), outlineVariant = Color(0xFFC2D1DF)
        ),
        accentGlowDark = Color(0xFF00E5FF),
        accentGlowLight = Color(0xFF0284C7)
    )

    MotorCockpitTheme.STEALTH_NIGHT_OPS -> CockpitPalettePair(
        dark = darkColorScheme(
            primary = Color(0xFF00D8FF), onPrimary = Color(0xFF00363D),
            primaryContainer = Color(0xFF004F58), onPrimaryContainer = Color(0xFFB4F7FF),
            secondary = Color(0xFF10E88A), onSecondary = Color(0xFF003824),
            secondaryContainer = Color(0xFF064E3B), onSecondaryContainer = Color(0xFFA7F3D0),
            tertiary = Color(0xFFFF9500), onTertiary = Color(0xFF3D1E00),
            tertiaryContainer = Color(0xFF4D2B00), onTertiaryContainer = Color(0xFFFFE0B2),
            error = Color(0xFFF43F5E), onError = Color(0xFF4C0519),
            errorContainer = Color(0xFF7F1D1D), onErrorContainer = Color(0xFFFFE4E6),
            background = Color(0xFF0A1118), onBackground = Color(0xFFE6EEF5),
            surface = Color(0xFF0A1118), onSurface = Color(0xFFE6EEF5),
            surfaceVariant = Color(0xFF182532), onSurfaceVariant = Color(0xFFA5B6C6),
            surfaceContainerLowest = Color(0xFF060B10),
            surfaceContainerLow = Color(0xFF0D161F),
            surfaceContainer = Color(0xFF111B24),
            surfaceContainerHigh = Color(0xFF182532),
            surfaceContainerHighest = Color(0xFF21303F),
            outline = Color(0xFF44586B), outlineVariant = Color(0xFF22303D)
        ),
        light = lightColorScheme(
            primary = Color(0xFF0369A1), onPrimary = Color.White,
            primaryContainer = Color(0xFFE0F2FE), onPrimaryContainer = Color(0xFF082F49),
            secondary = Color(0xFF047857), onSecondary = Color.White,
            secondaryContainer = Color(0xFFD1FAE5), onSecondaryContainer = Color(0xFF022C22),
            tertiary = Color(0xFFB45309), onTertiary = Color.White,
            tertiaryContainer = Color(0xFFFFEDD5), onTertiaryContainer = Color(0xFF431407),
            error = Color(0xFFBE123C), onError = Color.White,
            errorContainer = Color(0xFFFFE4E6), onErrorContainer = Color(0xFF4C0519),
            background = Color(0xFFF3F6F9), onBackground = Color(0xFF0E1721),
            surface = Color(0xFFF3F6F9), onSurface = Color(0xFF0E1721),
            surfaceVariant = Color(0xFFE1E8EE), onSurfaceVariant = Color(0xFF3E4E5E),
            surfaceContainerLowest = Color(0xFFFFFFFF),
            surfaceContainerLow = Color(0xFFF7F9FB),
            surfaceContainer = Color(0xFFEEF2F6),
            surfaceContainerHigh = Color(0xFFE4EAEF),
            surfaceContainerHighest = Color(0xFFD9E1E8),
            outline = Color(0xFF697B8C), outlineVariant = Color(0xFFC7D2DC)
        ),
        accentGlowDark = Color(0xFF00D8FF),
        accentGlowLight = Color(0xFF0369A1)
    )

    MotorCockpitTheme.GLOVE_TACTILE_HIGH_VIS -> CockpitPalettePair(
        dark = darkColorScheme(
            primary = Color(0xFF00E5FF), onPrimary = Color(0xFF00363D),
            primaryContainer = Color(0xFF004F58), onPrimaryContainer = Color(0xFFB4F7FF),
            secondary = Color(0xFFFF7043), onSecondary = Color(0xFF3D1200),
            secondaryContainer = Color(0xFF5C2400), onSecondaryContainer = Color(0xFFFED7AA),
            tertiary = Color(0xFF10E88A), onTertiary = Color(0xFF003824),
            tertiaryContainer = Color(0xFF064E3B), onTertiaryContainer = Color(0xFFA7F3D0),
            error = Color(0xFFFF4D5A), onError = Color(0xFF2B000A),
            errorContainer = Color(0xFF7A001C), onErrorContainer = Color(0xFFFFD6DE),
            background = Color(0xFF07111C), onBackground = Color(0xFFE8F1F8),
            surface = Color(0xFF07111C), onSurface = Color(0xFFE8F1F8),
            surfaceVariant = Color(0xFF142536), onSurfaceVariant = Color(0xFF9EB5CA),
            surfaceContainerLowest = Color(0xFF040B13),
            surfaceContainerLow = Color(0xFF091522),
            surfaceContainer = Color(0xFF0C1926),
            surfaceContainerHigh = Color(0xFF142536),
            surfaceContainerHighest = Color(0xFF1D3145),
            outline = Color(0xFF3B5A75), outlineVariant = Color(0xFF1E3245)
        ),
        light = lightColorScheme(
            primary = Color(0xFF0284C7), onPrimary = Color.White,
            primaryContainer = Color(0xFFE0F2FE), onPrimaryContainer = Color(0xFF082F49),
            secondary = Color(0xFFC2410C), onSecondary = Color.White,
            secondaryContainer = Color(0xFFFED7AA), onSecondaryContainer = Color(0xFF2B0D00),
            tertiary = Color(0xFF047857), onTertiary = Color.White,
            tertiaryContainer = Color(0xFFD1FAE5), onTertiaryContainer = Color(0xFF022C22),
            error = Color(0xFFB91C1C), onError = Color.White,
            errorContainer = Color(0xFFFECACA), onErrorContainer = Color(0xFF450A0A),
            background = Color(0xFFF1F6FB), onBackground = Color(0xFF0C1622),
            surface = Color(0xFFF1F6FB), onSurface = Color(0xFF0C1622),
            surfaceVariant = Color(0xFFDDE7F2), onSurfaceVariant = Color(0xFF354B63),
            surfaceContainerLowest = Color(0xFFFFFFFF),
            surfaceContainerLow = Color(0xFFF6F9FD),
            surfaceContainer = Color(0xFFECF2F8),
            surfaceContainerHigh = Color(0xFFE2EBF4),
            surfaceContainerHighest = Color(0xFFD5E1ED),
            outline = Color(0xFF647E96), outlineVariant = Color(0xFFC2D1E0)
        ),
        accentGlowDark = Color(0xFF00E5FF),
        accentGlowLight = Color(0xFF0284C7)
    )

    MotorCockpitTheme.RETRO_STREET_VOLT -> CockpitPalettePair(
        dark = darkColorScheme(
            primary = Color(0xFF00E5FF), onPrimary = Color(0xFF00363D),
            primaryContainer = Color(0xFF004F58), onPrimaryContainer = Color(0xFFB4F7FF),
            secondary = Color(0xFF2979FF), onSecondary = Color(0xFF001C52),
            secondaryContainer = Color(0xFF0D2E6B), onSecondaryContainer = Color(0xFFDBEAFE),
            tertiary = Color(0xFF10E88A), onTertiary = Color(0xFF003824),
            tertiaryContainer = Color(0xFF064E3B), onTertiaryContainer = Color(0xFFA7F3D0),
            error = Color(0xFFFF4D5A), onError = Color(0xFF4F0000),
            errorContainer = Color(0xFF7F1D1D), onErrorContainer = Color(0xFFFFDAD6),
            background = Color(0xFF07111C), onBackground = Color(0xFFE8F1F8),
            surface = Color(0xFF07111C), onSurface = Color(0xFFE8F1F8),
            surfaceVariant = Color(0xFF15273B), onSurfaceVariant = Color(0xFF9EB5CC),
            surfaceContainerLowest = Color(0xFF040B13),
            surfaceContainerLow = Color(0xFF0A1624),
            surfaceContainer = Color(0xFF0D1B2A),
            surfaceContainerHigh = Color(0xFF15273B),
            surfaceContainerHighest = Color(0xFF1E334B),
            outline = Color(0xFF3E5E7E), outlineVariant = Color(0xFF1E3348)
        ),
        light = lightColorScheme(
            primary = Color(0xFF0284C7), onPrimary = Color.White,
            primaryContainer = Color(0xFFE0F2FE), onPrimaryContainer = Color(0xFF082F49),
            secondary = Color(0xFF1D4ED8), onSecondary = Color.White,
            secondaryContainer = Color(0xFFDBEAFE), onSecondaryContainer = Color(0xFF1E3A8A),
            tertiary = Color(0xFF047857), onTertiary = Color.White,
            tertiaryContainer = Color(0xFFD1FAE5), onTertiaryContainer = Color(0xFF022C22),
            error = Color(0xFFDC2626), onError = Color.White,
            errorContainer = Color(0xFFFEE2E2), onErrorContainer = Color(0xFF450A0A),
            background = Color(0xFFF2F6FB), onBackground = Color(0xFF0C1622),
            surface = Color(0xFFF2F6FB), onSurface = Color(0xFF0C1622),
            surfaceVariant = Color(0xFFDDE7F2), onSurfaceVariant = Color(0xFF364C64),
            surfaceContainerLowest = Color(0xFFFFFFFF),
            surfaceContainerLow = Color(0xFFF6F9FD),
            surfaceContainer = Color(0xFFEDF2F8),
            surfaceContainerHigh = Color(0xFFE2EBF4),
            surfaceContainerHighest = Color(0xFFD6E1EE),
            outline = Color(0xFF667E98), outlineVariant = Color(0xFFC4D2E1)
        ),
        accentGlowDark = Color(0xFF00E5FF),
        accentGlowLight = Color(0xFF0284C7)
    )
}

// ============================================================================
// 4. 6 CAR COLOR SCHEMES (LIGHT & DARK)
// ============================================================================
fun carPaletteFor(theme: CarCockpitTheme): CockpitPalettePair = when (theme) {
    CarCockpitTheme.EXECUTIVE_CHAMPAGNE -> CockpitPalettePair(
        dark = darkColorScheme(
            primary = Color(0xFFE6C280), onPrimary = Color(0xFF332408),
            primaryContainer = Color(0xFF4D3812), onPrimaryContainer = Color(0xFFFFECC9),
            secondary = Color(0xFFD6B985), onSecondary = Color(0xFF2D2517),
            secondaryContainer = Color(0xFF3D321F), onSecondaryContainer = Color(0xFFF6E6C6),
            tertiary = Color(0xFF10E88A), onTertiary = Color(0xFF022C22),
            tertiaryContainer = Color(0xFF064E3B), onTertiaryContainer = Color(0xFFD1FAE5),
            error = Color(0xFFE74C3C), onError = Color(0xFF450A0A),
            errorContainer = Color(0xFF7F1D1D), onErrorContainer = Color(0xFFFEE2E2),
            background = Color(0xFF07121B), onBackground = Color(0xFFF1F5F9),
            surface = Color(0xFF07121B), onSurface = Color(0xFFF1F5F9),
            surfaceVariant = Color(0xFF162535), onSurfaceVariant = Color(0xFFA9C0D2),
            surfaceContainerLowest = Color(0xFF040B11),
            surfaceContainerLow = Color(0xFF091622),
            surfaceContainer = Color(0xFF0C1B28),
            surfaceContainerHigh = Color(0xFF122434),
            surfaceContainerHighest = Color(0xFF1A3044),
            outline = Color(0xFF6B5D47), outlineVariant = Color(0xFF1F3346)
        ),
        light = lightColorScheme(
            primary = Color(0xFF8C6A2B), onPrimary = Color.White,
            primaryContainer = Color(0xFFF9EBD2), onPrimaryContainer = Color(0xFF2E2006),
            secondary = Color(0xFF6E6251), onSecondary = Color.White,
            secondaryContainer = Color(0xFFECE5D8), onSecondaryContainer = Color(0xFF251F16),
            tertiary = Color(0xFF047857), onTertiary = Color.White,
            tertiaryContainer = Color(0xFFD1FAE5), onTertiaryContainer = Color(0xFF022C22),
            error = Color(0xFFBE123C), onError = Color.White,
            errorContainer = Color(0xFFFFE4E6), onErrorContainer = Color(0xFF4C0519),
            background = Color(0xFFFAF8F4), onBackground = Color(0xFF1C1914),
            surface = Color(0xFFFAF8F4), onSurface = Color(0xFF1C1914),
            surfaceVariant = Color(0xFFEBE5DA), onSurfaceVariant = Color(0xFF524A3E),
            surfaceContainerLowest = Color(0xFFFFFFFF),
            surfaceContainerLow = Color(0xFFF6F3EC),
            surfaceContainer = Color(0xFFF0ECE3),
            surfaceContainerHigh = Color(0xFFE8E2D7),
            surfaceContainerHighest = Color(0xFFDFD8CA),
            outline = Color(0xFF857A68), outlineVariant = Color(0xFFD5CCB9)
        ),
        accentGlowDark = Color(0xFFE6C280),
        accentGlowLight = Color(0xFF8C6A2B)
    )

    CarCockpitTheme.NORDIC_CABIN_MIST -> CockpitPalettePair(
        dark = darkColorScheme(
            primary = Color(0xFF93C5FD), onPrimary = Color(0xFF0A2647),
            primaryContainer = Color(0xFF1E3A5F), onPrimaryContainer = Color(0xFFE0F2FE),
            secondary = Color(0xFFCBD5E1), onSecondary = Color(0xFF1E293B),
            secondaryContainer = Color(0xFF334155), onSecondaryContainer = Color(0xFFF1F5F9),
            tertiary = Color(0xFF5EEAD4), onTertiary = Color(0xFF042F2E),
            tertiaryContainer = Color(0xFF115E59), onTertiaryContainer = Color(0xFFCCFBF1),
            error = Color(0xFFFDA4AF), onError = Color(0xFF4C0519),
            errorContainer = Color(0xFF881337), onErrorContainer = Color(0xFFFFE4E6),
            background = Color(0xFF0F141B), onBackground = Color(0xFFEAF0F6),
            surface = Color(0xFF0F141B), onSurface = Color(0xFFEAF0F6),
            surfaceVariant = Color(0xFF222D3A), onSurfaceVariant = Color(0xFFBAC6D4),
            surfaceContainerLowest = Color(0xFF0A0E13),
            surfaceContainerLow = Color(0xFF151C25),
            surfaceContainer = Color(0xFF1B232E),
            surfaceContainerHigh = Color(0xFF232D3B),
            surfaceContainerHighest = Color(0xFF2D394A),
            outline = Color(0xFF64748B), outlineVariant = Color(0xFF2B3748)
        ),
        light = lightColorScheme(
            primary = Color(0xFF2563EB), onPrimary = Color.White,
            primaryContainer = Color(0xFFDBEAFE), onPrimaryContainer = Color(0xFF1E3A8A),
            secondary = Color(0xFF475569), onSecondary = Color.White,
            secondaryContainer = Color(0xFFE2E8F0), onSecondaryContainer = Color(0xFF0F172A),
            tertiary = Color(0xFF0D9488), onTertiary = Color.White,
            tertiaryContainer = Color(0xFFCCFBF1), onTertiaryContainer = Color(0xFF042F2E),
            error = Color(0xFFDC2626), onError = Color.White,
            errorContainer = Color(0xFFFEE2E2), onErrorContainer = Color(0xFF450A0A),
            background = Color(0xFFF4F7FB), onBackground = Color(0xFF0F172A),
            surface = Color(0xFFF4F7FB), onSurface = Color(0xFF0F172A),
            surfaceVariant = Color(0xFFE1E8F2), onSurfaceVariant = Color(0xFF415167),
            surfaceContainerLowest = Color(0xFFFFFFFF),
            surfaceContainerLow = Color(0xFFF8FAFD),
            surfaceContainer = Color(0xFFEEF3F9),
            surfaceContainerHigh = Color(0xFFE5ECF4),
            surfaceContainerHighest = Color(0xFFD9E3EE),
            outline = Color(0xFF6B7C93), outlineVariant = Color(0xFFCBD5E1)
        ),
        accentGlowDark = Color(0xFF93C5FD),
        accentGlowLight = Color(0xFF2563EB)
    )

    CarCockpitTheme.GT_GRAND_TOURER -> CockpitPalettePair(
        dark = darkColorScheme(
            primary = Color(0xFF34D399), onPrimary = Color(0xFF003322),
            primaryContainer = Color(0xFF065F46), onPrimaryContainer = Color(0xFFA7F3D0),
            secondary = Color(0xFFF43F5E), onSecondary = Color(0xFF4C0519),
            secondaryContainer = Color(0xFF881337), onSecondaryContainer = Color(0xFFFFE4E6),
            tertiary = Color(0xFFFBBF24), onTertiary = Color(0xFF3B2400),
            tertiaryContainer = Color(0xFF5C3A00), onTertiaryContainer = Color(0xFFFEF3C7),
            error = Color(0xFFFB7185), onError = Color(0xFF4C0519),
            errorContainer = Color(0xFF881337), onErrorContainer = Color(0xFFFFE4E6),
            background = Color(0xFF0B1210), onBackground = Color(0xFFE6F0EC),
            surface = Color(0xFF0B1210), onSurface = Color(0xFFE6F0EC),
            surfaceVariant = Color(0xFF1C2B25), onSurfaceVariant = Color(0xFFB3C9C0),
            surfaceContainerLowest = Color(0xFF060B09),
            surfaceContainerLow = Color(0xFF101A17),
            surfaceContainer = Color(0xFF15221E),
            surfaceContainerHigh = Color(0xFF1D2E28),
            surfaceContainerHighest = Color(0xFF273B34),
            outline = Color(0xFF4E6B60), outlineVariant = Color(0xFF243830)
        ),
        light = lightColorScheme(
            primary = Color(0xFF047857), onPrimary = Color.White,
            primaryContainer = Color(0xFFD1FAE5), onPrimaryContainer = Color(0xFF022C22),
            secondary = Color(0xFFBE123C), onSecondary = Color.White,
            secondaryContainer = Color(0xFFFFE4E6), onSecondaryContainer = Color(0xFF4C0519),
            tertiary = Color(0xFFB45309), onTertiary = Color.White,
            tertiaryContainer = Color(0xFFFEF3C7), onTertiaryContainer = Color(0xFF451A03),
            error = Color(0xFFDC2626), onError = Color.White,
            errorContainer = Color(0xFFFEE2E2), onErrorContainer = Color(0xFF450A0A),
            background = Color(0xFFF3F8F6), onBackground = Color(0xFF0B1914),
            surface = Color(0xFFF3F8F6), onSurface = Color(0xFF0B1914),
            surfaceVariant = Color(0xFFDCEAE4), onSurfaceVariant = Color(0xFF355046),
            surfaceContainerLowest = Color(0xFFFFFFFF),
            surfaceContainerLow = Color(0xFFF7FBF9),
            surfaceContainer = Color(0xFFECF4F1),
            surfaceContainerHigh = Color(0xFFE2EDE8),
            surfaceContainerHighest = Color(0xFFD6E5DF),
            outline = Color(0xFF5A786D), outlineVariant = Color(0xFFC0D4CC)
        ),
        accentGlowDark = Color(0xFF34D399),
        accentGlowLight = Color(0xFF047857)
    )

    CarCockpitTheme.MIDNIGHT_LOUNGE -> CockpitPalettePair(
        dark = darkColorScheme(
            primary = Color(0xFFF59E0B), onPrimary = Color(0xFF3B2000),
            primaryContainer = Color(0xFF5C3404), onPrimaryContainer = Color(0xFFFEF3C7),
            secondary = Color(0xFFD6B59C), onSecondary = Color(0xFF322115),
            secondaryContainer = Color(0xFF4A3425), onSecondaryContainer = Color(0xFFF5E6DA),
            tertiary = Color(0xFF6EE7B7), onTertiary = Color(0xFF022C22),
            tertiaryContainer = Color(0xFF064E3B), onTertiaryContainer = Color(0xFFD1FAE5),
            error = Color(0xFFFCA5A5), onError = Color(0xFF450A0A),
            errorContainer = Color(0xFF7F1D1D), onErrorContainer = Color(0xFFFEE2E2),
            background = Color(0xFF14100D), onBackground = Color(0xFFF2E9E1),
            surface = Color(0xFF14100D), onSurface = Color(0xFFF2E9E1),
            surfaceVariant = Color(0xFF2B221D), onSurfaceVariant = Color(0xFFD1C0B3),
            surfaceContainerLowest = Color(0xFF0D0A08),
            surfaceContainerLow = Color(0xFF1B1612),
            surfaceContainer = Color(0xFF221C17),
            surfaceContainerHigh = Color(0xFF2C241E),
            surfaceContainerHighest = Color(0xFF372D26),
            outline = Color(0xFF826E5F), outlineVariant = Color(0xFF3B3028)
        ),
        light = lightColorScheme(
            primary = Color(0xFF9A3412), onPrimary = Color.White,
            primaryContainer = Color(0xFFFFEDD5), onPrimaryContainer = Color(0xFF431407),
            secondary = Color(0xFF785845), onSecondary = Color.White,
            secondaryContainer = Color(0xFFF3E5DC), onSecondaryContainer = Color(0xFF2E1E14),
            tertiary = Color(0xFF047857), onTertiary = Color.White,
            tertiaryContainer = Color(0xFFD1FAE5), onTertiaryContainer = Color(0xFF022C22),
            error = Color(0xFFDC2626), onError = Color.White,
            errorContainer = Color(0xFFFEE2E2), onErrorContainer = Color(0xFF450A0A),
            background = Color(0xFFFBF6F1), onBackground = Color(0xFF1F1610),
            surface = Color(0xFFFBF6F1), onSurface = Color(0xFF1F1610),
            surfaceVariant = Color(0xFFEDE2D8), onSurfaceVariant = Color(0xFF5A483C),
            surfaceContainerLowest = Color(0xFFFFFFFF),
            surfaceContainerLow = Color(0xFFF8F1EA),
            surfaceContainer = Color(0xFFF2E9E0),
            surfaceContainerHigh = Color(0xFFEBE0D5),
            surfaceContainerHighest = Color(0xFFE2D5C8),
            outline = Color(0xFF8A7465), outlineVariant = Color(0xFFD8C8BA)
        ),
        accentGlowDark = Color(0xFFF59E0B),
        accentGlowLight = Color(0xFF9A3412)
    )

    CarCockpitTheme.DAYLIGHT_CRYSTAL -> CockpitPalettePair(
        dark = darkColorScheme(
            primary = Color(0xFF60A5FA), onPrimary = Color(0xFF062048),
            primaryContainer = Color(0xFF173566), onPrimaryContainer = Color(0xFFDBEAFE),
            secondary = Color(0xFFA5B4FC), onSecondary = Color(0xFF1E1B4B),
            secondaryContainer = Color(0xFF312E81), onSecondaryContainer = Color(0xFFE0E7FF),
            tertiary = Color(0xFF34D399), onTertiary = Color(0xFF022C22),
            tertiaryContainer = Color(0xFF064E3B), onTertiaryContainer = Color(0xFFD1FAE5),
            error = Color(0xFFF87171), onError = Color(0xFF450A0A),
            errorContainer = Color(0xFF7F1D1D), onErrorContainer = Color(0xFFFEE2E2),
            background = Color(0xFF0A1120), onBackground = Color(0xFFEBF1FA),
            surface = Color(0xFF0A1120), onSurface = Color(0xFFEBF1FA),
            surfaceVariant = Color(0xFF1B2840), onSurfaceVariant = Color(0xFFB8C7E0),
            surfaceContainerLowest = Color(0xFF060B14),
            surfaceContainerLow = Color(0xFF101A2E),
            surfaceContainer = Color(0xFF15223A),
            surfaceContainerHigh = Color(0xFF1D2D4A),
            surfaceContainerHighest = Color(0xFF26395B),
            outline = Color(0xFF5A739C), outlineVariant = Color(0xFF253754)
        ),
        light = lightColorScheme(
            primary = Color(0xFF1E3A8A), onPrimary = Color.White,
            primaryContainer = Color(0xFFDBEAFE), onPrimaryContainer = Color(0xFF172554),
            secondary = Color(0xFF334155), onSecondary = Color.White,
            secondaryContainer = Color(0xFFE2E8F0), onSecondaryContainer = Color(0xFF0F172A),
            tertiary = Color(0xFF047857), onTertiary = Color.White,
            tertiaryContainer = Color(0xFFD1FAE5), onTertiaryContainer = Color(0xFF022C22),
            error = Color(0xFFDC2626), onError = Color.White,
            errorContainer = Color(0xFFFEE2E2), onErrorContainer = Color(0xFF450A0A),
            background = Color(0xFFF8FAFC), onBackground = Color(0xFF0A1324),
            surface = Color(0xFFF8FAFC), onSurface = Color(0xFF0A1324),
            surfaceVariant = Color(0xFFE2E8F0), onSurfaceVariant = Color(0xFF334155),
            surfaceContainerLowest = Color(0xFFFFFFFF),
            surfaceContainerLow = Color(0xFFF8FAFC),
            surfaceContainer = Color(0xFFF1F5F9),
            surfaceContainerHigh = Color(0xFFE2E8F0),
            surfaceContainerHighest = Color(0xFFCBD5E1),
            outline = Color(0xFF475569), outlineVariant = Color(0xFFCBD5E1)
        ),
        accentGlowDark = Color(0xFF60A5FA),
        accentGlowLight = Color(0xFF1E3A8A)
    )

    CarCockpitTheme.URBAN_EV_MINIMAL -> CockpitPalettePair(
        dark = darkColorScheme(
            primary = Color(0xFF2DD4BF), onPrimary = Color(0xFF022E2A),
            primaryContainer = Color(0xFF0F4C46), onPrimaryContainer = Color(0xFFCCFBF1),
            secondary = Color(0xFF67E8F9), onSecondary = Color(0xFF083344),
            secondaryContainer = Color(0xFF164E63), onSecondaryContainer = Color(0xFFCFFAFE),
            tertiary = Color(0xFF34D399), onTertiary = Color(0xFF022C22),
            tertiaryContainer = Color(0xFF064E3B), onTertiaryContainer = Color(0xFFD1FAE5),
            error = Color(0xFFFB7185), onError = Color(0xFF4C0519),
            errorContainer = Color(0xFF881337), onErrorContainer = Color(0xFFFFE4E6),
            background = Color(0xFF0A1314), onBackground = Color(0xFFE6F3F3),
            surface = Color(0xFF0A1314), onSurface = Color(0xFFE6F3F3),
            surfaceVariant = Color(0xFF1A2C2E), onSurfaceVariant = Color(0xFFB0CBCD),
            surfaceContainerLowest = Color(0xFF050A0B),
            surfaceContainerLow = Color(0xFF0F1B1D),
            surfaceContainer = Color(0xFF142325),
            surfaceContainerHigh = Color(0xFF1C2F31),
            surfaceContainerHighest = Color(0xFF253C3F),
            outline = Color(0xFF4B6E72), outlineVariant = Color(0xFF223638)
        ),
        light = lightColorScheme(
            primary = Color(0xFF0F766E), onPrimary = Color.White,
            primaryContainer = Color(0xFFCCFBF1), onPrimaryContainer = Color(0xFF042F2E),
            secondary = Color(0xFF0E7490), onSecondary = Color.White,
            secondaryContainer = Color(0xFFCFFAFE), onSecondaryContainer = Color(0xFF083344),
            tertiary = Color(0xFF047857), onTertiary = Color.White,
            tertiaryContainer = Color(0xFFD1FAE5), onTertiaryContainer = Color(0xFF022C22),
            error = Color(0xFFDC2626), onError = Color.White,
            errorContainer = Color(0xFFFEE2E2), onErrorContainer = Color(0xFF450A0A),
            background = Color(0xFFF4FAFA), onBackground = Color(0xFF0A191A),
            surface = Color(0xFFF4FAFA), onSurface = Color(0xFF0A191A),
            surfaceVariant = Color(0xFFDCEBEB), onSurfaceVariant = Color(0xFF335052),
            surfaceContainerLowest = Color(0xFFFFFFFF),
            surfaceContainerLow = Color(0xFFF7FCFC),
            surfaceContainer = Color(0xFFECF6F6),
            surfaceContainerHigh = Color(0xFFE1EFEF),
            surfaceContainerHighest = Color(0xFFD5E7E7),
            outline = Color(0xFF56777A), outlineVariant = Color(0xFFBFD4D6)
        ),
        accentGlowDark = Color(0xFF2DD4BF),
        accentGlowLight = Color(0xFF0F766E)
    )
}
