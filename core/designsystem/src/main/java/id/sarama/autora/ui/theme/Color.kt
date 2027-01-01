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
// 2. MULTI-VEHICLE 3-THEME ADAPTIVE PALETTE ENUMS (3 MOTOR + 3 CAR)
// ============================================================================
enum class MotorCockpitTheme(
    val title: String
) {
    MOTOSPORT_CYAN("Cyber Halo"),
    NMAX_TOURING_SLATE("Quadrant Gauge"),
    STEALTH_NIGHT_OPS("Carbon Console");

    companion object {
        fun fromStored(value: String?): MotorCockpitTheme =
            entries.firstOrNull { it.name == value } ?: MOTOSPORT_CYAN
    }
}

enum class CarCockpitTheme(
    val title: String
) {
    EXECUTIVE_CHAMPAGNE("Executive Champagne"),
    GT_GRAND_TOURER("Copper Armor"),
    MIDNIGHT_LOUNGE("Cyan Quadrant");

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
// 3. 3 MOTOR COLOR SCHEMES (LIGHT & DARK)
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
}

// ============================================================================
// 4. 3 CAR COLOR SCHEMES (LIGHT & DARK)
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
}
