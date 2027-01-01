package id.sarama.autora

import androidx.compose.ui.graphics.luminance
import id.sarama.autora.ui.theme.CarCockpitTheme
import id.sarama.autora.ui.theme.MotorCockpitTheme
import id.sarama.autora.ui.theme.buildCockpitDesignTokens
import id.sarama.autora.ui.theme.carPaletteFor
import id.sarama.autora.ui.theme.motorPaletteFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MultiVehicleThemeSystemTest {

    @Test
    fun allThreeMotorAndThreeCarThemesHaveDistinctDarkAndLightLuminance() {
        assertEquals(3, MotorCockpitTheme.entries.size)
        assertEquals(3, CarCockpitTheme.entries.size)

        MotorCockpitTheme.entries.forEach { theme ->
            val p = motorPaletteFor(theme)
            assertTrue("Motor ${theme.name} dark bg must be dark", p.dark.background.luminance() < 0.20f)
            assertTrue("Motor ${theme.name} light bg must be light", p.light.background.luminance() > 0.75f)
        }
        CarCockpitTheme.entries.forEach { theme ->
            val p = carPaletteFor(theme)
            assertTrue("Car ${theme.name} dark bg must be dark", p.dark.background.luminance() < 0.20f)
            assertTrue("Car ${theme.name} light bg must be light", p.light.background.luminance() > 0.75f)
        }
    }

    @Test
    fun removedStoredThemesFallbackToDefaults() {
        assertEquals(MotorCockpitTheme.MOTOSPORT_CYAN, MotorCockpitTheme.fromStored("BIKORA_RACING_AMBER"))
        assertEquals(CarCockpitTheme.EXECUTIVE_CHAMPAGNE, CarCockpitTheme.fromStored("AVIATION_HUD"))
    }

    @Test
    fun heroDrawablesAdaptToVehicleAndLightDarkMode() {
        val motorExpectedDark = mapOf(
            MotorCockpitTheme.MOTOSPORT_CYAN to id.sarama.autora.core.designsystem.R.drawable.hero_motor_quadrant,
            MotorCockpitTheme.NMAX_TOURING_SLATE to id.sarama.autora.core.designsystem.R.drawable.hero_motor_orbital,
            MotorCockpitTheme.STEALTH_NIGHT_OPS to id.sarama.autora.core.designsystem.R.drawable.hero_motor_chrono
        )
        val motorExpectedLight = mapOf(
            MotorCockpitTheme.MOTOSPORT_CYAN to id.sarama.autora.core.designsystem.R.drawable.hero_motor_quadrant_light,
            MotorCockpitTheme.NMAX_TOURING_SLATE to id.sarama.autora.core.designsystem.R.drawable.hero_motor_orbital_light,
            MotorCockpitTheme.STEALTH_NIGHT_OPS to id.sarama.autora.core.designsystem.R.drawable.hero_motor_chrono_light
        )
        val carExpectedDark = mapOf(
            CarCockpitTheme.EXECUTIVE_CHAMPAGNE to id.sarama.autora.core.designsystem.R.drawable.hero_car_champagne,
            CarCockpitTheme.GT_GRAND_TOURER to id.sarama.autora.core.designsystem.R.drawable.hero_car_gt,
            CarCockpitTheme.MIDNIGHT_LOUNGE to id.sarama.autora.core.designsystem.R.drawable.hero_car_midnight
        )
        val carExpectedLight = mapOf(
            CarCockpitTheme.EXECUTIVE_CHAMPAGNE to id.sarama.autora.core.designsystem.R.drawable.hero_car_champagne_light,
            CarCockpitTheme.GT_GRAND_TOURER to id.sarama.autora.core.designsystem.R.drawable.hero_car_gt_light,
            CarCockpitTheme.MIDNIGHT_LOUNGE to id.sarama.autora.core.designsystem.R.drawable.hero_car_midnight_light
        )

        val resolvedDrawables = mutableSetOf<Int>()
        MotorCockpitTheme.entries.forEach { theme ->
            val dark = buildCockpitDesignTokens(false, true, theme, CarCockpitTheme.EXECUTIVE_CHAMPAGNE)
            val light = buildCockpitDesignTokens(false, false, theme, CarCockpitTheme.EXECUTIVE_CHAMPAGNE)
            assertEquals(motorExpectedDark[theme], dark.heroDrawableRes)
            assertEquals(motorExpectedLight[theme], light.heroDrawableRes)
            assertNotEquals(dark.heroDrawableRes, light.heroDrawableRes)
            resolvedDrawables += dark.heroDrawableRes
            resolvedDrawables += light.heroDrawableRes
        }
        CarCockpitTheme.entries.forEach { theme ->
            val dark = buildCockpitDesignTokens(true, true, MotorCockpitTheme.MOTOSPORT_CYAN, theme)
            val light = buildCockpitDesignTokens(true, false, MotorCockpitTheme.MOTOSPORT_CYAN, theme)
            assertEquals(carExpectedDark[theme], dark.heroDrawableRes)
            assertEquals(carExpectedLight[theme], light.heroDrawableRes)
            assertNotEquals(dark.heroDrawableRes, light.heroDrawableRes)
            resolvedDrawables += dark.heroDrawableRes
            resolvedDrawables += light.heroDrawableRes
        }

        assertEquals(12, resolvedDrawables.size)
    }
}
