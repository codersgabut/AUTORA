package id.sarama.autora.viewmodel

import androidx.lifecycle.viewModelScope
import id.sarama.autora.data.AppSettings
import id.sarama.autora.data.MotorAction
import id.sarama.autora.data.VehicleMode
import id.sarama.autora.network.DynamicControlType
import id.sarama.autora.network.EspHandshakeFetchResult
import id.sarama.autora.network.EspHandshakeParser
import id.sarama.autora.network.KeylessEvent
import id.sarama.autora.network.LocalNetworkSnapshot
import id.sarama.autora.network.MotorCommandResult
import id.sarama.autora.network.MotorWebSocketClient
import id.sarama.autora.network.NetworkValidator
import id.sarama.autora.network.WsModuleEvent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

private fun rssiSignalTier(rssi: Int): Int = when {
    rssi >= -63 -> 4
    rssi >= -75 -> 3
    rssi >= -84 -> 2
    else -> 1
}

private fun stabilizeRssiForUi(currentRssi: Int?, incomingRssi: Int?): Int? {
    if (incomingRssi == null) return currentRssi
    if (currentRssi == null) return incomingRssi
    if (rssiSignalTier(currentRssi) != rssiSignalTier(incomingRssi)) return incomingRssi
    return if (abs(incomingRssi - currentRssi) >= 4) incomingRssi else currentRssi
}

/** Selama service mengikuti timer modul, angkanya hanya datang dari service. Tanpa service, tampilkan langsung angka dari modul. */
internal fun moduleWarmUpTimer(
    current: WarmUpTimerState,
    event: WsModuleEvent.StatusPush,
    ignitionOn: Boolean,
    motorName: String,
    serviceActive: Boolean = id.sarama.autora.service.WarmUpTimerService.isActive
): WarmUpTimerState {
    val remainingSec = event.warmupRemSec ?: 0
    return when {
        !ignitionOn -> WarmUpTimerState()
        serviceActive -> current
        event.firmwareWarmupOn == true && remainingSec > 0 -> WarmUpTimerState(
            isRunning = true,
            totalSeconds = maxOf(if (current.isRunning) current.totalSeconds else 0, remainingSec),
            remainingSeconds = remainingSec,
            motorName = motorName
        )
        event.firmwareWarmupOn == false -> WarmUpTimerState()
        else -> current
    }
}

/** Pemanasan sudah berjalan di modul tetapi belum diikuti ponsel ini, misalnya setelah aplikasi dibuka ulang. */
private fun WifiMotorViewModel.followModuleWarmUpIfNeeded(event: WsModuleEvent.StatusPush, motorName: String) {
    val parsed = event.parsedStatus ?: return
    val remainingSec = event.warmupRemSec ?: return
    if (event.firmwareWarmupOn != true || remainingSec <= 0 || !parsed.ignitionOn) return
    if (inFlightIgnitionSeq != 0L || warmUpJob?.isActive == true) return
    if (!id.sarama.autora.service.WarmUpTimerService.canFollowModuleTimer) return
    id.sarama.autora.service.WarmUpTimerService.start(
        context = repository.appContext,
        durationSeconds = remainingSec,
        motorName = motorName,
        isCarMode = parsed.vehicleType == "car",
        moduleTimed = true
    )
}

internal fun WifiMotorViewModel.syncExternalCommandEvent(
    action: MotorAction,
    result: MotorCommandResult.Success
) {
    // ViewModel sudah merekonsiliasi hasil perintahnya sendiri dengan guard my*Seq;
    // mencegah event terlambat dari perintah yang sudah digantikan menimpa state terbaru.
    if (activeCommandCount > 0) return
    hadActiveConnection = true
    consecutivePollFailures = 0
    if (inFlightIgnitionSeq == 0L) {
        when (action) {
            MotorAction.DIRECT_START, MotorAction.CAR_ENGINE_START, MotorAction.STARTER_PRESS -> engineStartedInCycle = true
            MotorAction.IGNITION_OFF, MotorAction.MODE_AMAN, MotorAction.SLEEP,
            MotorAction.CAR_ENGINE_STOP, MotorAction.CAR_KONTAK_OFF, MotorAction.CAR_MODE_AMAN -> engineStartedInCycle = false
            else -> Unit
        }
    }
    val parsed = result.parsedStatus
    if (parsed != null && !parsed.alarmHidesState) {
        if (!parsed.ignitionOn && inFlightIgnitionSeq == 0L) {
            engineStartedInCycle = false
        }
        transientState.update { current ->
            val nextIgn = if (inFlightIgnitionSeq == 0L) parsed.ignitionOn else current.ignitionOn
            val nextEng = if (!nextIgn) false else engineStartedInCycle
            current.copy(
                isModuleConnected = true,
                walkAwayAlertMessage = null,
                alarmVibrationAlert = if (parsed.triggerAlertVibration) current.alarmVibrationAlert else null,
                lastCommandLatencyMs = result.latencyMs,
                ignitionOn = nextIgn,
                engineStartedInCycle = nextEng,
                warmUpTimer = if (!nextIgn) WarmUpTimerState() else current.warmUpTimer,
                lockModeAman = if (inFlightLockSeq == 0L) parsed.lockModeAman else current.lockModeAman,
                hasExtendedRemote = parsed.hasExtendedRemote,
                remoteFisikOn = if (parsed.hasExtendedRemote && inFlightRemoteSeq == 0L) {
                    parsed.remoteOn
                } else {
                    current.remoteFisikOn
                }
            )
        }
    } else if (action != MotorAction.STATUS && action != MotorAction.STARTER_RELEASE) {
        transientState.update { current ->
            val nextIgn = if (inFlightIgnitionSeq == 0L) {
                when (action) {
                    MotorAction.IGNITION_ON, MotorAction.DIRECT_START,
                    MotorAction.CAR_KONTAK_ON, MotorAction.CAR_ENGINE_START -> true
                    MotorAction.IGNITION_OFF, MotorAction.MODE_AMAN, MotorAction.SLEEP,
                    MotorAction.CAR_ENGINE_STOP, MotorAction.CAR_KONTAK_OFF, MotorAction.CAR_MODE_AMAN -> false
                    else -> current.ignitionOn
                }
            } else current.ignitionOn
            current.copy(
                isModuleConnected = true,
                walkAwayAlertMessage = null,
                alarmVibrationAlert = null,
                lastCommandLatencyMs = result.latencyMs,
                ignitionOn = nextIgn,
                engineStartedInCycle = if (!nextIgn) false else engineStartedInCycle,
                warmUpTimer = if (!nextIgn) WarmUpTimerState() else current.warmUpTimer,
                lockModeAman = if (inFlightLockSeq == 0L) {
                    when (action) {
                        MotorAction.MODE_AMAN, MotorAction.CAR_MODE_AMAN -> true
                        MotorAction.MODE_NORMAL, MotorAction.IGNITION_ON,
                        MotorAction.DIRECT_START,
                        MotorAction.CAR_MODE_NORMAL, MotorAction.CAR_KONTAK_ON,
                        MotorAction.CAR_ENGINE_START -> false
                        else -> current.lockModeAman
                    }
                } else current.lockModeAman,
                remoteFisikOn = if (inFlightRemoteSeq == 0L) {
                    when (action) {
                        MotorAction.REMOTE_ON -> true
                        MotorAction.REMOTE_OFF -> false
                        else -> current.remoteFisikOn
                    }
                } else current.remoteFisikOn
            )
        }
    }
}

