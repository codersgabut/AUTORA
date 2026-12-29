package id.sarama.autora.ui.screens

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BrightnessHigh
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import id.sarama.autora.data.AppSettings
import id.sarama.autora.data.AppThemeMode
import id.sarama.autora.data.NavMenuPosition
import id.sarama.autora.network.HapticHelper

@Composable
internal fun SettingsThemeModeRow(
    context: Context,
    settings: AppSettings,
    isDark: Boolean,
    appearanceTint: Color,
    themeModeExpanded: Boolean,
    onToggleThemeModeExpanded: () -> Unit,
    onSelectThemeMode: (AppThemeMode) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onToggleThemeModeExpanded)
                .padding(vertical = 4.dp)
                .testTag("theme_mode_toggle"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SettingsIconBadge(
                icon = if (isDark) Icons.Filled.DarkMode else Icons.Filled.BrightnessHigh,
                contentDescription = "Tema Tampilan",
                tint = appearanceTint
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Tema Tampilan",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Saat ini: ${settings.themeMode.label}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = if (themeModeExpanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                contentDescription = if (themeModeExpanded) "Tutup pilihan tema ${settings.themeMode.label}" else "Buka pilihan tema ${settings.themeMode.label}",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
        }
        AnimatedVisibility(visible = themeModeExpanded) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = settings.themeMode.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                SingleChoiceSegmentedButtonRow(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    AppThemeMode.entries.forEachIndexed { index, mode ->
                        SegmentedButton(
                            shape = SegmentedButtonDefaults.itemShape(
                                index = index,
                                count = AppThemeMode.entries.size
                            ),
                            selected = settings.themeMode == mode,
                            onClick = {
                                HapticHelper.vibrateTick(context, strong = false)
                                onSelectThemeMode(mode)
                            },
                            icon = {},
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("theme_mode_${mode.name.lowercase()}"),
                            label = {
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        )
                    }
                }
            }
        }
    }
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
        icon = Icons.Filled.WbSunny,
        iconTint = appearanceTint,
        checked = settings.keepScreenOn,
        testTag = "switch_keep_screen_on",
        onCheckedChange = onToggleKeepScreenOn
    )
}

@Composable
internal fun SettingsInteractionControlsSection(
    context: Context,
    settings: AppSettings,
    isCar: Boolean,
    appearanceTint: Color,
    navMenuPositionExpanded: Boolean,
    onToggleNavMenuPositionExpanded: () -> Unit,
    onSelectNavMenuPosition: (NavMenuPosition) -> Unit,
    onToggleHaptic: (Boolean) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onToggleNavMenuPositionExpanded)
                .padding(vertical = 4.dp)
                .testTag("nav_pos_toggle"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SettingsIconBadge(
                icon = Icons.Filled.Explore,
                contentDescription = "Posisi Menu",
                tint = appearanceTint
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Posisi Menu",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Saat ini: ${settings.navMenuPosition.label}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = if (navMenuPositionExpanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                contentDescription = if (navMenuPositionExpanded) "Tutup pilihan posisi menu ${settings.navMenuPosition.label}" else "Buka pilihan posisi menu ${settings.navMenuPosition.label}",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
        }
        AnimatedVisibility(visible = navMenuPositionExpanded) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = settings.navMenuPosition.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                SingleChoiceSegmentedButtonRow(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    NavMenuPosition.entries.forEachIndexed { index, position ->
                        SegmentedButton(
                            shape = SegmentedButtonDefaults.itemShape(
                                index = index,
                                count = NavMenuPosition.entries.size
                            ),
                            selected = settings.navMenuPosition == position,
                            onClick = {
                                HapticHelper.vibrateTick(context, strong = false)
                                onSelectNavMenuPosition(position)
                            },
                            icon = {},
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("nav_pos_${position.name.lowercase()}"),
                            label = {
                                Text(
                                    text = position.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        )
                    }
                }
            }
        }
    }

    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    SettingsSwitchRow(
        title = "Getaran Sentuhan",
        subtitle = if (isCar) {
            "Getar ringan singkat saat tombol ditekan (bunyi penanda tetap dari mobil)"
        } else {
            "Getar ringan singkat saat tombol ditekan (bunyi penanda tetap dari motor)"
        },
        icon = Icons.Filled.Vibration,
        iconTint = appearanceTint,
        checked = settings.hapticEnabled,
        testTag = "switch_haptic",
        onCheckedChange = onToggleHaptic
    )
}
