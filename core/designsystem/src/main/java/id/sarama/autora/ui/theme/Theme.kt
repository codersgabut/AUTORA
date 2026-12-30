package id.sarama.autora.ui.theme

import android.app.Activity
import androidx.annotation.DrawableRes
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import id.sarama.autora.core.designsystem.R
import id.sarama.autora.data.AccentTheme

// ============================================================================
// COMPOSITION LOCAL DESIGN TOKENS
// ============================================================================
@Immutable
data class CockpitDesignTokens(
    val isCarMode: Boolean,
    val isDark: Boolean,
    val motorTheme: MotorCockpitTheme,
    val carTheme: CarCockpitTheme,
    val activeThemeTitle: String,
    val accentGlow: Color,
    @DrawableRes val heroDrawableRes: Int
)

fun heroDrawableForMotorTheme(
    theme: MotorCockpitTheme,
    darkTheme: Boolean = true
): Int = if (darkTheme) {
    when (theme) {
        MotorCockpitTheme.MOTOSPORT_CYAN -> R.drawable.hero_motor_quadrant
        MotorCockpitTheme.BIKORA_RACING_AMBER -> R.drawable.hero_motor_turbine
        MotorCockpitTheme.NMAX_TOURING_SLATE -> R.drawable.hero_motor_orbital
        MotorCockpitTheme.STEALTH_NIGHT_OPS -> R.drawable.hero_motor_chrono
        MotorCockpitTheme.GLOVE_TACTILE_HIGH_VIS -> R.drawable.hero_motor_cyber
        MotorCockpitTheme.RETRO_STREET_VOLT -> R.drawable.hero_motor_tactical
        MotorCockpitTheme.SUPERBIKE_TFT -> R.drawable.hero_motor_cyber
    }
} else {
    when (theme) {
        MotorCockpitTheme.MOTOSPORT_CYAN -> R.drawable.hero_motor_quadrant_light
        MotorCockpitTheme.BIKORA_RACING_AMBER -> R.drawable.hero_motor_turbine_light
        MotorCockpitTheme.NMAX_TOURING_SLATE -> R.drawable.hero_motor_orbital_light
        MotorCockpitTheme.STEALTH_NIGHT_OPS -> R.drawable.hero_motor_chrono_light
        MotorCockpitTheme.GLOVE_TACTILE_HIGH_VIS -> R.drawable.hero_motor_cyber_light
        MotorCockpitTheme.RETRO_STREET_VOLT -> R.drawable.hero_motor_tactical_light
        MotorCockpitTheme.SUPERBIKE_TFT -> R.drawable.hero_motor_cyber_light
    }
}

fun heroDrawableForCarTheme(
    theme: CarCockpitTheme,
    darkTheme: Boolean = true
): Int = if (darkTheme) {
    when (theme) {
        CarCockpitTheme.EXECUTIVE_CHAMPAGNE -> R.drawable.hero_car_champagne
        CarCockpitTheme.NORDIC_CABIN_MIST -> R.drawable.hero_car_nordic
        CarCockpitTheme.GT_GRAND_TOURER -> R.drawable.hero_car_gt
        CarCockpitTheme.MIDNIGHT_LOUNGE -> R.drawable.hero_car_midnight
        CarCockpitTheme.DAYLIGHT_CRYSTAL -> R.drawable.hero_car_daylight
        CarCockpitTheme.URBAN_EV_MINIMAL -> R.drawable.hero_car_urban_ev
        CarCockpitTheme.AVIATION_HUD -> R.drawable.hero_car_gt
    }
} else {
    when (theme) {
        CarCockpitTheme.EXECUTIVE_CHAMPAGNE -> R.drawable.hero_car_champagne_light
        CarCockpitTheme.NORDIC_CABIN_MIST -> R.drawable.hero_car_nordic_light
        CarCockpitTheme.GT_GRAND_TOURER -> R.drawable.hero_car_gt_light
        CarCockpitTheme.MIDNIGHT_LOUNGE -> R.drawable.hero_car_midnight_light
        CarCockpitTheme.DAYLIGHT_CRYSTAL -> R.drawable.hero_car_daylight_light
        CarCockpitTheme.URBAN_EV_MINIMAL -> R.drawable.hero_car_urban_ev_light
        CarCockpitTheme.AVIATION_HUD -> R.drawable.hero_car_gt_light
    }
}