internal suspend fun WifiMotorViewModel.handleWsEvent(event: WsModuleEvent) {
    when (event) {
        is WsModuleEvent.Connected -> {
            val isBleTransport = event.ip == id.sarama.autora.network.MotorBleClient.BLE_HOST_LABEL
            lastWsStatusPushAtMs = System.currentTimeMillis()
            lastHandledAutoEventSeq = -1L
            lastAppliedStateSeq = -1L
            hadActiveConnection = true
            consecutivePollFailures = 0
            disconnectVerifyJob?.cancel()
            stopAutoReconnectLoop()
            transientState.update { current ->
                if (current.isModuleConnected &&
                    (isBleTransport || current.isWebSocketConnected) &&
                    (!isBleTransport || current.isBleActive) &&
                    !current.isWebSocketReconnecting &&
                    current.wsReconnectAttempt == 0
                ) {
                    current
                } else {
                    current.copy(
                        isModuleConnected = true,
                        isWebSocketConnected = if (isBleTransport) current.isWebSocketConnected else true,
                        isBleActive = if (isBleTransport) true else current.isBleActive,
                        isWebSocketReconnecting = false,
                        wsReconnectAttempt = 0,
                        connectionState = if (isBleTransport && current.connectionState !is ConnectionBannerState.Online) {
                            ConnectionBannerState.Online("Terhubung via Bluetooth", 1L)
                        } else {
                            current.connectionState
                        }
                    )
                }
            }
            if (!isBleTransport) {
                scheduleHandshakeRefreshIfNeeded()
            }
        }
        is WsModuleEvent.Reconnecting -> {
            transientState.update { current ->
                if (!current.isWebSocketConnected &&
                    current.isWebSocketReconnecting &&
                    current.wsReconnectAttempt == event.attempt
                ) {
                    current
                } else {
                    current.copy(
                        isWebSocketConnected = false,
                        isWebSocketReconnecting = true,
                        wsReconnectAttempt = event.attempt
                    )
                }
            }
        }
        is WsModuleEvent.StatusPush -> {
            val parsed = event.parsedStatus
            val incomingStateSeq = event.stateSeq ?: parsed?.stateSeq
            val prevAppliedStateSeq = lastAppliedStateSeq
            if (incomingStateSeq != null &&
                prevAppliedStateSeq > 0L &&
                incomingStateSeq < prevAppliedStateSeq &&
                (prevAppliedStateSeq - incomingStateSeq) <= 10L
            ) {
                return
            }
            if (incomingStateSeq != null) {
                lastAppliedStateSeq = incomingStateSeq
            }
            val incomingStateSource = event.stateSource ?: parsed?.stateSource
            lastWsStatusPushAtMs = System.currentTimeMillis()
            hadActiveConnection = true
            consecutivePollFailures = 0
            disconnectVerifyJob?.cancel()
            stopAutoReconnectLoop()
            val currentSettings = repository.getSettingsOnce()
            val motor = repository.getSelectedMotorOnce()
            val motorName = motor?.name ?: if (uiState.value.isCarMode) "Autora - Mobil" else "Autora - Motor"

            if (parsed != null && !parsed.alarmHidesState) {
                if (!parsed.ignitionOn) {
                    engineStartedInCycle = false
                }
                if (parsed.hasExtendedRemote &&
                    inFlightAutoStartSeq == 0L &&
                    parsed.autoStartOn != currentSettings.autoStartEnabled
                ) {
                    repository.updateAutoStart(parsed.autoStartOn)
                }
            }

            if (event.silentMode != null && inFlightSilenceSeq == 0L && event.silentMode != currentSettings.silenceMode) {
                repository.updateSilenceMode(event.silentMode)
            }
            if (event.vibrationSensorOn != null && inFlightVibrationSensorSeq == 0L && event.vibrationSensorOn != currentSettings.vibrationSensorEnabled) {
                repository.updateVibrationSensorEnabled(event.vibrationSensorOn)
            }
            if (event.valetModeOn != null && event.valetModeOn != currentSettings.valetModeEnabled) {
                repository.updateValetModeEnabled(event.valetModeOn)
            }

            val prevStateBeforePush = transientState.value
            val validThreshold = event.rssiThreshold?.takeIf { it in -95..-40 }
            val syncedEngineOnOverride = if (event.engineOn != null && inFlightIgnitionSeq == 0L) {
                val effectiveIgn = parsed?.ignitionOn ?: prevStateBeforePush.ignitionOn
                val synced = effectiveIgn && event.engineOn
                engineStartedInCycle = synced
                synced
            } else {
                null
            }

            followModuleWarmUpIfNeeded(event, motorName)
            if (parsed != null && parsed.alarmHidesState) {
                engineStartedInCycle = false
            }

            val incomingClicks = event.smartClicks
            val incomingProcessing = event.smartProcessing ?: if (incomingClicks != null && incomingClicks >= 3) true else false
            if (incomingClicks != null) {
                registerSmartStarterClick(incomingClicks, incomingProcessing)
            }

            if (event.vibrationSensitivityLevel != null &&
                event.vibrationSensitivityLevel != currentSettings.vibrationSensitivityLevel
            ) {
                repository.updateVibrationSensitivityLevel(event.vibrationSensitivityLevel)
            }
            if (event.antiBegalKeySec != null &&
                event.antiBegalKeySec != currentSettings.antiBegalKeySec
            ) {
                repository.updateAntiBegalKeySec(event.antiBegalKeySec)
            }
            if (event.rfAllowNoPhone != null &&
                event.rfAllowNoPhone != currentSettings.rfAllowNoPhone
            ) {
                repository.updateRfAllowNoPhone(event.rfAllowNoPhone)
            }
            if (event.emergencyPinSet != null &&
                event.emergencyPinSet != currentSettings.emergencyPinSet
            ) {
                repository.updateEmergencyPinSet(event.emergencyPinSet)
            }
            val vehicleLogLabel = if (parsed?.vehicleType == "car" || currentSettings.vehicleMode == VehicleMode.CAR) {
                "Autora - Mobil"
            } else {
                "Autora - Motor"
            }
            val prevSnapshot = transientState.value
            if (parsed != null && parsed.triggerAlertVibration) {
                val alarmReasonLabel = id.sarama.autora.network.ModuleTelemetryParser.formatLastAlarmReason(event.lastAlarmReason ?: parsed.lastAlarmReason)
                val alarmMsg = if (alarmReasonLabel != null) {
                    "Alarm aktif: $alarmReasonLabel"
                } else if (parsed.vehicleType == "car") {
                    "Alarm Mobil aktif (pintu/getar/rem/tamper)"
                } else {
                    "Alarm Motor aktif (getar / paksa kunci fisik)"
                }
                repository.appendSecurityEvent(vehicleLogLabel, alarmMsg, "ALERT")
            }
            if (event.moduleTempHigh == true && !prevSnapshot.moduleTempHigh) {
                val tStr = event.moduleTempC?.let { String.format(java.util.Locale.US, " %.0f°C", it) }.orEmpty()
                repository.appendSecurityEvent(vehicleLogLabel, "Suhu perangkat tinggi$tStr (peringatan saja)", "WARN")
            }
            if (parsed == null || !parsed.triggerAlertVibration) {
                val prevLowBattMsg = prevSnapshot.lowBatteryAlertMessage.orEmpty()
                val wasOvercharge = prevLowBattMsg.startsWith("PERINGATAN TEGANGAN BERLEBIH")
                val wasLowBatt = prevLowBattMsg.startsWith("Tegangan aki rendah")
                if (event.batteryOvercharge == true && !wasOvercharge) {
                    val vStr = event.batteryVolts?.let { String.format(java.util.Locale.US, " %.1fV", it) }.orEmpty()
                    repository.appendSecurityEvent(vehicleLogLabel, "Tegangan pengisian berlebih$vStr (cek kiprok)", "ALERT")
                } else if (event.batteryLow == true && !wasLowBatt) {
                    val vStr = event.batteryVolts?.let { String.format(java.util.Locale.US, " %.1fV", it) }.orEmpty()
                    repository.appendSecurityEvent(vehicleLogLabel, "Tegangan aki rendah$vStr (mode hemat aktif)", "WARN")
                }
            }

            val isBlePush = event.ip == id.sarama.autora.network.MotorBleClient.BLE_HOST_LABEL
            val incomingCooldownSec = (event.starterCooldownSec ?: parsed?.starterCooldownSec ?: 0).coerceAtLeast(0)
            val prevCooldownSec = transientState.value.starterCooldownSeconds
            if (incomingCooldownSec > 0 && (prevCooldownSec == 0 || incomingCooldownSec > prevCooldownSec)) {
                emitCommandFeedback(
                    "Dinamo starter sedang pendinginan ($incomingCooldownSec detik) — tunggu sebentar.",
                    isError = true
                )
            }
            val prevExtras = transientState.value.carExtras
            val incomingChargingWeak = event.chargingWeak ?: event.carExtras?.chargingWeak
            val wasChargingWeak = prevSnapshot.moduleChargingWeak || prevExtras?.chargingWeak == true
            if (incomingChargingWeak == true && !wasChargingWeak) {
                repository.appendSecurityEvent(vehicleLogLabel, "Pengisian aki lemah saat mesin hidup", "WARN")
            }
            val incomingResetReason = event.resetReason ?: parsed?.resetReason
            val incomingBootCount = event.bootCount ?: parsed?.bootCount
            if (id.sarama.autora.network.ModuleTelemetryParser.isWarningResetReason(incomingResetReason) &&
                (prevSnapshot.moduleResetReason != incomingResetReason || prevSnapshot.moduleBootCount != incomingBootCount)
            ) {
                val reasonLabel = id.sarama.autora.network.ModuleTelemetryParser.formatResetReason(incomingResetReason) ?: incomingResetReason
                repository.appendSecurityEvent(vehicleLogLabel, "Reset perangkat terdeteksi: $reasonLabel", "WARN")
            }
            val vehicleKey = "$vehicleLogLabel|${currentSettings.deviceSerial}"
            var crankHistory: List<Float>? = null
            event.crankMinVolts?.let { volts ->
                val (history, added) = repository.recordCrankVolts(vehicleKey, volts)
                crankHistory = history
                if (added && id.sarama.autora.data.ModuleHealth.isBatteryWeak(history)) {
                    repository.appendSecurityEvent(vehicleLogLabel, "Aki melemah: tegangan starter turun", "WARN")
                    emitCommandFeedback("Aki melemah. Periksa aki sebelum mogok.", isError = true)
                }
            }
            var detectedDrainV: Float? = null
            var clearDrain = false
            val nowWallMs = System.currentTimeMillis()
            if (event.batteryVolts != null && parsed != null && !parsed.alarmHidesState) {
                if (!parsed.ignitionOn && event.engineOn != true) {
                    val existingParked = repository.readParkedRestVoltage(vehicleKey)
                    val drain = id.sarama.autora.data.ModuleHealth.detectParasiticDrain(
                        existingParked,
                        event.batteryVolts,
                        nowWallMs
                    )
                    if (drain != null) {
                        detectedDrainV = drain
                        if (drain >= id.sarama.autora.data.ModuleHealth.PARASITIC_CRITICAL_DROP_V &&
                            prevSnapshot.moduleParasiticDrainV == null
                        ) {
                            val drainText = String.format(java.util.Locale.US, "%.2f V", drain)
                            repository.appendSecurityEvent(
                                vehicleLogLabel,
                                "Tegangan aki turun $drainText saat parkir (indikasi kebocoran arus)",
                                "WARN"
                            )
                        }
                    }
                    if (parsed.lockModeAman &&
                        (existingParked == null || prevSnapshot.ignitionOn || !prevSnapshot.lockModeAman || drain != null)
                    ) {
                        repository.saveParkedRestVoltage(
                            vehicleKey,
                            id.sarama.autora.data.ModuleHealth.ParkedVoltage(event.batteryVolts, nowWallMs)
                        )
                    }
                } else {
                    clearDrain = true
                }
            }
            if (incomingBootCount != null && parsed != null && !parsed.alarmHidesState) {
                val previous = repository.swapModuleSeen(
                    vehicleKey,
                    id.sarama.autora.data.ModuleHealth.Seen(incomingBootCount, parsed.lockModeAman)
                )
                if (id.sarama.autora.data.ModuleHealth.powerLostWhileLocked(previous, incomingBootCount, incomingResetReason)) {
                    repository.appendSecurityEvent(vehicleLogLabel, "Daya perangkat terputus saat kendaraan terkunci", "ALERT")
                    emitCommandFeedback("Daya perangkat sempat terputus saat terkunci. Periksa aki dan kabel.", isError = true)
                }
            }
            val liveSnapshotToStore = if (parsed != null && !parsed.alarmHidesState) {
                val currentVolt = (event.batteryVolts ?: prevSnapshot.moduleBatteryVolts)?.takeIf { it > 5.0f }
                id.sarama.autora.data.ModuleHealth.LastVehicleSnapshot(
                    locked = parsed.lockModeAman,
                    batteryVolts = currentVolt,
                    timestampMs = nowWallMs
                )
            } else {
                null
            }
            if (liveSnapshotToStore != null) {
                val selectedMotor = uiState.value.selectedMotor
                val snapshotKey = repository.snapshotVehicleKey(
                    selectedMotor?.id,
                    selectedMotor?.serialNumber ?: currentSettings.deviceSerial
                )
                repository.persistVehicleSnapshotIfChanged(snapshotKey, liveSnapshotToStore)
            }
            val isCarChargingMsg = event.carExtras != null || parsed?.vehicleType == "car" || currentSettings.deviceSerial.startsWith("CAR", ignoreCase = true)
            transientState.update { current ->
                val stableRssi = stabilizeRssiForUi(current.moduleRssi, event.rssi)
                val stableLatency = current.lastCommandLatencyMs ?: 1L
                val stableOnlineState = (current.connectionState as? ConnectionBannerState.Online)
                    ?.takeIf { current.isModuleConnected && current.alarmVibrationAlert == null }
                val base = current.copy(
                    isModuleConnected = true,
                    isWebSocketConnected = if (isBlePush) current.isWebSocketConnected else true,
                    isWebSocketReconnecting = if (isBlePush) current.isWebSocketReconnecting else false,
                    wsReconnectAttempt = if (isBlePush) current.wsReconnectAttempt else 0,
                    walkAwayAlertMessage = null,
                    lastCommandLatencyMs = stableLatency,
                    moduleRssi = stableRssi,
                    moduleBatteryVolts = event.batteryVolts ?: current.moduleBatteryVolts,
                    moduleBatOffsetMv = event.batOffsetMv ?: parsed?.batOffsetMv ?: current.moduleBatOffsetMv,
                    starterCooldownSeconds = incomingCooldownSec,
                    moduleResetReason = incomingResetReason ?: current.moduleResetReason,
                    moduleBootCount = incomingBootCount ?: current.moduleBootCount,
                    moduleChargingWeak = incomingChargingWeak ?: current.moduleChargingWeak,
                    moduleOvercharge = event.batteryOvercharge ?: current.moduleOvercharge,
                    moduleParasiticDrainV = when {
                        clearDrain -> null
                        detectedDrainV != null -> detectedDrainV
                        else -> current.moduleParasiticDrainV
                    },
                    moduleLearnedCrankMs = event.learnedCrankMs ?: current.moduleLearnedCrankMs,
                    lastVehicleSnapshot = liveSnapshotToStore ?: current.lastVehicleSnapshot,
                    moduleCrankMinVolts = event.crankMinVolts ?: current.moduleCrankMinVolts,
                    moduleTempC = event.moduleTempC ?: current.moduleTempC,
                    moduleTempHigh = event.moduleTempHigh ?: current.moduleTempHigh,
                    lastAlarmReason = event.lastAlarmReason ?: parsed?.lastAlarmReason ?: current.lastAlarmReason,
                    physicalKeyOn = event.physicalKeyOn ?: parsed?.physicalKeyOn ?: current.physicalKeyOn,
                    vibrationSensitivityLevel = event.vibrationSensitivityLevel ?: current.vibrationSensitivityLevel,
                    antiBegalKeySec = event.antiBegalKeySec ?: current.antiBegalKeySec,
                    rfAllowNoPhone = event.rfAllowNoPhone ?: current.rfAllowNoPhone,
                    emergencyPinSet = event.emergencyPinSet ?: current.emergencyPinSet,
                    lending = event.lending ?: current.lending,
                    phoneAccess = event.phoneAccess ?: current.phoneAccess,
                    carExtras = event.carExtras ?: current.carExtras,
                    motorKeylessStart = event.keylessStart ?: current.motorKeylessStart,
                    motorStandTest = event.standTest ?: current.motorStandTest,
                    moduleCrankHistory = crankHistory ?: current.moduleCrankHistory,
                    isBleActive = isBlePush || event.bleConnected == true || repository.isBleConnectedAndAuthed(),
                    lowBatteryAlertMessage = when {
                        event.batteryOvercharge == true -> {
                            val vText = event.batteryVolts?.let {
                                String.format(java.util.Locale.US, " (%.1fV)", it)
                            }.orEmpty()
                            "PERINGATAN TEGANGAN BERLEBIH$vText — Tegangan pengisian terlalu tinggi, segera periksa sistem pengisian (regulator/alternator)!"
                        }
                        event.batteryLow == true -> {
                            val vText = event.batteryVolts?.let {
                                String.format(java.util.Locale.US, " (%.1fV)", it)
                            }.orEmpty()
                            "Tegangan aki rendah$vText — Wi-Fi dihemat otomatis, segera isi/cek aki."
                        }
                        incomingChargingWeak == true ->
                            if (isCarChargingMsg) {
                                "Pengisian aki lemah saat mesin hidup — periksa alternator dan sabuk kipas."
                            } else {
                                "Pengisian aki lemah saat mesin hidup — periksa kiprok dan spul pengisian."
                            }
                        event.batteryOvercharge == false || event.batteryLow == false || incomingChargingWeak == false -> {
                            if (current.lowBatteryAlertMessage?.startsWith("Baterai ponsel tersisa") == true) {
                                current.lowBatteryAlertMessage
                            } else {
                                null
                            }
                        }
                        else -> current.lowBatteryAlertMessage
                    },
                    rssiThresholdDbm = validThreshold ?: current.rssiThresholdDbm,
                    smartClickCount = incomingClicks ?: current.smartClickCount,
                    isSmartProcessing = if (incomingClicks != null) incomingProcessing else current.isSmartProcessing,
                    optimisticSilenceMode = if (event.silentMode != null && inFlightSilenceSeq == 0L) {
                        event.silentMode
                    } else {
                        current.optimisticSilenceMode
                    },
                    optimisticVibrationSensor = if (event.vibrationSensorOn != null && inFlightVibrationSensorSeq == 0L) {
                        event.vibrationSensorOn
                    } else {
                        current.optimisticVibrationSensor
                    }
                )
                val withStatus = when {
                    parsed != null && parsed.triggerAlertVibration -> base.copy(
                        // Alarm bisa berbunyi saat mesin hidup (anti-begal, panik): tombol tetap mengikuti kondisi asli kendaraan
                        ignitionOn = !parsed.alarmHidesState && parsed.ignitionOn,
                        lockModeAman = parsed.alarmHidesState || parsed.lockModeAman,
                        engineStartedInCycle = !parsed.alarmHidesState && parsed.ignitionOn && parsed.engineRunning,
                        warmUpTimer = moduleWarmUpTimer(base.warmUpTimer, event, !parsed.alarmHidesState && parsed.ignitionOn, motorName),
                        remoteFisikOn = if (parsed.hasExtendedRemote && inFlightRemoteSeq == 0L) parsed.remoteOn else base.remoteFisikOn,
                        alarmVibrationAlert = if (parsed.vehicleType == "car") {
                            "Peringatan Alarm Mobil: Terdeteksi pintu dibuka paksa, getaran, atau pedal rem diinjak!"
                        } else {
                            motorAlarmMessage(parsed)
                        },
                        connectionState = ConnectionBannerState.Online(
                            message = alarmBannerTitle(parsed),
                            latencyMs = stableLatency
                        )
                    )
                    parsed != null -> {
                        val nextIgn = if (inFlightIgnitionSeq == 0L) parsed.ignitionOn else base.ignitionOn
                        base.copy(
                            alarmVibrationAlert = null,
                            ignitionOn = nextIgn,
                            engineStartedInCycle = if (parsed.vehicleType == "car") {
                                if (inFlightIgnitionSeq == 0L) parsed.engineRunning else base.engineStartedInCycle
                            } else if (!nextIgn) {
                                false
                            } else if (parsed.hasEngineField && inFlightIgnitionSeq == 0L) {
                                parsed.engineRunning
                            } else {
                                syncedEngineOnOverride ?: base.engineStartedInCycle
                            },
                            warmUpTimer = moduleWarmUpTimer(base.warmUpTimer, event, nextIgn, motorName),
                            lockModeAman = if (inFlightLockSeq == 0L) parsed.lockModeAman else base.lockModeAman,
                            hasExtendedRemote = parsed.hasExtendedRemote,
                            remoteFisikOn = if (parsed.hasExtendedRemote && inFlightRemoteSeq == 0L) {
                                parsed.remoteOn
                            } else {
                                base.remoteFisikOn
                            },
                            optimisticAutoStart = if (parsed.hasExtendedRemote && inFlightAutoStartSeq == 0L) {
                                parsed.autoStartOn
                            } else {
                                base.optimisticAutoStart
                            },
                            connectionState = stableOnlineState ?: ConnectionBannerState.Online(
                                message = if (isBlePush) "Terhubung via Bluetooth" else "Terhubung Langsung",
                                latencyMs = stableLatency
                            )
                        )
                    }
                    else -> base.copy(
                        engineStartedInCycle = if (!base.ignitionOn) false else (syncedEngineOnOverride ?: base.engineStartedInCycle),
                        connectionState = stableOnlineState ?: ConnectionBannerState.Online(
                            message = if (isBlePush) "Terhubung via Bluetooth" else "Terhubung Langsung",
                            latencyMs = stableLatency
                        )
                    )
                }
                if (withStatus == current) current else withStatus
            }

            if (parsed != null && !parsed.triggerAlertVibration && inFlightIgnitionSeq == 0L && parsed.vehicleType == "car") {
                engineStartedInCycle = parsed.engineRunning
            }

            if (incomingStateSource == "rf_blocked" &&
                (incomingStateSeq == null || incomingStateSeq != prevAppliedStateSeq)
            ) {
                emitCommandFeedback(
                    message = "Remote ditolak. Untuk membuka atau menyalakan, ponsel harus di dekat kendaraan atau PIN Darurat dimasukkan." +
                        when {
                            transientState.value.lending?.basicWithoutPhone == false && !uiState.value.isCarMode ->
                                " Untuk mematikan mesin, tekan tombol starter 3× cepat."
                            transientState.value.lending?.basicRemoteEqual == true -> " Untuk mematikan mesin, tahan tombol 4."
                            else -> " Remote biasa juga tidak bisa mematikan mesin motor."
                        },
                    isError = true
                )
                repository.appendSecurityEvent(vehicleLogLabel, "Remote ditolak: wajib dengan ponsel", "WARN")
            }

            val carRemoteRejection = when (incomingStateSource) {
                "rf_brake" -> "Remote ditolak: tarik rem tangan (atau Netral) dulu, lalu tahan tombol mesin lagi."
                "rf_door" -> "Remote ditolak: pintu mobil masih terbuka."
                "rf_tolak" -> "Remote ditolak: mesin belum bisa dihidupkan. Cek Start Jarak Jauh di Setelan, atau tunggu sebentar lalu coba lagi."
                else -> null
            }
            if (carRemoteRejection != null &&
                (incomingStateSeq == null || incomingStateSeq != prevAppliedStateSeq)
            ) {
                emitCommandFeedback(message = carRemoteRejection, isError = true)
            }

            if (incomingStateSource == "door_open" &&
                (incomingStateSeq == null || incomingStateSeq != prevAppliedStateSeq)
            ) {
                if (incomingStateSeq == null || repository.claimDoorOpenNotification(incomingStateSeq)) {
                    repository.notifyKeylessEvent(motorName, KeylessEvent.CAR_DOOR_OPEN)
                }
                emitCommandFeedback(message = "Pintu $motorName masih terbuka, jadi mobil belum terkunci.", isError = true)
                repository.appendSecurityEvent(vehicleLogLabel, "Ditinggal dengan pintu terbuka", "WARN")
            }

            if (incomingStateSource == "no_owner" &&
                (incomingStateSeq == null || incomingStateSeq != prevAppliedStateSeq)
            ) {
                emitCommandFeedback(
                    message = "Start mobil ditolak: ponsel pemilik tidak terdeteksi di dekat mobil.",
                    isError = true
                )
                repository.appendSecurityEvent(vehicleLogLabel, "Tombol start ditekan tanpa ponsel pemilik", "WARN")
            }

            if (parsed != null &&
                !parsed.triggerAlertVibration &&
                prevStateBeforePush.isModuleConnected &&
                inFlightLockSeq == 0L &&
                prevStateBeforePush.lockModeAman != parsed.lockModeAman
            ) {
                val srcSuffix = when (incomingStateSource) {
                    "rf" -> " (via Remote RF)"
                    "key" -> " (via Kunci Fisik)"
                    else -> ""
                }
                emitCommandFeedback(
                    message = if (parsed.lockModeAman) {
                        "Mode Aman aktif$srcSuffix"
                    } else {
                        "Mode Normal aktif$srcSuffix"
                    },
                    isError = false
                )
            }

            val latest = transientState.value
            repository.publishLiveSnapshot(
                ignitionOn = latest.ignitionOn,
                lockModeAman = latest.lockModeAman,
                remoteFisikOn = latest.remoteFisikOn,
                engineStartedInCycle = if (latest.ignitionOn) latest.engineStartedInCycle else false,
                parsedStatus = parsed
            )

            var parkingSavedThisPush = false
            val seq = event.autoEventSeq
            val autoEv = event.autoEvent
            if (seq != null) {
                if (lastHandledAutoEventSeq < 0L) {
                    lastHandledAutoEventSeq = seq
                    repository.seedObservedAutoEventSeq(seq)
                } else if (seq > lastHandledAutoEventSeq) {
                    lastHandledAutoEventSeq = seq
                    val shouldNotify = repository.claimKeylessNotification(seq)
                    when (autoEv) {
                        "auto_on" -> {
                            engineStartedInCycle = true
                            if (shouldNotify) {
                                repository.notifyKeylessEvent(motorName, KeylessEvent.ENGINE_STARTED)
                            }
                            emitCommandFeedback(
                                message = "Keyless: $motorName dihidupkan karena Anda mendekat",
                                isError = false
                            )
                            transientState.update {
                                it.copy(
                                    engineStartedInCycle = true,
                                    pendingTtsAnnouncement = "$motorName dihidupkan karena Anda mendekat."
                                )
                            }
                        }
                        "auto_off" -> {
                            engineStartedInCycle = false
                            if (shouldNotify) {
                                repository.notifyKeylessEvent(motorName, KeylessEvent.TURNED_OFF)
                            }
                            emitCommandFeedback(
                                message = "Keyless: $motorName dimatikan dan dikunci karena Anda menjauh",
                                isError = false
                            )
                            transientState.update {
                                it.copy(
                                    engineStartedInCycle = false,
                                    pendingTtsAnnouncement = "$motorName dimatikan dan dikunci karena Anda menjauh."
                                )
                            }
                            if (repository.hasLocationPermission() && repository.claimAutoParkingSave()) {
                                captureParkingSpotNow(silent = true)
                                parkingSavedThisPush = true
                            }
                        }
                        "auto_lock" -> {
                            if (shouldNotify) {
                                repository.notifyKeylessEvent(motorName, KeylessEvent.CAR_AUTO_LOCK)
                            }
                            emitCommandFeedback(
                                message = "Keyless: $motorName dikunci otomatis karena Anda menjauh",
                                isError = false
                            )
                            transientState.update {
                                it.copy(
                                    pendingTtsAnnouncement = "$motorName dikunci otomatis karena Anda menjauh."
                                )
                            }
                            if (repository.hasLocationPermission() && repository.claimAutoParkingSave()) {
                                captureParkingSpotNow(silent = true)
                                parkingSavedThisPush = true
                            }
                        }
                        "auto_unlock" -> {
                            if (shouldNotify) {
                                repository.notifyKeylessEvent(motorName, KeylessEvent.CAR_AUTO_UNLOCK)
                            }
                            emitCommandFeedback(
                                message = "Keyless: $motorName dibuka otomatis karena Anda mendekat",
                                isError = false
                            )
                        }
                        "leave_warn" -> emitCommandFeedback(
                            message = "Anda menjauh dan kontak $motorName masih menyala.",
                            isError = true
                        )
                        "engine_left" -> {
                            if (shouldNotify) {
                                repository.notifyKeylessEvent(motorName, KeylessEvent.ENGINE_LEFT)
                            }
                            emitCommandFeedback(
                                message = "Kontak $motorName masih menyala. Periksa motor Anda.",
                                isError = true
                            )
                            repository.appendSecurityEvent(vehicleLogLabel, "Ditinggal dengan kontak menyala", "WARN")
                        }
                        "stand_ok" -> emitCommandFeedback(
                            message = "Uji berhasil. Mesin Mati Otomatis siap digunakan.",
                            isError = false
                        )
                        "stand_fail" -> emitCommandFeedback(
                            message = "Mesin tidak mati saat diuji. Periksa sensor standar samping atau hubungi teknisi.",
                            isError = true
                        )
                    }
                }
            }
            if (parsed != null &&
                !parsed.triggerAlertVibration &&
                prevStateBeforePush.isModuleConnected &&
                inFlightLockSeq == 0L &&
                !prevStateBeforePush.lockModeAman &&
                parsed.lockModeAman &&
                !parkingSavedThisPush &&
                repository.hasLocationPermission() &&
                repository.claimAutoParkingSave()
            ) {
                captureParkingSpotNow(silent = true)
            }
        }
        is WsModuleEvent.HandshakePush -> {
            lastWsStatusPushAtMs = System.currentTimeMillis()
            repository.persistDetectedHandshake(event.config)
            transientState.update {
                it.copy(
                    dynamicOverrides = emptyMap(),
                    handshakeStatusNote = "Perangkat terhubung: v${event.config.firmwareVersion}"
                )
            }
        }
        is WsModuleEvent.Error -> {
            val isAuthTimeout = event.message.startsWith("AUTH_TIMEOUT", ignoreCase = true) ||
                event.message.contains("Timeout verifikasi", ignoreCase = true) ||
                event.message.contains("Waktu verifikasi", ignoreCase = true)
            val isAuthRejection = isAuthTimeout ||
                event.message.startsWith("UNAUTHORIZED", ignoreCase = true) ||
                event.message.startsWith("AUTH_REQUIRED", ignoreCase = true) ||
                event.message.startsWith("PHONE_LOCKED", ignoreCase = true) ||
                event.message.startsWith("RATE_LIMITED", ignoreCase = true)
            if (isAuthRejection) {
                if (isAuthTimeout) {
                    transientState.update { it.copy(isWebSocketConnected = false) }
                } else {
                    stopAutoReconnectLoop()
                    val msg = when {
                        event.message.startsWith("RATE_LIMITED", ignoreCase = true) ->
                            "Terlalu banyak percobaan Kode salah — tunggu 20 detik."
                        event.message.startsWith("PHONE_LOCKED", ignoreCase = true) ->
                            "Kunci Ponsel aktif: perangkat terkunci ke ponsel terdaftar. Izinkan ponsel baru dari Ponsel Utama (60 dtk) atau buka pakai PIN Darurat (3 mnt)."
                        else -> buildSerialMismatchMessage()
                    }
                    transientState.update {
                        it.copy(
                            isModuleConnected = false,
                            isWebSocketConnected = false,
                            isWebSocketReconnecting = false,
                            isAutoReconnecting = false,
                            connectionState = ConnectionBannerState.Offline(msg)
                        )
                    }
                    emitCommandFeedback(message = msg, isError = true)
                }
            } else {
                transientState.update { it.copy(isWebSocketConnected = false) }
            }
        }
        is WsModuleEvent.Disconnected -> {
            val bleStillAlive = repository.isBleConnectedAndAuthed()
            val wsStillAlive = repository.isWebSocketConnectedNow()
            if (bleStillAlive || wsStillAlive) {
                transientState.update {
                    it.copy(
                        isModuleConnected = true,
                        isWebSocketConnected = wsStillAlive,
                        isBleActive = bleStillAlive,
                        connectionState = if (!wsStillAlive && bleStillAlive) {
                            ConnectionBannerState.Online("Terhubung via Bluetooth", 1L)
                        } else {
                            it.connectionState
                        }
                    )
                }
                return
            }
            val wasModuleConnected = transientState.value.isModuleConnected
            transientState.update {
                if (wasModuleConnected) {
                    it.copy(isWebSocketConnected = false, isBleActive = false)
                } else {
                    it.copy(
                        isWebSocketConnected = false,
                        isBleActive = false,
                        moduleRssi = null,
                        lastCommandLatencyMs = null
                    )
                }
            }
            if (wasModuleConnected && activeCommandCount == 0) {
                verifyDisconnectAfterWsDrop()
            }
        }
    }
}

