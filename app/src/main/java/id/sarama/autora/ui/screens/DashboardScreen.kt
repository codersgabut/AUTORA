package id.sarama.autora.ui.screens

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.WarningAmber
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
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import id.sarama.autora.data.MotorAction
import id.sarama.autora.data.MotorEntity
import id.sarama.autora.network.DynamicFeatureItem
import id.sarama.autora.ui.components.GloveCockpitView
import id.sarama.autora.ui.components.InAppUpdateSheet
import id.sarama.autora.ui.components.LowBatterySafeguardBanner
import id.sarama.autora.ui.components.QuickMotorPickerSheet
import id.sarama.autora.ui.components.QuickParkingSheet
import id.sarama.autora.ui.components.WalkAwayAlertBanner
import id.sarama.autora.ui.components.WarmUpDurationSheet
import id.sarama.autora.ui.theme.StatusWarning
import id.sarama.autora.ui.theme.StatusWarningLight
import id.sarama.autora.ui.theme.isCockpitDarkTheme
import id.sarama.autora.viewmodel.WifiMotorUiState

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
    onUpdateVehicleMode: (id.sarama.autora.data.VehicleMode) -> Unit = {},
    onCycleThemeStyle: () -> Unit = {},
    onToggleValetMode: () -> Unit = {},
    onVerifyOwnerPin: ((String, (Boolean) -> Unit) -> Unit)? = null,
    onVerifyOwnerPattern: ((String, (Boolean) -> Unit) -> Unit)? = null,
    onOpenPasswordScreen: () -> Unit = {},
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
        id.sarama.autora.network.BiometricAuthHelper.authenticate(
            context = context,
            title = "$actionLabel via Sidik Jari",
            subtitle = "Tempelkan sidik jari pemilik untuk melanjutkan pada $vehicleWord",
            mode = id.sarama.autora.network.BiometricPromptMode.FINGERPRINT,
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

    val requestOwnerVerification = rememberOwnerVerification(
        uiState = uiState,
        onVerifyPin = onVerifyOwnerPin,
        onVerifyPattern = onVerifyOwnerPattern,
        onOpenPinSettings = onOpenPasswordScreen
    )
    // Mematikan pengaman butuh verifikasi pemilik; menyalakannya tidak
    val guardedToggleVibrationSensor: () -> Unit = {
        if (isLiveConnected && !uiState.isVehicleModeHardwareMismatch && uiState.settings.vibrationSensorEnabled) {
            requestOwnerVerification(
                OwnerVerificationRequest(
                    featureName = "Nonaktifkan Sensor Getar",
                    subtitle = "Konfirmasi pemilik sebelum mematikan sensor getar kendaraan",
                    actionButtonLabel = "Verifikasi & Matikan",
                    onVerified = onToggleVibrationSensor
                )
            )
        } else {
            onToggleVibrationSensor()
        }
    }

    val guardedExecuteAction: (MotorAction) -> Unit = { action ->
        if (uiState.isVehicleModeHardwareMismatch) {
            // Langsung teruskan ke executor agar pesan blokir tampil tanpa memunculkan dialog sidik jari/gigi netral
            onExecuteAction(action)
        } else {
            val requiresFingerprintStart = action.isEngineStartAction ||
                action == MotorAction.IGNITION_ON ||
                action == MotorAction.STARTER_PRESS ||
                action == MotorAction.CAR_KONTAK_ON ||
                action == MotorAction.CAR_UNLOCK ||
                action == MotorAction.SEAT ||
                action == MotorAction.MODE_NORMAL ||
                action == MotorAction.CAR_MODE_NORMAL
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
                            hasSeat = uiState.effectiveHasSeatActuator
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
        val pinToViewport = viewportHeight >= COCKPIT_PIN_MIN_HEIGHT
        AutoFitCockpitLayout(
            viewportHeight = viewportHeight,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp)
                .then(if (!pinToViewport) Modifier.verticalScroll(rememberScrollState()) else Modifier),
            topContent = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (pinToViewport) Modifier.fillMaxHeight() else Modifier)
                        .padding(top = 2.dp, bottom = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    // ZONE 1 & 2: Header + Hero Motor tetap di atas, menu tombol mengisi sisa ruang di tengah
                    id.sarama.autora.ui.components.PremiumAutomotiveCockpit(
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
                        onToggleVibrationSensor = guardedToggleVibrationSensor,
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
                            if (!uiState.isCarMode && !isLiveConnected) {
                                onPromptOffline()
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
                        viewportHeight = viewportHeight,
                        modifier = Modifier
                            .padding(horizontal = 8.dp)
                            .then(if (pinToViewport) Modifier.weight(1f) else Modifier)
                    )
                }
            },
            bottomDock = {
                // ZONE 2: Dock Lokasi Parkir & Navigasi Maps bertinggi seragam tetap di semua tema
                id.sarama.autora.ui.components.ThemedCockpitUtilityDock(
                    uiState = uiState,
                    onOpenParkingSheet = {
                        if (!acceptDockUiTap()) return@ThemedCockpitUtilityDock
                        showParkingSheet = true
                    },
                    onToggleFloating = {
                        if (!acceptDockUiTap()) return@ThemedCockpitUtilityDock
                        onToggleFloating()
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
            motorName = uiState.matchingSelectedMotor?.name ?: if (uiState.isCarMode) "Autora - Mobil" else "Autora - Motor",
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

    val updateReleaseForSheet = uiState.availableAppUpdate?.takeIf {
        id.sarama.autora.network.GitHubReleaseChecker.isNewerVersion(
            it.normalizedVersion,
            id.sarama.autora.BuildConfig.VERSION_NAME
        )
    }
    val availableFwUpdate = uiState.availableFirmwareUpdate

    // Auto-popup 1: Pembaruan Aplikasi (APK) langsung muncul otomatis saat buka aplikasi (1x per versi)
    LaunchedEffect(
        updateReleaseForSheet?.tagName,
        uiState.isPinUnlocked,
        uiState.settings.firstRunSetupCompleted,
        uiState.gloveModeActive,
        uiState.alarmVibrationAlert,
        uiState.isAppUpdateBannerDismissed
    ) {
        val rel = updateReleaseForSheet
        if (rel == null) {
            showAppUpdateSheet = false
            return@LaunchedEffect
        }
        if (uiState.isPinUnlocked &&
            uiState.settings.firstRunSetupCompleted &&
            !uiState.gloveModeActive &&
            uiState.alarmVibrationAlert == null &&
            !uiState.isAppUpdateBannerDismissed &&
            autoShownAppUpdateTag != rel.tagName
        ) {
            autoShownAppUpdateTag = rel.tagName
            showAppUpdateSheet = true
        }
    }

    // Auto-popup 2: Pembaruan Firmware muncul otomatis saat perangkat terhubung & Kontak OFF (1x per varian+versi)
    LaunchedEffect(
        availableFwUpdate?.let { "${it.variant.name}:${it.targetVersion}" },
        uiState.isPinUnlocked,
        uiState.settings.firstRunSetupCompleted,
        uiState.gloveModeActive,
        uiState.alarmVibrationAlert,
        uiState.ignitionOn,
        showAppUpdateSheet,
        uiState.isFirmwareUpdateBannerDismissed
    ) {
        val fw = availableFwUpdate
        if (fw == null) {
            showFirmwareUpdatePrompt = false
            return@LaunchedEffect
        }
        val key = "${fw.variant.name}:${fw.targetVersion}"
        if (uiState.isPinUnlocked &&
            uiState.settings.firstRunSetupCompleted &&
            !uiState.gloveModeActive &&
            uiState.alarmVibrationAlert == null &&
            !uiState.ignitionOn &&
            !showAppUpdateSheet &&
            !uiState.isFirmwareUpdateBannerDismissed &&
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
            onDismiss = {
                showAppUpdateSheet = false
                onDismissAppUpdateBanner()
            }
        )
    }

    if (showFirmwareUpdatePrompt && availableFwUpdate != null) {
        AlertDialog(
            onDismissRequest = {
                showFirmwareUpdatePrompt = false
                onDismissFirmwareUpdateBanner()
            },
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
                        onDismissFirmwareUpdateBanner()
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
                    text = "Perangkat akan otomatis mengunci Mode Aman, memberi 3× bunyi pendek, lalu mematikan koneksi Wi-Fi untuk menghemat aki (juga bisa dengan menahan Tombol 1 Remote Fisik selama 2–3 detik).\n\n" +
                        "• Remote Fisik (Tombol 1–4) tetap aktif seperti biasa. Kunci kontak fisik tetap terlindungi alarm selama Mode Aman dan dapat digunakan kembali setelah dibuka ke Mode Normal (Tombol 2).\n" +
                        when {
                            uiState.firmwareCapabilities.hasBle ->
                                "• Bluetooth tetap aktif, jadi HP Anda terhubung lagi sendiri saat mendekat. Wi-Fi menyala lagi dengan menahan Tombol 2 Remote Fisik selama 2–3 detik."
                            uiState.lending?.supportsPasses == true ->
                                "• Untuk menyalakan koneksi HP kembali: putar kunci kontak ke ON atau tekan tombol starter sekali (${vehicleWord.lowercase()} tetap terkunci), atau tahan Tombol 2 Remote Fisik selama 2–3 detik."
                            else ->
                                "• Untuk menyalakan koneksi HP kembali: tahan Tombol 2 Remote Fisik selama 2–3 detik hingga terdengar 2× bunyi pendek. Remote harus sudah terdaftar."
                        },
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



private val COCKPIT_PIN_MIN_HEIGHT = 500.dp

/**
 * Tata letak 3-zona tetap:
 * 1. Atas: Header + Hero Motor menempel dari paling atas dengan tinggi identik di semua tema.
 * 2. Bawah: Dock Lokasi Parkir / Google Maps menempel di paling bawah dengan tinggi identik.
 * 3. Tengah: Menu tombol menyesuaikan sisa ruang secara proporsional 1:1 (tanpa gepeng).
 * Pada layar sangat pendek / landscape (< 500.dp), konten tetap dapat digulir mulus.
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
        val fixedDockPx = (when {
            viewportHeight < 560.dp -> 84.dp
            viewportHeight < 620.dp -> 92.dp
            else -> 104.dp
        }).roundToPx()
        val pinToViewport = viewportHeight >= COCKPIT_PIN_MIN_HEIGHT && viewportPx > fixedDockPx

        val bottomPlaceable = measurables[1].measure(
            constraints.copy(minHeight = fixedDockPx, maxHeight = fixedDockPx)
        )

        if (pinToViewport) {
            val topSlotPx = (viewportPx - fixedDockPx).coerceAtLeast(1)
            val topPlaceable = measurables[0].measure(
                constraints.copy(minHeight = topSlotPx, maxHeight = topSlotPx)
            )
            layout(maxW, viewportPx) {
                topPlaceable.placeRelative(0, 0)
                bottomPlaceable.placeRelative(0, topSlotPx)
            }
        } else {
            val topPlaceable = measurables[0].measure(
                constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity)
            )
            val totalH = topPlaceable.height + bottomPlaceable.height
            val layoutH = maxOf(viewportPx, totalH)
            layout(maxW, layoutH) {
                topPlaceable.placeRelative(0, 0)
                bottomPlaceable.placeRelative(0, topPlaceable.height)
            }
        }
    }
}
