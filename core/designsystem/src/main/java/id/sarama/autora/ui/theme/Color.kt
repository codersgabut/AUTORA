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
val StatusDanger = Color(0xFFF43F5E)
val StatusDangerLight = Color(0xFFDC2626)

// ============================================================================
// 2. MULTI-VEHICLE 6-THEME ADAPTIVE PALETTE ENUMS (6 MOTOR + 6 CAR)
// ============================================================================
enum class MotorCockpitTheme(
    val title: String
) {
    MOTOSPORT_CYAN("Cyber Halo"),
    BIKORA_RACING_AMBER("Turbine Wing"),
    NMAX_TOURING_SLATE("Quadrant Gauge"),
    STEALTH_NIGHT_OPS("Carbon Console"),
    GLOVE_TACTILE_HIGH_VIS("Tactical Crown"),
    RETRO_STREET_VOLT("Stealth Hex"),
    SUPERBIKE_TFT("Superbike TFT");

    companion object {
        fun fromStored(value: String?): MotorCockpitTheme =
            entries.firstOrNull { it.name == value } ?: MOTOSPORT_CYAN
    }
}

enum class CarCockpitTheme(
    val title: String
) {
    EXECUTIVE_CHAMPAGNE("Executive Champagne"),
    NORDIC_CABIN_MIST("Blueprint Radial"),
    GT_GRAND_TOURER("Copper Armor"),
    MIDNIGHT_LOUNGE("Cyan Quadrant"),
    DAYLIGHT_CRYSTAL("Emerald Armor"),
    URBAN_EV_MINIMAL("Steel Blue Console"),
    AVIATION_HUD("Aviation HUD");

    companion object {
        fun fromStored(value: String?): CarCockpitTheme =
            entries.firstOrNull { it.name == value } ?: EXECUTIVE_CHAMPAGNE
    }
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

    MotorCockpitTheme.SUPERBIKE_TFT -> CockpitPalettePair(
        dark = darkColorScheme(
            primary = Color(0xFFF43F5E), onPrimary = Color(0xFF3A000D),
            primaryContainer = Color(0xFF5C0C1E), onPrimaryContainer = Color(0xFFFFE4E6),
            secondary = Color(0xFF38BDF8), onSecondary = Color(0xFF002D42),
            secondaryContainer = Color(0xFF0C4A6E), onSecondaryContainer = Color(0xFFE0F2FE),
            tertiary = Color(0xFF10E88A), onTertiary = Color(0xFF022C1C),
            tertiaryContainer = Color(0xFF064E3B), onTertiaryContainer = Color(0xFFA7F3D0),
            error = Color(0xFFFF4D5A), onError = Color(0xFF4F0000),
            errorContainer = Color(0xFF7F1D1D), onErrorContainer = Color(0xFFFFDAD6),
            background = Color(0xFF080C14), onBackground = Color(0xFFEEF2F7),
            surface = Color(0xFF080C14), onSurface = Color(0xFFEEF2F7),
            surfaceVariant = Color(0xFF161E2C), onSurfaceVariant = Color(0xFFA8B5C7),
            surfaceContainerLowest = Color(0xFF05070D),
            surfaceContainerLow = Color(0xFF0C121D),
            surfaceContainer = Color(0xFF101724),
            surfaceContainerHigh = Color(0xFF172030),
            surfaceContainerHighest = Color(0xFF1F2B3F),
            outline = Color(0xFF46566E), outlineVariant = Color(0xFF222D3E)
        ),
        light = lightColorScheme(
            primary = Color(0xFFBE123C), onPrimary = Color.White,
            primaryContainer = Color(0xFFFFE4E6), onPrimaryContainer = Color(0xFF4C0519),
            secondary = Color(0xFF0284C7), onSecondary = Color.White,
            secondaryContainer = Color(0xFFE0F2FE), onSecondaryContainer = Color(0xFF0C4A6E),
            tertiary = Color(0xFF047857), onTertiary = Color.White,
            tertiaryContainer = Color(0xFFD1FAE5), onTertiaryContainer = Color(0xFF022C22),
            error = Color(0xFFDC2626), onError = Color.White,
            errorContainer = Color(0xFFFEE2E2), onErrorContainer = Color(0xFF450A0A),
            background = Color(0xFFF4F6FA), onBackground = Color(0xFF0F172A),
            surface = Color(0xFFF4F6FA), onSurface = Color(0xFF0F172A),
            surfaceVariant = Color(0xFFE2E8F0), onSurfaceVariant = Color(0xFF475569),
            surfaceContainerLowest = Color(0xFFFFFFFF),
            surfaceContainerLow = Color(0xFFF8FAFC),
            surfaceContainer = Color(0xFFEEF2F6),
            surfaceContainerHigh = Color(0xFFE2E8F0),
            surfaceContainerHighest = Color(0xFFD6DEE8),
            outline = Color(0xFF64748B), outlineVariant = Color(0xFFCBD5E1)
        ),
        accentGlowDark = Color(0xFFF43F5E),
        accentGlowLight = Color(0xFFBE123C)
    )
}

