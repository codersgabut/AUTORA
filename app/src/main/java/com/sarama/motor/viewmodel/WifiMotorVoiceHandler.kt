package com.sarama.motor.viewmodel

import androidx.lifecycle.viewModelScope
import com.sarama.motor.data.MotorAction
import com.sarama.motor.network.MotorCommandResult
import com.sarama.motor.voice.OfflineMotorVoiceContext
import com.sarama.motor.voice.SmartOfflineVoiceEngine
import com.sarama.motor.voice.VoiceAppAction
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal fun WifiMotorViewModel.performConfirmPendingVoiceShutdown() {
    val pending = transientState.value.pendingVoiceShutdownConfirmation ?: return
    transientState.update {
        it.copy(pendingVoiceShutdownConfirmation = null)
    }
    if (pending.cancelWarmUp && transientState.value.warmUpTimer.isRunning) {
        warmUpEndElapsedMs = 0L
        warmUpJob?.cancel()
        warmUpJob = null
        com.sarama.motor.service.WarmUpTimerService.cancelKeepRunning(repository.appContext)
        transientState.update { it.copy(warmUpTimer = WarmUpTimerState()) }
    }
    voiceActionJob?.cancel()
    voiceActionJob = viewModelScope.launch {
        var allSucceeded = true
        pending.actions.forEachIndexed { index, action ->
            val ok = executeActionAndAwaitResult(action)
            if (!ok) allSucceeded = false
            if (index < pending.actions.lastIndex) {
                delay(350L)
            }
        }
        val vehicleWord = if (uiState.value.isCarMode) "mobil" else "motor"
        transientState.update {
            it.copy(
                pendingTtsAnnouncement = if (allSucceeded) {
                    "Baik, mesin $vehicleWord dimatikan."
                } else {
                    "Maaf, belum dapat mematikan mesin $vehicleWord. Periksa koneksi perangkat."
                }
            )
        }
    }
}

private suspend fun WifiMotorViewModel.executeActionAndAwaitResult(action: MotorAction): Boolean {
    val deferred = kotlinx.coroutines.CompletableDeferred<Boolean>()
    performExecuteAction(action) { succeeded ->
        if (!deferred.isCompleted) {
            deferred.complete(succeeded)
        }
    }
    return deferred.await()
}

/**
 * 100% On-Device Offline Smart Voice Command Pipeline (Zero Cloud, Zero Billing, Zero Quota):
 * - Understands natural casual Indonesian sentences, multi-command sequences, and status Q&A
 *   directly on-device using SmartOfflineVoiceEngine, then executes exact ESP8266 routes.
 * - When smartOfflineVoiceEnabled is turned off, falls back to exact phrase matching.
 */
