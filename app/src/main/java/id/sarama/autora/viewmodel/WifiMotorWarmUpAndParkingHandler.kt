package id.sarama.autora.viewmodel

import androidx.lifecycle.viewModelScope
import id.sarama.autora.data.MotorAction
import id.sarama.autora.network.MotorCommandResult
import id.sarama.autora.network.ParkingCaptureResult
import id.sarama.autora.service.WarmUpTimerService
import id.sarama.autora.service.WarmUpTracker
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock

/**
 * Memulai pemanasan: aplikasi hanya mengirim durasinya, lalu modul yang menyalakan mesin, menghitung, dan mematikannya.
 * Firmware lama yang belum mengenal perintah ini dinyalakan dengan start biasa dan dimatikan oleh [WarmUpTimerService].
 */
internal fun WifiMotorViewModel.performStartWarmUpTimer(durationMinutes: Int) {
    val snapshot = uiState.value
    if (snapshot.isVehicleModeHardwareMismatch) {
        val hwIsCar = snapshot.connectedHardwareIsCar == true
        emitCommandFeedback(
            if (hwIsCar) "Terhubung ke mobil. Beralih ke Mode Mobil untuk memanaskan mesin."
            else "Terhubung ke motor. Beralih ke Mode Motor untuk memanaskan mesin.",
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
    if (!alreadyRunning) {
        directStartInFlight = true
    }
    warmUpJob = viewModelScope.launch {
        try {
            val sendingMessage = if (alreadyRunning) {
                "Mengaktifkan timer pemanasan $safeMinutes menit..."
            } else {
                "Menghidupkan mesin untuk pemanasan $safeMinutes menit..."
            }
            transientState.update { it.copy(connectionState = ConnectionBannerState.Sending(sendingMessage)) }
            val nativeResult = repository.sendRawCommand("mesin/pemanasan/$totalSeconds")
            val isLegacyModule = nativeResult is MotorCommandResult.Failure && nativeResult.isUnknownCommand
            val startResult = when {
                !isLegacyModule -> nativeResult
                alreadyRunning -> repository.executeAction(action = MotorAction.STATUS, triggerHaptic = false)
                else -> repository.executeAction(
                    action = if (isCarMode) MotorAction.CAR_ENGINE_START else MotorAction.DIRECT_START
                )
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
                }
                is MotorCommandResult.Success -> {
                    val status = startResult.parsedStatus
                    if (status != null && !status.ignitionOn) {
                        applyParsedStatus(status, startResult.latencyMs, "Pemanasan belum dimulai")
                        emitCommandFeedback(
                            message = "Mesin belum dapat dihidupkan — periksa Mode Aman atau tunggu jeda pendinginan starter.",
                            isError = true
                        )
                        return@launch
                    }
                    engineStartedInCycle = true
                    applyParsedStatus(status, startResult.latencyMs, "Pemanasan $safeMinutes menit dimulai")
                    transientState.update { current ->
                        if (status == null) {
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
                    startWarmUpCountdown(
                        totalSeconds = totalSeconds,
                        motorName = motorName,
                        isCarMode = isCarMode,
                        moduleTimed = !isLegacyModule,
                        announcement = if (alreadyRunning) {
                            "Mesin sudah menyala, timer pemanasan $safeMinutes menit diaktifkan."
                        } else {
                            "Pemanasan mesin dimulai selama $safeMinutes menit."
                        }
                    )
                }
            }
        } finally {
            if (!alreadyRunning) directStartInFlight = false
            warmUpJob = null
        }
    }
}

private fun WifiMotorViewModel.startWarmUpCountdown(
    totalSeconds: Int,
    motorName: String,
    isCarMode: Boolean,
    moduleTimed: Boolean,
    announcement: String
) {
    transientState.update {
        it.copy(
            warmUpTimer = WarmUpTimerState(
                isRunning = true,
                totalSeconds = totalSeconds,
                remainingSeconds = totalSeconds,
                motorName = motorName
            ),
            pendingTtsAnnouncement = announcement
        )
    }
    val started = WarmUpTimerService.start(
        context = repository.appContext,
        durationSeconds = totalSeconds,
        motorName = motorName,
        isCarMode = isCarMode,
        moduleTimed = moduleTimed
    )
    // Tanpa service, modul tetap menghitung sendiri dan sisa waktunya tampil dari status modul. Firmware lama tidak.
    if (!started && !moduleTimed) {
        transientState.update { it.copy(warmUpTimer = WarmUpTimerState(), pendingTtsAnnouncement = null) }
        emitCommandFeedback(
            message = "Timer pemanasan gagal berjalan. Mesin tidak akan mati otomatis, matikan secara manual.",
            isError = true
        )
    }
}

internal fun canExtendWarmUp(remainingSeconds: Int): Boolean = remainingSeconds * 1000L > WarmUpTracker.NEAR_END_MS

/** Waktu di layar baru bertambah setelah modul menerima perubahannya. */
internal fun WifiMotorViewModel.performExtendWarmUpTimer(extraMinutes: Int) {
    if (!transientState.value.warmUpTimer.isRunning) return
    val maxTotalSeconds = if (uiState.value.isCarMode) 900 else 600
    viewModelScope.launch {
        // Ketukan beruntun diproses satu per satu agar setiap tambahan dihitung dari sisa waktu terbaru
        warmUpExtendMutex.withLock {
            val timer = if (WarmUpTimerService.isActive) WarmUpTimerService.state.value else transientState.value.warmUpTimer
            if (!timer.isRunning) return@withLock
            // Modul mungkin sudah lebih dulu mematikan mesin, dan perintah ini akan menyalakannya lagi
            if (!canExtendWarmUp(timer.remainingSeconds)) {
                emitCommandFeedback(message = "Waktu pemanasan hampir habis dan tidak bisa ditambah lagi.", isError = false)
                return@withLock
            }
            val target = (timer.remainingSeconds + extraMinutes.coerceAtLeast(1) * 60).coerceAtMost(maxTotalSeconds)
            if (target <= timer.remainingSeconds) {
                emitCommandFeedback(
                    message = "Durasi pemanasan sudah mencapai batas maksimal ${maxTotalSeconds / 60} menit.",
                    isError = false
                )
                return@withLock
            }
            if (!WarmUpTimerService.isModuleTimed) {
                WarmUpTimerService.setRemaining(target)
                return@withLock
            }
            if (!transientState.value.isModuleConnected && !transientState.value.isWebSocketConnected) {
                notifyModuleNotConnected()
                return@withLock
            }
            when (val result = repository.sendRawCommand("mesin/pemanasan/$target")) {
                is MotorCommandResult.Success -> {
                    val status = result.parsedStatus
                    val confirmedSec = if (status?.warmupOn != null) status.warmupRemSec ?: target else target
                    if (status?.warmupOn == false || confirmedSec <= 0) return@withLock // Status berikutnya yang menentukan
                    if (WarmUpTimerService.isActive) {
                        WarmUpTimerService.setRemaining(confirmedSec)
                    } else {
                        transientState.update { current ->
                            current.copy(
                                warmUpTimer = timer.copy(
                                    totalSeconds = maxOf(timer.totalSeconds, confirmedSec),
                                    remainingSeconds = confirmedSec
                                )
                            )
                        }
                    }
                }
                is MotorCommandResult.Failure -> emitCommandFeedback(
                    message = "Waktu pemanasan belum bertambah. ${result.message}",
                    isError = true
                )
            }
        }
    }
}

/** Hitungan berhenti setelah modul menerima perintah mati. Bila gagal, timer modul masih berjalan dan tetap ditampilkan. */
internal fun WifiMotorViewModel.performStopWarmUpAndKillEngine() {
    executeAction(if (uiState.value.isCarMode) MotorAction.CAR_ENGINE_STOP else MotorAction.IGNITION_OFF)
}

internal fun WifiMotorViewModel.performCancelWarmUpKeepRunning() {
    if (WarmUpTimerService.isActive && !WarmUpTimerService.isModuleTimed) {
        WarmUpTimerService.cancelKeepRunning(repository.appContext)
        transientState.update { it.copy(warmUpTimer = WarmUpTimerState()) }
        return
    }
    executeAction(if (uiState.value.isCarMode) MotorAction.CAR_WARMUP_CANCEL else MotorAction.WARMUP_CANCEL)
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
                parkingCaptureStatus = "Mencari lokasi GPS akurat..."
            )
        }
        try {
            val result = repository.captureAndSaveParkingSpot(
                note = note,
                onAccuracyUpdate = { accuracyMeters ->
                    val rounded = accuracyMeters.toInt().coerceAtLeast(1)
                    transientState.update {
                        it.copy(
                            parkingCaptureStatus = "Menajamkan lokasi GPS (±${rounded}m)..."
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
                        "Sinyal GPS kurang akurat (±${result.bestAccuracyMeters.toInt()}m). Coba di area lebih terbuka."
                    } else {
                        "Sinyal GPS belum akurat. Coba di area lebih terbuka."
                    }
                }
                ParkingCaptureResult.GpsDisabled ->
                    if (silent) null else "GPS ponsel tidak aktif — nyalakan Lokasi terlebih dahulu."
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
                    parkingCaptureStatus = if (silent) null else "Gagal membaca GPS ponsel."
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