// ============================================================================
// 4. 6 CAR COLOR SCHEMES (LIGHT & DARK)
// ============================================================================
fun carPaletteFor(theme: CarCockpitTheme): CockpitPalettePair = when (theme) {
    // Tema 1: Executive Champagne (Obsidian #0B0B0D + Champagne Gold #E5C07B)
    CarCockpitTheme.EXECUTIVE_CHAMPAGNE -> CockpitPalettePair(
        dark = darkColorScheme(
            primary = Color(0xFFE5C07B), onPrimary = Color(0xFF281B06),
            primaryContainer = Color(0xFF42321A), onPrimaryContainer = Color(0xFFFAEBD0),
            secondary = Color(0xFFC59B5F), onSecondary = Color(0xFF241706),
            secondaryContainer = Color(0xFF3A2B18), onSecondaryContainer = Color(0xFFF3E2C6),
            tertiary = Color(0xFF10B981), onTertiary = Color(0xFF022C22),
            tertiaryContainer = Color(0xFF064E3B), onTertiaryContainer = Color(0xFFD1FAE5),
            error = Color(0xFFF43F5E), onError = Color(0xFF4C0519),
            errorContainer = Color(0xFF881337), onErrorContainer = Color(0xFFFFE4E6),
            background = Color(0xFF0B0B0D), onBackground = Color(0xFFF7F3EB),
            surface = Color(0xFF0B0B0D), onSurface = Color(0xFFF7F3EB),
            surfaceVariant = Color(0xFF1B1917), onSurfaceVariant = Color(0xFFC9BFA9),
            surfaceContainerLowest = Color(0xFF060607),
            surfaceContainerLow = Color(0xFF101012),
            surfaceContainer = Color(0xFF161517),
            surfaceContainerHigh = Color(0xFF1F1D1B),
            surfaceContainerHighest = Color(0xFF292622),
            outline = Color(0xFF5C4E38), outlineVariant = Color(0xFF2E281F)
        ),
        light = lightColorScheme(
            primary = Color(0xFF9A6B26), onPrimary = Color.White,
            primaryContainer = Color(0xFFF5E7CE), onPrimaryContainer = Color(0xFF332005),
            secondary = Color(0xFF7A511A), onSecondary = Color.White,
            secondaryContainer = Color(0xFFEDE0CC), onSecondaryContainer = Color(0xFF2B1B06),
            tertiary = Color(0xFF047857), onTertiary = Color.White,
            tertiaryContainer = Color(0xFFD1FAE5), onTertiaryContainer = Color(0xFF022C22),
            error = Color(0xFFDC2626), onError = Color.White,
            errorContainer = Color(0xFFFEE2E2), onErrorContainer = Color(0xFF450A0A),
            background = Color(0xFFFAF7F2), onBackground = Color(0xFF1F1A14),
            surface = Color(0xFFFAF7F2), onSurface = Color(0xFF1F1A14),
            surfaceVariant = Color(0xFFECE4D8), onSurfaceVariant = Color(0xFF5C5040),
            surfaceContainerLowest = Color(0xFFFFFFFF),
            surfaceContainerLow = Color(0xFFFDFBF7),
            surfaceContainer = Color(0xFFF4EFE7),
            surfaceContainerHigh = Color(0xFFECE4D8),
            surfaceContainerHighest = Color(0xFFE2D7C7),
            outline = Color(0xFF9B896D), outlineVariant = Color(0xFFD6C7AE)
        ),
        accentGlowDark = Color(0xFFE5C07B),
        accentGlowLight = Color(0xFF9A6B26)
    )

    // Tema 3: Blueprint Radial (Cyan #00D8FF + Amber #FF9800 + Emerald #10E88A)
    CarCockpitTheme.NORDIC_CABIN_MIST -> CockpitPalettePair(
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

    // Tema 2: Copper Armor (Brushed Copper #E08E55 + Warm Amber Glow #FF9E4F)
    CarCockpitTheme.GT_GRAND_TOURER -> CockpitPalettePair(
        dark = darkColorScheme(
            primary = Color(0xFFE08E55), onPrimary = Color(0xFF2B1406),
            primaryContainer = Color(0xFF4A2B17), onPrimaryContainer = Color(0xFFFFDFC7),
            secondary = Color(0xFFFF9E4F), onSecondary = Color(0xFF331800),
            secondaryContainer = Color(0xFF522A0B), onSecondaryContainer = Color(0xFFFFE6D0),
            tertiary = Color(0xFFC4A48A), onTertiary = Color(0xFF241B14),
            tertiaryContainer = Color(0xFF3A2D23), onTertiaryContainer = Color(0xFFEDE0D4),
            error = Color(0xFFF43F5E), onError = Color(0xFF4C0519),
            errorContainer = Color(0xFF881337), onErrorContainer = Color(0xFFFFE4E6),
            background = Color(0xFF0E0D0C), onBackground = Color(0xFFF3EFEA),
            surface = Color(0xFF0E0D0C), onSurface = Color(0xFFF3EFEA),
            surfaceVariant = Color(0xFF24211F), onSurfaceVariant = Color(0xFFC9BCB2),
            surfaceContainerLowest = Color(0xFF090807),
            surfaceContainerLow = Color(0xFF141211),
            surfaceContainer = Color(0xFF1C1A18),
            surfaceContainerHigh = Color(0xFF252220),
            surfaceContainerHighest = Color(0xFF302B28),
            outline = Color(0xFF6B5342), outlineVariant = Color(0xFF362C25)
        ),
        light = lightColorScheme(
            primary = Color(0xFFB45309), onPrimary = Color.White,
            primaryContainer = Color(0xFFFFEDD5), onPrimaryContainer = Color(0xFF431407),
            secondary = Color(0xFF9A3412), onSecondary = Color.White,
            secondaryContainer = Color(0xFFFEE8DC), onSecondaryContainer = Color(0xFF3F1306),
            tertiary = Color(0xFF57534E), onTertiary = Color.White,
            tertiaryContainer = Color(0xFFE7E2DC), onTertiaryContainer = Color(0xFF1C1917),
            error = Color(0xFFDC2626), onError = Color.White,
            errorContainer = Color(0xFFFEE2E2), onErrorContainer = Color(0xFF450A0A),
            background = Color(0xFFF6F2EE), onBackground = Color(0xFF1C1612),
            surface = Color(0xFFF6F2EE), onSurface = Color(0xFF1C1612),
            surfaceVariant = Color(0xFFE9E1D9), onSurfaceVariant = Color(0xFF5A4B3F),
            surfaceContainerLowest = Color(0xFFFFFFFF),
            surfaceContainerLow = Color(0xFFFAF7F4),
            surfaceContainer = Color(0xFFF2ECE6),
            surfaceContainerHigh = Color(0xFFE9E1D9),
            surfaceContainerHighest = Color(0xFFDFD4C8),
            outline = Color(0xFF9A8472), outlineVariant = Color(0xFFD2C3B5)
        ),
        accentGlowDark = Color(0xFFE08E55),
        accentGlowLight = Color(0xFFB45309)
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

    // Tema 6: Emerald Armor (Emerald #34E89E / #10E88A + Gunmetal Steel)
    CarCockpitTheme.DAYLIGHT_CRYSTAL -> CockpitPalettePair(
        dark = darkColorScheme(
            primary = Color(0xFF34E89E), onPrimary = Color(0xFF022B1B),
            primaryContainer = Color(0xFF0E4431), onPrimaryContainer = Color(0xFFD0FCE8),
            secondary = Color(0xFF10E88A), onSecondary = Color(0xFF022C1C),
            secondaryContainer = Color(0xFF0C4630), onSecondaryContainer = Color(0xFFCFFBE6),
            tertiary = Color(0xFF90A49B), onTertiary = Color(0xFF18221E),
            tertiaryContainer = Color(0xFF26332E), onTertiaryContainer = Color(0xFFDCE6E1),
            error = Color(0xFFF43F5E), onError = Color(0xFF4C0519),
            errorContainer = Color(0xFF881337), onErrorContainer = Color(0xFFFFE4E6),
            background = Color(0xFF0D1211), onBackground = Color(0xFFEAF2EE),
            surface = Color(0xFF0D1211), onSurface = Color(0xFFEAF2EE),
            surfaceVariant = Color(0xFF1E2724), onSurfaceVariant = Color(0xFFB3C3BC),
            surfaceContainerLowest = Color(0xFF080B0A),
            surfaceContainerLow = Color(0xFF121817),
            surfaceContainer = Color(0xFF18201E),
            surfaceContainerHigh = Color(0xFF212B28),
            surfaceContainerHighest = Color(0xFF2B3733),
            outline = Color(0xFF455650), outlineVariant = Color(0xFF2A3531)
        ),
        light = lightColorScheme(
            primary = Color(0xFF047857), onPrimary = Color.White,
            primaryContainer = Color(0xFFD1FAE5), onPrimaryContainer = Color(0xFF022C22),
            secondary = Color(0xFF059669), onSecondary = Color.White,
            secondaryContainer = Color(0xFFD1FAE5), onSecondaryContainer = Color(0xFF022C22),
            tertiary = Color(0xFF475550), onTertiary = Color.White,
            tertiaryContainer = Color(0xFFDFE7E4), onTertiaryContainer = Color(0xFF10201A),
            error = Color(0xFFDC2626), onError = Color.White,
            errorContainer = Color(0xFFFEE2E2), onErrorContainer = Color(0xFF450A0A),
            background = Color(0xFFF2F7F5), onBackground = Color(0xFF10201A),
            surface = Color(0xFFF2F7F5), onSurface = Color(0xFF10201A),
            surfaceVariant = Color(0xFFE0EBE6), onSurfaceVariant = Color(0xFF3E514A),
            surfaceContainerLowest = Color(0xFFFFFFFF),
            surfaceContainerLow = Color(0xFFF6FAF8),
            surfaceContainer = Color(0xFFECF3F0),
            surfaceContainerHigh = Color(0xFFE0EBE6),
            surfaceContainerHighest = Color(0xFFD3E1DC),
            outline = Color(0xFF647C73), outlineVariant = Color(0xFFBCCDC6)
        ),
        accentGlowDark = Color(0xFF34E89E),
        accentGlowLight = Color(0xFF047857)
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

    // Tema 7: Aviation HUD (Brushed Titanium + Amber / Sky Blue)
    CarCockpitTheme.AVIATION_HUD -> CockpitPalettePair(
        dark = darkColorScheme(
            primary = Color(0xFFF59E0B), onPrimary = Color(0xFF2B1600),
            primaryContainer = Color(0xFF4D2E05), onPrimaryContainer = Color(0xFFFEF3C7),
            secondary = Color(0xFF38BDF8), onSecondary = Color(0xFF002D42),
            secondaryContainer = Color(0xFF0C4A6E), onSecondaryContainer = Color(0xFFE0F2FE),
            tertiary = Color(0xFF10E88A), onTertiary = Color(0xFF022C1C),
            tertiaryContainer = Color(0xFF064E3B), onTertiaryContainer = Color(0xFFA7F3D0),
            error = Color(0xFFF43F5E), onError = Color(0xFF4C0519),
            errorContainer = Color(0xFF881337), onErrorContainer = Color(0xFFFFE4E6),
            background = Color(0xFF0C1118), onBackground = Color(0xFFEAF0F6),
            surface = Color(0xFF0C1118), onSurface = Color(0xFFEAF0F6),
            surfaceVariant = Color(0xFF1E2630), onSurfaceVariant = Color(0xFFB4C0CD),
            surfaceContainerLowest = Color(0xFF070A0F),
            surfaceContainerLow = Color(0xFF111821),
            surfaceContainer = Color(0xFF161E29),
            surfaceContainerHigh = Color(0xFF1E2836),
            surfaceContainerHighest = Color(0xFF273344),
            outline = Color(0xFF526275), outlineVariant = Color(0xFF2A3542)
        ),
        light = lightColorScheme(
            primary = Color(0xFFB45309), onPrimary = Color.White,
            primaryContainer = Color(0xFFFEF3C7), onPrimaryContainer = Color(0xFF451A03),
            secondary = Color(0xFF0284C7), onSecondary = Color.White,
            secondaryContainer = Color(0xFFE0F2FE), onSecondaryContainer = Color(0xFF0C4A6E),
            tertiary = Color(0xFF047857), onTertiary = Color.White,
            tertiaryContainer = Color(0xFFD1FAE5), onTertiaryContainer = Color(0xFF022C22),
            error = Color(0xFFDC2626), onError = Color.White,
            errorContainer = Color(0xFFFEE2E2), onErrorContainer = Color(0xFF450A0A),
            background = Color(0xFFF2F5F9), onBackground = Color(0xFF0F172A),
            surface = Color(0xFFF2F5F9), onSurface = Color(0xFF0F172A),
            surfaceVariant = Color(0xFFE2E8F0), onSurfaceVariant = Color(0xFF475569),
            surfaceContainerLowest = Color(0xFFFFFFFF),
            surfaceContainerLow = Color(0xFFF8FAFC),
            surfaceContainer = Color(0xFFEDF2F7),
            surfaceContainerHigh = Color(0xFFE2E8F0),
            surfaceContainerHighest = Color(0xFFD6DEE8),
            outline = Color(0xFF64748B), outlineVariant = Color(0xFFCBD5E1)
        ),
        accentGlowDark = Color(0xFFF59E0B),
        accentGlowLight = Color(0xFFB45309)
    )
}
