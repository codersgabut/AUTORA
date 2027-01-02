package id.sarama.autora.ui.screens

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import id.sarama.autora.WifiMotorApp
import id.sarama.autora.data.DiagnosticInput
import id.sarama.autora.data.ModuleHealth
import id.sarama.autora.data.MotorAction
import id.sarama.autora.data.SmartDiagnosticEngine
import id.sarama.autora.network.CarExtras
import id.sarama.autora.network.StandTest
import id.sarama.autora.service.CompanionPresenceManager
import id.sarama.autora.viewmodel.CommandFeedbackToast
import id.sarama.autora.viewmodel.FirmwareCapabilities
import id.sarama.autora.viewmodel.WifiMotorUiState
import kotlinx.coroutines.delay

/** Data tambahan mobil. Null bila perangkat lunaknya belum mendukung; saat terputus ditampilkan nilai bawaan. */
private fun carExtrasForDisplay(uiState: WifiMotorUiState): CarExtras? {
    if (uiState.carExtras != null || uiState.isModuleConnected || uiState.isWebSocketConnected) return uiState.carExtras
    return CarExtras(
        unlockOnHandbrake = false,
        retainedAcc = false,
        chargingWeak = false,
        doorOpenHazard = false
    )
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
    val extras = carExtrasForDisplay(uiState)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SettingsSectionHeader("FITUR KENDARAAN MOBIL")
        GroupedSettingsPanel {
            SettingsSwitchRow(
                title = "Auto Buka / Kunci",
                subtitle = "Buka pintu otomatis saat ponsel mendekat dan kunci otomatis saat menjauh",
                icon = SettingsIcons.keyless,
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
            if (extras != null && settings.autoStartEnabled) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                KeylessRangeRow(
                    enabled = isCarLive,
                    isCar = true,
                    iconTint = securityTint,
                    feedback = uiState.commandFeedback,
                    currentRssi = uiState.moduleRssi,
                    rssiThresholdDbm = uiState.rssiThresholdDbm,
                    onNear = { onExecuteCarAction(MotorAction.CAR_RANGE_NEAR) },
                    onFar = { onExecuteCarAction(MotorAction.CAR_RANGE_FAR) },
                    onCalibrate = { onExecuteCarAction(MotorAction.CAR_RANGE_CALIBRATE) },
                    onReset = { onExecuteCarAction(MotorAction.CAR_RANGE_RESET) }
                )
            }
            if (settings.autoStartEnabled) {
                KeylessOemReadinessRows(
                    uiState = uiState,
                    accentTint = securityTint
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
            SettingsSwitchRow(
                title = "Kunci Otomatis Rem",
                subtitle = "Mengunci saat rem diinjak sesudah starter, membuka lagi saat mesin dimatikan",
                icon = SettingsIcons.brakeAutoLock,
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
            if (extras != null) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                SettingsSwitchRow(
                    title = "ACC Tetap Hidup",
                    subtitle = "Radio tetap hidup setelah mesin mati sampai pintu dibuka, paling lama 10 menit",
                    icon = SettingsIcons.retainedAcc,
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
                if (extras.doorOpenHazard != null) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    SettingsSwitchRow(
                        title = "Hazard Otomatis Pintu",
                        subtitle = "Nyalakan lampu hazard otomatis saat pintu dibuka sewaktu kontak ON / mesin hidup",
                        icon = SettingsIcons.doorOpenHazard,
                        iconTint = if (isCarLive && extras.doorOpenHazard) securityTint else MaterialTheme.colorScheme.onSurfaceVariant,
                        checked = extras.doorOpenHazard,
                        hardwareLocked = !isCarLive,
                        testTag = "switch_car_door_hazard",
                        onCheckedChange = { enabled ->
                            onExecuteCarAction(
                                if (enabled) MotorAction.CAR_DOOR_HAZARD_ON
                                else MotorAction.CAR_DOOR_HAZARD_OFF
                            )
                        }
                    )
                }
            }
        }
    }
}

private const val KEYLESS_OFF = 0
private const val KEYLESS_OPEN = 1
private const val KEYLESS_FULL = 2

/** [supportsOpenOnly] false pada perangkat lunak lama yang hanya mengenal Mati atau Buka dan Nyalakan. */
internal fun motorKeylessOptions(supportsOpenOnly: Boolean): List<SettingsOption<Int>> = listOfNotNull(
    SettingsOption(
        KEYLESS_OFF,
        "Mati",
        "Keyless otomatis nonaktif. Kunci dan mesin hanya dikendalikan lewat aplikasi, remote, atau kunci fisik.",
        "motor_keyless_off"
    ),
    SettingsOption(
        KEYLESS_OPEN,
        "Buka Mode Aman",
        "Mendekat otomatis membuka Mode Aman saja (kontak & mesin tetap mati). Menjauh otomatis mengunci kembali ke Mode Aman.",
        "motor_keyless_open"
    ).takeIf { supportsOpenOnly },
    SettingsOption(
        KEYLESS_FULL,
        "Buka dan Nyalakan",
        if (supportsOpenOnly) {
            "Mendekat (±3 m) otomatis membuka Mode Aman dan langsung menyalakan mesin. Menjauh membunyikan buzzer 4 detik lalu mematikan & mengunci jika standar samping turun (saat melaju tetap hidup demi keselamatan)."
        } else {
            "Mendekat langsung menghidupkan mesin."
        },
        "motor_keyless_full"
    )
)

/** Keyless motor: Mati, Buka Mode Aman, atau Buka dan Nyalakan. */
@Composable
internal fun MotorKeylessSettingsCard(
    uiState: WifiMotorUiState,
    accentTint: Color,
    onExecuteAction: (MotorAction) -> Unit
) {
    val isLive = uiState.isModuleConnected || uiState.isWebSocketConnected
    val enabled = uiState.settings.autoStartEnabled
    val start = uiState.motorKeylessStart // null = firmware lama: hanya Mati atau Buka dan Nyalakan
    val supportsOpenOnly = !isLive || start != null
    var confirmFull by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SettingsSectionHeader("KEYLESS MOTOR")
        GroupedSettingsPanel {
            val options = motorKeylessOptions(supportsOpenOnly)
            val selected = when {
                !enabled -> KEYLESS_OFF
                start == false -> KEYLESS_OPEN
                else -> KEYLESS_FULL
            }
            SettingsOptionRow(
                title = "Mode Keyless",
                value = if (!isLive) "Belum terhubung" else options.first { it.value == selected }.title,
                icon = SettingsIcons.keyless,
                iconTint = if (isLive && enabled) accentTint else MaterialTheme.colorScheme.onSurfaceVariant,
                testTag = "row_motor_keyless",
                options = options,
                selected = selected,
                note = if (supportsOpenOnly) null else "Perbarui perangkat lunak untuk pilihan Buka Mode Aman.",
                lockedNote = vehicleLockedNote(isCar = false, connected = isLive),
                onSelect = { choice ->
                    when (choice) {
                        KEYLESS_OFF -> onExecuteAction(MotorAction.AUTO_START_OFF)
                        KEYLESS_OPEN -> onExecuteAction(MotorAction.MOTOR_KEYLESS_OPEN_ONLY)
                        else -> confirmFull = true
                    }
                }
            )
            if (enabled && supportsOpenOnly) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                KeylessRangeRow(
                    enabled = isLive,
                    isCar = false,
                    iconTint = accentTint,
                    feedback = uiState.commandFeedback,
                    currentRssi = uiState.moduleRssi,
                    rssiThresholdDbm = uiState.rssiThresholdDbm,
                    onNear = { onExecuteAction(MotorAction.MOTOR_RANGE_NEAR) },
                    onFar = { onExecuteAction(MotorAction.MOTOR_RANGE_FAR) },
                    onCalibrate = { onExecuteAction(MotorAction.MOTOR_RANGE_CALIBRATE) },
                    onReset = { onExecuteAction(MotorAction.MOTOR_RANGE_RESET) }
                )
            }
            if (enabled) {
                KeylessOemReadinessRows(
                    uiState = uiState,
                    accentTint = accentTint
                )
            }
            uiState.motorStandTest?.let { standTest -> // Dipakai Keyless dan Panaskan, jadi tampil juga saat Keyless mati
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                StandTestRow(
                    standTest = standTest,
                    isLive = isLive,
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
            title = { Text("Aktifkan Buka dan Nyalakan?") },
            text = {
                Text(
                    "Begitu Anda mendekat (±3 m), Mode Aman langsung dibuka dan mesin langsung menyala otomatis (kecuali jika kunci kontak baru dipaksa orang saat terkunci).\n\n" +
                        "Saat Anda menjauh atau sinyal terputus selagi mesin hidup, buzzer peringatan berbunyi 4 detik lalu melepas bypass standar samping:\n" +
                        "• Jika standar samping turun (parkir), mesin otomatis mati, kontak OFF, dan motor terkunci.\n" +
                        "• Jika standar samping naik (sedang melaju), mesin tetap hidup demi keselamatan.\n\n" +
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
    isLive: Boolean,
    ignitionOn: Boolean,
    iconTint: Color,
    onExecuteAction: (MotorAction) -> Unit
) {
    var showSteps by remember { mutableStateOf(false) }
    SettingsNavRow(
        title = "Mesin Mati Otomatis",
        subtitle = if (!isLive) "Belum terhubung" else standTestStatus(standTest),
        icon = SettingsIcons.engineAutoOff,
        iconTint = if (standTest == StandTest.PASSED) iconTint else MaterialTheme.colorScheme.onSurfaceVariant,
        testTag = "row_stand_test",
        subtitleColor = if (standTest == StandTest.FAILED) {
            MaterialTheme.colorScheme.error
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        dimmed = !isLive,
        onClick = if (!isLive || standTest == StandTest.RUNNING || standTest == StandTest.AWAITING_ANSWER) null else ({ showSteps = true })
    )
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
    }
    if (showSteps) {
        AlertDialog(
            onDismissRequest = { showSteps = false },
            title = { Text("Uji Standar Samping") },
            text = {
                Text(
                    "1. Parkir di tempat terbuka dengan gigi netral.\n" +
                        "2. Turunkan standar samping, lalu hidupkan mesin dari aplikasi.\n" +
                        "3. Tunggu sampai mesin langsam, lalu ketuk Mulai dalam 3 menit setelah mesin menyala.\n\n" +
                        "Mesin seharusnya langsung mati. Jangan memutar gas atau menyentuh motor selama sekitar 15 detik." +
                        if (ignitionOn) "" else "\n\nKontak masih mati. Hidupkan mesin terlebih dahulu."
                )
            },
            confirmButton = {
                TextButton(
                    enabled = isLive && ignitionOn,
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

internal fun standTestStatus(standTest: StandTest): String = when (standTest) {
    StandTest.NOT_TESTED -> "Belum aktif — ketuk untuk uji 1× agar mesin & kontak bisa mati otomatis saat Anda menjauh atau selesai Panaskan (standar samping turun)."
    StandTest.PASSED -> "Aktif — saat Anda menjauh atau selesai Panaskan, mesin & kontak otomatis mati asalkan standar samping diturunkan."
    StandTest.RUNNING -> "Sedang menguji standar samping. Jangan memutar gas atau menyentuh motor (±15 detik)."
    StandTest.AWAITING_ANSWER -> "Apakah mesin motor langsung mati saat standar samping turun?"
    StandTest.FAILED -> "Mesin tidak mati saat diuji. Pastikan standar samping turun dan kabel standar terpasang benar, lalu uji ulang."
}

/** Lembar tetap terbuka supaya jaraknya bisa diubah bertahap, jadi hasil perintah ditampilkan di dalamnya. */
@Composable
private fun KeylessRangeRow(
    enabled: Boolean,
    isCar: Boolean,
    iconTint: Color,
    feedback: CommandFeedbackToast?,
    currentRssi: Int? = null,
    rssiThresholdDbm: Int? = null,
    onNear: () -> Unit,
    onFar: () -> Unit,
    onCalibrate: () -> Unit,
    onReset: () -> Unit
) {
    var calibratingSec by remember { mutableStateOf(0) }
    LaunchedEffect(calibratingSec, enabled) {
        if (!enabled && calibratingSec > 0) {
            calibratingSec = 0
        } else if (calibratingSec > 0) {
            delay(1000L)
            if (calibratingSec == 1) {
                calibratingSec = 0
                onCalibrate()
            } else {
                calibratingSec -= 1
            }
        }
    }
    val isCalibrating = calibratingSec > 0
    fun formatSignalProximity(rssi: Int?, fallback: String): String {
        val valid = rssi?.takeIf { it < 0 && it > -120 } ?: return fallback
        return when {
            valid >= -55 -> "Sangat Dekat"
            valid >= -70 -> "Dekat"
            valid >= -82 -> "Sedang"
            else -> "Jauh"
        }
    }
    SettingsSheetRow(
        title = if (isCar) "Jarak Auto Buka" else "Jarak Keyless",
        value = if (!enabled) "Belum terhubung" else if (isCar) "Atur jarak mobil terbuka saat ponsel mendekat" else "Atur jarak motor merespons saat ponsel mendekat",
        icon = SettingsIcons.openRange,
        iconTint = if (enabled) iconTint else MaterialTheme.colorScheme.onSurfaceVariant,
        testTag = "row_keyless_range",
        description = "Berdiri di titik kendaraan harus terbuka sambil membawa ponsel, lalu ketuk Kalibrasi Otomatis (3 dtk). Bila masih kurang pas, geser sedikit dengan Lebih Dekat atau Lebih Jauh.",
        lockedNote = vehicleLockedNote(isCar, enabled)
    ) {
        if (enabled) {
            val rssiNowLabel = formatSignalProximity(currentRssi, "—")
            val thresholdLabel = formatSignalProximity(rssiThresholdDbm, "Bawaan")
            SheetText(
                text = "Sinyal saat ini: $rssiNowLabel • Batas buka: $thresholdLabel",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        FilledTonalButton(
            enabled = enabled && !isCalibrating,
            onClick = { calibratingSec = 3 },
            modifier = Modifier.fillMaxWidth().testTag("range_calibrate")
        ) {
            val calibrateLabel = if (isCalibrating) {
                val proximitySuffix = formatSignalProximity(currentRssi, "").takeIf { it.isNotEmpty() }?.let { " • $it" }.orEmpty()
                "Tahan posisi $calibratingSec dtk…$proximitySuffix"
            } else {
                "Kalibrasi Otomatis (3 dtk)"
            }
            Text(calibrateLabel)
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                enabled = enabled && !isCalibrating,
                onClick = onNear,
                modifier = Modifier.weight(1f).testTag("range_near")
            ) { Text("Lebih Dekat", maxLines = 1) }
            OutlinedButton(
                enabled = enabled && !isCalibrating,
                onClick = onFar,
                modifier = Modifier.weight(1f).testTag("range_far")
            ) { Text("Lebih Jauh", maxLines = 1) }
        }
        TextButton(
            enabled = enabled && !isCalibrating,
            onClick = onReset,
            modifier = Modifier.fillMaxWidth().testTag("range_reset")
        ) { Text(if (isCar) "Reset Jarak Bawaan" else "Reset Bawaan (~3 m)") }
        if (feedback != null) {
            SheetText(
                text = feedback.message,
                color = if (feedback.isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun KeylessOemReadinessRows(
    uiState: WifiMotorUiState,
    accentTint: Color
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val activeSerial = (uiState.selectedMotor?.serialNumber?.takeIf { it.isNotBlank() }
        ?: uiState.settings.deviceSerial).trim()
    val knownBleMac = remember(context, activeSerial, uiState.isModuleConnected, uiState.isWebSocketConnected) {
        if (activeSerial.length >= 6) {
            runCatching {
                (context.applicationContext as? WifiMotorApp)?.repository?.getKnownBleAddress(activeSerial)
            }.getOrNull()
        } else null
    }
    var batteryExempt by remember(context) { mutableStateOf(BatteryExemption.isExempt(context)) }
    val companionSupported = remember(context) { CompanionPresenceManager.isSupported(context) }
    var companionAssociated by remember(context, knownBleMac) {
        mutableStateOf(CompanionPresenceManager.isAssociated(context, knownBleMac))
    }
    var companionError by remember(knownBleMac) { mutableStateOf<String?>(null) }

    val companionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            CompanionPresenceManager.ensureObservingPresence(context, knownBleMac)
            companionAssociated = CompanionPresenceManager.isAssociated(context, knownBleMac)
            companionError = null
        }
    }

    DisposableEffect(lifecycleOwner, context, knownBleMac) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                batteryExempt = BatteryExemption.isExempt(context)
                companionAssociated = CompanionPresenceManager.isAssociated(context, knownBleMac)
                if (companionAssociated) {
                    CompanionPresenceManager.ensureObservingPresence(context, knownBleMac)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    if (!batteryExempt) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Penghemat Baterai Ponsel Masih Aktif",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.error,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "Agar Keyless langsung bangun saat layar mati, izinkan Autora tanpa pembatasan baterai.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FilledTonalButton(
                onClick = { BatteryExemption.request(context) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("keyless_battery_exempt")
            ) {
                Text("Matikan Pembatasan")
            }
        }
    }

    if (companionSupported && !knownBleMac.isNullOrBlank() && !companionAssociated) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Deteksi Otomatis Saat Layar Mati",
                style = MaterialTheme.typography.titleSmall,
                color = accentTint,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "Izinkan sistem ponsel membangunkan Autora secara otomatis saat Anda mendekati kendaraan.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            companionError?.let { err ->
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
            OutlinedButton(
                onClick = {
                    companionError = null
                    CompanionPresenceManager.requestAssociation(
                        context = context,
                        macAddress = knownBleMac,
                        onIntentSender = { sender ->
                            runCatching {
                                companionLauncher.launch(IntentSenderRequest.Builder(sender).build())
                            }.onFailure {
                                companionError = "Tidak dapat membuka dialog pemasangan perangkat."
                            }
                        },
                        onAlreadyAssociated = {
                            companionAssociated = true
                            companionError = null
                        },
                        onFailure = { msg ->
                            companionError = msg
                        }
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("keyless_companion_assoc")
            ) {
                Text("Aktifkan")
            }
        }
    }
}

@Composable
private fun CrankHistoryRow(history: List<Float>, warningTint: Color, okTint: Color, isLive: Boolean = true) {
    val weak = ModuleHealth.isBatteryWeak(history)
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (isLive) 1f else 0.56f)
            .padding(vertical = 4.dp)
            .testTag("row_crank_history"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SettingsIconBadge(
            icon = SettingsIcons.starterVoltage,
            contentDescription = "Tegangan Starter",
            tint = if (!isLive) MaterialTheme.colorScheme.onSurfaceVariant else if (weak) warningTint else okTint
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Tegangan Starter",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = if (isLive) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = history.takeLast(5).joinToString("  ") { String.format(java.util.Locale.US, "%.1f V", it) } +
                    if (weak) ". Aki melemah." else ". Terbaru paling kanan.",
                style = MaterialTheme.typography.bodySmall,
                color = if (isLive && weak) warningTint else MaterialTheme.colorScheme.onSurfaceVariant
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
    onSaveBatteryOffsetMv: (Int) -> Unit,
    onOpenStarterCalibration: () -> Unit,
    onExecuteCarAction: (MotorAction) -> Unit,
    onOpenScanNetwork: (() -> Unit)? = null
) {
    val settings = uiState.settings
    val isLive = uiState.isModuleConnected || uiState.isWebSocketConnected
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SettingsSectionHeader("TEKNISI & DIAGNOSTIK")
        GroupedSettingsPanel {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .alpha(if (isLive) 1f else 0.56f)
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
                        icon = SettingsIcons.technician,
                        contentDescription = "Opsi Teknisi & Diagnostik",
                        tint = when {
                            !isLive -> MaterialTheme.colorScheme.onSurfaceVariant
                            uiState.moduleTempHigh -> warningTint
                            else -> connectionTint
                        }
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Opsi Teknisi & Diagnostik",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isLive) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = when {
                                isCar -> "Starter & pompa, rem tangan, kalibrasi aki, dan diagnostik perangkat"
                                capabilities.hasBatteryAdc -> "Starter & pompa, kalibrasi aki, dan diagnostik perangkat"
                                else -> "Starter & pompa dan diagnostik perangkat"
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
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    val pumpSummary = if (settings.fuelPumpDelayMs == 0) {
                        if (isCar) "Starter Langsung" else "Karburator (Langsung)"
                    } else {
                        "Jeda Pompa ${formatSecondsShort(settings.fuelPumpDelayMs)}"
                    }
                    val adaptiveNote = uiState.moduleLearnedCrankMs?.takeIf { it >= 400 }?.let { ms ->
                        " • Starter adaptif aktif (~${String.format(java.util.Locale.US, "%.1f", ms / 1000f)} dtk)"
                    }.orEmpty()
                    SettingsNavRow(
                        title = "Setelan Starter & Pompa",
                        subtitle = if (!isLive) "Belum terhubung" else "Durasi Starter ${formatSecondsShort(settings.starterCrankMs)} • $pumpSummary$adaptiveNote",
                        icon = SettingsIcons.starterPump,
                        iconTint = connectionTint,
                        testTag = "tile_starter_calibration",
                        dimmed = !isLive,
                        onClick = if (isLive) onOpenStarterCalibration else null
                    )
                    if (isCar) {
                        carExtrasForDisplay(uiState)?.let { extras ->
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                            SettingsSwitchRow(
                                title = "Buka Kunci Saat Rem Tangan",
                                subtitle = "Rem tangan ditarik membuka kunci. Jangan aktifkan bila kabelnya terhubung ke posisi Netral",
                                icon = SettingsIcons.handbrakeUnlock,
                                iconTint = if (isLive && extras.unlockOnHandbrake) connectionTint else MaterialTheme.colorScheme.onSurfaceVariant,
                                checked = extras.unlockOnHandbrake,
                                hardwareLocked = !isLive,
                                testTag = "switch_car_handbrake_unlock",
                                onCheckedChange = { enabled ->
                                    onExecuteCarAction(
                                        if (enabled) MotorAction.CAR_HANDBRAKE_UNLOCK_ON
                                        else MotorAction.CAR_HANDBRAKE_UNLOCK_OFF
                                    )
                                }
                            )
                        }
                    }
                    val canCalibrateBattery = !isCar || carExtrasForDisplay(uiState)?.batteryCalibration == true
                    if (capabilities.hasBatteryAdc && canCalibrateBattery) {
                        BatteryCalibrationSettingsSection(
                            isModuleConnected = isLive,
                            batteryVolts = uiState.moduleBatteryVolts,
                            batOffsetMv = uiState.moduleBatOffsetMv,
                            expanded = batteryCalExpanded,
                            onToggleExpanded = onToggleBatteryCalExpanded,
                            onSaveOffsetMv = onSaveBatteryOffsetMv
                        )
                    }
                    if (capabilities.hasBatteryAdc) {
                        val healthSummary = ModuleHealth.evaluateBatteryHealth(
                            currentVolts = uiState.moduleBatteryVolts,
                            crankHistory = uiState.moduleCrankHistory,
                            chargingWeak = uiState.moduleChargingWeak || uiState.carExtras?.chargingWeak == true,
                            overcharge = uiState.moduleOvercharge,
                            parasiticDrainVolts = uiState.moduleParasiticDrainV,
                            isCar = isCar
                        )
                        val healthTint = when (healthSummary.level) {
                            ModuleHealth.BatteryHealthLevel.HEALTHY -> connectionTint
                            ModuleHealth.BatteryHealthLevel.WEAKENING -> warningTint
                            ModuleHealth.BatteryHealthLevel.CHECK_NOW -> MaterialTheme.colorScheme.error
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .alpha(if (isLive || uiState.moduleCrankHistory.isNotEmpty() || uiState.moduleParasiticDrainV != null) 1f else 0.56f)
                                .padding(vertical = 4.dp)
                                .testTag("row_battery_health"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SettingsIconBadge(
                                icon = SettingsIcons.starterVoltage,
                                contentDescription = "Kesehatan Aki",
                                tint = healthTint
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Kesehatan Aki: ${healthSummary.label}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (healthSummary.level == ModuleHealth.BatteryHealthLevel.HEALTHY) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        healthTint
                                    }
                                )
                                Text(
                                    text = healthSummary.detail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    if (capabilities.hasBatteryAdc && uiState.moduleCrankHistory.isNotEmpty()) {
                        CrankHistoryRow(
                            history = uiState.moduleCrankHistory,
                            warningTint = warningTint,
                            okTint = connectionTint,
                            isLive = isLive
                        )
                    }
                    val diagContext = LocalContext.current
                    val diagLifecycleOwner = LocalLifecycleOwner.current
                    var isBatteryExempt by remember(diagContext, isLive) {
                        mutableStateOf(BatteryExemption.isExempt(diagContext))
                    }
                    DisposableEffect(diagLifecycleOwner, diagContext) {
                        val observer = LifecycleEventObserver { _, event ->
                            if (event == Lifecycle.Event.ON_RESUME) {
                                isBatteryExempt = BatteryExemption.isExempt(diagContext)
                            }
                        }
                        diagLifecycleOwner.lifecycle.addObserver(observer)
                        onDispose { diagLifecycleOwner.lifecycle.removeObserver(observer) }
                    }
                    val diagnosticItems = SmartDiagnosticEngine.diagnose(
                        DiagnosticInput(
                            isCar = isCar,
                            isLive = isLive,
                            hasBatteryAdc = capabilities.hasBatteryAdc,
                            batteryVolts = uiState.moduleBatteryVolts,
                            crankHistory = uiState.moduleCrankHistory,
                            chargingWeak = uiState.moduleChargingWeak || uiState.carExtras?.chargingWeak == true,
                            overcharge = uiState.moduleOvercharge,
                            parasiticDrainVolts = uiState.moduleParasiticDrainV,
                            starterCooldownSeconds = uiState.starterCooldownSeconds,
                            carHandbrakeOn = uiState.carHandbrakeOn,
                            carRemoteStartAllowed = uiState.carRemoteStartAllowed,
                            autoStartEnabled = settings.autoStartEnabled,
                            isBatteryExempt = isBatteryExempt,
                            moduleTempHigh = uiState.moduleTempHigh,
                            moduleResetReason = uiState.moduleResetReason,
                            rollingRemoteBatteryLow = uiState.lending?.rollBattLow == true
                        )
                    )
                    SettingsSecurityDiagnosticsSection(
                        capabilities = capabilities,
                        moduleTempHigh = uiState.moduleTempHigh,
                        moduleTempC = uiState.moduleTempC,
                        lastAlarmReason = uiState.lastAlarmReason,
                        moduleResetReason = uiState.moduleResetReason,
                        moduleBootCount = uiState.moduleBootCount,
                        isLive = isLive,
                        diagnosticItems = diagnosticItems,
                        onOpenScanNetwork = onOpenScanNetwork
                    )
                }
            }
        }
    }
}