internal fun WifiMotorViewModel.performSubmitVoiceInput(spokenRaw: String) {
    val cleaned = spokenRaw.trim()
    if (cleaned.isEmpty()) return

    val pendingShutdown = transientState.value.pendingVoiceShutdownConfirmation
    if (pendingShutdown != null) {
        when (SmartOfflineVoiceEngine.parseVoiceConfirmationResponse(cleaned)) {
            true -> {
                confirmPendingVoiceShutdown()
                return
            }
            false -> {
                dismissPendingVoiceShutdown()
                val vehicleWord = if (uiState.value.isCarMode) "mobil" else "motor"
                transientState.update {
                    it.copy(pendingTtsAnnouncement = "Baik, mesin $vehicleWord tetap menyala.")
                }
                return
            }
            null -> Unit
        }
    }

    if (transientState.value.pendingVoiceSleepConfirmation) {
        when (SmartOfflineVoiceEngine.parseVoiceConfirmationResponse(cleaned)) {
            true -> {
                confirmPendingVoiceSleep()
                transientState.update {
                    it.copy(pendingTtsAnnouncement = "Mode Hemat Daya dikonfirmasi.")
                }
                return
            }
            false -> {
                dismissPendingVoiceSleep()
                transientState.update {
                    it.copy(pendingTtsAnnouncement = "Mode Hemat Daya dibatalkan.")
                }
                return
            }
            null -> Unit
        }
    }

    val snapshot = uiState.value

    if (!snapshot.settings.smartOfflineVoiceEnabled) {
        val matched = SmartOfflineVoiceEngine.interpretClassic(
            spokenRaw = cleaned,
            customStartPhrase = snapshot.settings.voiceStartCommand,
            customStopPhrase = snapshot.settings.voiceStopCommand,
            customStartReply = snapshot.settings.voiceStartReply,
            customStopReply = snapshot.settings.voiceStopReply,
            isCarMode = snapshot.isCarMode
        )
        if (matched != null) {
            val (action, reply) = matched
            voiceErrorCount = 0
            if (action != MotorAction.STATUS && !snapshot.isModuleConnected && !snapshot.isWebSocketConnected) {
                val vehicleWord = if (snapshot.isCarMode) "mobil" else "motor"
                val offlineVoiceMsg = "Perangkat $vehicleWord belum terhubung. Sambungkan terlebih dahulu untuk menjalankan perintah."
                transientState.update { it.copy(pendingTtsAnnouncement = offlineVoiceMsg) }
                notifyModuleNotConnected(offlineVoiceMsg)
                return
            }
            if (snapshot.settings.fingerprintMotorControlEnabled && action.isVoiceStartOrIgnitionAction()) {
                val blockedMsg = "Mode sidik jari aktif. Nyalakan kendaraan lewat tombol Sidik Jari."
                transientState.update { it.copy(pendingTtsAnnouncement = blockedMsg) }
                emitCommandFeedback(message = blockedMsg, isError = false)
                return
            }
            if ((action == MotorAction.DIRECT_START ||
                    action == MotorAction.ENGINE_START ||
                    action == MotorAction.CAR_ENGINE_START) &&
                snapshot.selectedMotor?.isManualTransmission == true
            ) {
                val manualMsg = "Kendaraan transmisi Manual. Pastikan gigi Netral lalu hidupkan starter dari layar kokpit."
                transientState.update { it.copy(pendingTtsAnnouncement = manualMsg) }
                emitCommandFeedback(message = manualMsg, isError = true)
                return
            }
            if (action == MotorAction.SLEEP) {
                val confirmMsg = "Konfirmasi dibutuhkan untuk mengaktifkan Mode Hemat Daya."
                transientState.update {
                    it.copy(
                        pendingVoiceSleepConfirmation = true,
                        pendingTtsAnnouncement = confirmMsg
                    )
                }
                return
            }
            if (snapshot.settings.voiceShutdownConfirmEnabled &&
                snapshot.ignitionOn &&
                action.isVoiceShutdownAction()
            ) {
                val shutdownPrompt = if (action.isVoiceSafeModeAction()) {
                    "Kontak kendaraan sedang menyala. Yakin ingin mengaktifkan Mode Aman dan mematikan mesin? Ucapkan ya atau batal."
                } else {
                    "Kontak kendaraan sedang menyala. Yakin ingin mematikan mesin? Ucapkan ya atau batal."
                }
                transientState.update {
                    it.copy(
                        pendingVoiceShutdownConfirmation = PendingVoiceShutdownConfirmation(
                            spokenText = cleaned,
                            actions = listOf(action),
                            cancelWarmUp = snapshot.warmUpTimer.isRunning &&
                                (action == MotorAction.IGNITION_OFF || action == MotorAction.CAR_ENGINE_STOP || action == MotorAction.CAR_KONTAK_OFF),
                            label = action.label
                        ),
                        pendingTtsAnnouncement = shutdownPrompt
                    )
                }
                return
            }
            if (action == MotorAction.STATUS) {
                voiceActionJob?.cancel()
                voiceActionJob = viewModelScope.launch {
                    val authErr = performLiveStatusSyncForVoice()
                    val freshContext = buildFreshVoiceContextSnapshot(authErrorMessage = authErr)
                    val liveReport = SmartOfflineVoiceEngine.buildSmartLiveStatusReport(freshContext, cleaned)
                    transientState.update {
                        it.copy(pendingTtsAnnouncement = liveReport)
                    }
                    emitCommandFeedback(
                        message = liveReport,
                        isError = !freshContext.isModuleConnected,
                        showScanAction = !freshContext.isModuleConnected &&
                            freshContext.isHotspotReady &&
                            freshContext.isSerialConfigured &&
                            authErr == null
                    )
                }
                return
            }
            if ((action == MotorAction.IGNITION_OFF ||
                    action == MotorAction.CAR_ENGINE_STOP ||
                    action == MotorAction.CAR_KONTAK_OFF) &&
                snapshot.warmUpTimer.isRunning
            ) {
                warmUpEndElapsedMs = 0L
                warmUpJob?.cancel()
                warmUpJob = null
                com.sarama.motor.service.WarmUpTimerService.cancelKeepRunning(repository.appContext)
                transientState.update { it.copy(warmUpTimer = WarmUpTimerState()) }
            }
            if (action == MotorAction.IGNITION_OFF ||
                action == MotorAction.MODE_AMAN ||
                action == MotorAction.CAR_ENGINE_STOP ||
                action == MotorAction.CAR_KONTAK_OFF ||
                action == MotorAction.CAR_MODE_AMAN
            ) {
                transientState.update { it.copy(pendingVoiceShutdownConfirmation = null) }
            }
            voiceActionJob?.cancel()
            voiceActionJob = viewModelScope.launch {
                val ok = executeActionAndAwaitResult(action)
                transientState.update {
                    it.copy(
                        pendingTtsAnnouncement = if (ok) {
                            reply
                        } else {
                            val vehicleWord = if (uiState.value.isCarMode) "mobil" else "motor"
                            "Maaf, perintah ${action.label.lowercase()} belum dapat dijalankan. Periksa koneksi $vehicleWord."
                        }
                    )
                }
            }
        } else {
            voiceErrorCount += 1
            val errorReply = if (voiceErrorCount >= 3) {
                voiceErrorCount = 0
                "Perintah suara tidak dikenali. Periksa frasa di Setelan → Perintah Suara dan pastikan pengucapannya jelas."
            } else {
                "Maaf, perintah suara belum dikenali."
            }
            transientState.update {
                it.copy(pendingTtsAnnouncement = errorReply)
            }
            emitCommandFeedback(message = errorReply, isError = true)
        }
        return
    }

    val context = buildVoiceContextFromUiState(snapshot = snapshot)

    val decision = SmartOfflineVoiceEngine.interpret(cleaned, context)
    if (!decision.understood) {
        voiceErrorCount += 1
        val finalReply = if (voiceErrorCount >= 3) {
            voiceErrorCount = 0
            "Perintah belum dikenali. Coba ucapkan hidupkan motor, matikan mesin, mode aman, mode senyap, auto start, atau cek status."
        } else {
            decision.reply
        }
        transientState.update {
            it.copy(pendingTtsAnnouncement = finalReply)
        }
        emitCommandFeedback(message = finalReply, isError = true)
        return
    }

    voiceErrorCount = 0

    val hasHardwareCommand = decision.actions.any { it != MotorAction.STATUS } ||
        decision.dynamicSwitchCommands.isNotEmpty() ||
        decision.warmUpMinutes != null ||
        decision.cancelWarmUp
    if (hasHardwareCommand && !snapshot.isModuleConnected && !snapshot.isWebSocketConnected) {
        decision.appActions.forEach { appAction ->
            executeVoiceAppAction(appAction)
        }
        val vehicleWord = if (snapshot.isCarMode) "mobil" else "motor"
        val offlineVoiceMsg = "Perangkat $vehicleWord belum terhubung. Sambungkan terlebih dahulu untuk menjalankan perintah."
        transientState.update {
            it.copy(
                pendingVoiceSleepConfirmation = false,
                pendingVoiceShutdownConfirmation = null,
                pendingTtsAnnouncement = offlineVoiceMsg
            )
        }
        notifyModuleNotConnected(offlineVoiceMsg)
        return
    }

    val requestsSleep = decision.actions.contains(MotorAction.SLEEP)
    val nonSleepActions = decision.actions.filterNot { it == MotorAction.SLEEP }
    val includesShutdownAction = nonSleepActions.any { it.isVoiceShutdownAction() }
    val requiresShutdownConfirm = snapshot.settings.voiceShutdownConfirmEnabled &&
        snapshot.ignitionOn &&
        includesShutdownAction

    val shutdownActions = if (requiresShutdownConfirm) {
        nonSleepActions.filter { it.isVoiceShutdownAction() }
    } else emptyList()
    val immediateActions = if (requiresShutdownConfirm) {
        nonSleepActions.filterNot { it.isVoiceShutdownAction() }
    } else nonSleepActions

    val blocksVoiceStartForFingerprint = uiState.value.settings.fingerprintMotorControlEnabled && (
        decision.warmUpMinutes != null ||
            immediateActions.any { it.isVoiceStartOrIgnitionAction() }
        )
    if (blocksVoiceStartForFingerprint) {
        val blockedMsg = "Mode sidik jari aktif. Nyalakan kendaraan lewat tombol Sidik Jari."
        transientState.update { it.copy(pendingTtsAnnouncement = blockedMsg) }
        emitCommandFeedback(message = blockedMsg, isError = false)
        return
    }

    val pendingShutdownConfirmation = if (shutdownActions.isNotEmpty()) {
        PendingVoiceShutdownConfirmation(
            spokenText = cleaned,
            actions = shutdownActions,
            cancelWarmUp = decision.cancelWarmUp,
            label = shutdownActions.joinToString(" + ") { it.label }
        )
    } else null

    val includesLiveStatusReport = pendingShutdownConfirmation == null &&
        !requestsSleep &&
        immediateActions.contains(MotorAction.STATUS)

    val defersTtsUntilHardwareFinish = !requestsSleep &&
        pendingShutdownConfirmation == null &&
        !includesLiveStatusReport &&
        decision.warmUpMinutes == null &&
        (immediateActions.isNotEmpty() || decision.cancelWarmUp)

    val immediateTtsReply = when {
        requestsSleep -> "Konfirmasi di layar dibutuhkan untuk mengaktifkan Mode Hemat Daya."
        pendingShutdownConfirmation != null -> {
            if (shutdownActions.any { it.isVoiceSafeModeAction() }) {
                "Kontak kendaraan sedang menyala. Yakin ingin mengaktifkan Mode Aman dan mematikan mesin? Ucapkan ya atau batal."
            } else {
                "Kontak kendaraan sedang menyala. Yakin ingin mematikan mesin? Ucapkan ya atau batal."
            }
        }
        includesLiveStatusReport || decision.warmUpMinutes != null || defersTtsUntilHardwareFinish -> null
        else -> decision.reply
    }

    transientState.update {
        it.copy(
            pendingVoiceSleepConfirmation = requestsSleep,
            pendingVoiceShutdownConfirmation = when {
                pendingShutdownConfirmation != null -> pendingShutdownConfirmation
                includesShutdownAction -> null
                else -> it.pendingVoiceShutdownConfirmation
            },
            pendingTtsAnnouncement = immediateTtsReply ?: it.pendingTtsAnnouncement
        )
    }

    decision.dynamicSwitchCommands.forEach { dyn ->
        toggleDynamicSwitch(dyn.feature, dyn.targetState)
    }
    decision.appActions.forEach { appAction ->
        executeVoiceAppAction(appAction)
    }

    voiceActionJob?.cancel()
    when {
        decision.cancelWarmUp && pendingShutdownConfirmation == null -> {
            warmUpEndElapsedMs = 0L
            warmUpJob?.cancel()
            warmUpJob = null
            com.sarama.motor.service.WarmUpTimerService.cancelKeepRunning(repository.appContext)
            transientState.update { it.copy(warmUpTimer = WarmUpTimerState()) }
            voiceActionJob = viewModelScope.launch {
                val stopAction = if (uiState.value.isCarMode) MotorAction.CAR_ENGINE_STOP else MotorAction.IGNITION_OFF
                val ok = executeActionAndAwaitResult(stopAction)
                transientState.update {
                    it.copy(
                        pendingTtsAnnouncement = if (ok) {
                            decision.reply
                        } else {
                            "Maaf, gagal mematikan pemanasan mesin. Periksa koneksi perangkat."
                        }
                    )
                }
            }
        }
        (decision.warmUpMinutes != null ||
            immediateActions.any {
                it == MotorAction.DIRECT_START ||
                    it == MotorAction.ENGINE_START ||
                    it == MotorAction.CAR_ENGINE_START
            }) && uiState.value.selectedMotor?.isManualTransmission == true -> {
            val manualMsg = "Kendaraan transmisi Manual. Pastikan gigi Netral lalu hidupkan starter dari layar kokpit."
            transientState.update { it.copy(pendingTtsAnnouncement = manualMsg) }
            emitCommandFeedback(message = manualMsg, isError = true)
        }
        decision.warmUpMinutes != null -> {
            emitCommandFeedback(
                message = "Kontak menyala — tunggu pompa bensin lalu pemanasan ${decision.warmUpMinutes} menit",
                isError = false
            )
            startWarmUpTimer(decision.warmUpMinutes)
        }
        includesLiveStatusReport -> {
            val preStatusActions = immediateActions.filterNot { it == MotorAction.STATUS }
            voiceActionJob = viewModelScope.launch {
                preStatusActions.forEachIndexed { index, action ->
                    if (action == MotorAction.DIRECT_START || action == MotorAction.CAR_ENGINE_START) {
                        emitCommandFeedback(
                            message = "Kontak menyala — tunggu pompa bensin sebelum starter",
                            isError = false
                        )
                    }
                    executeActionAndAwaitResult(action)
                    if (index < preStatusActions.lastIndex) {
                        delay(350L)
                    }
                }
                if (preStatusActions.isNotEmpty()) {
                    delay(280L)
                }
                val authErr = performLiveStatusSyncForVoice()
                val freshContext = buildFreshVoiceContextSnapshot(authErrorMessage = authErr)
                val liveReport = SmartOfflineVoiceEngine.buildSmartLiveStatusReport(freshContext, cleaned)
                transientState.update {
                    it.copy(pendingTtsAnnouncement = liveReport)
                }
                emitCommandFeedback(
                    message = liveReport,
                    isError = !freshContext.isModuleConnected,
                    showScanAction = !freshContext.isModuleConnected &&
                        freshContext.isHotspotReady &&
                        freshContext.isSerialConfigured &&
                        authErr == null
                )
            }
        }
        immediateActions.isNotEmpty() -> {
            voiceActionJob = viewModelScope.launch {
                var allSucceeded = true
                immediateActions.forEachIndexed { index, action ->
                    if (action == MotorAction.DIRECT_START || action == MotorAction.CAR_ENGINE_START) {
                        emitCommandFeedback(
                            message = "Kontak menyala — tunggu pompa bensin sebelum starter",
                            isError = false
                        )
                    }
                    val ok = executeActionAndAwaitResult(action)
                    if (!ok) allSucceeded = false
                    if (index < immediateActions.lastIndex) {
                        delay(350L)
                    }
                }
                if (defersTtsUntilHardwareFinish) {
                    transientState.update {
                        it.copy(
                            pendingTtsAnnouncement = if (allSucceeded) {
                                decision.reply
                            } else {
                                val vehicleWord = if (uiState.value.isCarMode) "mobil" else "motor"
                                "Maaf, perintah belum dapat dijalankan. Periksa koneksi perangkat $vehicleWord."
                            }
                        )
                    }
                }
            }
        }
    }
}

