package com.sarama.autora.ui.theme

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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.sarama.autora.core.designsystem.R
import com.sarama.autora.data.AccentTheme

// ============================================================================
// 1. KAMUS ISTILAH KENDARAAN (MOTOR TWO-WHEEL vs MOBIL FOUR-WHEEL CABIN)
// ============================================================================
@Immutable
data class CockpitLexicon(
    val vehicleBadge: String,
    val primaryIgnitionLabel: String,
    val engineStartLabel: String,
    val engineStopLabel: String,
    val securityLockLabel: String,
    val securityUnlockLabel: String,
    val secondaryUtilityLabel: String,
    val hazardLabel: String,
    val hornSirenLabel: String,
    val locatorLabel: String,
    val warmUpLabel: String,
    val batteryGuardLabel: String,
    val remoteRfLabel: String,
    val specialModeLabel: String
)

val MotorCockpitLexicon = CockpitLexicon(
    vehicleBadge = "MOTOR / SKUTIK",
    primaryIgnitionLabel = "Kontak ON/OFF",
    engineStartLabel = "Starter Cepat",
    engineStopLabel = "Matikan Mesin",
    securityLockLabel = "Mode Aman",
    securityUnlockLabel = "Mode Normal",
    secondaryUtilityLabel = "Buka Jok",
    hazardLabel = "Mode Senyap",
    hornSirenLabel = "Sirine / Klakson",
    locatorLabel = "Cari Motor",
    warmUpLabel = "Timer Pemanasan",
    batteryGuardLabel = "Mode Hemat Daya",
    remoteRfLabel = "Remote Fisik",
    specialModeLabel = "Mode Stang"
)

val CarCockpitLexicon = CockpitLexicon(
    vehicleBadge = "KABIN MOBIL",
    primaryIgnitionLabel = "Kontak / IGN",
    engineStartLabel = "Start Mesin",
    engineStopLabel = "Stop Mesin",
    securityLockLabel = "Kunci Pintu",
    securityUnlockLabel = "Buka Pintu",
    secondaryUtilityLabel = "AC & Audio",
    hazardLabel = "Lampu Hazard",
    hornSirenLabel = "Sirine / Cari",
    locatorLabel = "Matikan Sirine",
    warmUpLabel = "Timer Pemanasan",
    batteryGuardLabel = "Mode Aman",
    remoteRfLabel = "Remote Fisik",
    specialModeLabel = "Buka Bagasi"
)

// ============================================================================
// 2. ADAPTIVE BUTTON COMPOSITION (BASED ON REAL MOTOR vs CAR FIRMWARE FEATURES)
// ============================================================================
enum class CockpitControlId {
    // Shared core
    ENGINE_START,
    ENGINE_STOP,
    HAZARD,
    SIREN_HORN,
    LOCATOR,
    WARM_UP,
    BATTERY_SAFEGUARD,
    REMOTE_RF,
    // Motor-only (motor_actions.h + Glove + Shake)
    MOTOR_IGNITION,
    MOTOR_ANTI_THEFT,
    MOTOR_SEAT_OPEN,
    MOTOR_GLOVE_MODE,
    MOTOR_SHAKE_CONTROL,
    // Car-only (car_actions.h V4.3 X3)
    CAR_CENTRAL_LOCK,
    CAR_CENTRAL_UNLOCK,
    CAR_CLIMATE_AC,
    CAR_TRUNK_OPEN
}

@Immutable
data class CockpitControlButtonSpec(
    val id: CockpitControlId,
    val label: String,
    @DrawableRes val iconRes: Int,
    val isPrimaryAction: Boolean = false
)

/**
 * Returns the exact adaptive control button list for Motor vs Car & selected density.
 * Strict separation:
 * - Motor NEVER receives Central Lock / AC & Fan / Trunk buttons.
 * - Car NEVER receives Seat Open / Glove Mode / Shake Control buttons.
 */