internal fun WifiMotorViewModel.ensureWebSocketConnected(ip: String? = null) {
    viewModelScope.launch {
        val settings = repository.getSettingsOnce()
        val motor = repository.getSelectedMotorOnce()
        val targetIp = ip ?: if (settings.autoIpMode) settings.activeIp else motor?.ipAddress ?: settings.activeIp
        val targetSerial = (motor?.serialNumber?.takeIf { it.isNotBlank() } ?: settings.deviceSerial).trim()
        val wsPort = uiState.value.espHandshakeConfig?.wsPort ?: MotorWebSocketClient.DEFAULT_WS_PORT
        if (targetSerial.length >= 6 &&
            NetworkValidator.isPrivateLanIp(targetIp) &&
            !repository.isWebSocketConnectedTo(targetIp, wsPort)
        ) {
            repository.connectWebSocket(ip = targetIp, wsPort = wsPort, serialNumber = targetSerial)
        }
    }
}

internal suspend fun WifiMotorViewModel.refreshLocalNetworkNow(): LocalNetworkSnapshot {
    val snapshot = withContext(Dispatchers.IO) {
        repository.inspectLocalNetwork()
    }
    transientState.update { it.copy(localNetwork = snapshot) }
    return snapshot
}

internal suspend fun WifiMotorViewModel.probeAndConnectFirstCandidate(
    candidates: List<Pair<String, Int>>,
    settings: AppSettings,
    probeTimeoutMs: Int,
    bannerPrefix: String,
    connectWebSocket: Boolean,
    isBackgroundPoll: Boolean = false,
    trustedIps: Set<String> = emptySet()
): MotorCommandResult.Success? {
    for ((candidateIp, candidatePort) in candidates) {
        val host = repository.probeSingleHost(
            ip = candidateIp,
            port = candidatePort,
            timeoutMs = probeTimeoutMs,
            isLastConnected = candidateIp == settings.lastConnectedIp
        )
        if (host != null) {
            // Security: never send the secret Device Serial to an unverified LAN port-80 host
            if (candidateIp !in trustedIps &&
                !repository.isGenuineSmartKeyModule(candidateIp, candidatePort, timeoutMs = 600)
            ) {
                continue
            }
            val statusResult = probeStatusFlexible(candidateIp, candidatePort, isBackgroundPoll = isBackgroundPoll)
            if (statusResult is MotorCommandResult.Success) {
                if (candidateIp != settings.activeIp || candidatePort != settings.activePort) {
                    repository.updateActiveIpAndPort(candidateIp, candidatePort)
                }
                hadActiveConnection = true
                consecutivePollFailures = 0
                if (connectWebSocket) {
                    ensureWebSocketConnected(candidateIp)
                }
                applyParsedStatus(
                    statusResult.parsedStatus,
                    statusResult.latencyMs,
                    bannerPrefix
                )
                if (connectWebSocket) {
                    transientState.update {
                        it.copy(isAutoReconnecting = false, autoReconnectAttempt = 0)
                    }
                }
                return statusResult
            }
        }
    }
    return null
}