private suspend fun WifiMotorViewModel.performLiveStatusSyncForVoice(): String? {
    var waitedMs = 0L
    while (activeCommandCount > 0 && waitedMs < 1500L) {
        delay(80L)
        waitedMs += 80L
    }

    val localNet = refreshLocalNetworkNow()
    val liveSettings = repository.getSettingsOnce()
    val selectedMotor = repository.getSelectedMotorOnce()
    val effectiveSerial = selectedMotor?.serialNumber?.takeIf { it.isNotBlank() } ?: liveSettings.deviceSerial

    if (effectiveSerial.length < 6) {
        transientState.update {
            it.copy(
                isModuleConnected = false,
                isWebSocketConnected = false,
                isStarterPressed = false,
                connectionState = ConnectionBannerState.Offline("Kode Perangkat belum diatur")
            )
        }
        return null
    }

    val hasLan = localNet.isHotspotActive ||
        localNet.isWifiConnected ||
        localNet.allLocalSubnets.isNotEmpty()
    if (!hasLan && !repository.isBleConnectedAndAuthed()) {
        transientState.update {
            it.copy(
                isModuleConnected = false,
                isWebSocketConnected = false,
                isStarterPressed = false,
                connectionState = ConnectionBannerState.Offline("Hotspot HP belum aktif")
            )
        }
        return null
    }

    transientState.update {
        it.copy(connectionState = ConnectionBannerState.Sending("Mengecek kondisi kendaraan..."))
    }

    val result = repository.executeAction(
        action = MotorAction.STATUS,
        triggerHaptic = false,
        overrideTimeoutMs = 1500
    )

    return when (result) {
        is MotorCommandResult.Success -> {
            hadActiveConnection = true
            consecutivePollFailures = 0
            stopAutoReconnectLoop()
            ensureWebSocketConnected()

            if (result.parsedHandshake != null) {
                repository.persistDetectedHandshake(result.parsedHandshake)
                updateCachedHandshake(result.parsedHandshake.rawJson, result.parsedHandshake)
                transientState.update {
                    it.copy(
                        dynamicOverrides = emptyMap(),
                        handshakeStatusNote = "Perangkat dikenali (${result.parsedHandshake.features.size} fitur aktif)"
                    )
                }
            } else {
                applyTelemetryFromResponse(result.rawBody)
            }
            applyParsedStatus(result.parsedStatus, result.latencyMs, "Status tersinkron")
            null
        }
        is MotorCommandResult.Failure -> {
            if (result.statusCode == 401 || result.statusCode == 404 || result.statusCode == 429) {
                val authMsg = if (result.statusCode == 429) {
                    "perangkat mengunci sementara karena terlalu banyak percobaan Kode Perangkat salah"
                } else {
                    "Kode Perangkat di aplikasi tidak cocok dengan perangkat motor"
                }
                transientState.update {
                    it.copy(
                        isModuleConnected = false,
                        isWebSocketConnected = false,
                        isStarterPressed = false,
                        connectionState = ConnectionBannerState.Offline(authMsg)
                    )
                }
                authMsg
            } else {
                transientState.update {
                    it.copy(
                        isModuleConnected = false,
                        isWebSocketConnected = false,
                        isStarterPressed = false,
                        connectionState = ConnectionBannerState.Offline(result.message)
                    )
                }
                null
            }
        }
    }
}

