package com.sarama.autora.viewmodel

import android.os.SystemClock
import androidx.lifecycle.viewModelScope
import com.sarama.autora.data.MotorAction
import com.sarama.autora.network.MotorCommandResult
import com.sarama.autora.network.ParkingCaptureResult
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Starts an automatic engine warm-up timer:
 * 1. Sends DIRECT_START (langsung%20hidup) to turn on and crank the engine.
 * 2. Counts down [durationMinutes] using monotonic elapsedRealtime (anti-drift) and automatically sends IGNITION_OFF (s1off) when finished.
 */
internal fun WifiMotorViewModel.performStartWarmUpTimer(durationMinutes: Int) {
    val snapshot = uiState.value
    if (snapshot.isVehicleModeHardwareMismatch) {
        val hwIsCar = snapshot.connectedHardwareIsCar == true
        emitCommandFeedback(
            if (hwIsCar) "Modul Mobil sedang terhubung — Pemanasan Motor diblokir."
            else "Modul Motor sedang terhubung — Pemanasan Mobil diblokir.",
            isError = true
        )
        return
    }
    val current = transientState.value
    if (current.warmUpTimer.isRunning || directStartInFlight) return
    if (!current.isModuleConnected && !current.isWebSocketConnected) {
        notifyModuleNotConnected()
        return
    }

    val isCarMode = snapshot.isCarMode
    val maxWarmUpMinutes = if (isCarMode) 15 else 10
    val safeMinutes = durationMinutes.coerceIn(1, maxWarmUpMinutes)
    val totalSeconds = safeMinutes * 60
    val motorName = snapshot.selectedMotor?.name ?: if (isCarMode) "Autora - Mobil" else "Autora - Motor"
    val alreadyRunning = current.isModuleConnected &&
        !current.lockModeAman &&
        current.ignitionOn &&
        engineStartedInCycle

    warmUpJob?.cancel()
    val startAction = if (isCarMode) MotorAction.CAR_ENGINE_START else MotorAction.DIRECT_START
    if (!alreadyRunning) {
        directStartInFlight = true
    }
    warmUpJob = viewModelScope.launch {
        if (!alreadyRunning) {
            try {
                transientState.update {
                    it.copy(connectionState = ConnectionBannerState.Sending("Menghidupkan mesin untuk pemanasan $safeMinutes menit..."))
                }
                val nativeWarmupRes = repository.sendRawCommand("mesin/pemanasan/$totalSeconds")
                val shouldFallbackToStart = nativeWarmupRes is MotorCommandResult.Failure && (
                    nativeWarmupRes.statusCode == 404 ||
                        (nativeWarmupRes.statusCode == 400 && (
                            nativeWarmupRes.message.contains("tidak dikenal", ignoreCase = true) ||
                                nativeWarmupRes.message.contains("unknown", ignoreCase = true)
                            ))
                    )
                val startResult = if (nativeWarmupRes is MotorCommandResult.Success) {
                    nativeWarmupRes
                } else if (shouldFallbackToStart) {
                    // Fallback aman untuk firmware lama yang belum mendukung mesin/pemanasan
                    repository.executeAction(action = startAction)
                } else {
                    nativeWarmupRes
                }
                when (startResult) {
                    is MotorCommandResult.Failure -> {
                        val isSafetyReject = startResult.statusCode == 400 || startResult.statusCode == 409
                        if (isSafetyReject) {
                            transientState.update {
                                it.copy(
                                    connectionState = ConnectionBannerState.Online(
                                        message = startResult.message,
                                        latencyMs = startResult.latencyMs
                                    )
                                )
                            }
                            emitCommandFeedback(message = startResult.message, isError = true)
                        } else {
                            transientState.update {
                                it.copy(
                                    isModuleConnected = false,
                                    isWebSocketConnected = false,
                                    connectionState = ConnectionBannerState.Offline(startResult.message)
                                )
                            }
                        }
                        return@launch
                    }
                    is MotorCommandResult.Success -> {
                        if (startResult.parsedStatus != null && !startResult.parsedStatus.ignitionOn) {
                            applyParsedStatus(startResult.parsedStatus, startResult.latencyMs, "Pemanasan belum dimulai")
                            emitCommandFeedback(
                                message = "Mesin belum dapat dihidupkan — periksa Mode Aman atau tunggu jeda pendinginan starter.",
                                isError = true
                            )
                            return@launch
                        }
                        engineStartedInCycle = true
                        applyParsedStatus(startResult.parsedStatus, startResult.latencyMs, "Pemanasan $safeMinutes menit dimulai")
                        transientState.update { current ->
                            if (startResult.parsedStatus == null) {
                                current.copy(
                                    ignitionOn = true,
                                    lockModeAman = false,
                                    isModuleConnected = true,
                                    engineStartedInCycle = true
                                )
                            } else {
                                current.copy(engineStartedInCycle = true)
                            }
                        }
                        warmUpEndElapsedMs = SystemClock.elapsedRealtime() + totalSeconds * 1000L
                        transientState.update {
                            it.copy(
                                warmUpTimer = WarmUpTimerState(
                                    isRunning = true,
                                    totalSeconds = totalSeconds,
                                    remainingSeconds = totalSeconds,
                                    motorName = motorName
                                ),
                                pendingTtsAnnouncement = "Pemanasan mesin dimulai selama $safeMinutes menit."
                            )
                        }
                        val started = com.sarama.autora.service.WarmUpTimerService.start(
                            context = repository.appContext,
                            durationSeconds = totalSeconds,
                            motorName = motorName,
                            isCarMode = isCarMode
                        )
                        if (!started) {
                            warmUpEndElapsedMs = 0L
                            transientState.update {
                                it.copy(
                                    warmUpTimer = WarmUpTimerState(),
                                    pendingTtsAnnouncement = null
                                )
                            }
                            emitCommandFeedback(
                                message = "Gagal menjalankan timer pemanasan di latar belakang.",
                                isError = true
                            )
                        }
                    }
                }
            } finally {
                directStartInFlight = false
                warmUpJob = null
            }
        } else {
            // Mesin sudah menyala: sinkronkan juga countdown pemanasan native ke modul agar aman bila HP padam
            repository.sendRawCommand("mesin/pemanasan/$totalSeconds")
            warmUpEndElapsedMs = SystemClock.elapsedRealtime() + totalSeconds * 1000L
            transientState.update {
                it.copy(
                    warmUpTimer = WarmUpTimerState(
                        isRunning = true,
                        totalSeconds = totalSeconds,
                        remainingSeconds = totalSeconds,
                        motorName = motorName
                    ),
                    pendingTtsAnnouncement = "Mesin sudah menyala, timer pemanasan $safeMinutes menit diaktifkan."
                )
            }
            val started = com.sarama.autora.service.WarmUpTimerService.start(
                context = repository.appContext,
                durationSeconds = totalSeconds,
                motorName = motorName,
                isCarMode = isCarMode
            )
            if (!started) {
                warmUpEndElapsedMs = 0L
                transientState.update {
                    it.copy(
                        warmUpTimer = WarmUpTimerState(),
                        pendingTtsAnnouncement = null
                    )
                }
                emitCommandFeedback(
                    message = "Gagal menjalankan timer pemanasan di latar belakang.",
                    isError = true
                )
            }
            warmUpJob = null
        }
    }
}