internal suspend fun WifiMotorViewModel.probeStatusFlexible(
    ip: String,
    port: Int,
    isBackgroundPoll: Boolean = false
): MotorCommandResult {
    return repository.executeAction(
        action = MotorAction.STATUS,
        triggerHaptic = false,
        overrideIp = ip,
        overridePort = port,
        overrideTimeoutMs = 1200,
        allowMdnsFallback = false,
        isBackgroundPoll = isBackgroundPoll
    )
}

internal fun WifiMotorViewModel.performQuickReconnect(autoFallbackScan: Boolean) {
    if (transientState.value.isQuickReconnecting) return
    transientState.update {
        it.copy(
            isQuickReconnecting = true,
            connectionState = ConnectionBannerState.Sending(
                "Mencari kendaraan..."
            )
        )
    }
    viewModelScope.launch {
        val snapshot: id.sarama.autora.network.LocalNetworkSnapshot
        val settings: id.sarama.autora.data.AppSettings
        val motor: id.sarama.autora.data.MotorEntity?
        val connected: Boolean
        val sawHandshake: Boolean
        try {
            snapshot = refreshLocalNetworkNow()
            settings = repository.getSettingsOnce()
            motor = repository.getSelectedMotorOnce()
            val livePrefix = snapshot.subnetPrefix
            val allCandidates = buildReconnectCandidates(settings, snapshot, motor)
            val fastCandidates = if (snapshot.isHotspotActive && !livePrefix.isNullOrBlank()) {
                allCandidates.filter { (ip, _) -> ip.startsWith("$livePrefix.") }
            } else {
                allCandidates
            }
            val savedTrustedIps = if (snapshot.isHotspotActive) {
                listOfNotNull(
                    settings.lastConnectedIp.takeIf { it.isNotBlank() },
                    settings.activeIp.takeIf { it.isNotBlank() },
                    motor?.ipAddress?.takeIf { it.isNotBlank() }
                ).toSet()
            } else {
                emptySet()
            }

            val matched = if (fastCandidates.isNotEmpty()) {
                probeAndConnectFirstCandidate(
                    candidates = fastCandidates,
                    settings = settings,
                    probeTimeoutMs = 450,
                    bannerPrefix = "Terhubung ke perangkat",
                    connectWebSocket = false,
                    trustedIps = savedTrustedIps
                )
            } else {
                null
            }
            connected = matched != null
            sawHandshake = matched?.parsedHandshake != null

            if (!connected) {
            var discoveredMatched = false
            if (autoFallbackScan && snapshot.hasLocalLan) {
                val udpHosts = repository.discoverUdpModules(
                    snapshot = snapshot,
                    timeoutMs = 550L,
                    stopOnFirst = true
                )
                if (udpHosts.isNotEmpty()) {
                    val udpRes = probeAndConnectFirstCandidate(
                        candidates = udpHosts.map { it.ip to it.port },
                        settings = settings,
                        probeTimeoutMs = 500,
                        bannerPrefix = "Terhubung otomatis",
                        connectWebSocket = true,
                        trustedIps = udpHosts.map { it.ip }.toSet()
                    )
                    if (udpRes != null) {
                        discoveredMatched = true
                        hadActiveConnection = true
                        consecutivePollFailures = 0
                        stopAutoReconnectLoop()
                        if (udpRes.parsedHandshake == null) {
                            scheduleHandshakeRefreshIfNeeded()
                        } else {
                            hasSyncedHandshakeThisSession = true
                            forceHandshakeRefreshOnConnect = false
                        }
                    }
                }
            }
            if (!discoveredMatched && autoFallbackScan && snapshot.hasLocalLan) {
                val mdnsHost = repository.discoverMdnsModule(750L)
                if (mdnsHost != null) {
                    val mdnsRes = probeAndConnectFirstCandidate(
                        candidates = listOf(mdnsHost.ip to mdnsHost.port),
                        settings = settings,
                        probeTimeoutMs = 500,
                        bannerPrefix = "Terhubung otomatis",
                        connectWebSocket = true,
                        trustedIps = emptySet()
                    )
                    if (mdnsRes != null) {
                        discoveredMatched = true
                        hadActiveConnection = true
                        consecutivePollFailures = 0
                        stopAutoReconnectLoop()
                        if (mdnsRes.parsedHandshake == null) {
                            scheduleHandshakeRefreshIfNeeded()
                        } else {
                            hasSyncedHandshakeThisSession = true
                            forceHandshakeRefreshOnConnect = false
                        }
                    }
                }
            }
            // Hotspot boleh menyala selagi Wi-Fi modul tidur: Bluetooth tetap dicoba sebelum memindai seluruh Hotspot
            if (!discoveredMatched) {
                discoveredMatched = connectViaBluetooth(settings, motor, quick = snapshot.hasLocalLan)
            }
            if (!discoveredMatched && autoFallbackScan && snapshot.hasLocalLan) {
                transientState.update {
                    it.copy(
                        isQuickReconnecting = false,
                        connectionState = ConnectionBannerState.Sending("Mencari kendaraan di Hotspot ponsel...")
                    )
                }
                autoScanAndSaveModuleIp()
            } else if (!discoveredMatched) {
                val vehicleLower = if (uiState.value.isCarMode) "mobil" else "motor"
                transientState.update {
                    it.copy(
                        isModuleConnected = false,
                        isStarterPressed = false,
                        connectionState = ConnectionBannerState.Offline(
                            "Perangkat $vehicleLower belum merespons. Pastikan Hotspot ponsel atau Bluetooth aktif dan perangkat menyala."
                        )
                    )
                }
                if (hadActiveConnection &&
                    transientState.value.localNetwork.hasLocalLan
                ) {
                    startAutoReconnectLoop(immediate = false)
                }
            }
        } else {
            hadActiveConnection = true
            consecutivePollFailures = 0
            stopAutoReconnectLoop()
            ensureWebSocketConnected()
            if (!sawHandshake) {
                scheduleHandshakeRefreshIfNeeded()
            } else {
                hasSyncedHandshakeThisSession = true
                forceHandshakeRefreshOnConnect = false
            }
        }
        } finally {
            transientState.update { it.copy(isQuickReconnecting = false) }
        }
    }
}

