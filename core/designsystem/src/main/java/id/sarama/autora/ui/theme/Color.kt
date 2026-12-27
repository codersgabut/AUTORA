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
        subtitle = "Busur ganda Mode Aman/Normal, sayap Cari/Panaskan, dial neon 1-tombol & kartu Auto-Start",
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
        title = "Radial Cluster",
        subtitle = "Dial multi-tick cyan & amber dengan 5 satelit melingkar",
        previewHex = 0xFF00D8FF,
        secondaryHex = 0xFFFF9800,
        defaultDensity = CockpitDensity.STANDARD
    ),
    NORDIC_CABIN_MIST(
        title = "Tactical Titanium",
        subtitle = "4 sayap logam titanium beraksen merah & jembatan karbon",
        previewHex = 0xFFFF3038,
        secondaryHex = 0xFF9AA5B1,
        defaultDensity = CockpitDensity.ESSENTIAL
    ),
    GT_GRAND_TOURER(
        title = "Carbon Crimson",
        subtitle = "Serat karbon merah racing dengan tombol parallelogram miring",
        previewHex = 0xFFFF2A3C,
        secondaryHex = 0xFFFF6D1F,
        defaultDensity = CockpitDensity.FULL_TACTICAL
    ),
    MIDNIGHT_LOUNGE(
        title = "Cyan Quadrant",
        subtitle = "4 kuadran berlekuk memeluk dial cyan & deck oktagonal",
        previewHex = 0xFF00E5FF,
        secondaryHex = 0xFF10E88A,
        defaultDensity = CockpitDensity.ESSENTIAL
    ),
    DAYLIGHT_CRYSTAL(
        title = "Tactical Armor",
        subtitle = "Plat armor berpaku keling dengan saklar rocker & aksen emerald",
        previewHex = 0xFF10E88A,
        secondaryHex = 0xFFF59E0B,
        defaultDensity = CockpitDensity.STANDARD
    ),
    URBAN_EV_MINIMAL(
        title = "Steel Blue Console",
        subtitle = "Dock baja-biru & dial krom dengan bar lengkung minimalis",
        previewHex = 0xFF4FD8FF,
        secondaryHex = 0xFF2DD4BF,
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
    // Tema 1: Radial Cluster (Cyan #00D8FF + Amber #FF9800)
    CarCockpitTheme.EXECUTIVE_CHAMPAGNE -> CockpitPalettePair(
        dark = darkColorScheme(
            primary = Color(0xFF00D8FF), onPrimary = Color(0xFF002A33),
            primaryContainer = Color(0xFF0A3E4E), onPrimaryContainer = Color(0xFFCFF7FF),
            secondary = Color(0xFFFF9800), onSecondary = Color(0xFF331B00),
            secondaryContainer = Color(0xFF4F2E00), onSecondaryContainer = Color(0xFFFFE7C2),
            tertiary = Color(0xFF10E88A), onTertiary = Color(0xFF022C22),
            tertiaryContainer = Color(0xFF064E3B), onTertiaryContainer = Color(0xFFD1FAE5),
            error = Color(0xFFF43F5E), onError = Color(0xFF4C0519),
            errorContainer = Color(0xFF881337), onErrorContainer = Color(0xFFFFE4E6),
            background = Color(0xFF07131C), onBackground = Color(0xFFF1F5F9),
            surface = Color(0xFF07131C), onSurface = Color(0xFFF1F5F9),
            surfaceVariant = Color(0xFF13222F), onSurfaceVariant = Color(0xFFA7C0D4),
            surfaceContainerLowest = Color(0xFF040B11),
            surfaceContainerLow = Color(0xFF091622),
            surfaceContainer = Color(0xFF0D1D2A),
            surfaceContainerHigh = Color(0xFF132636),
            surfaceContainerHighest = Color(0xFF1B3347),
            outline = Color(0xFF3C5F78), outlineVariant = Color(0xFF1D3446)
        ),
        light = lightColorScheme(
            primary = Color(0xFF0284C7), onPrimary = Color.White,
            primaryContainer = Color(0xFFE0F2FE), onPrimaryContainer = Color(0xFF0C4A6E),
            secondary = Color(0xFFD97706), onSecondary = Color.White,
            secondaryContainer = Color(0xFFFEF3C7), onSecondaryContainer = Color(0xFF451A03),
            tertiary = Color(0xFF059669), onTertiary = Color.White,
            tertiaryContainer = Color(0xFFD1FAE5), onTertiaryContainer = Color(0xFF022C22),
            error = Color(0xFFDC2626), onError = Color.White,
            errorContainer = Color(0xFFFEE2E2), onErrorContainer = Color(0xFF450A0A),
            background = Color(0xFFF3F9FC), onBackground = Color(0xFF0B1C28),
            surface = Color(0xFFF3F9FC), onSurface = Color(0xFF0B1C28),
            surfaceVariant = Color(0xFFE2EEF5), onSurfaceVariant = Color(0xFF3B5366),
            surfaceContainerLowest = Color(0xFFFFFFFF),
            surfaceContainerLow = Color(0xFFF6FBFD),
            surfaceContainer = Color(0xFFECF4F9),
            surfaceContainerHigh = Color(0xFFE2EEF5),
            surfaceContainerHighest = Color(0xFFD5E5EF),
            outline = Color(0xFF6B8599), outlineVariant = Color(0xFFC2D4E2)
        ),
        accentGlowDark = Color(0xFF00D8FF),
        accentGlowLight = Color(0xFF0284C7)
    )

    // Tema 3: Tactical Titanium Red (Crimson #FF3038 + Titanium #9AA5B1)
    CarCockpitTheme.NORDIC_CABIN_MIST -> CockpitPalettePair(
        dark = darkColorScheme(
            primary = Color(0xFFFF3038), onPrimary = Color(0xFF400004),
            primaryContainer = Color(0xFF5C1216), onPrimaryContainer = Color(0xFFFFDADB),
            secondary = Color(0xFF9AA5B1), onSecondary = Color(0xFF1F262E),
            secondaryContainer = Color(0xFF323B45), onSecondaryContainer = Color(0xFFE6ECF2),
            tertiary = Color(0xFFFF6B1A), onTertiary = Color(0xFF381600),
            tertiaryContainer = Color(0xFF572404), onTertiaryContainer = Color(0xFFFFE5D0),
            error = Color(0xFFFF4D55), onError = Color(0xFF450A0A),
            errorContainer = Color(0xFF7F1D1D), onErrorContainer = Color(0xFFFEE2E2),
            background = Color(0xFF0F1114), onBackground = Color(0xFFEDF0F4),
            surface = Color(0xFF0F1114), onSurface = Color(0xFFEDF0F4),
            surfaceVariant = Color(0xFF23282E), onSurfaceVariant = Color(0xFFBAC2CC),
            surfaceContainerLowest = Color(0xFF090A0C),
            surfaceContainerLow = Color(0xFF14171B),
            surfaceContainer = Color(0xFF1A1E24),
            surfaceContainerHigh = Color(0xFF22272E),
            surfaceContainerHighest = Color(0xFF2C323B),
            outline = Color(0xFF5D6672), outlineVariant = Color(0xFF2F363E)
        ),
        light = lightColorScheme(
            primary = Color(0xFFDC2626), onPrimary = Color.White,
            primaryContainer = Color(0xFFFEE2E2), onPrimaryContainer = Color(0xFF450A0A),
            secondary = Color(0xFF475569), onSecondary = Color.White,
            secondaryContainer = Color(0xFFE2E8F0), onSecondaryContainer = Color(0xFF0F172A),
            tertiary = Color(0xFFD97706), onTertiary = Color.White,
            tertiaryContainer = Color(0xFFFEF3C7), onTertiaryContainer = Color(0xFF451A03),
            error = Color(0xFFDC2626), onError = Color.White,
            errorContainer = Color(0xFFFEE2E2), onErrorContainer = Color(0xFF450A0A),
            background = Color(0xFFF5F6F8), onBackground = Color(0xFF11151B),
            surface = Color(0xFFF5F6F8), onSurface = Color(0xFF11151B),
            surfaceVariant = Color(0xFFE5E9EE), onSurfaceVariant = Color(0xFF47515C),
            surfaceContainerLowest = Color(0xFFFFFFFF),
            surfaceContainerLow = Color(0xFFF8F9FA),
            surfaceContainer = Color(0xFFF0F2F5),
            surfaceContainerHigh = Color(0xFFE7EAEF),
            surfaceContainerHighest = Color(0xFFDCE1E8),
            outline = Color(0xFF707A86), outlineVariant = Color(0xFFC8CFD8)
        ),
        accentGlowDark = Color(0xFFFF3038),
        accentGlowLight = Color(0xFFDC2626)
    )

    // Tema 2: Carbon Crimson Racing (Crimson #FF2A3C + Orange #FF6D1F)
    CarCockpitTheme.GT_GRAND_TOURER -> CockpitPalettePair(
        dark = darkColorScheme(
            primary = Color(0xFFFF2A3C), onPrimary = Color(0xFF3E0008),
            primaryContainer = Color(0xFF5D0D16), onPrimaryContainer = Color(0xFFFFDADE),
            secondary = Color(0xFFFF6D1F), onSecondary = Color(0xFF3B1500),
            secondaryContainer = Color(0xFF572204), onSecondaryContainer = Color(0xFFFFE6D5),
            tertiary = Color(0xFFCBD5E1), onTertiary = Color(0xFF1E293B),
            tertiaryContainer = Color(0xFF334155), onTertiaryContainer = Color(0xFFF1F5F9),
            error = Color(0xFFFF4B5C), onError = Color(0xFF4C0519),
            errorContainer = Color(0xFF881337), onErrorContainer = Color(0xFFFFE4E6),
            background = Color(0xFF0C0B0D), onBackground = Color(0xFFF2F2F5),
            surface = Color(0xFF0C0B0D), onSurface = Color(0xFFF2F2F5),
            surfaceVariant = Color(0xFF1E1C20), onSurfaceVariant = Color(0xFFC4BDC4),
            surfaceContainerLowest = Color(0xFF070608),
            surfaceContainerLow = Color(0xFF121013),
            surfaceContainer = Color(0xFF181519),
            surfaceContainerHigh = Color(0xFF211C21),
            surfaceContainerHighest = Color(0xFF2C252B),
            outline = Color(0xFF6B3A40), outlineVariant = Color(0xFF322327)
        ),
        light = lightColorScheme(
            primary = Color(0xFFDC2626), onPrimary = Color.White,
            primaryContainer = Color(0xFFFEE2E2), onPrimaryContainer = Color(0xFF450A0A),
            secondary = Color(0xFFEA580C), onSecondary = Color.White,
            secondaryContainer = Color(0xFFFFEDD5), onSecondaryContainer = Color(0xFF431407),
            tertiary = Color(0xFF334155), onTertiary = Color.White,
            tertiaryContainer = Color(0xFFE2E8F0), onTertiaryContainer = Color(0xFF0F172A),
            error = Color(0xFFDC2626), onError = Color.White,
            errorContainer = Color(0xFFFEE2E2), onErrorContainer = Color(0xFF450A0A),
            background = Color(0xFFF8F5F6), onBackground = Color(0xFF181113),
            surface = Color(0xFFF8F5F6), onSurface = Color(0xFF181113),
            surfaceVariant = Color(0xFFECE5E7), onSurfaceVariant = Color(0xFF564449),
            surfaceContainerLowest = Color(0xFFFFFFFF),
            surfaceContainerLow = Color(0xFFFAF8F8),
            surfaceContainer = Color(0xFFF4EFF0),
            surfaceContainerHigh = Color(0xFFECE5E7),
            surfaceContainerHighest = Color(0xFFE2D9DC),
            outline = Color(0xFF8A6F75), outlineVariant = Color(0xFFD6C9CC)
        ),
        accentGlowDark = Color(0xFFFF2A3C),
        accentGlowLight = Color(0xFFDC2626)
    )

    // Tema 5: Cyan Quadrant Concave (Cyan #00E5FF + Emerald #10E88A)
    CarCockpitTheme.MIDNIGHT_LOUNGE -> CockpitPalettePair(
        dark = darkColorScheme(
            primary = Color(0xFF00E5FF), onPrimary = Color(0xFF002B33),
            primaryContainer = Color(0xFF0A4352), onPrimaryContainer = Color(0xFFCFFAFF),
            secondary = Color(0xFF10E88A), onSecondary = Color(0xFF022C22),
            secondaryContainer = Color(0xFF064E3B), onSecondaryContainer = Color(0xFFD1FAE5),
            tertiary = Color(0xFFFF9800), onTertiary = Color(0xFF331C00),
            tertiaryContainer = Color(0xFF522F00), onTertiaryContainer = Color(0xFFFFE8C2),
            error = Color(0xFFF43F5E), onError = Color(0xFF4C0519),
            errorContainer = Color(0xFF881337), onErrorContainer = Color(0xFFFFE4E6),
            background = Color(0xFF06131C), onBackground = Color(0xFFEDF6FA),
            surface = Color(0xFF06131C), onSurface = Color(0xFFEDF6FA),
            surfaceVariant = Color(0xFF122330), onSurfaceVariant = Color(0xFFA7C4D4),
            surfaceContainerLowest = Color(0xFF030B10),
            surfaceContainerLow = Color(0xFF091823),
            surfaceContainer = Color(0xFF0D202D),
            surfaceContainerHigh = Color(0xFF132A3A),
            surfaceContainerHighest = Color(0xFF1B374B),
            outline = Color(0xFF355C73), outlineVariant = Color(0xFF1D3849)
        ),
        light = lightColorScheme(
            primary = Color(0xFF0284C7), onPrimary = Color.White,
            primaryContainer = Color(0xFFE0F2FE), onPrimaryContainer = Color(0xFF0C4A6E),
            secondary = Color(0xFF059669), onSecondary = Color.White,
            secondaryContainer = Color(0xFFD1FAE5), onSecondaryContainer = Color(0xFF022C22),
            tertiary = Color(0xFFD97706), onTertiary = Color.White,
            tertiaryContainer = Color(0xFFFEF3C7), onTertiaryContainer = Color(0xFF451A03),
            error = Color(0xFFDC2626), onError = Color.White,
            errorContainer = Color(0xFFFEE2E2), onErrorContainer = Color(0xFF450A0A),
            background = Color(0xFFF2F9FA), onBackground = Color(0xFF091B24),
            surface = Color(0xFFF2F9FA), onSurface = Color(0xFF091B24),
            surfaceVariant = Color(0xFFE0EFF3), onSurfaceVariant = Color(0xFF365564),
            surfaceContainerLowest = Color(0xFFFFFFFF),
            surfaceContainerLow = Color(0xFFF5FBFD),
            surfaceContainer = Color(0xFFEBF5F8),
            surfaceContainerHigh = Color(0xFFE0EFF3),
            surfaceContainerHighest = Color(0xFFD2E6EC),
            outline = Color(0xFF638391), outlineVariant = Color(0xFFBDD5DD)
        ),
        accentGlowDark = Color(0xFF00E5FF),
        accentGlowLight = Color(0xFF0284C7)
    )

    // Tema 6: Tactical Armor Overland (Emerald #10E88A + Gunmetal Olive)
    CarCockpitTheme.DAYLIGHT_CRYSTAL -> CockpitPalettePair(
        dark = darkColorScheme(
            primary = Color(0xFF10E88A), onPrimary = Color(0xFF022C1C),
            primaryContainer = Color(0xFF0F4430), onPrimaryContainer = Color(0xFFCFFBE6),
            secondary = Color(0xFFF59E0B), onSecondary = Color(0xFF3B2000),
            secondaryContainer = Color(0xFF5A3304), onSecondaryContainer = Color(0xFFFEF3C7),
            tertiary = Color(0xFF8AA096), onTertiary = Color(0xFF192420),
            tertiaryContainer = Color(0xFF283530), onTertiaryContainer = Color(0xFFDCE6E1),
            error = Color(0xFFF43F5E), onError = Color(0xFF4C0519),
            errorContainer = Color(0xFF881337), onErrorContainer = Color(0xFFFFE4E6),
            background = Color(0xFF0E1311), onBackground = Color(0xFFEAF1EE),
            surface = Color(0xFF0E1311), onSurface = Color(0xFFEAF1EE),
            surfaceVariant = Color(0xFF1F2724), onSurfaceVariant = Color(0xFFB3C2BC),
            surfaceContainerLowest = Color(0xFF080B0A),
            surfaceContainerLow = Color(0xFF131917),
            surfaceContainer = Color(0xFF19201D),
            surfaceContainerHigh = Color(0xFF222B27),
            surfaceContainerHighest = Color(0xFF2B3631),
            outline = Color(0xFF4E5E57), outlineVariant = Color(0xFF2B3631)
        ),
        light = lightColorScheme(
            primary = Color(0xFF059669), onPrimary = Color.White,
            primaryContainer = Color(0xFFD1FAE5), onPrimaryContainer = Color(0xFF022C22),
            secondary = Color(0xFFD97706), onSecondary = Color.White,
            secondaryContainer = Color(0xFFFEF3C7), onSecondaryContainer = Color(0xFF451A03),
            tertiary = Color(0xFF475550), onTertiary = Color.White,
            tertiaryContainer = Color(0xFFDFE7E4), onTertiaryContainer = Color(0xFF10201A),
            error = Color(0xFFDC2626), onError = Color.White,
            errorContainer = Color(0xFFFEE2E2), onErrorContainer = Color(0xFF450A0A),
            background = Color(0xFFF3F7F5), onBackground = Color(0xFF10201A),
            surface = Color(0xFFF3F7F5), onSurface = Color(0xFF10201A),
            surfaceVariant = Color(0xFFE2EBE7), onSurfaceVariant = Color(0xFF3E514A),
            surfaceContainerLowest = Color(0xFFFFFFFF),
            surfaceContainerLow = Color(0xFFF6F9F8),
            surfaceContainer = Color(0xFFECF2EF),
            surfaceContainerHigh = Color(0xFFE2EBE7),
            surfaceContainerHighest = Color(0xFFD5E1DC),
            outline = Color(0xFF667C73), outlineVariant = Color(0xFFC2D1CB)
        ),
        accentGlowDark = Color(0xFF10E88A),
        accentGlowLight = Color(0xFF059669)
    )

    // Tema 4: Steel Blue Console (Ice Blue #4FD8FF + Teal #2DD4BF)
    CarCockpitTheme.URBAN_EV_MINIMAL -> CockpitPalettePair(
        dark = darkColorScheme(
            primary = Color(0xFF4FD8FF), onPrimary = Color(0xFF002A38),
            primaryContainer = Color(0xFF104258), onPrimaryContainer = Color(0xFFD2F5FF),
            secondary = Color(0xFF2DD4BF), onSecondary = Color(0xFF022E2A),
            secondaryContainer = Color(0xFF0F4C46), onSecondaryContainer = Color(0xFFCCFBF1),
            tertiary = Color(0xFFF59E0B), onTertiary = Color(0xFF3B2000),
            tertiaryContainer = Color(0xFF5A3304), onTertiaryContainer = Color(0xFFFEF3C7),
            error = Color(0xFFF87171), onError = Color(0xFF450A0A),
            errorContainer = Color(0xFF7F1D1D), onErrorContainer = Color(0xFFFEE2E2),
            background = Color(0xFF0B1520), onBackground = Color(0xFFEBF2F9),
            surface = Color(0xFF0B1520), onSurface = Color(0xFFEBF2F9),
            surfaceVariant = Color(0xFF1D2C3A), onSurfaceVariant = Color(0xFFB3C7D9),
            surfaceContainerLowest = Color(0xFF070D14),
            surfaceContainerLow = Color(0xFF101C28),
            surfaceContainer = Color(0xFF152331),
            surfaceContainerHigh = Color(0xFF1D2E3F),
            surfaceContainerHighest = Color(0xFF263B50),
            outline = Color(0xFF4C6880), outlineVariant = Color(0xFF24394D)
        ),
        light = lightColorScheme(
            primary = Color(0xFF0284C7), onPrimary = Color.White,
            primaryContainer = Color(0xFFE0F2FE), onPrimaryContainer = Color(0xFF0C4A6E),
            secondary = Color(0xFF0D9488), onSecondary = Color.White,
            secondaryContainer = Color(0xFFCCFBF1), onSecondaryContainer = Color(0xFF042F2E),
            tertiary = Color(0xFFD97706), onTertiary = Color.White,
            tertiaryContainer = Color(0xFFFEF3C7), onTertiaryContainer = Color(0xFF451A03),
            error = Color(0xFFDC2626), onError = Color.White,
            errorContainer = Color(0xFFFEE2E2), onErrorContainer = Color(0xFF450A0A),
            background = Color(0xFFF3F7FB), onBackground = Color(0xFF0D1E2E),
            surface = Color(0xFFF3F7FB), onSurface = Color(0xFF0D1E2E),
            surfaceVariant = Color(0xFFE2EBF4), onSurfaceVariant = Color(0xFF3E5368),
            surfaceContainerLowest = Color(0xFFFFFFFF),
            surfaceContainerLow = Color(0xFFF6F9FC),
            surfaceContainer = Color(0xFFECF2F8),
            surfaceContainerHigh = Color(0xFFE2EBF4),
            surfaceContainerHighest = Color(0xFFD5E2EE),
            outline = Color(0xFF668099), outlineVariant = Color(0xFFBFD0E0)
        ),
        accentGlowDark = Color(0xFF4FD8FF),
        accentGlowLight = Color(0xFF0284C7)
    )
}
