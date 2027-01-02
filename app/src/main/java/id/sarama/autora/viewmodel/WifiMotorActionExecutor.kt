package id.sarama.autora.viewmodel

import androidx.lifecycle.viewModelScope
import id.sarama.autora.data.MotorAction
import id.sarama.autora.network.ModuleStatusBits
import id.sarama.autora.network.MotorCommandResult
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal fun WifiMotorViewModel.performExecuteAction(
    action: MotorAction,
    onFinished: ((Boolean) -> Unit)? = null
) {
    // Hard Guardrail Isolasi Mode Motor vs Mobil (Lapis 1: UI Mode vs Tipe Aksi)
    val snapshotUi = uiState.value
    val isCarModeActive = snapshotUi.isCarMode
    if (!isCarModeActive && action.isCarOnlyAction) {
        emitCommandFeedback("Fungsi ini hanya tersedia di Mode Mobil.", isError = true)
        onFinished?.invoke(false)
        return
    }
    if (isCarModeActive && action.isMotorOnlyAction) {
        emitCommandFeedback("Fungsi ini hanya tersedia di Mode Motor.", isError = true)
        onFinished?.invoke(false)
        return
    }

    // Hard Guardrail Isolasi Hardware vs UI Mode (Lapis 2: Cegah dobel reaksi lintas kendaraan)
    if (action != MotorAction.STATUS &&
        action != MotorAction.STARTER_RELEASE &&
        snapshotUi.isVehicleModeHardwareMismatch
    ) {
        val hwIsCar = snapshotUi.connectedHardwareIsCar == true
        val msg = if (hwIsCar) {
            "Terhubung ke mobil. Beralih ke Mode Mobil untuk mengendalikannya."
        } else {
            "Terhubung ke motor. Beralih ke Mode Motor untuk mengendalikannya."
        }
        emitCommandFeedback(msg, isError = true)
        onFinished?.invoke(false)
        return
    }

    val isSafetyBypass = action == MotorAction.STATUS ||
        action == MotorAction.STARTER_PRESS ||
        action == MotorAction.STARTER_RELEASE ||
        action == MotorAction.IGNITION_OFF ||
        action == MotorAction.CAR_ENGINE_STOP ||
        action == MotorAction.CAR_KONTAK_OFF ||
        action == MotorAction.MODE_AMAN ||
        action == MotorAction.CAR_MODE_AMAN ||
        action == MotorAction.CAR_ALARM_STOP ||
        action == MotorAction.PANIC_ALARM
    val nowMs = System.currentTimeMillis()
    val lastSameActionMs = lastActionDispatchByActionMs[action] ?: 0L
    if (!isSafetyBypass && (nowMs - lastSameActionMs) < 140L) {
        onFinished?.invoke(false)
        return
    }

    val prevSnapshot = transientState.value
    val isConnectedLive = prevSnapshot.isModuleConnected || prevSnapshot.isWebSocketConnected
    if (action != MotorAction.STATUS && action != MotorAction.STARTER_RELEASE && !isConnectedLive) {
        notifyModuleNotConnected()
        onFinished?.invoke(false)
        return
    }
    val prevEngineStartedInCycle = engineStartedInCycle
    val currentSettings = uiState.value.settings
    val effectiveAutoStart = prevSnapshot.optimisticAutoStart ?: currentSettings.autoStartEnabled
    val effectiveSilence = prevSnapshot.optimisticSilenceMode ?: currentSettings.silenceMode
    val effectiveVibrationSensor = prevSnapshot.optimisticVibrationSensor ?: currentSettings.vibrationSensorEnabled
    val prevVibrationSensor = prevSnapshot.optimisticVibrationSensor
    val wasConnected = prevSnapshot.isModuleConnected
    repository.triggerInstantActionFeedback(action)

    // Strict anti-2nd-command guard across all modes BEFORE network send
    if (action == MotorAction.DIRECT_START ||
        action == MotorAction.CAR_ENGINE_START
    ) {
        if (directStartInFlight) {
            onFinished?.invoke(true)
            return
        }
    }
    val hasKnownLockState = isConnectedLive || lockSeq > 0L
    val hasKnownRemoteState = isConnectedLive || remoteSeq > 0L
    val hasKnownAutoStartState = isConnectedLive || autoStartSeq > 0L || prevSnapshot.optimisticAutoStart != null
    val hasKnownSilenceState = isConnectedLive || silenceSeq > 0L || prevSnapshot.optimisticSilenceMode != null
    val hasKnownVibrationSensorState = isConnectedLive || vibrationSensorSeq > 0L || prevSnapshot.optimisticVibrationSensor != null
    val alreadyInState = when (action) {
        MotorAction.IGNITION_ON, MotorAction.CAR_KONTAK_ON ->
            prevSnapshot.ignitionOn && !prevSnapshot.lockModeAman
        MotorAction.DIRECT_START, MotorAction.CAR_ENGINE_START ->
            !prevSnapshot.lockModeAman && prevSnapshot.ignitionOn && (engineStartedInCycle || prevSnapshot.engineStartedInCycle)
        MotorAction.MODE_NORMAL, MotorAction.CAR_MODE_NORMAL ->
            hasKnownLockState && !prevSnapshot.lockModeAman && prevSnapshot.alarmVibrationAlert == null
        MotorAction.AUTO_START_ON, MotorAction.CAR_PROXIMITY_ON ->
            effectiveAutoStart
        MotorAction.AUTO_START_OFF, MotorAction.CAR_PROXIMITY_OFF ->
            hasKnownAutoStartState && !effectiveAutoStart
        MotorAction.SILENCE, MotorAction.CAR_SILENT_ON ->
            effectiveSilence
        MotorAction.SOUND, MotorAction.CAR_SILENT_OFF ->
            hasKnownSilenceState && !effectiveSilence
        MotorAction.REMOTE_ON ->
            hasKnownRemoteState && prevSnapshot.remoteFisikOn
        MotorAction.REMOTE_OFF ->
            hasKnownRemoteState && !prevSnapshot.remoteFisikOn
        MotorAction.VIBRATION_SENSOR_ON ->
            hasKnownVibrationSensorState && effectiveVibrationSensor
        MotorAction.VIBRATION_SENSOR_OFF ->
            hasKnownVibrationSensorState && !effectiveVibrationSensor
        else -> false
    }
    if (alreadyInState) {
        onFinished?.invoke(true)
        return
    }
    if (!isSafetyBypass) {
        lastActionDispatchByActionMs[action] = nowMs
    }

    if (action == MotorAction.FIND_VEHICLE) {
        val nowMs = System.currentTimeMillis()
        if (nowMs - lastFindVehicleClickAtMs < WifiMotorViewModel.FIND_VEHICLE_COOLDOWN_MS) {
            onFinished?.invoke(true)
            return
        }
        lastFindVehicleClickAtMs = nowMs
    }

    if (action == MotorAction.IGNITION_OFF ||
        action == MotorAction.MODE_AMAN ||
        action == MotorAction.SLEEP ||
        action == MotorAction.CAR_ENGINE_STOP ||
        action == MotorAction.CAR_KONTAK_OFF ||
        action == MotorAction.CAR_MODE_AMAN
    ) {
        // Hitungan pemanasan berhenti setelah modul menerima perintah ini; bila gagal terkirim, timernya memang masih berjalan
        engineStartedInCycle = false
    }

    val prevAutoStart = prevSnapshot.optimisticAutoStart
    val prevSilence = prevSnapshot.optimisticSilenceMode

    val touchesIgnition = action.isEngineStartAction ||
        action == MotorAction.IGNITION_ON ||
        action == MotorAction.IGNITION_OFF ||
        action == MotorAction.MODE_AMAN ||
        action == MotorAction.SLEEP ||
        action == MotorAction.CAR_KONTAK_ON ||
        action == MotorAction.CAR_KONTAK_OFF ||
        action == MotorAction.CAR_ENGINE_STOP ||
        action == MotorAction.CAR_MODE_AMAN
    val touchesLock = action == MotorAction.MODE_AMAN ||
        action == MotorAction.MODE_NORMAL ||
        action == MotorAction.IGNITION_ON ||
        action == MotorAction.DIRECT_START ||
        action == MotorAction.CAR_MODE_AMAN ||
        action == MotorAction.CAR_MODE_NORMAL
    val touchesRemote = action == MotorAction.REMOTE_ON || action == MotorAction.REMOTE_OFF
    val touchesAutoStart = action == MotorAction.AUTO_START_ON ||
        action == MotorAction.AUTO_START_OFF ||
        action == MotorAction.CAR_PROXIMITY_ON ||
        action == MotorAction.CAR_PROXIMITY_OFF
    val touchesSilence = action == MotorAction.SILENCE ||
        action == MotorAction.SOUND ||
        action == MotorAction.CAR_SILENT_ON ||
        action == MotorAction.CAR_SILENT_OFF
    val touchesVibrationSensor = action == MotorAction.VIBRATION_SENSOR_ON || action == MotorAction.VIBRATION_SENSOR_OFF

    val targetIgnitionOn = action.isEngineStartAction ||
        action == MotorAction.IGNITION_ON ||
        action == MotorAction.CAR_KONTAK_ON
    val targetLockModeAman = action == MotorAction.MODE_AMAN || action == MotorAction.CAR_MODE_AMAN
    val targetRemoteOn = action == MotorAction.REMOTE_ON

    val myIgnitionSeq = if (touchesIgnition) (++ignitionSeq).also { inFlightIgnitionSeq = it } else 0L
    val myLockSeq = if (touchesLock) (++lockSeq).also { inFlightLockSeq = it } else 0L
    val myRemoteSeq = if (touchesRemote) (++remoteSeq).also { inFlightRemoteSeq = it } else 0L
    val myAutoStartSeq = if (touchesAutoStart) (++autoStartSeq).also { inFlightAutoStartSeq = it } else 0L
    val mySilenceSeq = if (touchesSilence) (++silenceSeq).also { inFlightSilenceSeq = it } else 0L
    val myVibrationSensorSeq = if (touchesVibrationSensor) (++vibrationSensorSeq).also { inFlightVibrationSensorSeq = it } else 0L

    val pulseId = WifiMotorViewModel.actionPulseIdFor(action)
    val nextPulseNonce = if (pulseId != null) ++actionPulseNonce else 0L

    transientState.update { current ->
        current.copy(
            connectionState = ConnectionBannerState.Sending("Mengirim ${action.label}..."),
            lastTriggeredActionId = pulseId,
            lastTriggeredActionNonce = nextPulseNonce,
            ignitionOn = if (touchesIgnition) targetIgnitionOn else current.ignitionOn,
            engineStartedInCycle = if (touchesIgnition && !targetIgnitionOn) false else current.engineStartedInCycle,
            lockModeAman = if (touchesLock) targetLockModeAman else current.lockModeAman,
            remoteFisikOn = if (touchesRemote) targetRemoteOn else current.remoteFisikOn,
            optimisticAutoStart = if (touchesAutoStart) {
                action == MotorAction.AUTO_START_ON || action == MotorAction.CAR_PROXIMITY_ON
            } else current.optimisticAutoStart,
            optimisticSilenceMode = if (touchesSilence) {
                action == MotorAction.SILENCE || action == MotorAction.CAR_SILENT_ON
            } else current.optimisticSilenceMode,
            optimisticVibrationSensor = if (touchesVibrationSensor) {
                action == MotorAction.VIBRATION_SENSOR_ON
            } else current.optimisticVibrationSensor
        )
    }

    if (pulseId != null && nextPulseNonce > 0L) {
        viewModelScope.launch {
            delay(750L)
            transientState.update { current ->
                if (current.lastTriggeredActionNonce == nextPulseNonce) {
                    current.copy(
                        lastTriggeredActionId = null,
                        lastTriggeredActionNonce = 0L
                    )
                } else {
                    current
                }
            }
        }
    }

    val mySessionGen = sessionGeneration
    val startIgnitionSeq = ignitionSeq
    val tracksStartFlight = action.isEngineStartAction
    viewModelScope.launch {
        activeCommandCount += 1
        if (tracksStartFlight) directStartInFlight = true
        var commandSucceeded = false
        try {
            val result = repository.executeAction(action = action, triggerHaptic = false)
            if (sessionGeneration != mySessionGen) return@launch
            when (result) {
                is MotorCommandResult.Success -> {
                    commandSucceeded = true
                    val statusAllowsEngine = result.parsedStatus == null ||
                        (!result.parsedStatus.alarmHidesState && result.parsedStatus.ignitionOn)
                    val isLatestIgnitionSeq = if (touchesIgnition) {
                        ignitionSeq == myIgnitionSeq
                    } else {
                        ignitionSeq == startIgnitionSeq
                    }
                    if (isLatestIgnitionSeq) {
                        if (action.isEngineStartAction && statusAllowsEngine) {
                            engineStartedInCycle = true
                            transientState.update { it.copy(engineStartedInCycle = true) }
                        } else if (action == MotorAction.IGNITION_OFF ||
                            action == MotorAction.MODE_AMAN ||
                            action == MotorAction.SLEEP ||
                            action == MotorAction.CAR_ENGINE_STOP ||
                            action == MotorAction.CAR_KONTAK_OFF ||
                            action == MotorAction.CAR_MODE_AMAN ||
                            !statusAllowsEngine
                        ) {
                            engineStartedInCycle = false
                            transientState.update { it.copy(engineStartedInCycle = false) }
                        }
                    }
                    hadActiveConnection = true
                    consecutivePollFailures = 0
                    stopAutoReconnectLoop()
                    ensureWebSocketConnected()

                    if (touchesIgnition && inFlightIgnitionSeq == myIgnitionSeq) inFlightIgnitionSeq = 0L
                    if (touchesLock && inFlightLockSeq == myLockSeq) inFlightLockSeq = 0L
                    if (touchesRemote && inFlightRemoteSeq == myRemoteSeq) inFlightRemoteSeq = 0L
                    if (touchesAutoStart && autoStartSeq == myAutoStartSeq) {
                        if (inFlightAutoStartSeq == myAutoStartSeq) inFlightAutoStartSeq = 0L
                        val committedAutoStart = action == MotorAction.AUTO_START_ON ||
                            action == MotorAction.CAR_PROXIMITY_ON
                        repository.updateAutoStart(committedAutoStart)
                        transientState.update {
                            if (autoStartSeq == myAutoStartSeq) it.copy(optimisticAutoStart = committedAutoStart) else it
                        }
                    }
                    if (touchesSilence && silenceSeq == mySilenceSeq) {
                        if (inFlightSilenceSeq == mySilenceSeq) inFlightSilenceSeq = 0L
                        val committedSilence = action == MotorAction.SILENCE ||
                            action == MotorAction.CAR_SILENT_ON
                        repository.updateSilenceMode(committedSilence)
                        transientState.update {
                            if (silenceSeq == mySilenceSeq) it.copy(optimisticSilenceMode = committedSilence) else it
                        }
                    }
                    if (touchesVibrationSensor && vibrationSensorSeq == myVibrationSensorSeq) {
                        if (inFlightVibrationSensorSeq == myVibrationSensorSeq) inFlightVibrationSensorSeq = 0L
                        val committedVib = action == MotorAction.VIBRATION_SENSOR_ON
                        repository.updateVibrationSensorEnabled(committedVib)
                        transientState.update {
                            if (vibrationSensorSeq == myVibrationSensorSeq) it.copy(optimisticVibrationSensor = committedVib) else it
                        }
                    }

                    if (result.parsedHandshake != null) {
                        transientState.update {
                            it.copy(
                                dynamicOverrides = emptyMap(),
                                handshakeStatusNote = "Perangkat dikenali (${result.parsedHandshake.features.size} fitur aktif)"
                            )
                        }
                    } else {
                        applyTelemetryFromResponse(result.rawBody)
                    }
                    val successBanner = when (action) {
                        MotorAction.AUTO_START_ON -> {
                            val activeDbm = transientState.value.rssiThresholdDbm
                            val effect = if (transientState.value.motorKeylessStart == true) {
                                "mendekat membuka Mode Aman & menyalakan mesin"
                            } else {
                                "mendekat membuka Mode Aman (kontak & mesin tetap mati)"
                            }
                            "Keyless aktif (${WifiMotorViewModel.describeRssiThreshold(activeDbm)}): $effect"
                        }
                        MotorAction.MOTOR_KEYLESS_OPEN_ONLY -> {
                            val activeDbm = transientState.value.rssiThresholdDbm
                            "Keyless Buka Mode Aman aktif (${WifiMotorViewModel.describeRssiThreshold(activeDbm)})"
                        }
                        MotorAction.MOTOR_KEYLESS_FULL -> {
                            val activeDbm = transientState.value.rssiThresholdDbm
                            "Keyless Buka dan Nyalakan aktif (${WifiMotorViewModel.describeRssiThreshold(activeDbm)})"
                        }
                        MotorAction.FIND_VEHICLE -> {
                            val vehicleLabel = uiState.value.selectedMotor?.name ?: if (isCarModeActive) "mobil" else "motor"
                            "Bunyi penanda menyala di $vehicleLabel"
                        }
                        MotorAction.PANIC_ALARM -> "Mode Panic aktif (30 detik). Tekan Kunci / Buka untuk menghentikan."
                        else -> "${action.label} berhasil"
                    }
                    val isSuperseded = (touchesIgnition && ignitionSeq != myIgnitionSeq) ||
                        (touchesLock && lockSeq != myLockSeq) ||
                        (touchesRemote && remoteSeq != myRemoteSeq) ||
                        (touchesAutoStart && autoStartSeq != myAutoStartSeq) ||
                        (touchesSilence && silenceSeq != mySilenceSeq) ||
                        (touchesVibrationSensor && vibrationSensorSeq != myVibrationSensorSeq)
                    if (!isSuperseded) {
                        applyParsedStatus(result.parsedStatus, result.latencyMs, successBanner)
                    }
                    val shouldAnnounceSuccessPill = action == MotorAction.AUTO_START_ON ||
                        action == MotorAction.MOTOR_KEYLESS_OPEN_ONLY ||
                        action == MotorAction.MOTOR_KEYLESS_FULL ||
                        action == MotorAction.SLEEP ||
                        action == MotorAction.PANIC_ALARM
                    if (shouldAnnounceSuccessPill) {
                        emitCommandFeedback(message = successBanner, isError = false)
                    }
                    if (!isSuperseded && result.parsedStatus == null) {
                        transientState.update { current ->
                            current.copy(
                                isModuleConnected = true,
                                ignitionOn = if (touchesIgnition && ignitionSeq == myIgnitionSeq) {
                                    targetIgnitionOn
                                } else current.ignitionOn,
                                lockModeAman = if (touchesLock && lockSeq == myLockSeq) {
                                    targetLockModeAman
                                } else current.lockModeAman,
                                remoteFisikOn = if (touchesRemote && remoteSeq == myRemoteSeq) {
                                    targetRemoteOn
                                } else current.remoteFisikOn
                            )
                        }
                        if (action != MotorAction.STATUS &&
                            action != MotorAction.STARTER_PRESS &&
                            action != MotorAction.STARTER_RELEASE &&
                            !transientState.value.isWebSocketConnected
                        ) {
                            viewModelScope.launch {
                                delay(160L)
                                pollStatusSilently()
                            }
                        }
                    }
                    val savesParkingSpot = action == MotorAction.MODE_AMAN ||
                        action == MotorAction.CAR_MODE_AMAN ||
                        action == MotorAction.CAR_LOCK
                    if (savesParkingSpot && repository.hasLocationPermission() && repository.claimAutoParkingSave()) {
                        captureParkingSpotNow(silent = true)
                    }
                    val logTitle = when (action) {
                        MotorAction.MODE_AMAN -> "Mode Aman diaktifkan"
                        MotorAction.MODE_NORMAL -> "Mode Normal dibuka"
                        MotorAction.CAR_MODE_AMAN -> "Mode Aman Mobil diaktifkan"
                        MotorAction.CAR_MODE_NORMAL -> "Mode Normal Mobil dibuka"
                        MotorAction.DIRECT_START -> "Mesin dihidupkan dari aplikasi"
                        MotorAction.CAR_ENGINE_START -> "Mesin mobil dihidupkan dari aplikasi"
                        MotorAction.VALET_ON, MotorAction.CAR_VALET_ON -> "Mode Bengkel diaktifkan"
                        MotorAction.VALET_OFF, MotorAction.CAR_VALET_OFF -> "Mode Bengkel dinonaktifkan"
                        MotorAction.PANIC_ALARM -> "Mode Panic diaktifkan"
                        else -> null
                    }
                    if (logTitle != null) {
                        val vehLabel = if (action.isCarOnlyAction || isCarModeActive) "Autora - Mobil" else "Autora - Motor"
                        val logLevel = if (action == MotorAction.PANIC_ALARM) "WARN" else "INFO"
                        viewModelScope.launch {
                            repository.appendSecurityEvent(vehLabel, logTitle, logLevel)
                        }
                    }
                }
                is MotorCommandResult.Failure -> {
                    if (touchesIgnition && inFlightIgnitionSeq == myIgnitionSeq) inFlightIgnitionSeq = 0L
                    if (touchesLock && inFlightLockSeq == myLockSeq) inFlightLockSeq = 0L
                    if (touchesRemote && inFlightRemoteSeq == myRemoteSeq) inFlightRemoteSeq = 0L
                    if (touchesAutoStart && inFlightAutoStartSeq == myAutoStartSeq) inFlightAutoStartSeq = 0L
                    if (touchesSilence && inFlightSilenceSeq == mySilenceSeq) inFlightSilenceSeq = 0L
                    if (touchesVibrationSensor && inFlightVibrationSensorSeq == myVibrationSensorSeq) inFlightVibrationSensorSeq = 0L

                    fun TransientState.revertTouchedDomains(): TransientState = copy(
                        ignitionOn = if (touchesIgnition && ignitionSeq == myIgnitionSeq) prevSnapshot.ignitionOn else ignitionOn,
                        engineStartedInCycle = if ((touchesIgnition && ignitionSeq == myIgnitionSeq) || action == MotorAction.STARTER_PRESS) {
                            prevSnapshot.engineStartedInCycle
                        } else {
                            engineStartedInCycle
                        },
                        lockModeAman = if (touchesLock && lockSeq == myLockSeq) prevSnapshot.lockModeAman else lockModeAman,
                        remoteFisikOn = if (touchesRemote && remoteSeq == myRemoteSeq) prevSnapshot.remoteFisikOn else remoteFisikOn,
                        optimisticAutoStart = if (touchesAutoStart && autoStartSeq == myAutoStartSeq) prevAutoStart else optimisticAutoStart,
                        optimisticSilenceMode = if (touchesSilence && silenceSeq == mySilenceSeq) prevSilence else optimisticSilenceMode,
                        optimisticVibrationSensor = if (touchesVibrationSensor && vibrationSensorSeq == myVibrationSensorSeq) prevVibrationSensor else optimisticVibrationSensor
                    )

                    fun restoreEngineStartedFlagIfNeeded() {
                        if ((touchesIgnition && ignitionSeq == myIgnitionSeq) || action == MotorAction.STARTER_PRESS) {
                            this@performExecuteAction.engineStartedInCycle = prevEngineStartedInCycle
                        }
                    }

                    val isAuthRejection = result.statusCode == 401 ||
                        result.statusCode == 404 ||
                        result.statusCode == 429
                    val isProtoRejection = result.statusCode == 400 || result.statusCode == 409

                    if (isAuthRejection) {
                        restoreEngineStartedFlagIfNeeded()
                        val authMsg = when (result.statusCode) {
                            429 -> "Terlalu banyak percobaan Kode salah — perangkat mengunci 20 detik."
                            else -> buildSerialMismatchMessage()
                        }
                        transientState.update { current ->
                            current.revertTouchedDomains().copy(
                                isModuleConnected = false,
                                isWebSocketConnected = false,
                                isStarterPressed = false,
                                connectionState = ConnectionBannerState.Offline(authMsg)
                            )
                        }
                        if (action != MotorAction.STARTER_RELEASE) {
                            emitCommandFeedback(message = authMsg, isError = true)
                        }
                    } else if (isProtoRejection) {
                        restoreEngineStartedFlagIfNeeded()
                        val isUnsupportedCmd = result.statusCode == 400 ||
                            result.message.contains("UNKNOWN_CMD", ignoreCase = true) ||
                            result.message.contains("tidak dikenal", ignoreCase = true)
                        val protoMsg = when {
                            isUnsupportedCmd && action == MotorAction.PANIC_ALARM ->
                                "Perbarui perangkat lunak kendaraan untuk memakai Mode Panic."
                            isUnsupportedCmd && (action == MotorAction.CAR_DOOR_HAZARD_ON || action == MotorAction.CAR_DOOR_HAZARD_OFF) ->
                                "Perbarui perangkat lunak mobil untuk memakai Hazard Otomatis Pintu."
                            else -> result.message
                        }
                        transientState.update { current ->
                            current.revertTouchedDomains().copy(
                                connectionState = ConnectionBannerState.Online(
                                    message = protoMsg,
                                    latencyMs = result.latencyMs
                                )
                            )
                        }
                        if (action != MotorAction.STARTER_RELEASE) {
                            emitCommandFeedback(message = protoMsg, isError = true)
                        }
                    } else if (!wasConnected) {
                        restoreEngineStartedFlagIfNeeded()
                        val liveSnapshot = refreshLocalNetworkNow()
                        val liveSettings = repository.getSettingsOnce()
                        val livePrefix = liveSnapshot.subnetPrefix
                        val subnetChanged = !livePrefix.isNullOrBlank() &&
                            !liveSettings.activeIp.startsWith("$livePrefix.")

                        transientState.update { current ->
                            current.revertTouchedDomains().copy(
                                isModuleConnected = false,
                                isWebSocketConnected = false,
                                isStarterPressed = false,
                                connectionState = ConnectionBannerState.Offline(result.message)
                            )
                        }
                        if (action != MotorAction.STARTER_RELEASE &&
                            liveSettings.autoIpMode &&
                            !transientState.value.scanState.isScanning &&
                            (liveSnapshot.isHotspotActive || liveSnapshot.isWifiConnected || liveSnapshot.allLocalSubnets.isNotEmpty())
                        ) {
                            emitCommandFeedback(
                                message = if (subnetChanged) {
                                    "Jaringan Hotspot berubah — otomatis mencari kendaraan..."
                                } else {
                                    "Koneksi berubah — otomatis mencari kendaraan..."
                                },
                                isError = false
                            )
                            autoScanAndSaveModuleIp(silent = false)
                        } else if (action != MotorAction.STARTER_RELEASE) {
                            emitCommandFeedback(
                                message = "${action.label} belum terkirim — pastikan Hotspot ponsel aktif & ${if (isCarModeActive) "perangkat mobil" else "perangkat motor"} menyala.",
                                isError = true,
                                showScanAction = true
                            )
                        }
                    } else {
                        val liveNet = refreshLocalNetworkNow()
                        val settings = repository.getSettingsOnce()
                        val stillReachable = isModuleStillReachable(settings)
                        if (sessionGeneration != mySessionGen) return@launch
                        val hasLan = liveNet.isHotspotActive || liveNet.isWifiConnected
                        val networkDropped = !hasLan && !stillReachable

                        if (stillReachable) {
                            val verifyRes = if (action != MotorAction.STATUS && action != MotorAction.STARTER_RELEASE) {
                                repository.executeAction(
                                    action = MotorAction.STATUS,
                                    triggerHaptic = false,
                                    overrideTimeoutMs = 1200,
                                    allowMdnsFallback = false
                                )
                            } else null
                            if (sessionGeneration != mySessionGen) return@launch

                            val verifiedBits = (verifyRes as? MotorCommandResult.Success)?.parsedStatus
                            val alreadyAppliedOnHardware = if (verifiedBits != null && !verifiedBits.alarmHidesState) {
                                when {
                                    action.isEngineStartAction ->
                                        verifiedBits.vehicleType == "car" && verifiedBits.engineRunning
                                    touchesIgnition -> verifiedBits.ignitionOn == targetIgnitionOn
                                    touchesLock -> verifiedBits.lockModeAman == targetLockModeAman
                                    touchesAutoStart && verifiedBits.hasExtendedRemote ->
                                        verifiedBits.autoStartOn == (action == MotorAction.AUTO_START_ON || action == MotorAction.CAR_PROXIMITY_ON)
                                    touchesRemote && verifiedBits.hasExtendedRemote ->
                                        verifiedBits.remoteOn == targetRemoteOn
                                    else -> false
                                }
                            } else {
                                false
                            }

                            if (verifyRes is MotorCommandResult.Success && alreadyAppliedOnHardware) {
                                commandSucceeded = true
                                if (touchesAutoStart && autoStartSeq == myAutoStartSeq) {
                                    val committedAutoStart = action == MotorAction.AUTO_START_ON ||
                                        action == MotorAction.CAR_PROXIMITY_ON
                                    repository.updateAutoStart(committedAutoStart)
                                    transientState.update { it.copy(optimisticAutoStart = committedAutoStart) }
                                }
                                if (touchesSilence && silenceSeq == mySilenceSeq) {
                                    val committedSilence = action == MotorAction.SILENCE ||
                                        action == MotorAction.CAR_SILENT_ON
                                    repository.updateSilenceMode(committedSilence)
                                    transientState.update { it.copy(optimisticSilenceMode = committedSilence) }
                                }
                                applyParsedStatus(verifyRes.parsedStatus, verifyRes.latencyMs, "${action.label} berhasil")
                            } else if (verifyRes is MotorCommandResult.Success) {
                                restoreEngineStartedFlagIfNeeded()
                                transientState.update { it.revertTouchedDomains() }
                                applyParsedStatus(verifyRes.parsedStatus, verifyRes.latencyMs, "Status tersinkron")
                                if (action != MotorAction.STATUS && action != MotorAction.STARTER_RELEASE) {
                                    emitCommandFeedback(
                                        message = "Sinyal sempat tertunda, status disinkronkan — coba tekan ${action.label} sekali lagi.",
                                        isError = true
                                    )
                                }
                            } else {
                                restoreEngineStartedFlagIfNeeded()
                                transientState.update { current ->
                                    current.revertTouchedDomains().copy(
                                        connectionState = ConnectionBannerState.Online(
                                            message = "Respons perangkat terlambat, status dikembalikan",
                                            latencyMs = result.latencyMs
                                        )
                                    )
                                }
                                if (action != MotorAction.STATUS && action != MotorAction.STARTER_RELEASE) {
                                    emitCommandFeedback(
                                        message = "Koneksi ke perangkat padat — coba tekan ${action.label} sekali lagi.",
                                        isError = true
                                    )
                                }
                            }
                        } else {
                            restoreEngineStartedFlagIfNeeded()
                            transientState.update { current ->
                                current.revertTouchedDomains().copy(
                                    isModuleConnected = false,
                                    isWebSocketConnected = false,
                                    isStarterPressed = false,
                                    connectionState = ConnectionBannerState.Offline(result.message)
                                )
                            }
                            if (action != MotorAction.STARTER_RELEASE) {
                                emitCommandFeedback(
                                    message = "Koneksi terputus — cek Hotspot ponsel atau Bluetooth lalu ketuk Sambung.",
                                    isError = true,
                                    showScanAction = true
                                )
                            }
                            triggerWalkAwayCheckIfNeeded(
                                wasConnected = true,
                                wasIgnitionOn = prevSnapshot.ignitionOn,
                                wasLockedAman = prevSnapshot.lockModeAman,
                                settings = settings
                            )
                            if (networkDropped) {
                                stopAutoReconnectLoop()
                                repository.suspendWebSocketForNetworkLoss("Wi-Fi/Hotspot terputus")
                            } else {
                                startAutoReconnectLoop(immediate = false)
                            }
                        }
                    }
                }
            }
        } finally {
            if (sessionGeneration == mySessionGen) {
                if (tracksStartFlight) directStartInFlight = false
                if (touchesIgnition && inFlightIgnitionSeq == myIgnitionSeq) inFlightIgnitionSeq = 0L
                if (touchesLock && inFlightLockSeq == myLockSeq) inFlightLockSeq = 0L
                if (touchesRemote && inFlightRemoteSeq == myRemoteSeq) inFlightRemoteSeq = 0L
                if (touchesAutoStart && inFlightAutoStartSeq == myAutoStartSeq) inFlightAutoStartSeq = 0L
                if (touchesSilence && inFlightSilenceSeq == mySilenceSeq) inFlightSilenceSeq = 0L
                if (touchesVibrationSensor && inFlightVibrationSensorSeq == myVibrationSensorSeq) inFlightVibrationSensorSeq = 0L
            }
            activeCommandCount = (activeCommandCount - 1).coerceAtLeast(0)
            onFinished?.invoke(commandSucceeded)
        }
    }
}