/** Sambungkan lewat Bluetooth. Dilewati bila Bluetooth HP mati, izin belum ada, atau modulnya ESP8266 (tanpa Bluetooth). */
private suspend fun WifiMotorViewModel.connectViaBluetooth(
    settings: AppSettings,
    motor: id.sarama.autora.data.MotorEntity?,
    quick: Boolean
): Boolean {
    val serial = (motor?.serialNumber?.takeIf { it.isNotBlank() } ?: settings.deviceSerial).trim()
    if (serial.length < 6 || uiState.value.isEsp8266Board || !repository.canAttemptBleConnect()) return false
    transientState.update {
        it.copy(connectionState = ConnectionBannerState.Sending("Mencari kendaraan lewat Bluetooth..."))
    }
    if (!repository.connectBleAuto(serial, timeoutMs = if (quick) 6000L else 8500L)) return false
    hadActiveConnection = true
    consecutivePollFailures = 0
    stopAutoReconnectLoop()
    transientState.update {
        it.copy(
            isModuleConnected = true,
            isBleActive = true,
            connectionState = ConnectionBannerState.Online("Terhubung via Bluetooth", 1L)
        )
    }
    return true
}

internal fun WifiMotorViewModel.scheduleHandshakeRefreshIfNeeded(force: Boolean = false) {
    viewModelScope.launch {
        val motor = repository.getSelectedMotorOnce()
        val cachedBlank = motor?.lastHandshakeJson.isNullOrBlank()
        if (!force && !forceHandshakeRefreshOnConnect && hasSyncedHandshakeThisSession && !cachedBlank) {
            return@launch
        }
        delay(500L)
        if (activeCommandCount == 0 && transientState.value.isModuleConnected) {
            syncEspHandshake(silent = true)
        }
    }
}

