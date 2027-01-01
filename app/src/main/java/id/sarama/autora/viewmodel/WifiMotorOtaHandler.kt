package id.sarama.autora.viewmodel

import androidx.lifecycle.viewModelScope
import id.sarama.autora.network.RfLearnOutcome
import id.sarama.autora.network.rfLearnOutcome
import id.sarama.autora.network.OtaUploadResult
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal fun WifiMotorViewModel.performStartOtaFirmwareUpdate(
    firmwareBytes: ByteArray,
    fileName: String
) {
    val current = transientState.value
    val vehicleLower = if (uiState.value.isCarMode) "mobil" else "motor"
    if (current.otaState.isUploading) return
    if (!current.isModuleConnected) {
        transientState.update {
            it.copy(
                otaState = OtaUpdateUiState(
                    statusMessage = "Perangkat $vehicleLower belum terhubung ke Hotspot ponsel. Pastikan sudah terhubung sebelum memperbarui.",
                    isError = true
                )
            )
        }
        return
    }
    if (current.isBleActive && !current.isWebSocketConnected && !current.localNetwork.hasLocalLan) {
        viewModelScope.launch {
            repository.sendRawCommand("wifi/on")
        }
        transientState.update {
            it.copy(
                otaState = OtaUpdateUiState(
                    statusMessage = "Wi-Fi perangkat sedang dibangunkan otomatis. Pastikan Hotspot ponsel aktif, lalu ulangi pembaruan setelah tersambung.",
                    isError = false
                )
            )
        }
        return
    }
    if (current.lockModeAman) {
        transientState.update {
            it.copy(
                otaState = OtaUpdateUiState(
                    statusMessage = "Matikan Mode Aman (pindah ke Mode Normal) terlebih dahulu sebelum memperbarui perangkat.",
                    isError = true
                )
            )
        }
        return
    }
    if (current.ignitionOn || current.isStarterPressed) {
        transientState.update {
            it.copy(
                otaState = OtaUpdateUiState(
                    statusMessage = "Matikan kontak dan mesin $vehicleLower terlebih dahulu sebelum memperbarui perangkat.",
                    isError = true
                )
            )
        }
        return
    }
    val battV = current.moduleBatteryVolts
    if (battV != null && battV > 5.0f && battV < id.sarama.autora.network.ModuleTelemetryParser.BATTERY_LOW_WARN_V) {
        val vLabel = String.format(java.util.Locale.US, "%.1fV", battV)
        transientState.update {
            it.copy(
                otaState = OtaUpdateUiState(
                    statusMessage = "Tegangan aki terlalu rendah ($vLabel < 11.6V). Isi aki terlebih dahulu agar pembaruan aman.",
                    isError = true
                )
            )
        }
        return
    }
    when (val validation = id.sarama.autora.network.OtaFirmwareValidator.validate(firmwareBytes)) {
        is id.sarama.autora.network.OtaFirmwareValidationResult.Invalid -> {
            transientState.update {
                it.copy(
                    otaState = OtaUpdateUiState(
                        statusMessage = validation.reason,
                        isError = true
                    )
                )
            }
            return
        }
        is id.sarama.autora.network.OtaFirmwareValidationResult.Valid -> {
            val connectedVariant = uiState.value.resolvedConnectedOtaVariant
            if (connectedVariant != null && validation.targetVariant != null && validation.targetVariant != connectedVariant) {
                transientState.update {
                    it.copy(
                        otaState = OtaUpdateUiState(
                            statusMessage = "Ditolak demi keamanan: berkas ini untuk ${validation.targetVariant.displayLabel}, sedangkan perangkat terhubung adalah ${connectedVariant.displayLabel}.",
                            isError = true
                        )
                    )
                }
                return
            }
        }
    }

    transientState.update {
        it.copy(
            otaState = OtaUpdateUiState(
                isUploading = true,
                progress = 0f,
                statusMessage = "Mengirim pembaruan ke perangkat... Jangan matikan Hotspot.",
                isError = false,
                succeeded = false
            )
        )
    }

    viewModelScope.launch {
        var otaSucceeded = false
        try {
            repository.suspendWebSocketForNetworkLoss("Persiapan pembaruan perangkat")
            activeCommandCount += 1
            val result = try {
                repository.uploadOtaFirmware(
                    firmwareBytes = firmwareBytes,
                    fileName = fileName,
                    onProgress = { pct ->
                        transientState.update { state ->
                            if (state.otaState.isUploading) {
                                val clamped = pct.coerceIn(0f, 1f)
                                val phaseMsg = if (clamped >= 0.94f) {
                                    "Memasang & memverifikasi di perangkat..."
                                } else {
                                    "Mengirim berkas pembaruan (${(clamped * 100).toInt()}%)..."
                                }
                                state.copy(
                                    otaState = state.otaState.copy(
                                        progress = clamped,
                                        statusMessage = phaseMsg
                                    )
                                )
                            } else state
                        }
                    }
                )
            } finally {
                activeCommandCount = (activeCommandCount - 1).coerceAtLeast(0)
            }
            when (result) {
                is OtaUploadResult.Success -> {
                    otaSucceeded = true
                    hasSyncedHandshakeThisSession = false
                    forceHandshakeRefreshOnConnect = true
                    clearCachedHandshake()
                    repository.clearSelectedMotorHandshakeCache()
                    val otaSessionGen = sessionGeneration
                    transientState.update {
                        it.copy(
                            isModuleConnected = false,
                            isWebSocketConnected = false,
                            isBleActive = false,
                            otaState = OtaUpdateUiState(
                                isUploading = false,
                                progress = 1f,
                                statusMessage = result.message,
                                isError = false,
                                succeeded = true
                            )
                        )
                    }
                    emitCommandFeedback(message = result.message, isError = false)
                    delay(3800L)
                    if (sessionGeneration == otaSessionGen) {
                        if (!repository.resumeWebSocketAutoReconnect(retryImmediately = true)) {
                            ensureWebSocketConnected()
                        }
                        quickReconnect(autoFallbackScan = false)
                        startAutoReconnectLoop(immediate = false)
                    }
                }
                is OtaUploadResult.Failure -> {
                    transientState.update {
                        it.copy(
                            otaState = OtaUpdateUiState(
                                isUploading = false,
                                progress = 0f,
                                statusMessage = result.message,
                                isError = true,
                                succeeded = false
                            )
                        )
                    }
                    if (!repository.resumeWebSocketAutoReconnect(retryImmediately = true)) {
                        ensureWebSocketConnected()
                    }
                    emitCommandFeedback(message = result.message, isError = true)
                }
            }
        } catch (ce: kotlinx.coroutines.CancellationException) {
            transientState.update { state ->
                if (state.otaState.isUploading) {
                    state.copy(otaState = state.otaState.copy(isUploading = false))
                } else state
            }
            if (!otaSucceeded) {
                repository.resumeWebSocketAutoReconnect(retryImmediately = false)
            }
            throw ce
        } catch (e: Throwable) {
            val errMsg = e.message?.takeIf { it.isNotBlank() } ?: "Pembaruan gagal karena gangguan tak terduga."
            transientState.update {
                it.copy(
                    otaState = OtaUpdateUiState(
                        isUploading = false,
                        progress = 0f,
                        statusMessage = errMsg,
                        isError = true,
                        succeeded = false
                    )
                )
            }
            if (!repository.resumeWebSocketAutoReconnect(retryImmediately = true)) {
                ensureWebSocketConnected()
            }
            emitCommandFeedback(message = errMsg, isError = true)
        } finally {
            if (transientState.value.otaState.isUploading) {
                transientState.update { it.copy(otaState = it.otaState.copy(isUploading = false)) }
            }
        }
    }
}