private fun WifiMotorViewModel.buildVoiceContextFromUiState(
    snapshot: WifiMotorUiState,
    authErrorMessage: String? = null
): OfflineMotorVoiceContext {
    val activeMotor = snapshot.selectedMotor
    val hasHotspotOrWifi = snapshot.localNetwork.isHotspotActive ||
        snapshot.localNetwork.isWifiConnected ||
        snapshot.localNetwork.allLocalSubnets.isNotEmpty()
    return OfflineMotorVoiceContext(
        motorName = activeMotor?.name ?: "Bikora SmartKey",
        isModuleConnected = snapshot.isModuleConnected,
        ignitionOn = snapshot.ignitionOn,
        lockModeAman = snapshot.lockModeAman,
        autoStartEnabled = snapshot.settings.autoStartEnabled,
        silenceMode = snapshot.settings.silenceMode,
        remoteFisikOn = snapshot.remoteFisikOn,
        customStartPhrase = snapshot.settings.voiceStartCommand,
        customStopPhrase = snapshot.settings.voiceStopCommand,
        customStartReply = snapshot.settings.voiceStartReply,
        customStopReply = snapshot.settings.voiceStopReply,
        isWarmUpRunning = snapshot.warmUpTimer.isRunning,
        gloveModeActive = snapshot.gloveModeActive,
        floatingServiceRunning = snapshot.settings.floatingServiceRunning,
        keepScreenOn = snapshot.settings.keepScreenOn,
        hapticEnabled = snapshot.settings.hapticEnabled,
        darkTheme = snapshot.settings.resolvedDarkTheme(repository.isSystemDarkMode()),
        autoReconnectEnabled = snapshot.settings.autoReconnectEnabled,
        walkAwayAlertEnabled = snapshot.settings.walkAwayAlertEnabled,
        alarmNotificationEnabled = snapshot.settings.alarmNotificationEnabled,
        vibrationSensorEnabled = snapshot.settings.vibrationSensorEnabled,
        customDynamicSwitches = snapshot.espHandshakeConfig?.extraCustomSwitches.orEmpty(),
        engineStartedInCycle = engineStartedInCycle,
        moduleRssi = snapshot.moduleRssi,
        latencyMs = snapshot.lastCommandLatencyMs,
        isHotspotReady = hasHotspotOrWifi,
        isWebSocketConnected = snapshot.isWebSocketConnected,
        isSerialConfigured = snapshot.settings.isSerialConfigured,
        warmUpRemainingText = snapshot.warmUpTimer.takeIf { it.isRunning }?.formattedRemaining,
        rssiThresholdLabel = WifiMotorViewModel.describeRssiThreshold(snapshot.rssiThresholdDbm),
        hasExtendedRemote = snapshot.hasExtendedRemote,
        brandModel = activeMotor?.brandModel.orEmpty(),
        dynamicGauges = snapshot.espHandshakeConfig?.gauges.orEmpty(),
        alarmVibrationAlert = snapshot.alarmVibrationAlert,
        authErrorMessage = authErrorMessage,
        isCarMode = snapshot.isCarMode,
        hasSeatActuator = activeMotor?.hasSeatActuator ?: true
    )
}