internal fun WifiMotorViewModel.performSyncEspHandshake(silent: Boolean) {
    if (transientState.value.isSyncingHandshake) return
    if (silent && activeCommandCount > 0) return
    if (!silent) {
        transientState.update {
            it.copy(
                isSyncingHandshake = true,
                handshakeStatusNote = "Memeriksa fitur perangkat..."
            )
        }
    } else {
        transientState.update { it.copy(isSyncingHandshake = true) }
    }
    viewModelScope.launch {
        try {
            when (val result = repository.performEspHandshake()) {
                is EspHandshakeFetchResult.Detected -> {
                    hasSyncedHandshakeThisSession = true
                    forceHandshakeRefreshOnConnect = false
                    updateCachedHandshake(result.config.rawJson, result.config)
                    transientState.update {
                        it.copy(
                            isSyncingHandshake = false,
                            dynamicOverrides = emptyMap(),
                            handshakeStatusNote = "Tersinkron: v${result.config.firmwareVersion} (${result.config.features.size} fitur)"
                        )
                    }
                }
                is EspHandshakeFetchResult.NotSupportedOrOffline -> {
                    transientState.update {
                        it.copy(
                            isSyncingHandshake = false,
                            handshakeStatusNote = if (silent) it.handshakeStatusNote else "Daftar fitur perangkat belum terbaca (${result.message})"
                        )
                    }
                }
            }
        } finally {
            transientState.update { it.copy(isSyncingHandshake = false) }
        }
    }
}

internal fun WifiMotorViewModel.applyTelemetryFromResponse(rawBody: String) {
    if (rawBody.isBlank()) return
    val currentConfig = uiState.value.espHandshakeConfig ?: return
    val merged = EspHandshakeParser.mergeTelemetryUpdate(currentConfig, rawBody)
    if (merged != currentConfig) {
        val newOverrides = mutableMapOf<String, DynamicFeatureOverride>()
        merged.features.forEach { item ->
            newOverrides[item.id] = DynamicFeatureOverride(
                boolState = if (item.type == DynamicControlType.SWITCH) item.boolState else null,
                currentValue = if (item.type != DynamicControlType.SWITCH) item.currentValue else null
            )
        }
        transientState.update { it.copy(dynamicOverrides = it.dynamicOverrides + newOverrides) }
    }
}

internal suspend fun WifiMotorViewModel.isModuleStillReachable(settings: AppSettings): Boolean {
    if (repository.isBleConnectedAndAuthed()) return true
    val motor = repository.getSelectedMotorOnce()
    val ip = motor?.ipAddress ?: settings.activeIp
    val port = motor?.port ?: settings.activePort
    if (!NetworkValidator.isPrivateLanIp(ip)) return false
    return repository.probeSingleHost(
        ip = ip,
        port = port,
        timeoutMs = 500,
        isLastConnected = ip == settings.lastConnectedIp
    ) != null
}

