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
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import id.sarama.autora.data.ModuleHealth
import id.sarama.autora.data.MotorAction
import id.sarama.autora.network.CarExtras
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
    onExecuteCarAction: (MotorAction) -> Unit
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
                    "Mengunci saat rem diinjak sesudah starter, membuka lagi saat mesin dimatikan"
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
            uiState.carExtras?.let { extras ->
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                KeylessRangeRow(
                    enabled = isCarLive,
                    nearLabel = "Dekat",
                    farLabel = "Jauh",
                    onNear = { onExecuteCarAction(MotorAction.CAR_RANGE_NEAR) },
                    onFar = { onExecuteCarAction(MotorAction.CAR_RANGE_FAR) },
                    onCalibrate = { onExecuteCarAction(MotorAction.CAR_RANGE_CALIBRATE) }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                SettingsSwitchRow(
                    title = "Batas Mesin 30 Menit",
                    subtitle = "Mesin dari tombol 4 atau aplikasi mati sendiri bila tidak ada yang mengemudi",
                    icon = Icons.Filled.WarningAmber,
                    iconTint = if (extras.engineLimit) securityTint else MaterialTheme.colorScheme.onSurfaceVariant,
                    checked = extras.engineLimit,
                    hardwareLocked = !isCarLive,
                    testTag = "switch_car_engine_limit",
                    onCheckedChange = { enabled ->
                        onExecuteCarAction(
                            if (enabled) MotorAction.CAR_ENGINE_LIMIT_ON
                            else MotorAction.CAR_ENGINE_LIMIT_OFF
                        )
                    }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                SettingsSwitchRow(
                    title = "Buka Kunci Saat Rem Tangan",
                    subtitle = "Rem tangan ditarik membuka kunci. Jangan aktifkan bila kabelnya tersambung ke posisi Netral",
                    icon = Icons.Filled.Lock,
                    iconTint = if (extras.unlockOnHandbrake) securityTint else MaterialTheme.colorScheme.onSurfaceVariant,
                    checked = extras.unlockOnHandbrake,
                    hardwareLocked = !isCarLive,
                    testTag = "switch_car_handbrake_unlock",
                    onCheckedChange = { enabled ->
                        onExecuteCarAction(
                            if (enabled) MotorAction.CAR_HANDBRAKE_UNLOCK_ON
                            else MotorAction.CAR_HANDBRAKE_UNLOCK_OFF
                        )
                    }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                SettingsSwitchRow(
                    title = "ACC Tetap Hidup",
                    subtitle = "Radio tetap hidup setelah mesin mati sampai pintu dibuka, paling lama 10 menit",
                    icon = Icons.Filled.Key,
                    iconTint = if (extras.retainedAcc) securityTint else MaterialTheme.colorScheme.onSurfaceVariant,
                    checked = extras.retainedAcc,
                    hardwareLocked = !isCarLive,
                    testTag = "switch_car_retained_acc",
                    onCheckedChange = { enabled ->
                        onExecuteCarAction(
                            if (enabled) MotorAction.CAR_RETAINED_ACC_ON
                            else MotorAction.CAR_RETAINED_ACC_OFF
                        )
                    }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                ServiceReminderRow(extras, isCarLive, warningTint, onExecuteCarAction)
            }
            if (uiState.moduleCrankHistory.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                CrankHistoryRow(uiState.moduleCrankHistory, warningTint)
            }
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
private fun ServiceReminderRow(
    extras: CarExtras,
    enabled: Boolean,
    warningTint: Color,
    onExecuteCarAction: (MotorAction) -> Unit
) {
    val choices = listOf(
        0 to MotorAction.CAR_SERVICE_OFF,
        100 to MotorAction.CAR_SERVICE_100,
        250 to MotorAction.CAR_SERVICE_250,
        500 to MotorAction.CAR_SERVICE_500
    )
    Column(modifier = Modifier.fillMaxWidth().padding(16.dp).testTag("row_car_service")) {
        Text(text = "Pengingat Servis", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
        Text(
            text = when {
                extras.serviceIntervalHours == 0 -> "Dihitung dari jam mesin hidup. Sekarang mati."
                extras.serviceDue -> "Waktunya servis. Total jam mesin: ${extras.engineHours}."
                else -> "Sisa ${extras.serviceRemainingHours} jam mesin. Total jam mesin: ${extras.engineHours}."
            },
            style = MaterialTheme.typography.bodySmall,
            color = if (extras.serviceDue) warningTint else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            choices.forEach { (hours, action) ->
                FilterChip(
                    selected = extras.serviceIntervalHours == hours,
                    enabled = enabled,
                    onClick = { onExecuteCarAction(action) },
                    label = { Text(if (hours == 0) "Mati" else "$hours jam") }
                )
            }
        }
        if (extras.serviceIntervalHours > 0) {
            TextButton(enabled = enabled, onClick = { onExecuteCarAction(MotorAction.CAR_SERVICE_DONE) }) {
                Text("Servis Selesai")
            }
        }
    }
}

/** Keyless motor: mati, hanya kunci dan buka, atau sekaligus menyalakan mesin. */
@Composable
internal fun MotorKeylessSettingsCard(
    uiState: WifiMotorUiState,
    warningTint: Color,
    onExecuteAction: (MotorAction) -> Unit
) {
    val isLive = uiState.isModuleConnected || uiState.isWebSocketConnected
    val enabled = uiState.settings.autoStartEnabled
    val start = uiState.motorKeylessStart // null = firmware lama: hanya mati atau penuh
    var confirmFull by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "KEYLESS MOTOR",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        GroupedSettingsPanel {
            Column(modifier = Modifier.fillMaxWidth().padding(16.dp).testTag("row_motor_keyless")) {
                Text(
                    text = if (isLive) "Saat HP menjauh motor terkunci, saat mendekat:" else "Sambungkan ke modul motor untuk mengubah pengaturan ini.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !enabled,
                        enabled = isLive,
                        onClick = { onExecuteAction(MotorAction.AUTO_START_OFF) },
                        label = { Text("Mati") }
                    )
                    if (start != null) {
                        FilterChip(
                            selected = enabled && !start,
                            enabled = isLive,
                            onClick = { onExecuteAction(MotorAction.MOTOR_KEYLESS_OPEN_ONLY) },
                            label = { Text("Buka") }
                        )
                    }
                    FilterChip(
                        selected = enabled && start != false,
                        enabled = isLive,
                        onClick = { confirmFull = true },
                        label = { Text("Buka dan nyalakan") }
                    )
                }
            }
            if (start != null) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                KeylessRangeRow(
                    enabled = isLive,
                    nearLabel = "Lebih dekat",
                    farLabel = "Lebih jauh",
                    onNear = { onExecuteAction(MotorAction.MOTOR_RANGE_NEAR) },
                    onFar = { onExecuteAction(MotorAction.MOTOR_RANGE_FAR) },
                    onCalibrate = { onExecuteAction(MotorAction.MOTOR_RANGE_CALIBRATE) }
                )
            }
            if (uiState.moduleCrankHistory.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                CrankHistoryRow(uiState.moduleCrankHistory, warningTint)
            }
        }
    }
    if (confirmFull) {
        AlertDialog(
            onDismissRequest = { confirmFull = false },
            title = { Text("Nyalakan saat mendekat?") },
            text = { Text("Mesin menyala sendiri saat HP mendekat. Pakai hanya bila gigi netral atau matic, dan jangan di garasi tertutup.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmFull = false
                    onExecuteAction(if (start == null) MotorAction.AUTO_START_ON else MotorAction.MOTOR_KEYLESS_FULL)
                }) { Text("Aktifkan") }
            },
            dismissButton = { TextButton(onClick = { confirmFull = false }) { Text("Batal") } }
        )
    }
}

@Composable
private fun KeylessRangeRow(
    enabled: Boolean,
    nearLabel: String,
    farLabel: String,
    onNear: () -> Unit,
    onFar: () -> Unit,
    onCalibrate: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth().padding(16.dp).testTag("row_keyless_range")) {
        Text(text = "Jarak Buka", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
        Text(
            text = "Kalibrasi: berdiri di tempat kendaraan harus terbuka sambil membawa HP, lalu tekan Kalibrasi.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(enabled = enabled, onClick = onNear) { Text(nearLabel) }
            TextButton(enabled = enabled, onClick = onFar) { Text(farLabel) }
            TextButton(enabled = enabled, onClick = onCalibrate) { Text("Kalibrasi") }
        }
    }
}

@Composable
private fun CrankHistoryRow(history: List<Float>, warningTint: Color) {
    val weak = ModuleHealth.isBatteryWeak(history)
    Column(modifier = Modifier.fillMaxWidth().padding(16.dp).testTag("row_crank_history")) {
        Text(text = "Tegangan Starter", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
        Text(
            text = history.takeLast(5).joinToString("  ") { String.format(java.util.Locale.US, "%.1f V", it) } +
                if (weak) ". Aki melemah." else ". Terbaru paling kanan.",
            style = MaterialTheme.typography.bodySmall,
            color = if (weak) warningTint else MaterialTheme.colorScheme.onSurfaceVariant
        )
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
