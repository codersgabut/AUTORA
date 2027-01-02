package id.sarama.autora.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.core.content.ContextCompat
import id.sarama.autora.data.MotorAction
import id.sarama.autora.data.MotorEntity
import id.sarama.autora.ui.components.InAppUpdateSheet
import id.sarama.autora.ui.components.QuickMotorPickerSheet
import id.sarama.autora.ui.components.QuickParkingSheet
import id.sarama.autora.ui.components.VoiceCommandSheet
import id.sarama.autora.ui.components.WarmUpDurationSheet
import id.sarama.autora.ui.theme.StatusWarning
import id.sarama.autora.ui.theme.StatusWarningLight
import id.sarama.autora.ui.theme.isCockpitDarkTheme
import id.sarama.autora.viewmodel.WifiMotorUiState
import id.sarama.autora.voice.AutoraVoiceCommandEngine
import id.sarama.autora.voice.VoiceCommandOutcome
import id.sarama.autora.voice.VoiceVehicleContext
import id.sarama.autora.voice.VoiceVehicleProfile
import id.sarama.autora.voice.rememberAutoraVoiceController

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
    onUpdateParkingPhoto: (String) -> Unit = {},
    onClearParkingSpot: () -> Unit,
    onQuickReconnect: () -> Unit,
    onStartWarmUp: (Int) -> Unit,
    onExtendWarmUp: () -> Unit,
    onStopWarmUpAndKill: () -> Unit,
    onCancelWarmUpKeepRunning: () -> Unit,
    onToggleAutoStart: () -> Unit,
    onToggleSilence: () -> Unit,
    onSetSilenceMode: (Boolean) -> Unit = { _ -> onToggleSilence() },
    onToggleVibrationSensor: () -> Unit = {},
    onPromptOffline: () -> Unit = {},
    onRefreshNetwork: () -> Unit,
    onOpenMotorsScreen: () -> Unit,
    onOpenVehicleEditor: () -> Unit,
    onDismissLowBatteryAlert: () -> Unit = {},
    onUpdateVehicleMode: (id.sarama.autora.data.VehicleMode) -> Unit = {},
    onToggleValetMode: () -> Unit = {},
    onSetValetMode: (Boolean) -> Unit = { _ -> onToggleValetMode() },
    onVerifyOwnerPin: ((String, (Boolean) -> Unit) -> Unit)? = null,
    onVerifyOwnerPattern: ((String, (Boolean) -> Unit) -> Unit)? = null,
    onOpenPasswordScreen: () -> Unit = {},
    onSuppressNextBackgroundLock: () -> Unit = {},
    onDismissAppUpdate: () -> Unit = {},
    onOpenFirmwareUpdate: () -> Unit = {},
    onDismissFirmwareUpdate: () -> Unit = {},
    onOpenNetworkScreen: () -> Unit = {},
    onMarkOilChanged: () -> Unit = {},
    onMarkStnkPaid: () -> Unit = {},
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
    var showVoiceSheet by remember { mutableStateOf(false) }
    var lastVoiceTranscript by remember { mutableStateOf("") }
    var lastVoiceOutcome by remember { mutableStateOf<VoiceCommandOutcome?>(null) }
    var sessionTtsOverride by remember(uiState.settings.voiceReplyTtsEnabled) { mutableStateOf<Boolean?>(null) }
    var voicePermissionDenied by remember { mutableStateOf(false) }
    val effectiveVoiceTtsEnabled = sessionTtsOverride ?: uiState.settings.voiceReplyTtsEnabled

    val voiceMaintenanceMotor = uiState.matchingSelectedMotor ?: uiState.selectedMotor
    val voiceVehicleName = voiceMaintenanceMotor?.name?.ifBlank {
        if (uiState.isCarMode) "Autora - Mobil" else "Autora - Motor"
    } ?: if (uiState.isCarMode) "Autora - Mobil" else "Autora - Motor"

    var voiceControllerRef by remember { mutableStateOf<id.sarama.autora.voice.AutoraVoiceController?>(null) }

    val handleVoiceTranscript: (String) -> Unit = { transcript ->
        lastVoiceTranscript = transcript
        val maintenance = id.sarama.autora.data.VehicleMaintenancePolicy.evaluate(voiceMaintenanceMotor)
        val spot = uiState.activeParkingSpot
        val parkingAgeMins = spot?.savedAtMs?.takeIf { it > 0L }?.let {
            ((System.currentTimeMillis() - it) / 60_000L).coerceAtLeast(0L)
        }
        val voiceCtx = VoiceVehicleContext(
            isCarMode = uiState.isCarMode,
            vehicleName = voiceVehicleName,
            isConnected = isLiveConnected,
            isHardwareMismatch = uiState.isVehicleModeHardwareMismatch,
            isEngineRunning = if (uiState.isCarMode) uiState.ignitionOn || uiState.engineStartedInCycle else uiState.engineStartedInCycle,
            ignitionOn = uiState.ignitionOn,
            lockModeAman = uiState.lockModeAman,
            carDoorsLocked = uiState.carDoorsLocked,
            carAcOn = uiState.carAcOn,
            carHandbrakeOn = uiState.carHandbrakeOn,
            carRemoteStartAllowed = uiState.carRemoteStartAllowed,
            carAntiBegalOn = uiState.carAntiBegalOn,
            silenceMode = uiState.settings.silenceMode,
            vibrationSensorEnabled = uiState.settings.vibrationSensorEnabled,
            valetModeEnabled = uiState.settings.valetModeEnabled,
            keylessEnabled = uiState.settings.autoStartEnabled,
            hasBatteryAdc = uiState.firmwareCapabilities.hasBatteryAdc,
            hasBle = uiState.firmwareCapabilities.hasBle,
            batteryVolts = uiState.moduleBatteryVolts,
            chargingWeak = uiState.moduleChargingWeak || uiState.carExtras?.chargingWeak == true,
            overcharge = uiState.moduleOvercharge,
            moduleTempC = uiState.moduleTempC,
            moduleTempHigh = uiState.moduleTempHigh,
            moduleRssi = uiState.moduleRssi,
            isBleActive = uiState.isBleActive,
            warmUpRunning = uiState.warmUpTimer.isRunning,
            warmUpRemainingSeconds = uiState.warmUpTimer.remainingSeconds,
            hasParkingSpot = spot != null,
            parkingNote = spot?.note.orEmpty(),
            parkingAgeMinutes = parkingAgeMins,
            oilDaysRemaining = maintenance.oilDaysRemaining?.toLong(),
            oilDueLabel = id.sarama.autora.data.VehicleMaintenancePolicy.formatDisplayDate(maintenance.oilNextDueIso),
            stnkDaysRemaining = maintenance.stnkDaysRemaining?.toLong(),
            stnkDueLabel = id.sarama.autora.data.VehicleMaintenancePolicy.formatDisplayDate(maintenance.stnkDueIso),
            availableVehicles = uiState.motors.map { m ->
                VoiceVehicleProfile(
                    id = m.id,
                    name = m.name,
                    isCar = id.sarama.autora.data.GarageAutoSelector.isCarProfile(m)
                )
            }
        )
        val outcome = AutoraVoiceCommandEngine.interpret(transcript, voiceCtx)
        lastVoiceOutcome = outcome
        if (effectiveVoiceTtsEnabled) {
            voiceControllerRef?.speak(outcome.spokenReply)
        }
        when (outcome) {
            is VoiceCommandOutcome.ExecuteMotorAction -> onExecuteAction(outcome.action)
            is VoiceCommandOutcome.StartWarmUp -> onStartWarmUp(outcome.minutes)
            is VoiceCommandOutcome.ExtendWarmUp -> onExtendWarmUp()
            is VoiceCommandOutcome.CancelWarmUpKeepRunning -> onCancelWarmUpKeepRunning()
            is VoiceCommandOutcome.ToggleValetMode -> onSetValetMode(outcome.targetEnable)
            is VoiceCommandOutcome.ToggleSilenceMode -> onSetSilenceMode(outcome.targetEnable)
            is VoiceCommandOutcome.ToggleKeyless -> onExecuteAction(
                if (uiState.isCarMode) {
                    if (outcome.targetEnable) MotorAction.CAR_PROXIMITY_ON else MotorAction.CAR_PROXIMITY_OFF
                } else {
                    if (outcome.targetEnable) MotorAction.AUTO_START_ON else MotorAction.AUTO_START_OFF
                }
            )
            is VoiceCommandOutcome.CaptureParkingSpot -> onCaptureParkingSpot()
            is VoiceCommandOutcome.OpenParkingSheet -> {
                showVoiceSheet = false
                showParkingSheet = true
            }
            is VoiceCommandOutcome.SelectVehicle -> {
                uiState.motors.firstOrNull { it.id == outcome.motorId }?.let { onSelectMotor(it) }
            }
            is VoiceCommandOutcome.SwitchVehicleMode -> {
                onUpdateVehicleMode(
                    if (outcome.targetIsCar) id.sarama.autora.data.VehicleMode.CAR
                    else id.sarama.autora.data.VehicleMode.MOTOR
                )
            }
            is VoiceCommandOutcome.TriggerQuickReconnect -> onQuickReconnect()
            is VoiceCommandOutcome.RequiresOwnerVerification -> {
                voiceControllerRef?.stopListening()
                showVoiceSheet = false
                requestOwnerVerification(
                    OwnerVerificationRequest(
                        featureName = outcome.verificationTitle,
                        subtitle = outcome.verificationSubtitle,
                        actionButtonLabel = "Verifikasi & Jalankan",
                        onVerified = {
                            onExecuteAction(outcome.action)
                            if (effectiveVoiceTtsEnabled) {
                                voiceControllerRef?.speak(outcome.verifiedSpokenReply)
                            }
                        }
                    )
                )
            }
            is VoiceCommandOutcome.SpeakOnly -> Unit
        }
    }

    val voiceController = if (uiState.settings.voiceCommandEnabled) {
        rememberAutoraVoiceController(
            ttsEnabled = effectiveVoiceTtsEnabled,
            onTranscriptRecognized = handleVoiceTranscript
        )
    } else {
        null
    }
    LaunchedEffect(voiceController) {
        voiceControllerRef = voiceController
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        voicePermissionDenied = !granted
        showVoiceSheet = true
        if (granted) {
            voiceController?.startListening()
        }
    }

    val openVoiceCommandSheet: () -> Unit = {
        lastVoiceTranscript = ""
        lastVoiceOutcome = null
        voiceController?.clearError()
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            voicePermissionDenied = false
            showVoiceSheet = true
            voiceController?.startListening()
        } else {
            onSuppressNextBackgroundLock()
            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    // Debounce per-tombol ditangani di WifiMotorActionExecutor agar ketukan berurutan antar tombol berbeda selalu 0 ms.
    fun acceptDockUiTap(): Boolean = true

    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        val viewportHeight = maxHeight
        val pinToViewport = viewportHeight >= COCKPIT_PIN_MIN_HEIGHT
        // Tata letak OEM satu tangan: Hero (atas) -> Lokasi Parkir (tengah) -> Semua Tombol Kokpit (bawah)
        id.sarama.autora.ui.components.PremiumAutomotiveCockpit(
            uiState = uiState,
            onSelectVehicleMode = onUpdateVehicleMode,
            onExecuteAction = guardedExecuteAction,
            onToggleIgnition = guardedToggleIgnition,
            onStarterPressDown = guardedStarterPressDown,
            onStarterRelease = onStarterRelease,
            onToggleAutoStart = onToggleAutoStart,
            onToggleSilence = onToggleSilence,
            onToggleVibrationSensor = guardedToggleVibrationSensor,
            onOpenVoiceCommand = if (uiState.settings.voiceCommandEnabled) openVoiceCommandSheet else null,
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
            parkingDock = {
                id.sarama.autora.ui.components.ThemedCockpitUtilityDock(
                    uiState = uiState,
                    onOpenParkingSheet = {
                        if (!acceptDockUiTap()) return@ThemedCockpitUtilityDock
                        showParkingSheet = true
                    }
                )
            },
            viewportHeight = viewportHeight,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp)
                .then(if (pinToViewport) Modifier.fillMaxHeight() else Modifier.verticalScroll(rememberScrollState()))
                .padding(horizontal = 8.dp)
        )

        val healthContext = LocalContext.current
        val healthLifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current
        var isBatteryExempt by remember(healthContext, isLiveConnected) {
            mutableStateOf(BatteryExemption.isExempt(healthContext))
        }
        androidx.compose.runtime.DisposableEffect(healthLifecycle, healthContext) {
            val obs = androidx.lifecycle.LifecycleEventObserver { _, event ->
                if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                    isBatteryExempt = BatteryExemption.isExempt(healthContext)
                }
            }
            healthLifecycle.lifecycle.addObserver(obs)
            onDispose { healthLifecycle.lifecycle.removeObserver(obs) }
        }
        var showHealthSheet by remember { mutableStateOf(false) }
        var dismissedHealthSignature by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
        val maintenanceMotor = uiState.matchingSelectedMotor ?: uiState.selectedMotor
        val maintenanceStatus = remember(
            maintenanceMotor?.id,
            maintenanceMotor?.lastOilChangeDate,
            maintenanceMotor?.oilIntervalMonths,
            maintenanceMotor?.stnkDueDate
        ) {
            id.sarama.autora.data.VehicleMaintenancePolicy.evaluate(maintenanceMotor)
        }
        val diagnosticItems = remember(
            uiState.isCarMode,
            isLiveConnected,
            uiState.firmwareCapabilities.hasBatteryAdc,
            uiState.moduleBatteryVolts,
            uiState.moduleCrankHistory,
            uiState.moduleChargingWeak,
            uiState.carExtras?.chargingWeak,
            uiState.moduleOvercharge,
            uiState.moduleParasiticDrainV,
            uiState.starterCooldownSeconds,
            uiState.carHandbrakeOn,
            uiState.carRemoteStartAllowed,
            uiState.settings.autoStartEnabled,
            isBatteryExempt,
            uiState.moduleTempHigh,
            uiState.moduleResetReason,
            uiState.lending?.rollBattLow,
            maintenanceStatus
        ) {
            id.sarama.autora.data.SmartDiagnosticEngine.diagnose(
                id.sarama.autora.data.DiagnosticInput(
                    isCar = uiState.isCarMode,
                    isLive = isLiveConnected,
                    hasBatteryAdc = uiState.firmwareCapabilities.hasBatteryAdc,
                    batteryVolts = uiState.moduleBatteryVolts,
                    crankHistory = uiState.moduleCrankHistory,
                    chargingWeak = uiState.moduleChargingWeak || uiState.carExtras?.chargingWeak == true,
                    overcharge = uiState.moduleOvercharge,
                    parasiticDrainVolts = uiState.moduleParasiticDrainV,
                    starterCooldownSeconds = uiState.starterCooldownSeconds,
                    carHandbrakeOn = uiState.carHandbrakeOn,
                    carRemoteStartAllowed = uiState.carRemoteStartAllowed,
                    autoStartEnabled = uiState.settings.autoStartEnabled,
                    isBatteryExempt = isBatteryExempt,
                    moduleTempHigh = uiState.moduleTempHigh,
                    moduleResetReason = uiState.moduleResetReason,
                    rollingRemoteBatteryLow = uiState.lending?.rollBattLow == true,
                    oilDaysRemaining = maintenanceStatus.oilDaysRemaining,
                    oilNextDueLabel = id.sarama.autora.data.VehicleMaintenancePolicy.formatDisplayDate(maintenanceStatus.oilNextDueIso),
                    stnkDaysRemaining = maintenanceStatus.stnkDaysRemaining,
                    stnkDueLabel = id.sarama.autora.data.VehicleMaintenancePolicy.formatDisplayDate(maintenanceStatus.stnkDueIso)
                )
            )
        }
        val proactiveAlerts = remember(diagnosticItems) {
            id.sarama.autora.data.SmartDiagnosticEngine.proactiveCockpitAlerts(diagnosticItems)
        }
        val currentHealthSignature = remember(proactiveAlerts) {
            proactiveAlerts.joinToString("|") { "${it.severity}:${it.title}" }
        }
        val visibleHealthAlerts = if (currentHealthSignature.isNotEmpty() && currentHealthSignature != dismissedHealthSignature) {
            proactiveAlerts
        } else {
            emptyList()
        }

        CockpitFloatingOverlayStack(
            uiState = uiState,
            warmUpPopupHidden = warmUpPopupHidden,
            onMinimizeWarmUp = { warmUpPopupHidden = true },
            onExtendWarmUp = onExtendWarmUp,
            onStopWarmUpAndKill = onStopWarmUpAndKill,
            onCancelWarmUpKeepRunning = onCancelWarmUpKeepRunning,
            onSelectVehicleMode = onUpdateVehicleMode,
            onOpenVehicleEditor = onOpenVehicleEditor,
            onDismissLowBatteryAlert = onDismissLowBatteryAlert,
            onDismissWalkAwayAlert = onDismissWalkAwayAlert,
            onDismissAlarmAlert = onDismissAlarmAlert,
            onExecuteAction = onExecuteAction,
            proactiveHealthAlerts = visibleHealthAlerts,
            onOpenHealthSheet = { showHealthSheet = true },
            onDismissHealthAlerts = { dismissedHealthSignature = currentHealthSignature },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .zIndex(50f)
        )

        if (showHealthSheet && proactiveAlerts.isNotEmpty()) {
            id.sarama.autora.ui.components.SmartHealthSummarySheet(
                alerts = proactiveAlerts,
                onOpenBatteryExemption = {
                    onSuppressNextBackgroundLock()
                    BatteryExemption.request(healthContext)
                },
                onOpenNetwork = onOpenNetworkScreen,
                onMarkOilChanged = onMarkOilChanged,
                onMarkStnkPaid = onMarkStnkPaid,
                onDismiss = { showHealthSheet = false }
            )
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
            motorName = uiState.matchingSelectedMotor?.name ?: if (uiState.isCarMode) "Autora - Mobil" else "Autora - Motor",
            endHint = warmUpEndHint(uiState.isCarMode, uiState.motorStandTest),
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
            parkingSpot = uiState.activeParkingSpot,
            hasLocationPermission = hasLocationPermission,
            isCapturingParking = uiState.isCapturingParking,
            parkingCaptureStatus = uiState.parkingCaptureStatus,
            onCaptureParkingSpot = onCaptureParkingSpot,
            onUpdateParkingNote = onUpdateParkingNote,
            onUpdateParkingPhoto = onUpdateParkingPhoto,
            onClearParkingSpot = onClearParkingSpot,
            onSuppressNextBackgroundLock = onSuppressNextBackgroundLock,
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
        uiState.alarmVibrationAlert,
        uiState.isAppUpdateDismissed
    ) {
        val rel = updateReleaseForSheet
        if (rel == null) {
            showAppUpdateSheet = false
            return@LaunchedEffect
        }
        if (uiState.isPinUnlocked &&
            uiState.settings.firstRunSetupCompleted &&
            uiState.alarmVibrationAlert == null &&
            !uiState.isAppUpdateDismissed &&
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
        uiState.alarmVibrationAlert,
        uiState.ignitionOn,
        showAppUpdateSheet,
        uiState.isFirmwareUpdateDismissed
    ) {
        val fw = availableFwUpdate
        if (fw == null) {
            showFirmwareUpdatePrompt = false
            return@LaunchedEffect
        }
        val key = "${fw.variant.name}:${fw.targetVersion}"
        if (uiState.isPinUnlocked &&
            uiState.settings.firstRunSetupCompleted &&
            uiState.alarmVibrationAlert == null &&
            !uiState.ignitionOn &&
            !showAppUpdateSheet &&
            !uiState.isFirmwareUpdateDismissed &&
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
                onDismissAppUpdate()
            }
        )
    }

    if (showFirmwareUpdatePrompt && availableFwUpdate != null) {
        AlertDialog(
            onDismissRequest = {
                showFirmwareUpdatePrompt = false
                onDismissFirmwareUpdate()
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
                    text = "Tersedia pembaruan untuk ${availableFwUpdate.variant.displayLabel}: v${availableFwUpdate.currentVersion} → v${availableFwUpdate.targetVersion}.\n\nPastikan Kontak tetap OFF dan Hotspot ponsel tetap aktif sebelum memulai.",
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showFirmwareUpdatePrompt = false
                        onDismissFirmwareUpdate()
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
                        onDismissFirmwareUpdate()
                    },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text("Nanti")
                }
            }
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
                            uiState.lending?.supportsPasses == true ->
                                "• Untuk menyalakan koneksi ponsel kembali: putar kunci kontak ke ON atau tekan tombol starter sekali (${vehicleWord.lowercase()} tetap terkunci), atau tahan Tombol 2 Remote Fisik selama 2–3 detik."
                            else ->
                                "• Untuk menyalakan koneksi ponsel kembali: tahan Tombol 2 Remote Fisik selama 2–3 detik hingga terdengar 2× bunyi pendek. Remote harus sudah terdaftar."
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

    if (showVoiceSheet && uiState.settings.voiceCommandEnabled) {
        val controller = voiceController
        val displayTranscript = when {
            controller?.isListening == true && controller.partialTranscript.isNotBlank() ->
                controller.partialTranscript
            else -> lastVoiceTranscript
        }
        val displayError = when {
            voicePermissionDenied ->
                "Izin mikrofon ditolak. Anda tetap dapat mengetuk contoh perintah di bawah atau mengizinkan mikrofon di Setelan Ponsel."
            else -> controller?.errorMessage
        }
        VoiceCommandSheet(
            vehicleName = voiceVehicleName,
            isCarMode = uiState.isCarMode,
            isConnected = isLiveConnected,
            isListening = controller?.isListening == true,
            isSpeaking = controller?.isSpeaking == true,
            ttsEnabled = effectiveVoiceTtsEnabled,
            rmsDb = controller?.rmsDb ?: 0f,
            transcript = displayTranscript,
            errorMessage = displayError,
            outcome = lastVoiceOutcome,
            onToggleTts = {
                val next = !effectiveVoiceTtsEnabled
                sessionTtsOverride = next
                if (!next) controller?.stopSpeaking()
            },
            onMicTap = {
                if (controller?.isListening == true) {
                    controller.stopListening()
                } else {
                    val granted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED
                    if (granted) {
                        voicePermissionDenied = false
                        controller?.startListening()
                    } else {
                        onSuppressNextBackgroundLock()
                        audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                }
            },
            onSuggestionTap = { phrase ->
                controller?.stopListening()
                controller?.clearError()
                handleVoiceTranscript(phrase)
            },
            onDismiss = {
                showVoiceSheet = false
                controller?.cancelAll()
            }
        )
    }
}



private val COCKPIT_PIN_MIN_HEIGHT = 500.dp
