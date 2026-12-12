package com.sarama.motor.ui.theme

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
val LightBg = Color(0xFFEEF3FA)
val TextPrimaryLight = Color(0xFF0A1322)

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

val HeroOverlayTextMuted = Color(0xFFCBD5E1)
val HeroOverlayTextMutedLight = Color(0xFF334155)
val HeroScrimTop = Color(0x9E06090F)
val HeroScrimMid = Color(0x4206090F)
val HeroScrimBottom = Color(0xCC06090F)
val HeroScrimLightTop = Color(0xDCF4F8FE)
val HeroScrimLightMid = Color(0xB3E9F1FB)
val HeroScrimLightBottom = Color(0xECF7FAFF)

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
        title = "Bikora Quadrant",
        subtitle = "4-Kuadran melengkung mengelilingi dial starter krom & tick-mark",
        previewHex = 0xFF00E5FF,
        secondaryHex = 0xFFFF9800,
        defaultDensity = CockpitDensity.STANDARD
    ),
    BIKORA_RACING_AMBER(
        title = "Turbine Wing",
        subtitle = "Sayap turbin kiri-kanan mengapit dial krom + grid tombol heksagonal",
        previewHex = 0xFFFF9800,
        secondaryHex = 0xFF00E5FF,
        defaultDensity = CockpitDensity.STANDARD
    ),
    NMAX_TOURING_SLATE(
        title = "Hexagon Orbital",
        subtitle = "Hub radial 6-petal futuristik dengan tombol melengkung ergonomis",
        previewHex = 0xFF38BDF8,
        secondaryHex = 0xFF34D399,
        defaultDensity = CockpitDensity.STANDARD
    ),
    STEALTH_NIGHT_OPS(
        title = "Chrono Console",
        subtitle = "Konsol dasbor carbon 3-pod menyatu dengan panel kontrol 2×2",
        previewHex = 0xFF4ADE80,
        secondaryHex = 0xFF00E5FF,
        defaultDensity = CockpitDensity.ESSENTIAL
    ),
    GLOVE_TACTILE_HIGH_VIS(
        title = "Cyber Arc HUD",
        subtitle = "Busur ganda Mode Aman/Normal di atas dial besar bersirip HUD",
        previewHex = 0xFF06B6D4,
        secondaryHex = 0xFFFACC15,
        defaultDensity = CockpitDensity.FULL_TACTICAL
    ),
    RETRO_STREET_VOLT(
        title = "Tactical Shield",
        subtitle = "Perisai neon berlekuk besar & lega untuk sentuhan cepat harian",
        previewHex = 0xFFF43F5E,
        secondaryHex = 0xFF00E5FF,
        defaultDensity = CockpitDensity.STANDARD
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
            primary = Color(0xFF00E5FF), onPrimary = Color(0xFF00363D),
            primaryContainer = Color(0xFF004F58), onPrimaryContainer = Color(0xFFB4F7FF),
            secondary = Color(0xFF38BDF8), onSecondary = Color(0xFF003349),
            secondaryContainer = Color(0xFF0C4A6E), onSecondaryContainer = Color(0xFFE0F2FE),
            tertiary = Color(0xFF34D399), onTertiary = Color(0xFF003824),
            tertiaryContainer = Color(0xFF064E3B), onTertiaryContainer = Color(0xFFA7F3D0),
            error = Color(0xFFFF6B7A), onError = Color(0xFF5C0011),
            errorContainer = Color(0xFF7F1D1D), onErrorContainer = Color(0xFFFFDAD6),
            background = Color(0xFF090E14), onBackground = Color(0xFFE5EFF5),
            surface = Color(0xFF090E14), onSurface = Color(0xFFE5EFF5),
            surfaceVariant = Color(0xFF1E293B), onSurfaceVariant = Color(0xFFB0C4D4),
            surfaceContainerLowest = Color(0xFF05080C),
            surfaceContainerLow = Color(0xFF0F1722),
            surfaceContainer = Color(0xFF141E2B),
            surfaceContainerHigh = Color(0xFF1C2838),
            surfaceContainerHighest = Color(0xFF263549),
            outline = Color(0xFF476078), outlineVariant = Color(0xFF223244)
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
        accentGlowDark = Color(0xFF00E5FF),
        accentGlowLight = Color(0xFF006B7D)
    )

    MotorCockpitTheme.BIKORA_RACING_AMBER -> CockpitPalettePair(
        dark = darkColorScheme(
            primary = Color(0xFFFF9500), onPrimary = Color(0xFF3D1E00),
            primaryContainer = Color(0xFF663300), onPrimaryContainer = Color(0xFFFFE0B2),
            secondary = Color(0xFFFF6D3A), onSecondary = Color(0xFF4A1200),
            secondaryContainer = Color(0xFF6B2108), onSecondaryContainer = Color(0xFFFFDBD0),
            tertiary = Color(0xFF34D399), onTertiary = Color(0xFF003824),
            tertiaryContainer = Color(0xFF064E3B), onTertiaryContainer = Color(0xFFA7F3D0),
            error = Color(0xFFFF6B6B), onError = Color(0xFF5A0008),
            errorContainer = Color(0xFF7F1D1D), onErrorContainer = Color(0xFFFFDAD6),
            background = Color(0xFF120E0A), onBackground = Color(0xFFF5EAE0),
            surface = Color(0xFF120E0A), onSurface = Color(0xFFF5EAE0),
            surfaceVariant = Color(0xFF2D221A), onSurfaceVariant = Color(0xFFD4BFA8),
            surfaceContainerLowest = Color(0xFF0B0806),
            surfaceContainerLow = Color(0xFF1A140F),
            surfaceContainer = Color(0xFF211A14),
            surfaceContainerHigh = Color(0xFF2B221B),
            surfaceContainerHighest = Color(0xFF362B22),
            outline = Color(0xFF8C735B), outlineVariant = Color(0xFF3E3024)
        ),
        light = lightColorScheme(
            primary = Color(0xFFB45309), onPrimary = Color.White,
            primaryContainer = Color(0xFFFFEDD5), onPrimaryContainer = Color(0xFF431407),
            secondary = Color(0xFFC2410C), onSecondary = Color.White,
            secondaryContainer = Color(0xFFFFE4D6), onSecondaryContainer = Color(0xFF431407),
            tertiary = Color(0xFF047857), onTertiary = Color.White,
            tertiaryContainer = Color(0xFFD1FAE5), onTertiaryContainer = Color(0xFF022C22),
            error = Color(0xFFDC2626), onError = Color.White,
            errorContainer = Color(0xFFFEE2E2), onErrorContainer = Color(0xFF450A0A),
            background = Color(0xFFFDF7F0), onBackground = Color(0xFF1F160E),
            surface = Color(0xFFFDF7F0), onSurface = Color(0xFF1F160E),
            surfaceVariant = Color(0xFFEFE3D6), onSurfaceVariant = Color(0xFF574435),
            surfaceContainerLowest = Color(0xFFFFFFFF),
            surfaceContainerLow = Color(0xFFFAF3EA),
            surfaceContainer = Color(0xFFF4EAE0),
            surfaceContainerHigh = Color(0xFFECE0D3),
            surfaceContainerHighest = Color(0xFFE4D5C6),
            outline = Color(0xFF8C7560), outlineVariant = Color(0xFFD9C7B5)
        ),
        accentGlowDark = Color(0xFFFF9500),
        accentGlowLight = Color(0xFFB45309)
    )

    MotorCockpitTheme.NMAX_TOURING_SLATE -> CockpitPalettePair(
        dark = darkColorScheme(
            primary = Color(0xFF60A5FA), onPrimary = Color(0xFF07254E),
            primaryContainer = Color(0xFF1E3A5F), onPrimaryContainer = Color(0xFFDBEAFE),
            secondary = Color(0xFF94A3B8), onSecondary = Color(0xFF1E293B),
            secondaryContainer = Color(0xFF334155), onSecondaryContainer = Color(0xFFE2E8F0),
            tertiary = Color(0xFF34D399), onTertiary = Color(0xFF003824),
            tertiaryContainer = Color(0xFF064E3B), onTertiaryContainer = Color(0xFFA7F3D0),
            error = Color(0xFFF87171), onError = Color(0xFF5A0909),
            errorContainer = Color(0xFF7F1D1D), onErrorContainer = Color(0xFFFEE2E2),
            background = Color(0xFF0E141E), onBackground = Color(0xFFE6EDF6),
            surface = Color(0xFF0E141E), onSurface = Color(0xFFE6EDF6),
            surfaceVariant = Color(0xFF233044), onSurfaceVariant = Color(0xFFBAC8DA),
            surfaceContainerLowest = Color(0xFF090D14),
            surfaceContainerLow = Color(0xFF141C2A),
            surfaceContainer = Color(0xFF192334),
            surfaceContainerHigh = Color(0xFF212E43),
            surfaceContainerHighest = Color(0xFF2B3A52),
            outline = Color(0xFF647996), outlineVariant = Color(0xFF2B3B52)
        ),
        light = lightColorScheme(
            primary = Color(0xFF1D4ED8), onPrimary = Color.White,
            primaryContainer = Color(0xFFDBEAFE), onPrimaryContainer = Color(0xFF1E3A8A),
            secondary = Color(0xFF475569), onSecondary = Color.White,
            secondaryContainer = Color(0xFFE2E8F0), onSecondaryContainer = Color(0xFF0F172A),
            tertiary = Color(0xFF047857), onTertiary = Color.White,
            tertiaryContainer = Color(0xFFD1FAE5), onTertiaryContainer = Color(0xFF022C22),
            error = Color(0xFFDC2626), onError = Color.White,
            errorContainer = Color(0xFFFEE2E2), onErrorContainer = Color(0xFF450A0A),
            background = Color(0xFFF1F5FA), onBackground = Color(0xFF0F172A),
            surface = Color(0xFFF1F5FA), onSurface = Color(0xFF0F172A),
            surfaceVariant = Color(0xFFDCE4EF), onSurfaceVariant = Color(0xFF3B4B62),
            surfaceContainerLowest = Color(0xFFFFFFFF),
            surfaceContainerLow = Color(0xFFF6F9FC),
            surfaceContainer = Color(0xFFECF1F8),
            surfaceContainerHigh = Color(0xFFE2E9F2),
            surfaceContainerHighest = Color(0xFFD6DFEB),
            outline = Color(0xFF64748B), outlineVariant = Color(0xFFC5D0E0)
        ),
        accentGlowDark = Color(0xFF60A5FA),
        accentGlowLight = Color(0xFF1D4ED8)
    )

    MotorCockpitTheme.STEALTH_NIGHT_OPS -> CockpitPalettePair(
        dark = darkColorScheme(
            primary = Color(0xFF4ADE80), onPrimary = Color(0xFF052E16),
            primaryContainer = Color(0xFF14532D), onPrimaryContainer = Color(0xFFBBF7D0),
            secondary = Color(0xFF6EE7B7), onSecondary = Color(0xFF022C22),
            secondaryContainer = Color(0xFF064E3B), onSecondaryContainer = Color(0xFFD1FAE5),
            tertiary = Color(0xFF38BDF8), onTertiary = Color(0xFF082F49),
            tertiaryContainer = Color(0xFF0C4A6E), onTertiaryContainer = Color(0xFFE0F2FE),
            error = Color(0xFFFB7185), onError = Color(0xFF4C0519),
            errorContainer = Color(0xFF7F1D1D), onErrorContainer = Color(0xFFFFE4E6),
            background = Color(0xFF050709), onBackground = Color(0xFFD4E0D8),
            surface = Color(0xFF050709), onSurface = Color(0xFFD4E0D8),
            surfaceVariant = Color(0xFF141C18), onSurfaceVariant = Color(0xFF93A89B),
            surfaceContainerLowest = Color(0xFF020304),
            surfaceContainerLow = Color(0xFF0A0E0C),
            surfaceContainer = Color(0xFF0F1512),
            surfaceContainerHigh = Color(0xFF161E1A),
            surfaceContainerHighest = Color(0xFF1E2923),
            outline = Color(0xFF3D5245), outlineVariant = Color(0xFF1D2922)
        ),
        light = lightColorScheme(
            primary = Color(0xFF15803D), onPrimary = Color.White,
            primaryContainer = Color(0xFFDCFCE7), onPrimaryContainer = Color(0xFF052E16),
            secondary = Color(0xFF0F766E), onSecondary = Color.White,
            secondaryContainer = Color(0xFFCCFBF1), onSecondaryContainer = Color(0xFF042F2E),
            tertiary = Color(0xFF0369A1), onTertiary = Color.White,
            tertiaryContainer = Color(0xFFE0F2FE), onTertiaryContainer = Color(0xFF082F49),
            error = Color(0xFFBE123C), onError = Color.White,
            errorContainer = Color(0xFFFFE4E6), onErrorContainer = Color(0xFF4C0519),
            background = Color(0xFFF4F7F5), onBackground = Color(0xFF0D1711),
            surface = Color(0xFFF4F7F5), onSurface = Color(0xFF0D1711),
            surfaceVariant = Color(0xFFDEE7E1), onSurfaceVariant = Color(0xFF374C3F),
            surfaceContainerLowest = Color(0xFFFFFFFF),
            surfaceContainerLow = Color(0xFFF7FAF8),
            surfaceContainer = Color(0xFFEEF3F0),
            surfaceContainerHigh = Color(0xFFE4ECE7),
            surfaceContainerHighest = Color(0xFFD9E4DD),
            outline = Color(0xFF5D7466), outlineVariant = Color(0xFFC3D1C8)
        ),
        accentGlowDark = Color(0xFF4ADE80),
        accentGlowLight = Color(0xFF15803D)
    )

    MotorCockpitTheme.GLOVE_TACTILE_HIGH_VIS -> CockpitPalettePair(
        dark = darkColorScheme(
            primary = Color(0xFFFACC15), onPrimary = Color(0xFF1A1400),
            primaryContainer = Color(0xFF4A3B00), onPrimaryContainer = Color(0xFFFEF08A),
            secondary = Color(0xFFFB923C), onSecondary = Color(0xFF2B1000),
            secondaryContainer = Color(0xFF5C2400), onSecondaryContainer = Color(0xFFFED7AA),
            tertiary = Color(0xFF22C55E), onTertiary = Color(0xFF00240C),
            tertiaryContainer = Color(0xFF0B4620), onTertiaryContainer = Color(0xFFBBF7D0),
            error = Color(0xFFFF4D6D), onError = Color(0xFF2B000A),
            errorContainer = Color(0xFF7A001C), onErrorContainer = Color(0xFFFFD6DE),
            background = Color(0xFF080A0C), onBackground = Color(0xFFFFFFFF),
            surface = Color(0xFF080A0C), onSurface = Color(0xFFFFFFFF),
            surfaceVariant = Color(0xFF1E2229), onSurfaceVariant = Color(0xFFE2E8F0),
            surfaceContainerLowest = Color(0xFF000000),
            surfaceContainerLow = Color(0xFF111418),
            surfaceContainer = Color(0xFF181C22),
            surfaceContainerHigh = Color(0xFF222730),
            surfaceContainerHighest = Color(0xFF2D333F),
            outline = Color(0xFFFACC15), outlineVariant = Color(0xFF64748B)
        ),
        light = lightColorScheme(
            primary = Color(0xFF854D0E), onPrimary = Color.White,
            primaryContainer = Color(0xFFFEF08A), onPrimaryContainer = Color(0xFF1A1200),
            secondary = Color(0xFFC2410C), onSecondary = Color.White,
            secondaryContainer = Color(0xFFFED7AA), onSecondaryContainer = Color(0xFF2B0D00),
            tertiary = Color(0xFF15803D), onTertiary = Color.White,
            tertiaryContainer = Color(0xFFBBF7D0), onTertiaryContainer = Color(0xFF052E16),
            error = Color(0xFFB91C1C), onError = Color.White,
            errorContainer = Color(0xFFFECACA), onErrorContainer = Color(0xFF450A0A),
            background = Color(0xFFFFFFFF), onBackground = Color(0xFF000000),
            surface = Color(0xFFFFFFFF), onSurface = Color(0xFF000000),
            surfaceVariant = Color(0xFFE2E8F0), onSurfaceVariant = Color(0xFF1E293B),
            surfaceContainerLowest = Color(0xFFFFFFFF),
            surfaceContainerLow = Color(0xFFF8FAFC),
            surfaceContainer = Color(0xFFF1F5F9),
            surfaceContainerHigh = Color(0xFFE2E8F0),
            surfaceContainerHighest = Color(0xFFCBD5E1),
            outline = Color(0xFF1E293B), outlineVariant = Color(0xFF94A3B8)
        ),
        accentGlowDark = Color(0xFFFACC15),
        accentGlowLight = Color(0xFF854D0E)
    )

    MotorCockpitTheme.RETRO_STREET_VOLT -> CockpitPalettePair(
        dark = darkColorScheme(
            primary = Color(0xFFC6FF00), onPrimary = Color(0xFF1B2600),
            primaryContainer = Color(0xFF364D00), onPrimaryContainer = Color(0xFFE8FF99),
            secondary = Color(0xFF00E676), onSecondary = Color(0xFF003819),
            secondaryContainer = Color(0xFF005227), onSecondaryContainer = Color(0xFFB9F6CA),
            tertiary = Color(0xFF38BDF8), onTertiary = Color(0xFF082F49),
            tertiaryContainer = Color(0xFF0C4A6E), onTertiaryContainer = Color(0xFFE0F2FE),
            error = Color(0xFFFF5252), onError = Color(0xFF4F0000),
            errorContainer = Color(0xFF7F1D1D), onErrorContainer = Color(0xFFFFDAD6),
            background = Color(0xFF0F1117), onBackground = Color(0xFFEEF2E6),
            surface = Color(0xFF0F1117), onSurface = Color(0xFFEEF2E6),
            surfaceVariant = Color(0xFF232833), onSurfaceVariant = Color(0xFFC2CCBA),
            surfaceContainerLowest = Color(0xFF090A0E),
            surfaceContainerLow = Color(0xFF151821),
            surfaceContainer = Color(0xFF1A1E29),
            surfaceContainerHigh = Color(0xFF232836),
            surfaceContainerHighest = Color(0xFF2D3344),
            outline = Color(0xFF6B785A), outlineVariant = Color(0xFF303846)
        ),
        light = lightColorScheme(
            primary = Color(0xFF4D7C0F), onPrimary = Color.White,
            primaryContainer = Color(0xFFECFCCB), onPrimaryContainer = Color(0xFF1A2E05),
            secondary = Color(0xFF047857), onSecondary = Color.White,
            secondaryContainer = Color(0xFFD1FAE5), onSecondaryContainer = Color(0xFF022C22),
            tertiary = Color(0xFF0369A1), onTertiary = Color.White,
            tertiaryContainer = Color(0xFFE0F2FE), onTertiaryContainer = Color(0xFF082F49),
            error = Color(0xFFDC2626), onError = Color.White,
            errorContainer = Color(0xFFFEE2E2), onErrorContainer = Color(0xFF450A0A),
            background = Color(0xFFF7F8F0), onBackground = Color(0xFF14180E),
            surface = Color(0xFFF7F8F0), onSurface = Color(0xFF14180E),
            surfaceVariant = Color(0xFFE4E9D8), onSurfaceVariant = Color(0xFF414D35),
            surfaceContainerLowest = Color(0xFFFFFFFF),
            surfaceContainerLow = Color(0xFFF9FAF3),
            surfaceContainer = Color(0xFFF0F3E6),
            surfaceContainerHigh = Color(0xFFE6EBDA),
            surfaceContainerHighest = Color(0xFFDBE2CC),
            outline = Color(0xFF6E7D5C), outlineVariant = Color(0xFFC8D2B8)
        ),
        accentGlowDark = Color(0xFFC6FF00),
        accentGlowLight = Color(0xFF4D7C0F)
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
            secondary = Color(0xFFC8B89A), onSecondary = Color(0xFF2D2517),
            secondaryContainer = Color(0xFF433926), onSecondaryContainer = Color(0xFFEDE2CE),
            tertiary = Color(0xFF6EE7B7), onTertiary = Color(0xFF022C22),
            tertiaryContainer = Color(0xFF064E3B), onTertiaryContainer = Color(0xFFD1FAE5),
            error = Color(0xFFFCA5A5), onError = Color(0xFF450A0A),
            errorContainer = Color(0xFF7F1D1D), onErrorContainer = Color(0xFFFEE2E2),
            background = Color(0xFF0E0D0B), onBackground = Color(0xFFF3EFE8),
            surface = Color(0xFF0E0D0B), onSurface = Color(0xFFF3EFE8),
            surfaceVariant = Color(0xFF26231D), onSurfaceVariant = Color(0xFFCFC6B8),
            surfaceContainerLowest = Color(0xFF080706),
            surfaceContainerLow = Color(0xFF151310),
            surfaceContainer = Color(0xFF1B1915),
            surfaceContainerHigh = Color(0xFF24211C),
            surfaceContainerHighest = Color(0xFF2E2A24),
            outline = Color(0xFF7A6E5A), outlineVariant = Color(0xFF353026)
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
