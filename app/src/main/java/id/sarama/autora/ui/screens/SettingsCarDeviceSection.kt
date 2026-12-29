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
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import id.sarama.autora.network.StandTest
import id.sarama.autora.viewmodel.FirmwareCapabilities
import id.sarama.autora.viewmodel.WifiMotorUiState

internal fun shouldShowTechnicianSection(
    isCar: Boolean,
    capabilities: FirmwareCapabilities,
    moduleTempHigh: Boolean,
    lastAlarmReason: String?,
    moduleResetReason: String?,
    hasCrankHistory: Boolean = false
): Boolean {
    if (!isCar && capabilities.hasBatteryAdc) return true
    if (hasCrankHistory) return true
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
    val offlineHint = "Hubungkan ke perangkat mobil untuk mengubah setelan ini."
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SettingsSectionHeader("FITUR KENDARAAN MOBIL")
        GroupedSettingsPanel {
            SettingsSwitchRow(
                title = "Keyless Mobil",
                subtitle = if (isCarLive) {
                    "Otomatis membuka kunci saat ponsel mendekat dan mengunci saat menjauh"
                } else offlineHint,
                icon = Icons.Filled.Radar,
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
            val extras = uiState.carExtras ?: if (!isCarLive) {
                CarExtras(
                    unlockOnHandbrake = false,
                    retainedAcc = false,
                    chargingWeak = false,
                    serviceIntervalHours = 0,
                    serviceRemainingHours = 0,
                    engineHours = 0,
                    serviceDue = false
                )
            } else null
            if (extras != null) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                KeylessRangeRow(
                    enabled = isCarLive,
                    iconTint = securityTint,
                    nearLabel = "Lebih Dekat",
                    farLabel = "Lebih Jauh",
                    onNear = { onExecuteCarAction(MotorAction.CAR_RANGE_NEAR) },
                    onFar = { onExecuteCarAction(MotorAction.CAR_RANGE_FAR) },
                    onCalibrate = { onExecuteCarAction(MotorAction.CAR_RANGE_CALIBRATE) }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                SettingsSwitchRow(
                    title = "Buka Kunci Saat Rem Tangan",
                    subtitle = if (isCarLive) {
                        "Rem tangan ditarik membuka kunci. Jangan aktifkan bila kabelnya terhubung ke posisi Netral"
                    } else offlineHint,
                    icon = Icons.Filled.LockOpen,
                    iconTint = if (isCarLive && extras.unlockOnHandbrake) securityTint else MaterialTheme.colorScheme.onSurfaceVariant,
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
                    subtitle = if (isCarLive) {
                        "Radio tetap hidup setelah mesin mati sampai pintu dibuka, paling lama 10 menit"
                    } else offlineHint,
                    icon = Icons.Filled.PowerSettingsNew,
                    iconTint = if (isCarLive && extras.retainedAcc) securityTint else MaterialTheme.colorScheme.onSurfaceVariant,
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
                ServiceReminderRow(extras, isCarLive, securityTint, warningTint, onExecuteCarAction)
            }
        }
    }
}

@Composable
private fun ServiceReminderRow(
    extras: CarExtras,
    enabled: Boolean,
    iconTint: Color,
    warningTint: Color,
    onExecuteCarAction: (MotorAction) -> Unit
) {
    val choices = listOf(
        0 to MotorAction.CAR_SERVICE_OFF,
        100 to MotorAction.CAR_SERVICE_100,
        250 to MotorAction.CAR_SERVICE_250,
        500 to MotorAction.CAR_SERVICE_500
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .testTag("row_car_service"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SettingsIconBadge(
                icon = Icons.Filled.Schedule,
                contentDescription = "Pengingat Servis",
                tint = if (extras.serviceDue) warningTint else iconTint
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Pengingat Servis",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = when {
                        extras.serviceIntervalHours == 0 -> "Dihitung dari jam mesin hidup. Saat ini nonaktif."
                        extras.serviceDue -> "Waktunya servis. Total jam mesin: ${extras.engineHours}."
                        else -> "Sisa ${extras.serviceRemainingHours} jam mesin. Total jam mesin: ${extras.engineHours}."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (extras.serviceDue) warningTint else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            choices.forEach { (hours, action) ->
                FilterChip(
                    selected = extras.serviceIntervalHours == hours,
                    enabled = enabled,
                    onClick = { onExecuteCarAction(action) },
                    label = { Text(if (hours == 0) "Nonaktif" else "$hours jam") }
                )
            }
        }
        if (extras.serviceIntervalHours > 0) {
            OutlinedButton(
                enabled = enabled,
                onClick = { onExecuteCarAction(MotorAction.CAR_SERVICE_DONE) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Servis Selesai")
            }
        }
    }
}

/** Keyless motor: nonaktif, buka saja, atau buka dan nyalakan. */
@Composable
internal fun MotorKeylessSettingsCard(
    uiState: WifiMotorUiState,
    accentTint: Color,
    onExecuteAction: (MotorAction) -> Unit
) {
    val isLive = uiState.isModuleConnected || uiState.isWebSocketConnected
    val enabled = uiState.settings.autoStartEnabled
    val start = uiState.motorKeylessStart // null = firmware lama: hanya nonaktif atau penuh
    val showOpenAndRange = !isLive || start != null
    var confirmFull by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SettingsSectionHeader("KEYLESS MOTOR")
        GroupedSettingsPanel {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp)
                    .testTag("row_motor_keyless"),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SettingsIconBadge(
                        icon = Icons.Filled.Radar,
                        contentDescription = "Keyless",
                        tint = if (isLive && enabled) accentTint else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Saat Anda Mendekat",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = when {
                                !isLive -> "Hubungkan ke perangkat motor untuk mengubah setelan ini."
                                !enabled -> "Motor hanya terbuka dan terkunci lewat aplikasi atau remote."
                                start == false -> "Mendekat membuka kunci. Menjauh mengunci lagi."
                                start == null -> "Mendekat menyalakan mesin. Perbarui perangkat lunak untuk pilihan Buka."
                                else -> "Mendekat membuka kunci dan menyalakan mesin. Bila Anda sendiri yang mengunci, mesin tidak ikut menyala."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = !enabled,
                        enabled = isLive,
                        onClick = { onExecuteAction(MotorAction.AUTO_START_OFF) },
                        label = { Text("Nonaktif") }
                    )
                    if (showOpenAndRange) {
                        FilterChip(
                            selected = enabled && start == false,
                            enabled = isLive,
                            onClick = { onExecuteAction(MotorAction.MOTOR_KEYLESS_OPEN_ONLY) },
                            label = { Text("Buka") }
                        )
                    }
                    FilterChip(
                        selected = enabled && start != false,
                        enabled = isLive,
                        onClick = { confirmFull = true },
                        label = { Text("Buka & Nyalakan") }
                    )
                }
            }
            if (showOpenAndRange) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                KeylessRangeRow(
                    enabled = isLive,
                    iconTint = accentTint,
                    nearLabel = "Lebih Dekat",
                    farLabel = "Lebih Jauh",
                    onNear = { onExecuteAction(MotorAction.MOTOR_RANGE_NEAR) },
                    onFar = { onExecuteAction(MotorAction.MOTOR_RANGE_FAR) },
                    onCalibrate = { onExecuteAction(MotorAction.MOTOR_RANGE_CALIBRATE) }
                )
            }
            uiState.motorStandTest?.let { standTest ->
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                StandTestRow(
                    standTest = standTest,
                    keylessOn = enabled,
                    ignitionOn = uiState.ignitionOn,
                    iconTint = accentTint,
                    onExecuteAction = onExecuteAction
                )
            }
        }
    }
    if (confirmFull) {
        AlertDialog(
            onDismissRequest = { confirmFull = false },
            title = { Text("Aktifkan Buka & Nyalakan?") },
            text = {
                Text(
                    "Mesin menyala sendiri saat Anda kembali ke motor. Motor yang Anda kunci sendiri hanya terbuka, mesinnya tidak ikut menyala.\n\n" +
                        "Pakai hanya untuk motor matic, atau motor manual yang switch netralnya terpasang. Jangan dipakai di garasi tertutup karena gas buangnya beracun."
                )
            },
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

/** Uji pemasangan: modul hanya boleh mematikan mesin yang ditinggal bila standar samping terbukti mematikan mesin. */
@Composable
private fun StandTestRow(
    standTest: StandTest,
    keylessOn: Boolean,
    ignitionOn: Boolean,
    iconTint: Color,
    onExecuteAction: (MotorAction) -> Unit
) {
    var showSteps by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .testTag("row_stand_test"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SettingsIconBadge(
                icon = Icons.Filled.PowerSettingsNew,
                contentDescription = "Mesin Mati Otomatis",
                tint = if (standTest == StandTest.PASSED && keylessOn) iconTint else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Mesin Mati Otomatis",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = standTestStatus(standTest, keylessOn),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (standTest == StandTest.FAILED) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
        }
        if (standTest == StandTest.AWAITING_ANSWER) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilledTonalButton(
                    onClick = { onExecuteAction(MotorAction.MOTOR_STAND_PASS) },
                    modifier = Modifier.weight(1f)
                ) { Text("Mesin Mati") }
                OutlinedButton(
                    onClick = { onExecuteAction(MotorAction.MOTOR_STAND_FAIL) },
                    modifier = Modifier.weight(1f)
                ) { Text("Mesin Masih Hidup") }
            }
        } else {
            OutlinedButton(
                enabled = standTest != StandTest.RUNNING,
                onClick = { showSteps = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    when (standTest) {
                        StandTest.RUNNING -> "Sedang Diuji"
                        StandTest.NOT_TESTED -> "Uji Standar Samping"
                        else -> "Uji Lagi"
                    }
                )
            }
        }
    }
    if (showSteps) {
        AlertDialog(
            onDismissRequest = { showSteps = false },
            title = { Text("Uji Standar Samping") },
            text = {
                Text(
                    "1. Parkir di tempat terbuka dengan gigi netral.\n" +
                        "2. Turunkan standar samping, lalu nyalakan mesin dari aplikasi.\n" +
                        "3. Tunggu sampai mesin langsam, lalu ketuk Mulai dalam 3 menit setelah mesin menyala.\n\n" +
                        "Mesin seharusnya langsung mati. Jangan memutar gas atau menyentuh motor selama sekitar 15 detik." +
                        if (ignitionOn) "" else "\n\nKontak masih mati. Nyalakan mesin terlebih dahulu."
                )
            },
            confirmButton = {
                TextButton(
                    enabled = ignitionOn,
                    onClick = {
                        showSteps = false
                        onExecuteAction(MotorAction.MOTOR_STAND_TEST)
                    }
                ) { Text("Mulai") }
            },
            dismissButton = { TextButton(onClick = { showSteps = false }) { Text("Batal") } }
        )
    }
}

