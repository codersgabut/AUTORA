package id.sarama.autora.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import id.sarama.autora.data.AppSettings
import id.sarama.autora.data.AppThemeMode
import id.sarama.autora.ui.theme.CarCockpitTheme
import id.sarama.autora.ui.theme.MotorCockpitTheme

@Composable
internal fun SettingsCockpitStyleRow(
    settings: AppSettings,
    isCar: Boolean,
    appearanceTint: Color,
    onSelectMotorTheme: (MotorCockpitTheme) -> Unit,
    onSelectCarTheme: (CarCockpitTheme) -> Unit
) {
    if (isCar) {
        SettingsOptionRow(
            title = "Gaya Kokpit Mobil",
            value = settings.carTheme.title,
            icon = SettingsIcons.cockpitStyle,
            iconTint = appearanceTint,
            testTag = "cockpit_style_toggle",
            options = CarCockpitTheme.entries.map {
                SettingsOption(it, it.title, testTag = "cockpit_car_${it.name.lowercase()}")
            },
            selected = settings.carTheme,
            onSelect = onSelectCarTheme
        )
    } else {
        SettingsOptionRow(
            title = "Gaya Kokpit Motor",
            value = settings.motorTheme.title,
            icon = SettingsIcons.cockpitStyle,
            iconTint = appearanceTint,
            testTag = "cockpit_style_toggle",
            options = MotorCockpitTheme.entries.map {
                SettingsOption(it, it.title, testTag = "cockpit_motor_${it.name.lowercase()}")
            },
            selected = settings.motorTheme,
            onSelect = onSelectMotorTheme
        )
    }
}

@Composable
internal fun SettingsThemeModeRow(
    settings: AppSettings,
    isDark: Boolean,
    appearanceTint: Color,
    onSelectThemeMode: (AppThemeMode) -> Unit
) {
    SettingsOptionRow(
        title = "Tema Tampilan",
        value = settings.themeMode.label,
        icon = if (isDark) SettingsIcons.darkTheme else SettingsIcons.lightTheme,
        iconTint = appearanceTint,
        testTag = "theme_mode_toggle",
        options = AppThemeMode.entries.map {
            SettingsOption(it, it.label, it.description, "theme_mode_${it.name.lowercase()}")
        },
        selected = settings.themeMode,
        onSelect = onSelectThemeMode
    )
}

@Composable
internal fun SettingsInteractionControlsSection(
    settings: AppSettings,
    isCar: Boolean,
    appearanceTint: Color,
    onToggleHaptic: (Boolean) -> Unit
) {
    SettingsSwitchRow(
        title = "Getaran Sentuhan",
        subtitle = if (isCar) {
            "Getar ringan singkat saat tombol ditekan (bunyi penanda tetap dari mobil)"
        } else {
            "Getar ringan singkat saat tombol ditekan (bunyi penanda tetap dari motor)"
        },
        icon = SettingsIcons.touchHaptic,
        iconTint = appearanceTint,
        checked = settings.hapticEnabled,
        testTag = "switch_haptic",
        onCheckedChange = onToggleHaptic
    )
}