internal fun WifiMotorViewModel.performResetOtaState() {
    if (transientState.value.otaState.isUploading) return
    transientState.update { it.copy(otaState = OtaUpdateUiState()) }
}

internal fun WifiMotorViewModel.performRefreshRfPairingState(silent: Boolean = false) {
    val currentState = transientState.value
    if (!currentState.isModuleConnected && !currentState.isWebSocketConnected) {
        if (!silent) {
            transientState.update {
                it.copy(
                    rfPairingState = it.rfPairingState.copy(
                        isLoading = false,
                        statusMessage = "Kendaraan belum terhubung. Hubungkan terlebih dahulu untuk membaca remote fisik.",
                        isError = true
                    )
                )
            }
        }
        return
    }
    if (!silent) {
        transientState.update {
            it.copy(
                rfPairingState = it.rfPairingState.copy(
                    isLoading = true,
                    isError = false
                )
            )
        }
    }
    val expectedGen = rfStateGeneration
    rfRefreshJob?.cancel()
    rfRefreshJob = viewModelScope.launch {
        val prevSnap = transientState.value.rfPairingState.snapshot
        val res = repository.fetchRfRemoteState()
        if (rfStateGeneration != expectedGen) {
            transientState.update {
                if (it.rfPairingState.isLoading) {
                    it.copy(rfPairingState = it.rfPairingState.copy(isLoading = false))
                } else it
            }
            return@launch
        }
        res.fold(
            onSuccess = { snap ->
                val outcome = rfLearnOutcome(prevSnap, snap)
                val (nextMessage, nextIsError) = when (outcome) {
                    RfLearnOutcome.SAVED -> "Tombol tersimpan." to false
                    RfLearnOutcome.INTERRUPTED ->
                        "Perekaman berhenti karena kendaraan terkunci atau kontak menyala." to true
                    RfLearnOutcome.USED_BY_OTHER_REMOTE ->
                        "Tombol ini sudah terdaftar di remote yang satunya. Tekan tombol dari remote yang sedang didaftarkan." to true
                    RfLearnOutcome.NO_SIGNAL ->
                        "Sinyal remote belum lengkap. Dekatkan remote ke kendaraan, lalu tekan tombol yang sama 2 kali." to true
                    // Pembaruan berkala tidak menghapus pesan; pesan hilang saat layar dibuka lagi atau perekaman dimulai
                    null -> if (silent) {
                        transientState.value.rfPairingState.let { it.statusMessage to it.isError }
                    } else {
                        null to false
                    }
                }
                transientState.update {
                    it.copy(
                        isModuleConnected = true,
                        remoteFisikOn = snap.remoteOn,
                        rfPairingState = it.rfPairingState.copy(
                            isLoading = false,
                            snapshot = snap,
                            statusMessage = nextMessage,
                            isError = nextIsError,
                            outcome = outcome ?: it.rfPairingState.outcome,
                            outcomeId = it.rfPairingState.outcomeId + if (outcome != null) 1 else 0
                        )
                    )
                }
            },
            onFailure = { err ->
                transientState.update {
                    if (!silent) {
                        it.copy(
                            rfPairingState = it.rfPairingState.copy(
                                isLoading = false,
                                statusMessage = err.message ?: "Gagal memuat data remote fisik.",
                                isError = true
                            )
                        )
                    } else if (it.rfPairingState.isLoading) {
                        it.copy(rfPairingState = it.rfPairingState.copy(isLoading = false))
                    } else {
                        it
                    }
                }
            }
        )
    }
}