internal fun standTestStatus(standTest: StandTest, keylessOn: Boolean): String = when (standTest) {
    StandTest.NOT_TESTED -> "Belum aktif. Lakukan uji satu kali agar mesin dapat mati otomatis saat Anda tinggalkan."
    StandTest.PASSED ->
        if (keylessOn) {
            "Aktif. Saat Anda menjauh, motor berbunyi 5 detik lalu mesin mati, asalkan standar samping turun."
        } else {
            "Sudah lulus uji. Bekerja setelah keyless dinyalakan."
        }
    StandTest.RUNNING -> "Sedang diuji. Jangan memutar gas atau menyentuh motor."
    StandTest.AWAITING_ANSWER -> "Apakah mesin sudah mati?"
    StandTest.FAILED -> "Mesin tidak mati saat diuji. Periksa sensor standar samping atau hubungi teknisi, lalu uji lagi."
}

@Composable
private fun KeylessRangeRow(
    enabled: Boolean,
    iconTint: Color,
    nearLabel: String,
    farLabel: String,
    onNear: () -> Unit,
    onFar: () -> Unit,
    onCalibrate: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .testTag("row_keyless_range"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SettingsIconBadge(
                icon = Icons.Filled.MyLocation,
                contentDescription = "Jarak Buka",
                tint = if (enabled) iconTint else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Jarak Buka",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Berdiri di titik kendaraan harus terbuka sambil membawa ponsel, lalu ketuk Kalibrasi.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OutlinedButton(
                enabled = enabled,
                onClick = onNear,
                modifier = Modifier.weight(1f),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp, vertical = 6.dp)
            ) { Text(nearLabel, style = MaterialTheme.typography.labelMedium, maxLines = 1) }
            OutlinedButton(
                enabled = enabled,
                onClick = onFar,
                modifier = Modifier.weight(1f),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp, vertical = 6.dp)
            ) { Text(farLabel, style = MaterialTheme.typography.labelMedium, maxLines = 1) }
            FilledTonalButton(
                enabled = enabled,
                onClick = onCalibrate,
                modifier = Modifier.weight(1f),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp, vertical = 6.dp)
            ) { Text("Kalibrasi", style = MaterialTheme.typography.labelMedium, maxLines = 1) }
        }
    }
}