fun buildCockpitDesignTokens(
    isCarMode: Boolean,
    darkTheme: Boolean,
    motorTheme: MotorCockpitTheme,
    carTheme: CarCockpitTheme
): CockpitDesignTokens {
    val pair = if (isCarMode) carPaletteFor(carTheme) else motorPaletteFor(motorTheme)
    val heroRes = if (isCarMode) {
        heroDrawableForCarTheme(carTheme, darkTheme = darkTheme)
    } else {
        heroDrawableForMotorTheme(motorTheme, darkTheme = darkTheme)
    }
    return CockpitDesignTokens(
        isCarMode = isCarMode,
        isDark = darkTheme,
        motorTheme = motorTheme,
        carTheme = carTheme,
        activeThemeTitle = if (isCarMode) carTheme.title else motorTheme.title,
        accentGlow = if (darkTheme) pair.accentGlowDark else pair.accentGlowLight,
        heroDrawableRes = heroRes
    )
}

val LocalCockpitDesignTokens = staticCompositionLocalOf {
    buildCockpitDesignTokens(
        isCarMode = false,
        darkTheme = true,
        motorTheme = MotorCockpitTheme.MOTOSPORT_CYAN,
        carTheme = CarCockpitTheme.EXECUTIVE_CHAMPAGNE
    )
}

// ============================================================================
// LEGACY ACCENT MIGRATION HELPER & MAIN COMPOSE THEME ENTRY POINT
// ============================================================================
fun AccentTheme.toMotorCockpitTheme(): MotorCockpitTheme = when (this) {
    AccentTheme.CYAN, AccentTheme.DYNAMIC -> MotorCockpitTheme.MOTOSPORT_CYAN
    AccentTheme.AMBER -> MotorCockpitTheme.BIKORA_RACING_AMBER
    AccentTheme.BLUE -> MotorCockpitTheme.NMAX_TOURING_SLATE
    AccentTheme.GREEN -> MotorCockpitTheme.STEALTH_NIGHT_OPS
    AccentTheme.RED -> MotorCockpitTheme.RETRO_STREET_VOLT
}

fun AccentTheme.toCarCockpitTheme(): CarCockpitTheme = when (this) {
    AccentTheme.AMBER, AccentTheme.DYNAMIC -> CarCockpitTheme.EXECUTIVE_CHAMPAGNE
    AccentTheme.BLUE -> CarCockpitTheme.NORDIC_CABIN_MIST
    AccentTheme.GREEN -> CarCockpitTheme.GT_GRAND_TOURER
    AccentTheme.RED -> CarCockpitTheme.MIDNIGHT_LOUNGE
    AccentTheme.CYAN -> CarCockpitTheme.URBAN_EV_MINIMAL
}

fun resolveCockpitColorScheme(
    isCarMode: Boolean,
    darkTheme: Boolean,
    motorTheme: MotorCockpitTheme,
    carTheme: CarCockpitTheme
): ColorScheme {
    val pair = if (isCarMode) carPaletteFor(carTheme) else motorPaletteFor(motorTheme)
    return if (darkTheme) pair.dark else pair.light
}

@Composable
fun WifiMotorTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    isCarMode: Boolean = false,
    motorTheme: MotorCockpitTheme = MotorCockpitTheme.MOTOSPORT_CYAN,
    carTheme: CarCockpitTheme = CarCockpitTheme.EXECUTIVE_CHAMPAGNE,
    accentTheme: AccentTheme? = null,
    content: @Composable () -> Unit
) {
    val resolvedMotorTheme = if (accentTheme != null && motorTheme == MotorCockpitTheme.MOTOSPORT_CYAN && accentTheme != AccentTheme.DYNAMIC) {
        accentTheme.toMotorCockpitTheme()
    } else {
        motorTheme
    }
    val resolvedCarTheme = if (accentTheme != null && carTheme == CarCockpitTheme.EXECUTIVE_CHAMPAGNE && accentTheme != AccentTheme.DYNAMIC) {
        accentTheme.toCarCockpitTheme()
    } else {
        carTheme
    }

    val colorScheme = remember(isCarMode, darkTheme, resolvedMotorTheme, resolvedCarTheme) {
        resolveCockpitColorScheme(
            isCarMode = isCarMode,
            darkTheme = darkTheme,
            motorTheme = resolvedMotorTheme,
            carTheme = resolvedCarTheme
        )
    }

    val tokens = remember(isCarMode, darkTheme, resolvedMotorTheme, resolvedCarTheme) {
        buildCockpitDesignTokens(
            isCarMode = isCarMode,
            darkTheme = darkTheme,
            motorTheme = resolvedMotorTheme,
            carTheme = resolvedCarTheme
        )
    }

    val typography = remember(isCarMode) {
        buildCockpitTypography(highVisBoost = false)
    }
    val shapes = remember(isCarMode) {
        if (isCarMode) CarCabinShapes else MotorSportShapes
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !darkTheme
                    isAppearanceLightNavigationBars = !darkTheme
                }
            }
        }
    }

    CompositionLocalProvider(LocalCockpitDesignTokens provides tokens) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = shapes,
            content = content
        )
    }
}

@Composable
fun isCockpitDarkTheme(): Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f