internal fun motorAlarmMessage(parsed: ModuleStatusBits): String =
    if (parsed.alarmHidesState || parsed.lockModeAman) {
        "Peringatan Mode Aman: Terdeteksi getaran atau upaya paksa kunci kontak saat Mode Aman aktif!"
    } else {
        "Alarm motor sedang berbunyi."
    }

internal fun alarmBannerTitle(parsed: ModuleStatusBits): String =
    if (parsed.alarmHidesState || parsed.lockModeAman) "PERINGATAN MODE AMAN" else "ALARM BERBUNYI"

internal fun WifiMotorViewModel.applyParsedStatus(
    parsed: ModuleStatusBits?,
    latencyMs: Long,
    label: String
) {
    if (parsed != null) {
        if (parsed.alarmHidesState || !parsed.ignitionOn) {
            engineStartedInCycle = false
        }
        if (parsed.hasExtendedRemote &&
            inFlightAutoStartSeq == 0L &&
            parsed.autoStartOn != (transientState.value.optimisticAutoStart ?: uiState.value.settings.autoStartEnabled)
        ) {
            viewModelScope.launch {
                repository.updateAutoStart(parsed.autoStartOn)
            }
        }
    }
    transientState.update { current ->
        val isSilentSync = label == "Status tersinkron"
        val stableOnlineState = (current.connectionState as? ConnectionBannerState.Online)
            ?.takeIf { isSilentSync && current.isModuleConnected && current.alarmVibrationAlert == null }
        val nextLatency = if (isSilentSync && current.isModuleConnected) {
            current.lastCommandLatencyMs ?: latencyMs
        } else {
            latencyMs
        }
        val next = when {
            parsed != null && parsed.triggerAlertVibration -> {
                current.copy(
                    isModuleConnected = true,
                    walkAwayAlertMessage = null,
                    lastCommandLatencyMs = nextLatency,
                    // Alarm bisa berbunyi saat mesin hidup (anti-begal, panik): tombol tetap mengikuti kondisi asli kendaraan
                    ignitionOn = !parsed.alarmHidesState && parsed.ignitionOn,
                    lockModeAman = parsed.alarmHidesState || parsed.lockModeAman,
                    engineStartedInCycle = !parsed.alarmHidesState && parsed.ignitionOn && parsed.engineRunning,
                    warmUpTimer = if (!parsed.alarmHidesState && parsed.ignitionOn) current.warmUpTimer else WarmUpTimerState(),
                    remoteFisikOn = if (parsed.hasExtendedRemote && inFlightRemoteSeq == 0L) parsed.remoteOn else current.remoteFisikOn,
                    alarmVibrationAlert = if (parsed.vehicleType == "car") {
                        "Peringatan Alarm Mobil: Terdeteksi pintu dibuka paksa, getaran, atau pedal rem diinjak!"
                    } else {
                        motorAlarmMessage(parsed)
                    },
                    connectionState = ConnectionBannerState.Online(
                        message = alarmBannerTitle(parsed),
                        latencyMs = nextLatency
                    )
                )
            }
            parsed != null -> {
                val nextIgn = if (inFlightIgnitionSeq == 0L) parsed.ignitionOn else current.ignitionOn
                current.copy(
                    isModuleConnected = true,
                    walkAwayAlertMessage = null,
                    alarmVibrationAlert = null,
                    lastCommandLatencyMs = nextLatency,
                    ignitionOn = nextIgn,
                    engineStartedInCycle = if (parsed.vehicleType == "car") {
                        parsed.engineRunning
                    } else if (!nextIgn) {
                        false
                    } else if (parsed.hasEngineField && inFlightIgnitionSeq == 0L) {
                        parsed.engineRunning
                    } else {
                        current.engineStartedInCycle
                    },
                    warmUpTimer = if (!nextIgn) WarmUpTimerState() else current.warmUpTimer,
                    lockModeAman = if (inFlightLockSeq == 0L) parsed.lockModeAman else current.lockModeAman,
                    hasExtendedRemote = parsed.hasExtendedRemote,
                    remoteFisikOn = if (parsed.hasExtendedRemote && inFlightRemoteSeq == 0L) {
                        parsed.remoteOn
                    } else {
                        current.remoteFisikOn
                    },
                    optimisticAutoStart = if (parsed.hasExtendedRemote && inFlightAutoStartSeq == 0L) {
                        parsed.autoStartOn
                    } else {
                        current.optimisticAutoStart
                    },
                    connectionState = stableOnlineState ?: ConnectionBannerState.Online(
                        message = "$label • Kode ${parsed.rawTitle}",
                        latencyMs = nextLatency
                    )
                )
            }
            else -> {
                current.copy(
                    isModuleConnected = true,
                    walkAwayAlertMessage = null,
                    lastCommandLatencyMs = nextLatency,
                    connectionState = stableOnlineState ?: ConnectionBannerState.Online(
                        message = label,
                        latencyMs = nextLatency
                    )
                )
            }
        }
        if (next == current) current else next
    }
    if (parsed != null && !parsed.triggerAlertVibration && inFlightIgnitionSeq == 0L && parsed.vehicleType == "car") {
        engineStartedInCycle = parsed.engineRunning
    }
    val latest = transientState.value
    repository.publishLiveSnapshot(
        ignitionOn = latest.ignitionOn,
        lockModeAman = latest.lockModeAman,
        remoteFisikOn = latest.remoteFisikOn,
        engineStartedInCycle = if (latest.ignitionOn) latest.engineStartedInCycle else false,
        parsedStatus = parsed
    )
}