@Composable
private fun CrankHistoryRow(history: List<Float>, warningTint: Color, okTint: Color) {
    val weak = ModuleHealth.isBatteryWeak(history)
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .testTag("row_crank_history"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SettingsIconBadge(
            icon = Icons.Filled.BatteryStd,
            contentDescription = "Tegangan Starter",
            tint = if (weak) warningTint else okTint
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Tegangan Starter",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = history.takeLast(5).joinToString("  ") { String.format(java.util.Locale.US, "%.1f V", it) } +
                    if (weak) ". Aki melemah." else ". Terbaru paling kanan.",
                style = MaterialTheme.typography.bodySmall,
                color = if (weak) warningTint else MaterialTheme.colorScheme.onSurfaceVariant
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
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SettingsSectionHeader("TEKNISI & DIAGNOSTIK")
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
                        icon = Icons.Filled.Build,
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
                            text = if (!isCar && capabilities.hasBatteryAdc) {
                                "Kalibrasi aki, tegangan starter & info diagnostik perangkat"
                            } else {
                                "Suhu, alarm terakhir, serta riwayat mulai ulang perangkat"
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
                    if (!isCar && capabilities.hasBatteryAdc) {
                        BatteryCalibrationSettingsSection(
                            isModuleConnected = uiState.isModuleConnected,
                            batteryVolts = uiState.moduleBatteryVolts,
                            batOffsetMv = uiState.moduleBatOffsetMv,
                            expanded = batteryCalExpanded,
                            onToggleExpanded = onToggleBatteryCalExpanded,
                            onSaveOffsetMv = onSaveBatteryOffsetMv
                        )
                    }
                    if (capabilities.hasBatteryAdc && uiState.moduleCrankHistory.isNotEmpty()) {
                        CrankHistoryRow(
                            history = uiState.moduleCrankHistory,
                            warningTint = warningTint,
                            okTint = connectionTint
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
}
