package id.sarama.autora.ui.screens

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
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.SettingsRemote
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import id.sarama.autora.data.MotorAction
import id.sarama.autora.network.ModuleTelemetryParser
import id.sarama.autora.viewmodel.FirmwareCapabilities
import id.sarama.autora.viewmodel.WifiMotorUiState

internal fun shouldShowTechnicianSection(
    isCar: Boolean,
    capabilities: FirmwareCapabilities,
    moduleTempHigh: Boolean,
    lastAlarmReason: String?,
    moduleResetReason: String?
): Boolean {
    if (!isCar) return true
    val hasTempWarning = capabilities.hasTempSensor && moduleTempHigh
    val hasLastAlarm = capabilities.hasLastAlarmReason &&
        ModuleTelemetryParser.formatLastAlarmReason(lastAlarmReason) != null
    val hasResetReason = ModuleTelemetryParser.formatResetReason(moduleResetReason) != null
    return hasTempWarning || hasLastAlarm || hasResetReason
}

@Composable
internal fun CarVehicleFeaturesSettingsCard(
    uiState: WifiMotorUiState,
    securityTint: Color,
    warningTint: Color,
    onExecuteCarAction: (MotorAction) -> Unit,
    onToggleSilenceMode: () -> Unit,
    onToggleRemoteFisik: () -> Unit,
    onToggleValetMode: () -> Unit
) {
    val settings = uiState.settings
    val isCarLive = uiState.isModuleConnected || uiState.isWebSocketConnected
    val offlineHint = "Sambungkan ke modul mobil untuk mengubah pengaturan ini."
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "FITUR KENDARAAN MOBIL",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        GroupedSettingsPanel {
            SettingsSwitchRow(
                title = "Keyless / Proximity Mobil",
                subtitle = if (isCarLive) {
                    "Otomatis membuka kunci saat HP mendekat & mengunci saat menjauh"
                } else offlineHint,
                icon = Icons.Filled.Key,
                iconTint = if (isCarLive && settings.autoStartEnabled) securityTint else MaterialTheme.colorScheme.onSurfaceVariant,
                checked = settings.autoStartEnabled,
                hardwareLocked = !isCarLive,
                testTag = "switch_car_proximity",
                onCheckedChange = { enabled ->
                    onExecuteCarAction(
                        if (enabled) MotorAction.CAR_PROXIMITY_ON
                        else MotorAction.CAR_PROXIMITY_OFF
                    )
                }
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
            SettingsSwitchRow(
                title = "Kunci Otomatis Rem",
                subtitle = if (isCarLive) {
                    "Mengunci pintu otomatis saat pedal rem diinjak 2× ketika mesin hidup"
                } else offlineHint,
                icon = Icons.Filled.Lock,
                iconTint = if (isCarLive && uiState.carAutoLockRemOn) securityTint else MaterialTheme.colorScheme.onSurfaceVariant,
                checked = uiState.carAutoLockRemOn,
                hardwareLocked = !isCarLive,
                testTag = "switch_car_autolock_brake",
                onCheckedChange = { enabled ->
                    onExecuteCarAction(
                        if (enabled) MotorAction.CAR_AUTOLOCK_ON
                        else MotorAction.CAR_AUTOLOCK_OFF
                    )
                }
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
            SettingsSwitchRow(
                title = "Mode Senyap",
                subtitle = if (isCarLive) {
                    "Bisukan suara beep konfirmasi saat kunci/buka pintu"
                } else offlineHint,
                icon = Icons.Filled.Tune,
                iconTint = if (isCarLive && settings.silenceMode) warningTint else MaterialTheme.colorScheme.onSurfaceVariant,
                checked = settings.silenceMode,
                hardwareLocked = !isCarLive,
                testTag = "switch_car_silence",
                onCheckedChange = { enabled ->
                    if (enabled != settings.silenceMode) onToggleSilenceMode()
                }
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
            SettingsSwitchRow(
                title = "Remote Fisik 433 MHz",
                subtitle = if (isCarLive) {
                    "Izinkan atau matikan sementara penerimaan sinyal remote fisik"
                } else offlineHint,
                icon = Icons.Filled.SettingsRemote,
                iconTint = if (isCarLive && uiState.remoteFisikOn) securityTint else warningTint,
                checked = uiState.remoteFisikOn,
                hardwareLocked = !isCarLive,
                testTag = "switch_car_remote_rf",
                onCheckedChange = { enabled ->
                    if (enabled != uiState.remoteFisikOn) onToggleRemoteFisik()
                }
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
            SettingsSwitchRow(
                title = "Mode Bengkel (Valet)",
                subtitle = if (isCarLive) {
                    "Nonaktifkan sementara alarm & immobilizer saat mobil diservis (auto-off 4 jam)"
                } else offlineHint,
                icon = Icons.Filled.WarningAmber,
                iconTint = if (isCarLive && settings.valetModeEnabled) warningTint else MaterialTheme.colorScheme.onSurfaceVariant,
                checked = settings.valetModeEnabled,
                hardwareLocked = !isCarLive,
                testTag = "switch_car_valet",
                onCheckedChange = { enabled ->
                    if (enabled != settings.valetModeEnabled) onToggleValetMode()
                }
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
            SettingsSwitchRow(
                title = "Lampu Hazard (Manual)",
                subtitle = if (isCarLive) {
                    "Disimpan di Setelan agar tidak kepencet di kokpit; ketuk badge berkedip di kokpit untuk mematikan"
                } else offlineHint,
                icon = Icons.Filled.WarningAmber,
                iconTint = if (uiState.carHazardOn) warningTint else MaterialTheme.colorScheme.onSurfaceVariant,
                checked = uiState.carHazardOn,
                hardwareLocked = !isCarLive,
                testTag = "switch_car_hazard",
                onCheckedChange = { enabled ->
                    if (enabled != uiState.carHazardOn) {
                        onExecuteCarAction(MotorAction.CAR_HAZARD_TOGGLE)
                    }
                }
            )
        }
    }
}

@Composable
internal fun TechnicianDiagnosticsSettingsCard(
    isCar: Boolean,
    uiState: WifiMotorUiState,
    capabilities: FirmwareCapabilities,
    connectionTint: Color,
    warningTint: Color,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    batteryCalExpanded: Boolean,
    onToggleBatteryCalExpanded: () -> Unit,
    onSaveBatteryOffsetMv: (Int) -> Unit
) {
    GroupedSettingsPanel {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onToggleExpanded)
                .padding(vertical = 4.dp)
                .testTag("tech_options_toggle"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SettingsIconBadge(
                    icon = Icons.Filled.Tune,
                    contentDescription = "Opsi Teknisi & Diagnostik",
                    tint = if (uiState.moduleTempHigh) warningTint else connectionTint
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Opsi Teknisi & Diagnostik",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (!isCar) {
                            "Kalibrasi tegangan aki & info diagnostik modul"
                        } else {
                            "Info suhu, alarm terakhir, reset & boot modul"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Icon(
                imageVector = if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                contentDescription = if (expanded) "Tutup Opsi Teknisi" else "Buka Opsi Teknisi",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
        }
        AnimatedVisibility(visible = expanded) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (!isCar) {
                    BatteryCalibrationSettingsSection(
                        isModuleConnected = uiState.isModuleConnected,
                        batteryVolts = uiState.moduleBatteryVolts,
                        batOffsetMv = uiState.moduleBatOffsetMv,
                        expanded = batteryCalExpanded,
                        onToggleExpanded = onToggleBatteryCalExpanded,
                        onSaveOffsetMv = onSaveBatteryOffsetMv
                    )
                }
                SettingsSecurityDiagnosticsSection(
                    capabilities = capabilities,
                    moduleTempHigh = uiState.moduleTempHigh,
                    moduleTempC = uiState.moduleTempC,
                    lastAlarmReason = uiState.lastAlarmReason,
                    moduleResetReason = uiState.moduleResetReason,
                    moduleBootCount = uiState.moduleBootCount
                )
            }
        }
    }
}