internal fun WifiMotorViewModel.performStartRfLearnSlot(slot: Int) {
    if (slot !in 1..8) return
    val current = transientState.value
    if (!current.isModuleConnected && !current.isWebSocketConnected) {
        notifyModuleNotConnected()
        return
    }
    if (current.lockModeAman || current.rfPairingState.snapshot.modeAman) {
        transientState.update {
            it.copy(
                rfPairingState = it.rfPairingState.copy(
                    statusMessage = "Pindahkan ke Mode Normal terlebih dahulu sebelum mendaftarkan remote.",
                    isError = true
                )
            )
        }
        return
    }
    if (current.ignitionOn || current.rfPairingState.snapshot.kontakOn) {
        val vehicleLower = if (uiState.value.isCarMode) "mobil" else "motor"
        transientState.update {
            it.copy(
                rfPairingState = it.rfPairingState.copy(
                    statusMessage = "Matikan kontak dan mesin $vehicleLower terlebih dahulu sebelum mendaftarkan remote.",
                    isError = true
                )
            )
        }
        return
    }
    rfRefreshJob?.cancel()
    transientState.update { // Hasil tombol sebelumnya tidak boleh terbaca sebagai hasil tombol ini
        it.copy(rfPairingState = it.rfPairingState.copy(isLoading = false, statusMessage = null, isError = false, outcome = null))
    }
    val opGen = ++rfStateGeneration
    viewModelScope.launch {
        val res = repository.startRfLearnSlot(slot)
        if (rfStateGeneration != opGen) return@launch
        res.fold(
            onSuccess = {
                transientState.update {
                    it.copy(
                        isModuleConnected = true,
                        rfPairingState = it.rfPairingState.copy(
                            isLoading = false,
                            snapshot = it.rfPairingState.snapshot.copy(
                                learningSlot = slot,
                                learnRemainingSec = 15
                            ),
                            statusMessage = null,
                            isError = false,
                            outcome = null
                        )
                    )
                }
                performRefreshRfPairingState(silent = true)
            },
            onFailure = { err ->
                transientState.update {
                    it.copy(
                        rfPairingState = it.rfPairingState.copy(
                            isLoading = false,
                            statusMessage = err.message ?: "Gagal memulai perekaman tombol remote.",
                            isError = true
                        )
                    )
                }
            }
        )
    }
}