fun resolveCockpitControls(
    isCarMode: Boolean,
    density: CockpitDensity
): List<CockpitControlButtonSpec> {
    if (!isCarMode) {
        val lex = MotorCockpitLexicon
        val essential = listOf(
            CockpitControlButtonSpec(CockpitControlId.MOTOR_IGNITION, lex.primaryIgnitionLabel, R.drawable.ic_motor_ignition, isPrimaryAction = true),
            CockpitControlButtonSpec(CockpitControlId.ENGINE_START, lex.engineStartLabel, R.drawable.ic_motor_start, isPrimaryAction = true),
            CockpitControlButtonSpec(CockpitControlId.ENGINE_STOP, lex.engineStopLabel, R.drawable.ic_hud_power_off, isPrimaryAction = true),
            CockpitControlButtonSpec(CockpitControlId.MOTOR_ANTI_THEFT, lex.securityLockLabel, R.drawable.ic_motor_antitheft, isPrimaryAction = true)
        )
        if (density == CockpitDensity.ESSENTIAL) return essential

        val standard = essential + listOf(
            CockpitControlButtonSpec(CockpitControlId.MOTOR_SEAT_OPEN, lex.secondaryUtilityLabel, R.drawable.ic_motor_seat_open),
            CockpitControlButtonSpec(CockpitControlId.HAZARD, lex.hazardLabel, R.drawable.ic_btn_hazard),
            CockpitControlButtonSpec(CockpitControlId.SIREN_HORN, lex.hornSirenLabel, R.drawable.ic_btn_siren_horn),
            CockpitControlButtonSpec(CockpitControlId.LOCATOR, lex.locatorLabel, R.drawable.ic_motor_radar)
        )
        if (density == CockpitDensity.STANDARD) return standard

        return standard + listOf(
            CockpitControlButtonSpec(CockpitControlId.WARM_UP, lex.warmUpLabel, R.drawable.ic_cockpit_warmup),
            CockpitControlButtonSpec(CockpitControlId.BATTERY_SAFEGUARD, lex.batteryGuardLabel, R.drawable.ic_btn_battery_saver),
            CockpitControlButtonSpec(CockpitControlId.MOTOR_SHAKE_CONTROL, "Sensor Getar / Shake", R.drawable.ic_motor_shake),
            CockpitControlButtonSpec(CockpitControlId.MOTOR_GLOVE_MODE, lex.specialModeLabel, R.drawable.ic_motor_glove)
        )
    } else {
        val lex = CarCockpitLexicon
        val essential = listOf(
            CockpitControlButtonSpec(CockpitControlId.ENGINE_START, lex.engineStartLabel, R.drawable.ic_car_start, isPrimaryAction = true),
            CockpitControlButtonSpec(CockpitControlId.ENGINE_STOP, lex.engineStopLabel, R.drawable.ic_hud_power_off, isPrimaryAction = true),
            CockpitControlButtonSpec(CockpitControlId.CAR_CENTRAL_LOCK, lex.securityLockLabel, R.drawable.ic_car_lock, isPrimaryAction = true),
            CockpitControlButtonSpec(CockpitControlId.CAR_CENTRAL_UNLOCK, lex.securityUnlockLabel, R.drawable.ic_car_unlock, isPrimaryAction = true)
        )
        if (density == CockpitDensity.ESSENTIAL) return essential

        val standard = essential + listOf(
            CockpitControlButtonSpec(CockpitControlId.CAR_CLIMATE_AC, lex.secondaryUtilityLabel, R.drawable.ic_car_climate),
            CockpitControlButtonSpec(CockpitControlId.HAZARD, lex.hazardLabel, R.drawable.ic_car_hazard),
            CockpitControlButtonSpec(CockpitControlId.SIREN_HORN, lex.hornSirenLabel, R.drawable.ic_car_siren),
            CockpitControlButtonSpec(CockpitControlId.LOCATOR, lex.locatorLabel, R.drawable.ic_motor_radar)
        )
        if (density == CockpitDensity.STANDARD) return standard

        return standard + listOf(
            CockpitControlButtonSpec(CockpitControlId.CAR_TRUNK_OPEN, lex.specialModeLabel, R.drawable.ic_car_trunk),
            CockpitControlButtonSpec(CockpitControlId.WARM_UP, lex.warmUpLabel, R.drawable.ic_cockpit_warmup),
            CockpitControlButtonSpec(CockpitControlId.BATTERY_SAFEGUARD, lex.batteryGuardLabel, R.drawable.ic_btn_battery_saver),
            CockpitControlButtonSpec(CockpitControlId.REMOTE_RF, lex.remoteRfLabel, R.drawable.ic_btn_remote_rf)
        )
    }
}