internal fun WifiMotorViewModel.performExtendWarmUpTimer(extraMinutes: Int) {
    val currentTimer = transientState.value.warmUpTimer
    if (!currentTimer.isRunning) return
    val isCarMode = uiState.value.isCarMode
    val maxTotalSeconds = if (isCarMode) 900 else 600
    val requestedExtraSec = extraMinutes.coerceAtLeast(1) * 60
    val allowedExtraSec = (maxTotalSeconds - currentTimer.remainingSeconds).coerceAtLeast(0)
    val effectiveExtraSec = minOf(requestedExtraSec, allowedExtraSec)
    if (effectiveExtraSec <= 0) {
        val maxMin = maxTotalSeconds / 60
        emitCommandFeedback(
            message = "Durasi pemanasan sudah mencapai batas maksimal $maxMin menit.",
            isError = false
        )
        return
    }
    if (warmUpEndElapsedMs > 0L) {
        warmUpEndElapsedMs += effectiveExtraSec * 1000L
    }
    com.sarama.autora.service.WarmUpTimerService.extend(repository.appContext, effectiveExtraSec)
    var updatedRemaining = 0
    transientState.update { current ->
        val timer = current.warmUpTimer
        updatedRemaining = (timer.remainingSeconds + effectiveExtraSec).coerceAtMost(maxTotalSeconds)
        current.copy(
            warmUpTimer = timer.copy(
                totalSeconds = (timer.totalSeconds + effectiveExtraSec).coerceAtMost(maxTotalSeconds),
                remainingSeconds = updatedRemaining
            )
        )
    }
    if (updatedRemaining > 0) {
        viewModelScope.launch {
            repository.sendRawCommand("mesin/pemanasan/$updatedRemaining")
        }
    }
}