internal fun WifiMotorViewModel.performCancelRfLearn() {
    val current = transientState.value
    if (!current.isModuleConnected && !current.isWebSocketConnected) {
        notifyModuleNotConnected()
        return
    }
    rfRefreshJob?.cancel()
    transientState.update {
        if (it.rfPairingState.isLoading) it.copy(rfPairingState = it.rfPairingState.copy(isLoading = false)) else it
    }
    val opGen = ++rfStateGeneration
    viewModelScope.launch {
        repository.cancelRfLearn()
        if (rfStateGeneration != opGen) return@launch
        transientState.update {
            it.copy(
                rfPairingState = it.rfPairingState.copy(
                    isLoading = false,
                    snapshot = it.rfPairingState.snapshot.copy(
                        learningSlot = 0,
                        learnRemainingSec = 0
                    ),
                    statusMessage = "Perekaman dibatalkan.",
                    isError = false
                )
            )
        }
        performRefreshRfPairingState(silent = true)
    }
}

/** [remote] 1 = Utama, 2 = Cadangan, null = semua. */
internal fun WifiMotorViewModel.performClearRfRemoteCodes(remote: Int?) {
    val current = transientState.value
    if (!current.isModuleConnected && !current.isWebSocketConnected) {
        notifyModuleNotConnected()
        return
    }
    if (current.lockModeAman || current.rfPairingState.snapshot.modeAman) {
        transientState.update {
            it.copy(
                rfPairingState = it.rfPairingState.copy(
                    statusMessage = "Pindahkan ke Mode Normal terlebih dahulu sebelum menghapus kode remote.",
                    isError = true
                )
            )
        }
        return
    }
    if (current.ignitionOn || current.rfPairingState.snapshot.kontakOn) {
        transientState.update {
            it.copy(
                rfPairingState = it.rfPairingState.copy(
                    statusMessage = "Matikan kontak dan mesin terlebih dahulu sebelum menghapus kode remote.",
                    isError = true
                )
            )
        }
        return
    }
    rfRefreshJob?.cancel()
    transientState.update {
        if (it.rfPairingState.isLoading) it.copy(rfPairingState = it.rfPairingState.copy(isLoading = false)) else it
    }
    val opGen = ++rfStateGeneration
    viewModelScope.launch {
        val res = repository.clearRfRemoteCodes(remote)
        if (rfStateGeneration != opGen) return@launch
        res.fold(
            onSuccess = {
                transientState.update {
                    it.copy(
                        isModuleConnected = true,
                        rfPairingState = it.rfPairingState.copy(
                            isLoading = false,
                            snapshot = it.rfPairingState.snapshot.withoutCodes(remote).copy(
                                learningSlot = 0,
                                learnRemainingSec = 0
                            ),
                            statusMessage = if (remote == null) "Remote biasa dihapus." else "Remote ${if (remote == 1) "Utama" else "Cadangan"} dihapus.",
                            isError = false
                        )
                    )
                }
                performRefreshRfPairingState(silent = true)
            },
            onFailure = { err ->
                transientState.update {
                    it.copy(
                        rfPairingState = it.rfPairingState.copy(
                            isLoading = false,
                            statusMessage = err.message ?: "Gagal menghapus kode remote.",
                            isError = true
                        )
                    )
                }
            }
        )
    }
}
