package id.sarama.autora.ui.screens

import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import id.sarama.autora.data.AppSettings
import id.sarama.autora.data.AppThemeMode
import id.sarama.autora.data.NavMenuPosition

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
internal fun SettingsKeepScreenOnRow(
    settings: AppSettings,
    isCar: Boolean,
    appearanceTint: Color,
    onToggleKeepScreenOn: (Boolean) -> Unit
) {
    SettingsSwitchRow(
        title = "Layar Tetap Menyala",
        subtitle = if (isCar) {
            "Layar tidak redup saat ponsel terpasang di dasbor mobil"
        } else {
            "Layar tidak redup saat ponsel terpasang di stang motor"
        },
        icon = SettingsIcons.keepScreenOn,
        iconTint = appearanceTint,
        checked = settings.keepScreenOn,
        testTag = "switch_keep_screen_on",
        onCheckedChange = onToggleKeepScreenOn
    )
}

@Composable
internal fun SettingsInteractionControlsSection(
    settings: AppSettings,
    isCar: Boolean,
    appearanceTint: Color,
    onSelectNavMenuPosition: (NavMenuPosition) -> Unit,
    onToggleHaptic: (Boolean) -> Unit
) {
    SettingsOptionRow(
        title = "Posisi Menu",
        value = settings.navMenuPosition.label,
        icon = SettingsIcons.menuPosition,
        iconTint = appearanceTint,
        testTag = "nav_pos_toggle",
        options = NavMenuPosition.entries.map {
            SettingsOption(it, it.label, it.description, "nav_pos_${it.name.lowercase()}")
        },
        selected = settings.navMenuPosition,
        onSelect = onSelectNavMenuPosition
    )
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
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