// ============================================================================
// 3. COMPOSITION LOCAL DESIGN TOKENS
// ============================================================================
@Immutable
data class CockpitDesignTokens(
    val isCarMode: Boolean,
    val isDark: Boolean,
    val motorTheme: MotorCockpitTheme,
    val carTheme: CarCockpitTheme,
    val activeThemeTitle: String,
    val density: CockpitDensity,
    val lexicon: CockpitLexicon,
    val accentGlow: Color,
    val borderStrokeDp: Dp,
    val minTouchTargetDp: Dp,
    val iconSizeDp: Dp,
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
    }
} else {
    when (theme) {
        MotorCockpitTheme.MOTOSPORT_CYAN -> R.drawable.hero_motor_quadrant_light
        MotorCockpitTheme.BIKORA_RACING_AMBER -> R.drawable.hero_motor_turbine_light
        MotorCockpitTheme.NMAX_TOURING_SLATE -> R.drawable.hero_motor_orbital_light
        MotorCockpitTheme.STEALTH_NIGHT_OPS -> R.drawable.hero_motor_chrono_light
        MotorCockpitTheme.GLOVE_TACTILE_HIGH_VIS -> R.drawable.hero_motor_cyber_light
        MotorCockpitTheme.RETRO_STREET_VOLT -> R.drawable.hero_motor_tactical_light
    }
}

fun heroDrawableForCarTheme(theme: CarCockpitTheme): Int = when (theme) {
    CarCockpitTheme.EXECUTIVE_CHAMPAGNE -> R.drawable.hero_car_champagne
    CarCockpitTheme.NORDIC_CABIN_MIST -> R.drawable.hero_car_nordic
    CarCockpitTheme.GT_GRAND_TOURER -> R.drawable.hero_car_gt
    CarCockpitTheme.MIDNIGHT_LOUNGE -> R.drawable.hero_car_midnight
    CarCockpitTheme.DAYLIGHT_CRYSTAL -> R.drawable.hero_car_daylight
    CarCockpitTheme.URBAN_EV_MINIMAL -> R.drawable.hero_car_urban_ev
}

fun buildCockpitDesignTokens(
    isCarMode: Boolean,
    darkTheme: Boolean,
    motorTheme: MotorCockpitTheme,
    carTheme: CarCockpitTheme
): CockpitDesignTokens {
    val pair = if (isCarMode) carPaletteFor(carTheme) else motorPaletteFor(motorTheme)
    val isHighVisGlove = !isCarMode && motorTheme == MotorCockpitTheme.GLOVE_TACTILE_HIGH_VIS
    val heroRes = if (isCarMode) {
        heroDrawableForCarTheme(carTheme)
    } else {
        heroDrawableForMotorTheme(motorTheme, darkTheme = darkTheme)
    }
    return CockpitDesignTokens(
        isCarMode = isCarMode,
        isDark = darkTheme,
        motorTheme = motorTheme,
        carTheme = carTheme,
        activeThemeTitle = if (isCarMode) carTheme.title else motorTheme.title,
        density = if (isCarMode) carTheme.defaultDensity else motorTheme.defaultDensity,
        lexicon = if (isCarMode) CarCockpitLexicon else MotorCockpitLexicon,
        accentGlow = if (darkTheme) pair.accentGlowDark else pair.accentGlowLight,
        borderStrokeDp = when {
            isHighVisGlove -> 2.dp
            isCarMode -> 1.dp
            else -> 1.25.dp
        },
        minTouchTargetDp = when {
            isHighVisGlove -> 64.dp
            isCarMode -> 52.dp
            else -> 56.dp
        },
        iconSizeDp = when {
            isHighVisGlove -> 28.dp
            isCarMode -> 22.dp
            else -> 24.dp
        },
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
// 4. LEGACY ACCENT MIGRATION HELPER & MAIN COMPOSE THEME ENTRY POINT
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

    val highVisBoost = !isCarMode && (
        resolvedMotorTheme == MotorCockpitTheme.GLOVE_TACTILE_HIGH_VIS ||
            resolvedMotorTheme == MotorCockpitTheme.RETRO_STREET_VOLT
        )
    val typography = remember(isCarMode, highVisBoost) {
        buildCockpitTypography(isCarMode = isCarMode, highVisBoost = highVisBoost)
    }
    val shapes = remember(isCarMode, resolvedMotorTheme) {
        when {
            isCarMode -> CarCabinShapes
            resolvedMotorTheme == MotorCockpitTheme.GLOVE_TACTILE_HIGH_VIS -> MotorGloveHighVisShapes
            else -> MotorSportShapes
        }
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
