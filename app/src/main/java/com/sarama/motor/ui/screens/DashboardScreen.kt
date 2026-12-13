package com.sarama.motor.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.IconButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.sarama.motor.data.MotorAction
import com.sarama.motor.data.MotorEntity
import com.sarama.motor.network.DynamicFeatureItem
import com.sarama.motor.ui.components.GloveCockpitView
import com.sarama.motor.ui.components.InAppUpdateSheet
import com.sarama.motor.ui.components.LowBatterySafeguardBanner
import com.sarama.motor.ui.components.QuickMotorPickerSheet
import com.sarama.motor.ui.components.QuickParkingSheet
import com.sarama.motor.ui.components.WalkAwayAlertBanner
import com.sarama.motor.ui.components.WarmUpDurationSheet
import com.sarama.motor.ui.theme.StatusWarning
import com.sarama.motor.ui.theme.StatusWarningLight
import com.sarama.motor.ui.theme.isCockpitDarkTheme
import com.sarama.motor.viewmodel.WifiMotorUiState

private val DashboardBannerShape = RoundedCornerShape(20.dp)
private val DashboardDockCardShape = RoundedCornerShape(28.dp)

@Composable
fun DashboardScreen(
    uiState: WifiMotorUiState,
    hasLocationPermission: Boolean,
    onSelectMotor: (MotorEntity) -> Unit,
    onToggleIgnition: () -> Unit,
    onStarterPressDown: () -> Unit,
    onStarterRelease: () -> Unit,
    onExecuteAction: (MotorAction) -> Unit,
    onDismissAlarmAlert: () -> Unit,
    onDismissWalkAwayAlert: () -> Unit,
    onCaptureParkingSpot: () -> Unit,
    onUpdateParkingNote: (String) -> Unit,
    onClearParkingSpot: () -> Unit,
    onQuickReconnect: () -> Unit,
    onStartWarmUp: (Int) -> Unit,
    onExtendWarmUp: () -> Unit,
    onStopWarmUpAndKill: () -> Unit,
    onCancelWarmUpKeepRunning: () -> Unit,
    onToggleAutoStart: () -> Unit,
    onToggleSilence: () -> Unit,
    onToggleRemoteFisik: () -> Unit,
    onToggleVibrationSensor: () -> Unit = {},
    onPromptOffline: () -> Unit = {},
    onLaunchVoiceCommand: () -> Unit,
    onRefreshNetwork: () -> Unit,
    onToggleFloating: () -> Unit,
    onToggleGloveMode: () -> Unit,
    onExitGloveMode: () -> Unit,
    onOpenNetworkScreen: () -> Unit,
    onOpenMotorsScreen: () -> Unit,
    onOpenSerialScreen: () -> Unit,
    onToggleDynamicSwitch: (DynamicFeatureItem, Boolean) -> Unit,
    onPreviewDynamicSlider: (String, Float) -> Unit,
    onCommitDynamicSlider: (DynamicFeatureItem, Float) -> Unit,
    onAutoScanAndSave: () -> Unit = {},
    onConfirmVoiceSleep: () -> Unit = {},
    onDismissVoiceSleep: () -> Unit = {},
    onConfirmVoiceShutdown: () -> Unit = {},
    onDismissVoiceShutdown: () -> Unit = {},
    onDismissLowBatteryAlert: () -> Unit = {},
    onUpdateVehicleMode: (com.sarama.motor.data.VehicleMode) -> Unit = {},
    onCycleThemeStyle: () -> Unit = {},
    onSaveCarAuxConfig: (com.sarama.motor.data.AuxChannelConfig, com.sarama.motor.data.AuxChannelConfig) -> Unit = { _, _ -> },
    onToggleValetMode: () -> Unit = {},
    onSuppressNextBackgroundLock: () -> Unit = {},
    onDismissAppUpdateBanner: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose {
            onStarterRelease()
        }
    }

    val context = LocalContext.current
    val activeMotor = uiState.selectedMotor
    var showSleepDialog by remember { mutableStateOf(false) }

    if (uiState.gloveModeActive) {
        Box(modifier = modifier.fillMaxSize()) {
            GloveCockpitView(
                uiState = uiState,
                onToggleIgnition = onToggleIgnition,
                onStarterPressDown = onStarterPressDown,
                onStarterRelease = onStarterRelease,
                onExecuteAction = onExecuteAction,
                onQuickReconnect = onQuickReconnect,
                onRefreshStatus = {
                    onRefreshNetwork()
                    onExecuteAction(MotorAction.STATUS)
                },
                onLaunchVoiceCommand = onLaunchVoiceCommand,
                onExitGloveMode = onExitGloveMode,
                modifier = Modifier.fillMaxSize()
            )
            if (uiState.lowBatteryAlertMessage != null ||
                uiState.walkAwayAlertMessage != null ||
                uiState.alarmVibrationAlert != null
            ) {
                Column(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .widthIn(max = 680.dp)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (uiState.alarmVibrationAlert != null) {
                        VibrationAlertBanner(
                            message = uiState.alarmVibrationAlert,
                            onLockAman = {
                                onDismissAlarmAlert()
                                onExecuteAction(if (uiState.isCarMode) MotorAction.CAR_MODE_AMAN else MotorAction.MODE_AMAN)
                            },
                            onDismiss = onDismissAlarmAlert
                        )
                    }
                    if (uiState.walkAwayAlertMessage != null) {
                        WalkAwayAlertBanner(
                            message = uiState.walkAwayAlertMessage,
                            onDismiss = onDismissWalkAwayAlert
                        )
                    }
                    if (uiState.lowBatteryAlertMessage != null) {
                        LowBatterySafeguardBanner(
                            message = uiState.lowBatteryAlertMessage,
                            onOpenSeat = { onExecuteAction(MotorAction.SEAT) },
                            onDismiss = onDismissLowBatteryAlert,
                            hasSeat = !uiState.isCarMode && (activeMotor?.hasSeatActuator ?: true)
                        )
                    }
                }
            }
        }
    } else {
    var showMotorPickerSheet by remember { mutableStateOf(false) }
    var showWarmUpSheet by remember { mutableStateOf(false) }
    var warmUpPopupHidden by remember { mutableStateOf(false) }
    LaunchedEffect(uiState.warmUpTimer.isRunning) {
        if (!uiState.warmUpTimer.isRunning) {
            warmUpPopupHidden = false
        }
    }
    var showParkingSheet by remember { mutableStateOf(false) }
    var showAppUpdateSheet by remember { mutableStateOf(false) }
    var pendingManualStartLabel by remember { mutableStateOf<String?>(null) }
    var pendingManualStartAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    // Debounce per-tombol ditangani di WifiMotorActionExecutor agar ketukan berurutan antar tombol berbeda selalu 0 ms.
    fun acceptDockUiTap(): Boolean = true

    val fingerprintStartRequired = uiState.settings.fingerprintMotorControlEnabled
    val isLiveConnected = uiState.isModuleConnected || uiState.isWebSocketConnected
    val vehicleWord = if (uiState.isCarMode) "Mobil" else "Motor"
    val isManualVehicle = activeMotor?.isManualTransmission == true

    fun runWithManualSafetyIfNeeded(
        actionLabel: String,
        onConfirmed: () -> Unit
    ) {
        if (isManualVehicle) {
            pendingManualStartLabel = actionLabel
            pendingManualStartAction = onConfirmed
        } else {
            onConfirmed()
        }
    }

    fun runWithFingerprintIfNeeded(
        actionLabel: String,
        onAuthorized: () -> Unit
    ) {
        if (!fingerprintStartRequired || !isLiveConnected) {
            onAuthorized()
            return
        }
        com.sarama.motor.network.BiometricAuthHelper.authenticate(
            context = context,
            title = "$actionLabel via Sidik Jari",
            subtitle = "Tempelkan sidik jari pemilik untuk melanjutkan pada $vehicleWord",
            mode = com.sarama.motor.network.BiometricPromptMode.FINGERPRINT,
            negativeButtonText = "Batal",
            onNegativeButton = {},
            onSuccess = onAuthorized,
            onError = { errMsg ->
                if (errMsg.isNotBlank()) {
                    Toast.makeText(context, errMsg, Toast.LENGTH_SHORT).show()
                }
            }
        )
    }

    val guardedExecuteAction: (MotorAction) -> Unit = { action ->
        if (uiState.isVehicleModeHardwareMismatch) {
            // Langsung teruskan ke executor agar pesan blokir tampil tanpa memunculkan dialog sidik jari/gigi netral
            onExecuteAction(action)
        } else {
            val requiresFingerprintStart = when (action) {
                MotorAction.IGNITION_ON,
                MotorAction.DIRECT_START,
                MotorAction.ENGINE_START,
                MotorAction.STARTER_PRESS,
                MotorAction.CAR_KONTAK_ON,
                MotorAction.CAR_ENGINE_START -> true
                else -> false
            }
            val requiresManualNeutralCheck = when (action) {
                MotorAction.DIRECT_START,
                MotorAction.ENGINE_START,
                MotorAction.STARTER_PRESS,
                MotorAction.CAR_ENGINE_START -> true
                else -> false
            }
            val executeFinal = {
                if (requiresFingerprintStart) {
                    runWithFingerprintIfNeeded(action.label) { onExecuteAction(action) }
                } else {
                    onExecuteAction(action)
                }
            }
            if (requiresManualNeutralCheck) {
                runWithManualSafetyIfNeeded(action.label, executeFinal)
            } else {
                executeFinal()
            }
        }
    }

    val guardedToggleIgnition: () -> Unit = {
        if (uiState.isVehicleModeHardwareMismatch) {
            onToggleIgnition()
        } else if (!uiState.ignitionOn) {
            runWithFingerprintIfNeeded("Nyalakan Kontak $vehicleWord") { onToggleIgnition() }
        } else {
            onToggleIgnition()
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        AutoFitCockpitLayout(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            topContent = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp, bottom = 5.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    // ZONE 1: Kokpit Otomotif Premium 6-Tema (mengisi dari atas dulu, stabil di semua tema)
                    com.sarama.motor.ui.components.PremiumAutomotiveCockpit(
                        uiState = uiState,
                        onSelectVehicleMode = onUpdateVehicleMode,
                        onCycleThemeStyle = onCycleThemeStyle,
                        onExecuteAction = guardedExecuteAction,
                        onToggleIgnition = guardedToggleIgnition,
                        onStarterPressDown = onStarterPressDown,
                        onStarterRelease = onStarterRelease,
                        onToggleAutoStart = onToggleAutoStart,
                        onToggleSilence = onToggleSilence,
                        onToggleVibrationSensor = onToggleVibrationSensor,
                        onToggleGloveMode = {
                            if (uiState.isVehicleModeHardwareMismatch) return@PremiumAutomotiveCockpit
                            onToggleGloveMode()
                        },
                        onToggleFloating = {
                            if (!acceptDockUiTap()) return@PremiumAutomotiveCockpit
                            onToggleFloating()
                        },
                        onRequestSleepMode = {
                            if (uiState.isVehicleModeHardwareMismatch) return@PremiumAutomotiveCockpit
                            val isConnectedLive = uiState.isModuleConnected || uiState.isWebSocketConnected
                            if (!isConnectedLive) {
                                onPromptOffline()
                                return@PremiumAutomotiveCockpit
                            }
                            if (uiState.ignitionOn || uiState.engineStartedInCycle) {
                                Toast.makeText(context, "Matikan kontak & mesin dulu sebelum Hemat Daya.", Toast.LENGTH_SHORT).show()
                                return@PremiumAutomotiveCockpit
                            }
                            if (!acceptDockUiTap()) return@PremiumAutomotiveCockpit
                            showSleepDialog = true
                        },
                        onToggleValetMode = {
                            if (uiState.isVehicleModeHardwareMismatch) return@PremiumAutomotiveCockpit
                            if (!acceptDockUiTap()) return@PremiumAutomotiveCockpit
                            onToggleValetMode()
                        },
                        onToggleRemoteFisik = {
                            if (!acceptDockUiTap()) return@PremiumAutomotiveCockpit
                            onToggleRemoteFisik()
                        },
                        onOpenWarmUpSheet = {
                            if (uiState.isVehicleModeHardwareMismatch) return@PremiumAutomotiveCockpit
                            if (uiState.warmUpTimer.isRunning) {
                                warmUpPopupHidden = false
                                return@PremiumAutomotiveCockpit
                            }
                            runWithManualSafetyIfNeeded("Panasin Mesin $vehicleWord") {
                                showWarmUpSheet = true
                            }
                        },
                        onOpenVehiclePicker = { showMotorPickerSheet = true },
                        onRefreshConnection = {
                            if (!acceptDockUiTap()) return@PremiumAutomotiveCockpit
                            if (uiState.isModuleConnected) {
                                onRefreshNetwork()
                                onExecuteAction(MotorAction.STATUS)
                            } else {
                                onQuickReconnect()
                            }
                        },
                        onSaveCarAuxConfig = onSaveCarAuxConfig,
                        onOpenMotorsScreen = onOpenMotorsScreen,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )

                    if (uiState.lowBatteryAlertMessage != null) {
                        Box(modifier = Modifier.padding(horizontal = 12.dp)) {
                            LowBatterySafeguardBanner(
                                message = uiState.lowBatteryAlertMessage,
                                onOpenSeat = { onExecuteAction(MotorAction.SEAT) },
                                onDismiss = onDismissLowBatteryAlert,
                                hasSeat = !uiState.isCarMode && (activeMotor?.hasSeatActuator ?: false)
                            )
                        }
                    }

                    if (uiState.walkAwayAlertMessage != null) {
                        Box(modifier = Modifier.padding(horizontal = 12.dp)) {
                            WalkAwayAlertBanner(
                                message = uiState.walkAwayAlertMessage,
                                onDismiss = onDismissWalkAwayAlert
                            )
                        }
                    }

                    if (uiState.alarmVibrationAlert != null) {
                        Box(modifier = Modifier.padding(horizontal = 12.dp)) {
                            VibrationAlertBanner(
                                message = uiState.alarmVibrationAlert,
                                onLockAman = {
                                    onDismissAlarmAlert()
                                    onExecuteAction(if (uiState.isCarMode) MotorAction.CAR_MODE_AMAN else MotorAction.MODE_AMAN)
                                },
                                onDismiss = onDismissAlarmAlert
                            )
                        }
                    }

                    val availableUpdate = uiState.availableAppUpdate
                    if (availableUpdate != null && !uiState.appUpdateBannerDismissed) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp)
                                .minimumInteractiveComponentSize()
                                .clip(DashboardBannerShape)
                                .background(MaterialTheme.colorScheme.secondaryContainer)
                                .clickable { showAppUpdateSheet = true }
                                .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp)
                                .testTag("banner_in_app_update"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "Pembaruan Aplikasi",
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Pembaruan Aplikasi v${availableUpdate.normalizedVersion}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Text(
                                    text = "Ketuk untuk unduh & pasang langsung di aplikasi",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                                )
                            }
                            IconButton(
                                onClick = onDismissAppUpdateBanner,
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Tutup info pembaruan",
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }

                    if (!uiState.settings.isSerialConfigured) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp)
                                .minimumInteractiveComponentSize()
                                .clip(DashboardBannerShape)
                                .background(MaterialTheme.colorScheme.primaryContainer)
                                .clickable(onClick = onOpenSerialScreen)
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                                .testTag("banner_missing_serial"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Key,
                                contentDescription = "Atur Kode Perangkat",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Kode Perangkat Belum Diatur",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = if (uiState.isCarMode) {
                                        "Ketuk untuk memasukkan Kode Perangkat mobil"
                                    } else {
                                        "Ketuk untuk memasukkan Kode Perangkat motor"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }

                    // ActiveWarmUpCard dipindahkan menjadi popup overlay di atas kokpit agar tidak mendorong menu/dock lain
                }
            },
            bottomDock = {
                // ZONE 2: Dock Peta Parkir & Asisten Suara otomatis menyesuaikan sisa tinggi layar
                com.sarama.motor.ui.components.ThemedCockpitUtilityDock(
                    uiState = uiState,
                    onToggleRemoteFisik = {
                        if (!acceptDockUiTap()) return@ThemedCockpitUtilityDock
                        onToggleRemoteFisik()
                    },
                    onOpenParkingSheet = {
                        if (!acceptDockUiTap()) return@ThemedCockpitUtilityDock
                        showParkingSheet = true
                    },
                    onRequestSleepMode = {
                        if (uiState.isCarMode || uiState.isVehicleModeHardwareMismatch) {
                            return@ThemedCockpitUtilityDock
                        }
                        val isConnectedLive = uiState.isModuleConnected || uiState.isWebSocketConnected
                        if (!isConnectedLive) {
                            onPromptOffline()
                            return@ThemedCockpitUtilityDock
                        }
                        if (uiState.ignitionOn || uiState.engineStartedInCycle) {
                            Toast.makeText(context, "Matikan kontak & mesin dulu sebelum Hemat Daya.", Toast.LENGTH_SHORT).show()
                            return@ThemedCockpitUtilityDock
                        }
                        if (!acceptDockUiTap()) return@ThemedCockpitUtilityDock
                        showSleepDialog = true
                    },
                    onToggleFloating = {
                        if (!acceptDockUiTap()) return@ThemedCockpitUtilityDock
                        onToggleFloating()
                    },
                    onExecuteAction = { act ->
                        if (!acceptDockUiTap()) return@ThemedCockpitUtilityDock
                        onExecuteAction(act)
                    },
                    onLaunchVoiceCommand = onLaunchVoiceCommand,
                    onToggleValetMode = {
                        if (!acceptDockUiTap()) return@ThemedCockpitUtilityDock
                        onToggleValetMode()
                    },
                    modifier = Modifier.padding(start = 8.dp, end = 8.dp, bottom = 4.dp)
                )
            }
        )

        if (uiState.warmUpTimer.isRunning && !warmUpPopupHidden) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                ActiveWarmUpCard(
                    warmUpState = uiState.warmUpTimer,
                    onExtendWarmUp = onExtendWarmUp,
                    onStopAndKill = onStopWarmUpAndKill,
                    onCancelKeepRunning = onCancelWarmUpKeepRunning,
                    onMinimize = { warmUpPopupHidden = true }
                )
            }
        }
    }

    if (showMotorPickerSheet) {
        QuickMotorPickerSheet(
            motors = uiState.motors,
            isCarMode = uiState.isCarMode,
            globalSerialFallback = uiState.settings.deviceSerial,
            onSelectMotor = onSelectMotor,
            onManageMotors = onOpenMotorsScreen,
            onDismiss = { showMotorPickerSheet = false }
        )
    }

    if (showWarmUpSheet) {
        WarmUpDurationSheet(
            motorName = uiState.matchingSelectedMotor?.name ?: if (uiState.isCarMode) "AUTORA PRO" else "Bikora SmartKey",
            onStartWarmUp = onStartWarmUp,
            onDismiss = { showWarmUpSheet = false }
        )
    }

    if (showParkingSheet) {
        QuickParkingSheet(
            parkingSpot = uiState.settings.lastParkingSpot,
            hasLocationPermission = hasLocationPermission,
            isCapturingParking = uiState.isCapturingParking,
            parkingCaptureStatus = uiState.parkingCaptureStatus,
            onCaptureParkingSpot = onCaptureParkingSpot,
            onUpdateParkingNote = onUpdateParkingNote,
            onClearParkingSpot = onClearParkingSpot,
            onDismiss = { showParkingSheet = false }
        )
    }

    val updateReleaseForSheet = uiState.availableAppUpdate
    if (showAppUpdateSheet && updateReleaseForSheet != null) {
        InAppUpdateSheet(
            release = updateReleaseForSheet,
            onSuppressNextBackgroundLock = onSuppressNextBackgroundLock,
            onDismiss = { showAppUpdateSheet = false }
        )
    }

    val manualAction = pendingManualStartAction
    if (manualAction != null) {
        val warningTint = if (isCockpitDarkTheme()) StatusWarning else StatusWarningLight
        AlertDialog(
            onDismissRequest = {
                pendingManualStartAction = null
                pendingManualStartLabel = null
            },
            icon = {
                Icon(
                    imageVector = Icons.Filled.WarningAmber,
                    contentDescription = "Pengaman Transmisi Manual",
                    tint = warningTint
                )
            },
            title = {
                Text(
                    text = "Pengaman Transmisi Manual",
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            text = {
                Text(
                    text = if (uiState.isCarMode) {
                        "Anda akan menjalankan \"${pendingManualStartLabel ?: "Starter Mesin"}\" pada mobil transmisi Manual.\n\nPastikan posisi tuas gigi NETRAL (N) dan rem tangan aktif sebelum menghidupkan mesin!"
                    } else {
                        "Anda akan menjalankan \"${pendingManualStartLabel ?: "Starter Mesin"}\" pada motor transmisi Manual.\n\nPastikan posisi gigi NETRAL (N) sebelum menghidupkan mesin dari jarak jauh!"
                    },
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val actionToRun = manualAction
                        pendingManualStartAction = null
                        pendingManualStartLabel = null
                        actionToRun()
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("btn_confirm_manual_neutral")
                ) {
                    Text("Ya, Gigi Netral")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        pendingManualStartAction = null
                        pendingManualStartLabel = null
                    },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text("Batal")
                }
            }
        )
    }
    }

    if (showSleepDialog || uiState.pendingVoiceSleepConfirmation) {
        AlertDialog(
            onDismissRequest = {
                showSleepDialog = false
                onDismissVoiceSleep()
            },
            icon = {
                Icon(
                    imageVector = Icons.Filled.WarningAmber,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = {
                Text(
                    text = "Aktifkan Mode Hemat Daya?",
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            text = {
                Text(
                    text = "Perangkat otomatis mengunci Mode Aman, memberi 3x bunyi pendek, lalu mematikan koneksi WiFi untuk menghemat aki (juga aktif otomatis setelah 12 jam parkir atau dengan menahan Tombol 1 Remote Fisik selama 2–3 detik).\n\n" +
                        "• Tekan biasa Tombol 1 (Kunci), Tombol 2 (Buka), Tombol 3 (Cari Motor), Tombol 4 (Hidup/Mati Mesin), dan kunci kontak fisik tetap berfungsi normal.\n" +
                        "• Untuk menyalakan koneksi HP kembali: tahan Tombol 2 Remote Fisik selama 2–3 detik hingga terdengar 1x bunyi panjang.",
                    textAlign = TextAlign.Start,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val confirmFromVoice = uiState.pendingVoiceSleepConfirmation && !showSleepDialog
                        showSleepDialog = false
                        if (confirmFromVoice) {
                            onConfirmVoiceSleep()
                        } else {
                            onDismissVoiceSleep()
                            onExecuteAction(MotorAction.SLEEP)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("btn_confirm_sleep")
                ) {
                    Text("Aktifkan Hemat Daya")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showSleepDialog = false
                        onDismissVoiceSleep()
                    },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text("Batal")
                }
            }
        )
    }

    val pendingShutdown = uiState.pendingVoiceShutdownConfirmation
    if (pendingShutdown != null) {
        val warningTint = if (isCockpitDarkTheme()) StatusWarning else StatusWarningLight
        AlertDialog(
            onDismissRequest = onDismissVoiceShutdown,
            icon = {
                Icon(
                    imageVector = Icons.Filled.WarningAmber,
                    contentDescription = "Peringatan matikan mesin lewat suara",
                    tint = warningTint
                )
            },
            title = {
                Text(
                    text = "Konfirmasi Matikan Mesin",
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            text = {
                Text(
                    text = "Kontak motor masih menyala.\n\nPerintah suara: \"${pendingShutdown.spokenText}\"\nAksi: ${pendingShutdown.label}\n\nYakin ingin mematikan mesin sekarang? Ketuk tombol atau ucapkan \"Ya\" / \"Batal\".",
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = onConfirmVoiceShutdown,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("btn_confirm_voice_shutdown")
                ) {
                    Text("Ya, Matikan")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = onDismissVoiceShutdown,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("btn_cancel_voice_shutdown")
                ) {
                    Text("Batal")
                }
            }
        )
    }
}



@Composable
private fun CleanUtilityChip(
    label: String,
    @androidx.annotation.DrawableRes iconRes: Int,
    active: Boolean,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (active) accent.copy(alpha = 0.16f)
                else MaterialTheme.colorScheme.surfaceContainerHigh
            )
            .border(
                1.dp,
                if (active) accent.copy(alpha = 0.55f)
                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            painter = androidx.compose.ui.res.painterResource(id = iconRes),
            contentDescription = label,
            tint = if (active) accent else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
            color = if (active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

/**
 * Mengisi kokpit dari atas dulu (card luar stabil tidak melompat saat pindah tema),
 * dan area bawah (Peta Parkir + Suara) otomatis menyesuaikan mengisi sisa tinggi layar
 * tanpa scroll. Bila layar sangat pendek, kedua slot mengecil proporsional dari puncak layar.
 */
@Composable
private fun AutoFitCockpitLayout(
    modifier: Modifier = Modifier,
    topContent: @Composable () -> Unit,
    bottomDock: @Composable () -> Unit
) {
    Layout(
        content = {
            topContent()
            bottomDock()
        },
        modifier = modifier
    ) { measurables, constraints ->
        val maxW = constraints.maxWidth
        val maxH = constraints.maxHeight
        val minDockPx = 134.dp.roundToPx()

        val topPlaceable = measurables[0].measure(
            constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity)
        )
        val remainingH = if (maxH != Constraints.Infinity) {
            maxH - topPlaceable.height
        } else {
            minDockPx
        }

        val dockTargetH = if (remainingH >= minDockPx) remainingH else minDockPx
        val bottomPlaceable = measurables[1].measure(
            constraints.copy(minHeight = dockTargetH, maxHeight = dockTargetH)
        )

        val totalH = topPlaceable.height + bottomPlaceable.height
        val scaleYFactor = if (maxH != Constraints.Infinity && totalH > maxH && totalH > 0) {
            (maxH.toFloat() / totalH.toFloat()).coerceIn(0.80f, 1f)
        } else {
            1f
        }
        val layoutH = if (maxH != Constraints.Infinity) maxH else totalH

        layout(maxW, layoutH) {
            if (scaleYFactor < 0.999f) {
                topPlaceable.placeWithLayer(0, 0) {
                    scaleX = 1f
                    scaleY = scaleYFactor
                    transformOrigin = TransformOrigin(0.5f, 0f)
                }
                val scaledTopY = (topPlaceable.height * scaleYFactor).toInt()
                bottomPlaceable.placeWithLayer(0, scaledTopY) {
                    scaleX = 1f
                    scaleY = scaleYFactor
                    transformOrigin = TransformOrigin(0.5f, 0f)
                }
            } else {
                topPlaceable.placeRelative(0, 0)
                bottomPlaceable.placeRelative(0, topPlaceable.height)
            }
        }
    }
}