internal fun WifiMotorViewModel.performPollStatusSilently() {
    val local = transientState.value
    // Saat WebSocket aktif & terhubung, tidak perlu polling HTTP latar belakang
    // supaya tampilan aplikasi tetap tenang dan tidak merefresh terus-menerus.
    if (activeCommandCount > 0 ||
        repository.isCommandPipelineBusy() ||
        local.isQuickReconnecting ||
        local.scanState.isScanning ||
        (local.isModuleConnected && (local.isWebSocketConnected || local.isBleActive || repository.isBleConnectedAndAuthed()))
    ) {
        return
    }
    viewModelScope.launch {
        val preSnapshot = refreshLocalNetworkNow()
        if (!local.isModuleConnected && !preSnapshot.isHotspotActive) {
            val preSettings = repository.getSettingsOnce()
            val preMotor = repository.getSelectedMotorOnce()
            val targetIp = preMotor?.ipAddress?.takeIf { it.isNotBlank() } ?: preSettings.activeIp
            val targetPort = preMotor?.port ?: preSettings.activePort
            if (!NetworkValidator.isPrivateLanIp(targetIp) ||
                !repository.isGenuineSmartKeyModule(targetIp, targetPort, timeoutMs = 600)
            ) {
                return@launch
            }
        }
        val result = repository.executeAction(
            action = MotorAction.STATUS,
            triggerHaptic = false,
            isBackgroundPoll = true
        )
        when (result) {
            is MotorCommandResult.Success -> {
                hadActiveConnection = true
                consecutivePollFailures = 0
                stopAutoReconnectLoop()
                ensureWebSocketConnected()
                applyParsedStatus(result.parsedStatus, result.latencyMs, "Status tersinkron")
            }
            is MotorCommandResult.Failure -> {
                if (result.message.startsWith("Lewati sinkron latar")) return@launch
                if (result.statusCode == 401 || result.statusCode == 404 || result.statusCode == 429) {
                    consecutivePollFailures = 0
                    stopAutoReconnectLoop()
                    val authMsg = if (result.statusCode == 429) {
                        "Perangkat mengunci sementara (terlalu banyak percobaan Kode salah)."
                    } else {
                        buildSerialMismatchMessage()
                    }
                    transientState.update {
                        it.copy(
                            isModuleConnected = false,
                            isWebSocketConnected = false,
                            isStarterPressed = false,
                            connectionState = ConnectionBannerState.Offline(authMsg)
                        )
                    }
                    return@launch
                }
                consecutivePollFailures += 1
                val snapshot = refreshLocalNetworkNow()
                val settings = repository.getSettingsOnce()
                val hasLan = snapshot.isHotspotActive || snapshot.isWifiConnected
                val reachable = if (hasLan) isModuleStillReachable(settings) else false
                val networkDropped = !hasLan && !reachable
                val confirmedDisconnected = networkDropped ||
                    (consecutivePollFailures >= WifiMotorViewModel.DISCONNECT_FAILURE_THRESHOLD && !reachable)

                if (confirmedDisconnected) {
                    handleConfirmedDisconnect(
                        networkDropped = networkDropped,
                        settings = settings
                    )
                }
            }
        }
    }
}

internal fun WifiMotorViewModel.verifyDisconnectAfterWsDrop() {
    disconnectVerifyJob?.cancel()
    disconnectVerifyJob = viewModelScope.launch {
        delay(650L)
        if (activeCommandCount > 0 ||
            repository.isCommandPipelineBusy() ||
            transientState.value.isWebSocketConnected ||
            repository.isBleConnectedAndAuthed()
        ) {
            if (repository.isBleConnectedAndAuthed()) {
                transientState.update {
                    it.copy(
                        isModuleConnected = true,
                        isBleActive = true,
                        isWebSocketConnected = false,
                        isWebSocketReconnecting = false
                    )
                }
            }
            return@launch
        }
        val snapshot = refreshLocalNetworkNow()
        val settings = repository.getSettingsOnce()
        val hasLan = snapshot.hasLocalLan
        val reachable = if (hasLan) isModuleStillReachable(settings) else false
        if (reachable) {
            if (!transientState.value.isWebSocketConnected) {
                if (!repository.retryWebSocketNow(resetBackoff = false)) {
                    ensureWebSocketConnected()
                }
            }
        } else if (transientState.value.isModuleConnected) {
            handleConfirmedDisconnect(
                networkDropped = !hasLan,
                settings = settings
            )
        }
    }
}

internal suspend fun WifiMotorViewModel.handleConfirmedDisconnect(
    networkDropped: Boolean,
    settings: AppSettings
) {
    val prev = transientState.value
    consecutivePollFailures = 0
    transientState.update {
        it.copy(
            isModuleConnected = false,
            isWebSocketConnected = false,
            isStarterPressed = false,
            connectionState = ConnectionBannerState.Offline(
                when {
                    networkDropped ->
                        "Koneksi Wi-Fi/Hotspot terputus — akan menyambung otomatis saat terhubung kembali."
                    else ->
                        "Sinyal perangkat terputus — menyambung ulang otomatis..."
                }
            )
        )
    }
    triggerWalkAwayCheckIfNeeded(
        wasConnected = prev.isModuleConnected,
        wasIgnitionOn = prev.ignitionOn,
        wasLockedAman = prev.lockModeAman,
        settings = settings
    )
    if (networkDropped) {
        stopAutoReconnectLoop()
        repository.suspendWebSocketForNetworkLoss("Wi-Fi/Hotspot terputus")
    }
    startAutoReconnectLoop(immediate = true) // Tanpa Hotspot: lewat Bluetooth
}

internal fun WifiMotorViewModel.performOnNetworkAvailabilityChanged(available: Boolean) {
    viewModelScope.launch {
        id.sarama.autora.network.LocalSubnetBinder.invalidateCache()
        val snapshot = refreshLocalNetworkNow()
        val settings = repository.getSettingsOnce()
        if (available) {
            val bleOnlyActive = transientState.value.isBleActive && repository.isBleConnectedAndAuthed()
            if (!transientState.value.isWebSocketConnected &&
                (snapshot.isHotspotActive || (transientState.value.isModuleConnected && !bleOnlyActive))
            ) {
                if (!repository.retryWebSocketNow(resetBackoff = true) && transientState.value.isModuleConnected) {
                    ensureWebSocketConnected()
                }
            }
            if (!transientState.value.isModuleConnected && snapshot.hasLocalLan) {
                startAutoReconnectLoop(immediate = true)
            }
            // On phones supporting concurrent WiFi + Hotspot ("WiFi Sharing"), connecting to
            // a home router can trigger a brief SoftAP channel switch that drops ESP8266 for
            // 2–5 seconds (and may assign a new DHCP IP). Verify after settling and recover
            // automatically without disturbing an already healthy WebSocket stream.
            if (snapshot.isConcurrentWifiAndHotspot) {
                concurrentWifiVerifyJob?.cancel()
                concurrentWifiVerifyJob = viewModelScope.launch {
                    kotlinx.coroutines.delay(2500L)
                    id.sarama.autora.network.LocalSubnetBinder.invalidateCache()
                    val settledSnapshot = refreshLocalNetworkNow()
                    val settledSettings = repository.getSettingsOnce()
                    if (!settledSnapshot.hasLocalLan) {
                        return@launch
                    }
                    val wsAgeMs = System.currentTimeMillis() - lastWsStatusPushAtMs
                    val wsHealthy = transientState.value.isWebSocketConnected &&
                        lastWsStatusPushAtMs > 0L &&
                        wsAgeMs < 6000L
                    if (!wsHealthy) {
                        quickReconnect(autoFallbackScan = settledSettings.autoIpMode)
                    }
                }
            }
        } else {
            concurrentWifiVerifyJob?.cancel()
            val stillHasLocalNet = snapshot.hasLocalLan
            if (!stillHasLocalNet && !isModuleStillReachable(settings)) {
                stopAutoReconnectLoop()
                repository.suspendWebSocketForNetworkLoss("Wi-Fi/Hotspot terputus")
                if (repository.isBleConnectedAndAuthed()) {
                    transientState.update {
                        it.copy(
                            isModuleConnected = true,
                            isBleActive = true,
                            isWebSocketConnected = false,
                            isWebSocketReconnecting = false,
                            wsReconnectAttempt = 0
                        )
                    }
                } else if (transientState.value.isModuleConnected || transientState.value.isWebSocketReconnecting) {
                    val prev = transientState.value
                    consecutivePollFailures = 0
                    transientState.update {
                        it.copy(
                            isModuleConnected = false,
                            isWebSocketConnected = false,
                            isWebSocketReconnecting = false,
                            wsReconnectAttempt = 0,
                            moduleRssi = null,
                            lastCommandLatencyMs = null,
                            isStarterPressed = false,
                            connectionState = ConnectionBannerState.Offline(
                                "Koneksi Wi-Fi/Hotspot terputus — menunggu sinyal kembali..."
                            )
                        )
                    }
                    triggerWalkAwayCheckIfNeeded(
                        wasConnected = prev.isModuleConnected,
                        wasIgnitionOn = prev.ignitionOn,
                        wasLockedAman = prev.lockModeAman,
                        settings = settings
                    )
                }
            }
        }
    }
}

internal fun WifiMotorViewModel.performResumeConnectionOnForeground() {
    viewModelScope.launch {
        val current = transientState.value
        val settings = repository.getSettingsOnce()

        // Jika sudah terhubung penuh via WebSocket atau BLE 5.0, jangan memicu refresh jaringan atau UI.
        if (current.isModuleConnected && (current.isWebSocketConnected || (current.isBleActive && repository.isBleConnectedAndAuthed()))) {
            if (current.isWebSocketConnected) {
                repository.resumeWebSocketAutoReconnect(retryImmediately = false)
            }
            return@launch
        }

        // Bluetooth dijaga layanan latar belakang. Bila masih tersambung, cukup baca keadaan modul: tombol baru aktif setelah
        // status diterima, dan aplikasi tidak mengirim perintah apa pun ke kendaraan.
        if (repository.isBleConnectedAndAuthed()) {
            repository.executeAction(MotorAction.STATUS, triggerHaptic = false)
            if (transientState.value.isModuleConnected) return@launch
        }

        val snapshot = refreshLocalNetworkNow()
        if (!transientState.value.isModuleConnected && !snapshot.hasLocalLan) {
            startAutoReconnectLoop(immediate = true) // Tanpa Hotspot: sambungkan lewat Bluetooth
            return@launch
        }
        if (!transientState.value.isWebSocketConnected && snapshot.hasLocalLan) {
            if (!repository.resumeWebSocketAutoReconnect(retryImmediately = true) &&
                transientState.value.isModuleConnected
            ) {
                ensureWebSocketConnected()
            }
        }
        if (!transientState.value.isModuleConnected && snapshot.hasLocalLan) {
            val livePrefix = snapshot.subnetPrefix
            val savedOnDifferentSubnet = !livePrefix.isNullOrBlank() &&
                !settings.activeIp.startsWith("$livePrefix.")
            if (savedOnDifferentSubnet || snapshot.isHotspotActive) {
                quickReconnect(autoFallbackScan = true)
            } else if (hadActiveConnection) {
                startAutoReconnectLoop(immediate = true)
            }
        }
    }
}

