package id.sarama.autora.feature.car

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * Tema 6 Mobil (Ref: 1798360706467.jpg) — EMERALD ARMOR
 * Plat armor gunmetal berpaku keling dengan aksen emerald terang, bracket bumper samping
 * bercahaya emerald, 4 sayap cekung memeluk dial gear 12-gigi, dan plat tombol bevel ganda.
 */
@Composable
internal fun CarDaylightCrystalCockpit(
    state: CarCockpitState,
    palette: CarCockpitPalette,
    callbacks: CarCockpitCallbacks,
    onOpenSecuritySheet: () -> Unit = {}
) {
    val isDark = palette.isDark
    val armor = if (isDark) {
        ArmoredGearPalette(
            accent = Color(0xFF34E89E),
            glow = Color(0xFF10E88A),
            glowSecondary = Color(0xFF22C55E),
            plateTop = Color(0xFF2C3432),
            plateBottom = Color(0xFF191F1D),
            plateFrame = Color(0xFF495752),
            frameHighlight = Color(0xFF9FB0A9).copy(alpha = 0.48f),
            bracketFillTop = Color(0xFF333D3A),
            bracketFillBottom = Color(0xFF1B2220),
            bracketRim = Color(0xFF566862),
            gearBezel = Color(0xFF4E5B56),
            rivetTint = Color(0xFF7D9189),
            activeFillTop = Color(0xFF28B87E),
            activeFillBottom = Color(0xFF116B48),
            activeContentTint = Color(0xFFF3FFF9)
        )
    } else {
        ArmoredGearPalette(
            accent = Color(0xFF047857),
            glow = Color(0xFF059669),
            glowSecondary = Color(0xFF0D9488),
            plateTop = Color(0xFFEAF1EE),
            plateBottom = Color(0xFFD5E1DC),
            plateFrame = Color(0xFFA2B3AC),
            frameHighlight = Color.White.copy(alpha = 0.80f),
            bracketFillTop = Color(0xFFDEE8E3),
            bracketFillBottom = Color(0xFFC4D3CD),
            bracketRim = Color(0xFF7F968D),
            gearBezel = Color(0xFF83968E),
            rivetTint = Color(0xFF647870),
            activeFillTop = Color(0xFF059669),
            activeFillBottom = Color(0xFF045940),
            activeContentTint = Color.White
        )
    }
    CarArmoredGearCockpit(
        state = state,
        palette = palette,
        armor = armor,
        callbacks = callbacks,
        onOpenSecuritySheet = onOpenSecuritySheet
    )
}