private suspend fun WifiMotorViewModel.buildFreshVoiceContextSnapshot(
    authErrorMessage: String? = null
): OfflineMotorVoiceContext {
    val local = transientState.value
    val settings = repository.getSettingsOnce()
    val motor = repository.getSelectedMotorOnce()
    val effectiveSerial = motor?.serialNumber?.takeIf { it.isNotBlank() } ?: settings.deviceSerial
    val effectiveSettings = settings.copy(
        deviceSerial = effectiveSerial,
        autoStartEnabled = local.optimisticAutoStart ?: settings.autoStartEnabled,
        silenceMode = local.optimisticSilenceMode ?: settings.silenceMode,
        vibrationSensorEnabled = local.optimisticVibrationSensor ?: settings.vibrationSensorEnabled
    )
    val rawHandshake = motor?.lastHandshakeJson.orEmpty()
    val baseHandshake = resolveCachedHandshake(rawHandshake)
    val mergedHandshake = baseHandshake?.let { config ->
        if (local.dynamicOverrides.isEmpty()) {
            config
        } else {
            config.copy(
                features = config.features.map { item ->
                    val ov = local.dynamicOverrides[item.id]
                    if (ov == null) item
                    else item.copy(
                        boolState = ov.boolState ?: item.boolState,
                        currentValue = ov.currentValue ?: item.currentValue
                    )
                }
            )
        }
    }
    val hasHotspotOrWifi = local.localNetwork.isHotspotActive ||
        local.localNetwork.isWifiConnected ||
        local.localNetwork.allLocalSubnets.isNotEmpty()
    val effectiveIsCarMode = com.sarama.motor.data.VehicleMode.resolveEffective(
        preferred = effectiveSettings.vehicleMode,
        motor = motor,
        liveVehicleType = repository.liveSnapshot.value.detectedVehicleType,
        deviceSerialFallback = effectiveSettings.deviceSerial
    ) == com.sarama.motor.data.VehicleMode.CAR

    return OfflineMotorVoiceContext(
        motorName = motor?.name ?: "Bikora SmartKey",
        isModuleConnected = local.isModuleConnected,
        ignitionOn = local.ignitionOn,
        lockModeAman = local.lockModeAman,
        autoStartEnabled = effectiveSettings.autoStartEnabled,
        silenceMode = effectiveSettings.silenceMode,
        remoteFisikOn = local.remoteFisikOn,
        customStartPhrase = effectiveSettings.voiceStartCommand,
        customStopPhrase = effectiveSettings.voiceStopCommand,
        customStartReply = effectiveSettings.voiceStartReply,
        customStopReply = effectiveSettings.voiceStopReply,
        isWarmUpRunning = local.warmUpTimer.isRunning,
        gloveModeActive = local.gloveModeActive,
        floatingServiceRunning = effectiveSettings.floatingServiceRunning,
        keepScreenOn = effectiveSettings.keepScreenOn,
        hapticEnabled = effectiveSettings.hapticEnabled,
        darkTheme = effectiveSettings.resolvedDarkTheme(repository.isSystemDarkMode()),
        autoReconnectEnabled = effectiveSettings.autoReconnectEnabled,
        walkAwayAlertEnabled = effectiveSettings.walkAwayAlertEnabled,
        alarmNotificationEnabled = effectiveSettings.alarmNotificationEnabled,
        vibrationSensorEnabled = effectiveSettings.vibrationSensorEnabled,
        customDynamicSwitches = mergedHandshake?.extraCustomSwitches.orEmpty(),
        engineStartedInCycle = engineStartedInCycle,
        moduleRssi = local.moduleRssi,
        latencyMs = local.lastCommandLatencyMs,
        isHotspotReady = hasHotspotOrWifi,
        isWebSocketConnected = local.isWebSocketConnected,
        isSerialConfigured = effectiveSettings.isSerialConfigured,
        warmUpRemainingText = local.warmUpTimer.takeIf { it.isRunning }?.formattedRemaining,
        rssiThresholdLabel = WifiMotorViewModel.describeRssiThreshold(local.rssiThresholdDbm),
        hasExtendedRemote = local.hasExtendedRemote,
        brandModel = motor?.brandModel.orEmpty(),
        dynamicGauges = mergedHandshake?.gauges.orEmpty(),
        alarmVibrationAlert = local.alarmVibrationAlert,
        authErrorMessage = authErrorMessage,
        isCarMode = effectiveIsCarMode,
        hasSeatActuator = motor?.hasSeatActuator ?: !effectiveIsCarMode
    )
}