internal suspend fun WifiMotorViewModel.triggerWalkAwayCheckIfNeeded(
    wasConnected: Boolean,
    wasIgnitionOn: Boolean,
    wasLockedAman: Boolean,
    settings: AppSettings
) {
    val safety = repository.lastModuleSafety
    if (!wasConnected) return
    if (!wasIgnitionOn && wasLockedAman) return
    if (repository.isBleConnectedAndAuthed()) return // Wi-Fi putus, tetapi HP masih di dekat kendaraan

    val selectedVehicle = repository.getSelectedMotorOnce()
    val motorName = selectedVehicle?.name ?: if (uiState.value.isCarMode) "Autora - Mobil" else "Autora - Motor"
    val reason = safety.connectionLostReason(motorName, wasIgnitionOn)
    transientState.update { it.copy(walkAwayAlertMessage = reason) }
    repository.notifyWalkAwayAlert(motorName = motorName, reason = reason)
}

internal fun WifiMotorViewModel.performStartAutoReconnectLoop(immediate: Boolean) {
    if (transientState.value.isModuleConnected) {
        stopAutoReconnectLoop()
        return
    }
    if (autoReconnectJob?.isActive == true && !immediate) return

    autoReconnectJob?.cancel()
    autoReconnectJob = viewModelScope.launch {
        try {
            val initSettings = repository.getSettingsOnce()

            val initialNet = refreshLocalNetworkNow()
            if (!initialNet.hasLocalLan) {
                val initMotor = repository.getSelectedMotorOnce()
                val initSerial = (initMotor?.serialNumber?.takeIf { it.isNotBlank() } ?: initSettings.deviceSerial).trim()
                var bleAttempt = 0
                // Tanpa Hotspot hanya ada Bluetooth: coba terus selama aplikasi terbuka, bukan sekali saja
                while (initSerial.length >= 6 && repository.canAttemptBleConnect() && !transientState.value.isModuleConnected) {
                    val bleOk = repository.connectBleAuto(initSerial, timeoutMs = 4000L)
                    if (!bleOk) {
                        bleAttempt += 1
                        // Layanan latar belakang meneruskan percobaan; hasilnya masuk lewat status modul
                        if (bleAttempt >= 2 && id.sarama.autora.service.MotorDiscoveryService.isRunning) return@launch
                        delay(if (bleAttempt <= 5) 6_000L else 20_000L)
                        if (refreshLocalNetworkNow().hasLocalLan) {
                            startAutoReconnectLoop(immediate = true)
                            return@launch
                        }
                        continue
                    }
                    hadActiveConnection = true
                    consecutivePollFailures = 0
                    transientState.update {
                        it.copy(
                            isModuleConnected = true,
                            isBleActive = true,
                            isAutoReconnecting = false,
                            connectionState = ConnectionBannerState.Online("Terhubung via Bluetooth", 1L)
                        )
                    }
                }
                return@launch
            }
            var attempt = 0
            while (!transientState.value.isModuleConnected) {
                val settings = repository.getSettingsOnce()

            val preNet = refreshLocalNetworkNow()
            if (!preNet.hasLocalLan) break

            if (attempt > 0 || !immediate) {
                val waitMs = WifiMotorViewModel.computeAutoReconnectDelayMs(attempt)
                transientState.update {
                    it.copy(
                        isAutoReconnecting = true,
                        autoReconnectAttempt = attempt
                    )
                }
                delay(waitMs)
            }

            if (transientState.value.isModuleConnected) break
            if (transientState.value.isQuickReconnecting || transientState.value.scanState.isScanning) {
                delay(1500L)
                continue
            }

            val snapshot = refreshLocalNetworkNow()
            if (!snapshot.hasLocalLan) break

            attempt += 1
            transientState.update {
                it.copy(
                    isAutoReconnecting = true,
                    autoReconnectAttempt = attempt
                )
            }

            // Coba sambungkan ulang WebSocket langsung ke target terakhir hanya saat Hotspot aktif
            // (di WiFi publik/kantor, verifikasi /setup/info terlebih dahulu agar Serial tidak terkirim ke host lain)
            if (snapshot.isHotspotActive) {
                repository.retryWebSocketNow(resetBackoff = false)
            }

            val motor = repository.getSelectedMotorOnce()
            val candidates = buildReconnectCandidates(settings, snapshot, motor)
            val savedTrustedIps = if (snapshot.isHotspotActive) {
                listOfNotNull(
                    settings.lastConnectedIp.takeIf { it.isNotBlank() },
                    settings.activeIp.takeIf { it.isNotBlank() },
                    motor?.ipAddress?.takeIf { it.isNotBlank() }
                ).toSet()
            } else {
                emptySet()
            }
            var reconnected = probeAndConnectFirstCandidate(
                candidates = candidates,
                settings = settings,
                probeTimeoutMs = 500,
                bannerPrefix = "Terhubung kembali otomatis",
                connectWebSocket = true,
                isBackgroundPoll = true,
                trustedIps = savedTrustedIps
            ) != null
            if (!reconnected) {
                val udpHosts = repository.discoverUdpModules(
                    snapshot = snapshot,
                    timeoutMs = 500L,
                    stopOnFirst = true
                ).filter { host -> candidates.none { it.first == host.ip && it.second == host.port } }
                if (udpHosts.isNotEmpty()) {
                    reconnected = probeAndConnectFirstCandidate(
                        candidates = udpHosts.map { it.ip to it.port },
                        settings = settings,
                        probeTimeoutMs = 500,
                        bannerPrefix = "Terhubung kembali otomatis",
                        connectWebSocket = true,
                        isBackgroundPoll = true,
                        trustedIps = udpHosts.map { it.ip }.toSet()
                    ) != null
                }
            }
            if (!reconnected) {
                val mdnsHost = repository.discoverMdnsModule(600L)
                if (mdnsHost != null && candidates.none { it.first == mdnsHost.ip && it.second == mdnsHost.port }) {
                    reconnected = probeAndConnectFirstCandidate(
                        candidates = listOf(mdnsHost.ip to mdnsHost.port),
                        settings = settings,
                        probeTimeoutMs = 500,
                        bannerPrefix = "Terhubung kembali otomatis",
                        connectWebSocket = true,
                        isBackgroundPoll = true,
                        trustedIps = emptySet()
                    ) != null
                }
            }
            // Security & battery: only perform a /24 port-80 sweep when phone Hotspot is active,
            // and verify Bikora/Sarama identity via secret-free /setup/info before ever sending Serial.
            if (!reconnected && snapshot.isHotspotActive && (attempt == 2 || attempt % 4 == 0)) {
                val hotspotPrefix = snapshot.subnetPrefix
                if (!hotspotPrefix.isNullOrBlank()) {
                    var sweepFound = false
                    val testedHosts = mutableSetOf<String>()
                    repository.scanSubnet(
                        subnetPrefix = hotspotPrefix,
                        port = motor?.port ?: settings.activePort,
                        excludeIps = snapshot.ownIps,
                        priorityIps = candidates.map { it.first },
                        lastConnectedIp = settings.lastConnectedIp,
                        timeoutMs = 200,
                        fullHotspotSweep = true
                    ).collect { progress ->
                        if (!sweepFound) {
                            for (host in progress.discoveredHosts) {
                                val hostKey = "${host.ip}:${host.port}"
                                if (!testedHosts.add(hostKey)) continue
                                if (!repository.isGenuineSmartKeyModule(host.ip, host.port, timeoutMs = 600)) continue
                                val cmdResult = repository.executeAction(
                                    action = MotorAction.STATUS,
                                    triggerHaptic = false,
                                    overrideIp = host.ip,
                                    overridePort = host.port,
                                    overrideTimeoutMs = 1200,
                                    allowMdnsFallback = false,
                                    isBackgroundPoll = true
                                )
                                if (cmdResult is MotorCommandResult.Success) {
                                    saveVerifiedIpToDataStore(host.ip, host.port, cmdResult)
                                    sweepFound = true
                                    reconnected = true
                                    break
                                }
                            }
                        }
                    }
                }
            }
            if (reconnected) break
        }
        } finally {
            transientState.update {
                if (it.isAutoReconnecting || it.autoReconnectAttempt != 0) {
                    it.copy(isAutoReconnecting = false, autoReconnectAttempt = 0)
                } else it
            }
        }
    }
}

internal fun WifiMotorViewModel.performStopAutoReconnectLoop() {
    autoReconnectJob?.cancel()
    autoReconnectJob = null
    transientState.update {
        if (it.isAutoReconnecting || it.autoReconnectAttempt != 0) {
            it.copy(isAutoReconnecting = false, autoReconnectAttempt = 0)
        } else it
    }
}
