package id.sarama.autora.feature.car

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * Tema 2 Mobil (Ref: 1798359606263.jpg) — COPPER ARMOR
 * Plat armor berpaku keling dengan aksen tembaga/bronze hangat, bracket bumper samping
 * bercahaya amber, 4 sayap cekung memeluk dial gear 12-gigi, dan plat tombol bevel ganda.
 */
@Composable
internal fun CarGrandTourerCockpit(
    state: CarCockpitState,
    palette: CarCockpitPalette,
    callbacks: CarCockpitCallbacks,
    onOpenSecuritySheet: () -> Unit = {}
) {
    val isDark = palette.isDark
    val armor = if (isDark) {
        ArmoredGearPalette(
            accent = Color(0xFFE08E55),
            glow = Color(0xFFFF9E4F),
            glowSecondary = Color(0xFFF59E0B),
            plateTop = Color(0xFF332D29),
            plateBottom = Color(0xFF1F1B19),
            plateFrame = Color(0xFF56473D),
            frameHighlight = Color(0xFF9E7B61).copy(alpha = 0.58f),
            bracketFillTop = Color(0xFF3B3029),
            bracketFillBottom = Color(0xFF211B17),
            bracketRim = Color(0xFF8C6245),
            gearBezel = Color(0xFF8C5B3A),
            rivetTint = Color(0xFFC47A46),
            activeFillTop = Color(0xFFD9874E),
            activeFillBottom = Color(0xFF8E4D24),
            activeContentTint = Color(0xFFFFF8F2)
        )
    } else {
        ArmoredGearPalette(
            accent = Color(0xFFB45309),
            glow = Color(0xFFD97706),
            glowSecondary = Color(0xFF9A3412),
            plateTop = Color(0xFFF2ECE6),
            plateBottom = Color(0xFFE0D5CA),
            plateFrame = Color(0xFFBBA896),
            frameHighlight = Color.White.copy(alpha = 0.78f),
            bracketFillTop = Color(0xFFE8DDD2),
            bracketFillBottom = Color(0xFFD1C0AF),
            bracketRim = Color(0xFFAC7F5A),
            gearBezel = Color(0xFFAE7952),
            rivetTint = Color(0xFF9E653B),
            activeFillTop = Color(0xFFD97706),
            activeFillBottom = Color(0xFF9A450A),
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