private fun WifiMotorViewModel.executeVoiceAppAction(appAction: VoiceAppAction) {
    when (appAction) {
        VoiceAppAction.GLOVE_MODE_ON -> setGloveMode(true)
        VoiceAppAction.GLOVE_MODE_OFF -> setGloveMode(false)
        VoiceAppAction.QUICK_RECONNECT -> quickReconnect(autoFallbackScan = true)
        VoiceAppAction.SCAN_MODULE_IP -> autoScanAndSaveModuleIp()
        VoiceAppAction.KEEP_SCREEN_ON -> toggleKeepScreenOn(true)
        VoiceAppAction.KEEP_SCREEN_OFF -> toggleKeepScreenOn(false)
        VoiceAppAction.HAPTIC_ON -> toggleHaptic(true)
        VoiceAppAction.HAPTIC_OFF -> toggleHaptic(false)
        VoiceAppAction.DARK_THEME_ON -> toggleDarkTheme(true)
        VoiceAppAction.DARK_THEME_OFF -> toggleDarkTheme(false)
        VoiceAppAction.AUTO_RECONNECT_ON -> toggleAutoReconnect(true)
        VoiceAppAction.AUTO_RECONNECT_OFF -> toggleAutoReconnect(false)
        VoiceAppAction.WALK_AWAY_OFF -> toggleWalkAwayAlert(false)
        VoiceAppAction.ALARM_NOTIF_OFF -> toggleAlarmNotification(false)
        VoiceAppAction.KEEP_WARM_UP_RUNNING -> cancelWarmUpKeepRunning()
        VoiceAppAction.FLOATING_ON,
        VoiceAppAction.FLOATING_OFF,
        VoiceAppAction.CAPTURE_PARKING,
        VoiceAppAction.WALK_AWAY_ON,
        VoiceAppAction.ALARM_NOTIF_ON -> {
            transientState.update { current ->
                current.copy(pendingVoiceAppActions = current.pendingVoiceAppActions + appAction)
            }
        }
    }
}

private fun MotorAction.isVoiceStartOrIgnitionAction(): Boolean =
    this == MotorAction.DIRECT_START ||
        this == MotorAction.ENGINE_START ||
        this == MotorAction.IGNITION_ON ||
        this == MotorAction.CAR_ENGINE_START ||
        this == MotorAction.CAR_KONTAK_ON

private fun MotorAction.isVoiceShutdownAction(): Boolean =
    this == MotorAction.IGNITION_OFF ||
        this == MotorAction.MODE_AMAN ||
        this == MotorAction.CAR_ENGINE_STOP ||
        this == MotorAction.CAR_KONTAK_OFF ||
        this == MotorAction.CAR_MODE_AMAN

private fun MotorAction.isVoiceSafeModeAction(): Boolean =
    this == MotorAction.MODE_AMAN ||
        this == MotorAction.CAR_MODE_AMAN

