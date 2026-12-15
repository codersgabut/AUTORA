package com.sarama.motor.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SystemUpdate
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
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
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
    onDismissLowBatteryAlert: () -> Unit = {},
    onUpdateVehicleMode: (com.sarama.motor.data.VehicleMode) -> Unit = {},
    onCycleThemeStyle: () -> Unit = {},
    onToggleValetMode: () -> Unit = {},
    onSuppressNextBackgroundLock: () -> Unit = {},
    onDismissAppUpdateBanner: () -> Unit = {},
    onOpenFirmwareUpdate: () -> Unit = {},
    onDismissFirmwareUpdateBanner: () -> Unit = {},
    onOpenMapsWithFloating: () -> Unit = {},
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
    var pendingManualStartLabel by remember { mutableStateOf<String?>(null) }
    var pendingManualStartAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var showManualAutoStartDialog by remember { mutableStateOf(false) }
    var showFirmwareUpdatePrompt by remember { mutableStateOf(false) }
    var autoShownAppUpdateTag by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(null) }
    var autoShownFwUpdateKey by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(null) }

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
            val requiresFingerprintStart = action.isEngineStartAction ||
                action == MotorAction.IGNITION_ON ||
                action == MotorAction.STARTER_PRESS ||
                action == MotorAction.CAR_KONTAK_ON
            val requiresManualNeutralCheck = action.isEngineStartAction ||
                action == MotorAction.STARTER_PRESS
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

    var starterHoldAuthorizedUntilMs by remember(activeMotor?.id, uiState.ignitionOn) {
        mutableStateOf(0L)
    }
    val guardedStarterPressDown: () -> Unit = {
        val isLiveConnected = uiState.isModuleConnected || uiState.isWebSocketConnected
        val needsHoldGate = isManualVehicle || uiState.settings.fingerprintMotorControlEnabled
        val nowElapsed = android.os.SystemClock.elapsedRealtime()
        if (uiState.isVehicleModeHardwareMismatch || !isLiveConnected || !uiState.ignitionOn) {
            // Biarkan ViewModel menampilkan umpan balik standar tanpa memicu dialog/biometrik
            onStarterPressDown()
        } else if (needsHoldGate && nowElapsed > starterHoldAuthorizedUntilMs) {
            val unlockHoldWindow = {
                starterHoldAuthorizedUntilMs = android.os.SystemClock.elapsedRealtime() + 20_000L
                Toast.makeText(
                    context,
                    "Terverifikasi • Sekarang tekan & tahan tombol Starter",
                    Toast.LENGTH_SHORT
                ).show()
            }
            val executeFinal = {
                runWithFingerprintIfNeeded("Starter $vehicleWord", unlockHoldWindow)
            }
            runWithManualSafetyIfNeeded("Starter $vehicleWord", executeFinal)
        } else {
            onStarterPressDown()
        }
    }

    if (uiState.gloveModeActive) {
        Box(modifier = modifier.fillMaxSize()) {
            GloveCockpitView(
                uiState = uiState,
                onToggleIgnition = guardedToggleIgnition,
                onStarterPressDown = guardedStarterPressDown,
                onStarterRelease = onStarterRelease,
                onExecuteAction = guardedExecuteAction,
                onQuickReconnect = onQuickReconnect,
                onRefreshStatus = {
                    onRefreshNetwork()
                    onExecuteAction(MotorAction.STATUS)
                },
                onExitGloveMode = onExitGloveMode,
                onOpenGoogleMaps = onOpenMapsWithFloating,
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
    // Debounce per-tombol ditangani di WifiMotorActionExecutor agar ketukan berurutan antar tombol berbeda selalu 0 ms.
    fun acceptDockUiTap(): Boolean = true

    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        val viewportHeight = maxHeight
        AutoFitCockpitLayout(
            viewportHeight = viewportHeight,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp)
                .verticalScroll(rememberScrollState()),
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
                        onStarterPressDown = guardedStarterPressDown,
                        onStarterRelease = onStarterRelease,
                        onToggleAutoStart = {
                            if (uiState.isVehicleModeHardwareMismatch) {
                                onToggleAutoStart()
                            } else if (!uiState.isCarMode && isManualVehicle && !uiState.settings.autoStartEnabled) {
                                showManualAutoStartDialog = true
                            } else {
                                onToggleAutoStart()
                            }
                        },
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
                            runWithManualSafetyIfNeeded("Panaskan Mesin $vehicleWord") {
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
                        onOpenMotorsScreen = onOpenMotorsScreen,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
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
                    onToggleValetMode = {
                        if (!acceptDockUiTap()) return@ThemedCockpitUtilityDock
                        onToggleValetMode()
                    },
                    modifier = Modifier.padding(start = 8.dp, end = 8.dp, bottom = 4.dp)
                )
            }
        )

        CockpitFloatingOverlayStack(
            uiState = uiState,
            warmUpPopupHidden = warmUpPopupHidden,
            onMinimizeWarmUp = { warmUpPopupHidden = true },
            onExtendWarmUp = onExtendWarmUp,
            onStopWarmUpAndKill = onStopWarmUpAndKill,
            onCancelWarmUpKeepRunning = onCancelWarmUpKeepRunning,
            onSelectVehicleMode = onUpdateVehicleMode,
            onOpenMotorsScreen = onOpenMotorsScreen,
            onOpenSerialScreen = onOpenSerialScreen,
            onOpenAppUpdateSheet = { showAppUpdateSheet = true },
            onDismissAppUpdateBanner = onDismissAppUpdateBanner,
            onOpenFirmwareUpdate = onOpenFirmwareUpdate,
            onDismissFirmwareUpdateBanner = onDismissFirmwareUpdateBanner,
            onDismissLowBatteryAlert = onDismissLowBatteryAlert,
            onDismissWalkAwayAlert = onDismissWalkAwayAlert,
            onDismissAlarmAlert = onDismissAlarmAlert,
            onExecuteAction = onExecuteAction,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .zIndex(50f)
        )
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
            onStartWarmUp = { mins ->
                runWithFingerprintIfNeeded("Panaskan Mesin $vehicleWord") {
                    onStartWarmUp(mins)
                }
            },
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
    val availableFwUpdate = uiState.availableFirmwareUpdate

    // Auto-popup 1: Pembaruan Aplikasi (APK) langsung muncul otomatis saat buka aplikasi (1x per versi/sesi)
    LaunchedEffect(
        updateReleaseForSheet?.tagName,
        uiState.isPinUnlocked,
        uiState.settings.firstRunSetupCompleted,
        uiState.gloveModeActive,
        uiState.alarmVibrationAlert,
        uiState.appUpdateBannerDismissed
    ) {
        val rel = updateReleaseForSheet ?: return@LaunchedEffect
        if (uiState.isPinUnlocked &&
            uiState.settings.firstRunSetupCompleted &&
            !uiState.gloveModeActive &&
            uiState.alarmVibrationAlert == null &&
            !uiState.appUpdateBannerDismissed &&
            autoShownAppUpdateTag != rel.tagName
        ) {
            autoShownAppUpdateTag = rel.tagName
            showAppUpdateSheet = true
        }
    }

    // Auto-popup 2: Pembaruan Firmware muncul otomatis saat perangkat terhubung & Kontak OFF (1x per varian+versi/sesi)
    LaunchedEffect(
        availableFwUpdate?.let { "${it.variant.name}:${it.targetVersion}" },
        uiState.isPinUnlocked,
        uiState.settings.firstRunSetupCompleted,
        uiState.gloveModeActive,
        uiState.alarmVibrationAlert,
        uiState.ignitionOn,
        showAppUpdateSheet,
        uiState.firmwareUpdateBannerDismissed
    ) {
        val fw = availableFwUpdate ?: return@LaunchedEffect
        val key = "${fw.variant.name}:${fw.targetVersion}"
        if (uiState.isPinUnlocked &&
            uiState.settings.firstRunSetupCompleted &&
            !uiState.gloveModeActive &&
            uiState.alarmVibrationAlert == null &&
            !uiState.ignitionOn &&
            !showAppUpdateSheet &&
            !uiState.firmwareUpdateBannerDismissed &&
            autoShownFwUpdateKey != key
        ) {
            autoShownFwUpdateKey = key
            showFirmwareUpdatePrompt = true
        }
    }

    if (showAppUpdateSheet && updateReleaseForSheet != null) {
        InAppUpdateSheet(
            release = updateReleaseForSheet,
            onSuppressNextBackgroundLock = onSuppressNextBackgroundLock,
            onDismiss = { showAppUpdateSheet = false }
        )
    }

    if (showFirmwareUpdatePrompt && availableFwUpdate != null) {
        AlertDialog(
            onDismissRequest = { showFirmwareUpdatePrompt = false },
            icon = {
                Icon(
                    imageVector = Icons.Filled.SystemUpdate,
                    contentDescription = "Pembaruan Perangkat",
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = {
                Text(
                    text = "Pembaruan Perangkat Tersedia",
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            text = {
                Text(
                    text = "Tersedia pembaruan untuk ${availableFwUpdate.variant.displayLabel}: v${availableFwUpdate.currentVersion} → v${availableFwUpdate.targetVersion}.\n\nPastikan Kontak tetap OFF dan Hotspot HP tetap aktif sebelum memulai.",
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showFirmwareUpdatePrompt = false
                        onOpenFirmwareUpdate()
                    },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text("Perbarui Sekarang")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showFirmwareUpdatePrompt = false
                        onDismissFirmwareUpdateBanner()
                    },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text("Nanti")
                }
            }
        )
    }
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

    if (showManualAutoStartDialog) {
        val warningTint = if (isCockpitDarkTheme()) StatusWarning else StatusWarningLight
        AlertDialog(
            onDismissRequest = { showManualAutoStartDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Filled.WarningAmber,
                    contentDescription = "Pengaman Auto-Start Transmisi Manual",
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
                    text = "Auto-Start akan menyalakan kontak & starter otomatis saat HP mendekat ke $vehicleWord.\n\nHanya aktifkan jika pengaman posisi Gigi Netral (N) sudah terpasang agar $vehicleWord tidak melompat saat gigi masuk.",
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showManualAutoStartDialog = false
                        onToggleAutoStart()
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("btn_confirm_manual_auto_start")
                ) {
                    Text("Tetap Aktifkan")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showManualAutoStartDialog = false },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text("Batal")
                }
            }
        )
    }

    if (showSleepDialog) {
        AlertDialog(
            onDismissRequest = {
                showSleepDialog = false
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
                    text = "Perangkat akan otomatis mengunci Mode Aman, memberi 3x bunyi pendek, lalu mematikan koneksi WiFi untuk menghemat aki (juga aktif otomatis setelah 12 jam parkir atau dengan menahan Tombol 1 Remote Fisik selama 2–3 detik).\n\n" +
                        "• Remote Fisik (Tombol 1–4) tetap aktif seperti biasa. Kunci kontak fisik tetap terlindungi alarm selama Mode Aman dan dapat digunakan kembali setelah dibuka ke Mode Normal (Tombol 2).\n" +
                        "• Untuk menyalakan koneksi HP kembali: tahan Tombol 2 Remote Fisik selama 2–3 detik hingga terdengar 2x bunyi pendek.",
                    textAlign = TextAlign.Start,
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSleepDialog = false
                        onExecuteAction(MotorAction.SLEEP)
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
                    },
                    modifier = Modifier.minimumInteractiveComponentSize()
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
 * tanpa scroll di layar normal. Bila layar sangat pendek/landscape atau font besar,
 * dial & teks tetap proporsional 1:1 (tanpa gepeng) dan dapat digulir mulus ke bawah.
 */
@Composable
private fun AutoFitCockpitLayout(
    viewportHeight: androidx.compose.ui.unit.Dp,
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
        val viewportPx = viewportHeight.roundToPx().coerceAtLeast(0)
        val minDockPx = 138.dp.roundToPx()

        val topPlaceable = measurables[0].measure(
            constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity)
        )
        val remainingH = if (viewportPx > 0) {
            viewportPx - topPlaceable.height
        } else {
            minDockPx
        }

        val dockTargetH = if (remainingH >= minDockPx) remainingH else minDockPx
        val bottomPlaceable = measurables[1].measure(
            constraints.copy(minHeight = dockTargetH, maxHeight = dockTargetH)
        )

        val totalH = topPlaceable.height + bottomPlaceable.height
        val layoutH = maxOf(viewportPx, totalH)

        layout(maxW, layoutH) {
            topPlaceable.placeRelative(0, 0)
            bottomPlaceable.placeRelative(0, topPlaceable.height)
        }
    }
}