internal fun WifiMotorViewModel.performStopWarmUpAndKillEngine() {
    warmUpAutoShutdownInFlight = false
    warmUpEndElapsedMs = 0L
    warmUpJob?.cancel()
    warmUpJob = null
    com.sarama.autora.service.WarmUpTimerService.cancelKeepRunning(repository.appContext)
    transientState.update { it.copy(warmUpTimer = WarmUpTimerState()) }
    val stopAction = if (uiState.value.isCarMode) MotorAction.CAR_ENGINE_STOP else MotorAction.IGNITION_OFF
    executeAction(stopAction)
}

internal fun WifiMotorViewModel.performCancelWarmUpKeepRunning() {
    warmUpAutoShutdownInFlight = false
    warmUpEndElapsedMs = 0L
    warmUpJob?.cancel()
    warmUpJob = null
    com.sarama.autora.service.WarmUpTimerService.cancelKeepRunning(repository.appContext)
    transientState.update { it.copy(warmUpTimer = WarmUpTimerState()) }
    if (transientState.value.isModuleConnected || transientState.value.isWebSocketConnected) {
        val cancelAction = if (uiState.value.isCarMode) MotorAction.CAR_WARMUP_CANCEL else MotorAction.WARMUP_CANCEL
        executeAction(cancelAction)
    }
}

internal fun WifiMotorViewModel.performCaptureParkingSpotNow(
    note: String,
    silent: Boolean
) {
    if (transientState.value.isCapturingParking) return
    parkingCaptureJob?.cancel()
    parkingCaptureJob = viewModelScope.launch {
        transientState.update {
            it.copy(
                isCapturingParking = true,
                parkingCaptureStatus = "Mengunci GPS presisi (target <5m)..."
            )
        }
        try {
            val result = repository.captureAndSaveParkingSpot(
                note = note,
                onAccuracyUpdate = { accuracyMeters ->
                    val rounded = accuracyMeters.toInt().coerceAtLeast(1)
                    transientState.update {
                        it.copy(
                            parkingCaptureStatus = "Akurasi ±${rounded}m — menajamkan <5m..."
                        )
                    }
                }
            )
            val statusMsg: String? = when (result) {
                is ParkingCaptureResult.Locked -> {
                    if (result.isApproximate && !silent) {
                        "Tersimpan (estimasi ±${result.location.accuracyMeters.toInt().coerceAtLeast(1)}m — area tertutup)."
                    } else null
                }
                is ParkingCaptureResult.LowAccuracyTimeout -> {
                    if (silent) null
                    else if (result.bestAccuracyMeters != null) {
                        "Akurasi terbaik ±${result.bestAccuracyMeters.toInt()}m (perlu ≤20m). Belum disimpan."
                    } else {
                        "Sinyal GPS belum akurat. Coba di area lebih terbuka."
                    }
                }
                ParkingCaptureResult.GpsDisabled ->
                    if (silent) null else "GPS HP tidak aktif — nyalakan Lokasi terlebih dahulu."
                ParkingCaptureResult.PermissionMissing ->
                    if (silent) null else "Izin lokasi diperlukan untuk mengunci titik parkir."
            }
            transientState.update {
                it.copy(
                    isCapturingParking = false,
                    parkingCaptureStatus = statusMsg
                )
            }
        } catch (ce: kotlinx.coroutines.CancellationException) {
            throw ce
        } catch (_: Exception) {
            transientState.update {
                it.copy(
                    isCapturingParking = false,
                    parkingCaptureStatus = if (silent) null else "Gagal membaca GPS HP."
                )
            }
        }
    }
}

internal fun WifiMotorViewModel.performUpdateParkingSpotNote(note: String) {
    viewModelScope.launch {
        repository.updateParkingNote(note)
    }
}

internal fun WifiMotorViewModel.performClearParkingSpot() {
    parkingCaptureJob?.cancel()
    viewModelScope.launch {
        repository.clearParkingSpot()
        transientState.update { it.copy(isCapturingParking = false, parkingCaptureStatus = null) }
    }
}
