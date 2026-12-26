package id.sarama.autora.viewmodel

import androidx.lifecycle.viewModelScope
import id.sarama.autora.data.WifiMotorRepository
import id.sarama.autora.network.ProvisionResult
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal fun WifiMotorViewModel.performDetectSetupApModule() {
    val current = transientState.value.hotspotProvisionState
    if (current.isCheckingSetupAp || current.isSubmitting || current.isResettingWifi) return

    val isCar = uiState.value.isCarMode
    val vehicleLower = if (isCar) "mobil" else "motor"
    val setupSsidHint = if (isCar) "Car_Setup_XXXX" else "Autora_Setup_XXXX / Bikora_Setup_XXXX"

    viewModelScope.launch {
        transientState.update {
            it.copy(
                hotspotProvisionState = it.hotspotProvisionState.copy(
                    isCheckingSetupAp = true,
                    statusMessage = "Mencari perangkat $vehicleLower...",
                    isError = false,
                    completedProvision = false
                )
            )
        }
        val res = repository.fetchSetupApInfo(WifiMotorRepository.DEFAULT_SETUP_AP_IP, 80)
        res.fold(
            onSuccess = { info ->
                val detectedSn = info.deviceSerial.trim()
                val snDisplay = when {
                    detectedSn.length >= 6 -> " • Kode Perangkat: $detectedSn (Otomatis Terisi)"
                    info.serialHint.isNotBlank() -> " • Kode: ${info.serialHint}"
                    else -> ""
                }
                val msg = if (info.setupMode) {
                    "Perangkat ditemukan (${info.apSsid.ifBlank { "Mode Pengaturan Awal" }}$snDisplay)"
                } else {
                    "Perangkat merespons di mode normal$snDisplay"
                }
                if (detectedSn.length >= 6 && uiState.value.settings.deviceSerial.isBlank()) {
                    repository.updateDeviceSerial(detectedSn)
                }
                transientState.update {
                    it.copy(
                        hotspotProvisionState = HotspotProvisionUiState(
                            isCheckingSetupAp = false,
                            setupApDetected = true,
                            detectedApInfo = info,
                            statusMessage = msg,
                            isError = false,
                            completedProvision = false
                        )
                    )
                }
            },
            onFailure = { err ->
                transientState.update {
                    it.copy(
                        hotspotProvisionState = it.hotspotProvisionState.copy(
                            isCheckingSetupAp = false,
                            setupApDetected = false,
                            detectedApInfo = null,
                            statusMessage = err.message
                                ?: "Perangkat belum ditemukan. Pastikan WiFi HP tersambung ke $setupSsidHint.",
                            isError = true,
                            completedProvision = false
                        )
                    )
                }
            }
        )
    }
}

internal fun WifiMotorViewModel.performProvisionModuleHotspot(
    serialNumber: String,
    ssid: String,
    password: String
) {
    val current = transientState.value.hotspotProvisionState
    if (current.isSubmitting || current.isResettingWifi) return

    val isCar = uiState.value.isCarMode
    val vehicleLabel = if (isCar) "Mobil" else "Motor"
    val cleanSerial = serialNumber.trim()
    val cleanSsid = ssid.trim()
    val cleanPass = password.replace("\r", "").replace("\n", "")

    if (cleanSerial.length < 6) {
        transientState.update {
            it.copy(
                hotspotProvisionState = it.hotspotProvisionState.copy(
                    statusMessage = "Kode Perangkat wajib diisi minimal 6 karakter.",
                    isError = true,
                    completedProvision = false
                )
            )
        }
        return
    }
    if (cleanSsid.isEmpty() || cleanSsid.toByteArray(Charsets.UTF_8).size > 32) {
        transientState.update {
            it.copy(
                hotspotProvisionState = it.hotspotProvisionState.copy(
                    statusMessage = "Nama Hotspot HP wajib diisi (maksimal 32 karakter).",
                    isError = true,
                    completedProvision = false
                )
            )
        }
        return
    }
    val passLen = cleanPass.toByteArray(Charsets.UTF_8).size
    if (passLen in 1..7 || passLen > 63) {
        transientState.update {
            it.copy(
                hotspotProvisionState = it.hotspotProvisionState.copy(
                    statusMessage = "Sandi Hotspot minimal 8 karakter (atau kosongkan jika Hotspot tanpa sandi).",
                    isError = true,
                    completedProvision = false
                )
            )
        }
        return
    }

    viewModelScope.launch {
        transientState.update {
            it.copy(
                hotspotProvisionState = it.hotspotProvisionState.copy(
                    isSubmitting = true,
                    statusMessage = "Mengirim pengaturan Hotspot ke perangkat...",
                    isError = false,
                    completedProvision = false
                )
            )
        }
        val targetIp = current.detectedApInfo?.apIp?.takeIf { it.isNotBlank() }
            ?: WifiMotorRepository.DEFAULT_SETUP_AP_IP
        val authSerial = current.detectedApInfo?.deviceSerial?.trim()
            ?.takeIf { it.length >= 6 }
            ?: cleanSerial
        val result = repository.provisionModuleWifi(
            ip = targetIp,
            port = 80,
            serialNumber = cleanSerial,
            ssid = cleanSsid,
            password = cleanPass,
            authSerial = authSerial
        )
        when (result) {
            is ProvisionResult.Success -> {
                repository.updateDeviceSerial(cleanSerial)
                repository.updateFirstRunSetupCompleted(true)
                repository.updateAutoIpMode(true)
                transientState.update {
                    it.copy(
                        hotspotProvisionState = HotspotProvisionUiState(
                            isSubmitting = false,
                            setupApDetected = false,
                            detectedApInfo = null,
                            statusMessage = result.message,
                            isError = false,
                            completedProvision = true
                        )
                    )
                }
                emitCommandFeedback(
                    message = "Hotspot tersimpan. Nyalakan Hotspot HP lalu ketuk Cari $vehicleLabel.",
                    isError = false
                )
            }
            is ProvisionResult.Failure -> {
                transientState.update {
                    it.copy(
                        hotspotProvisionState = it.hotspotProvisionState.copy(
                            isSubmitting = false,
                            statusMessage = result.message,
                            isError = true,
                            completedProvision = false
                        )
                    )
                }
            }
        }
    }
}

internal fun WifiMotorViewModel.performResetModuleWifiToSetupAp() {
    val current = transientState.value.hotspotProvisionState
    if (current.isCheckingSetupAp || current.isSubmitting || current.isResettingWifi) return

    val snapshot = uiState.value
    val isCar = snapshot.isCarMode
    val vehicleLower = if (isCar) "mobil" else "motor"
    val setupSsidHint = if (isCar) "Car_Setup_XXXX" else "Autora_Setup_XXXX / Bikora_Setup_XXXX"

    if (!snapshot.isModuleConnected) {
        transientState.update {
            it.copy(
                hotspotProvisionState = it.hotspotProvisionState.copy(
                    statusMessage = "Hubungkan perangkat $vehicleLower lewat Hotspot HP terlebih dahulu untuk mengatur ulang koneksi dari aplikasi.",
                    isError = true,
                    completedProvision = false
                )
            )
        }
        return
    }
    if (snapshot.isBleActive && !snapshot.isWebSocketConnected) {
        transientState.update {
            it.copy(
                hotspotProvisionState = it.hotspotProvisionState.copy(
                    statusMessage = "Atur ulang koneksi WiFi memerlukan sambungan Hotspot HP (bukan Bluetooth saja).",
                    isError = true,
                    completedProvision = false
                )
            )
        }
        return
    }
    val isModeAman = snapshot.lockModeAman
    if (isModeAman) {
        transientState.update {
            it.copy(
                hotspotProvisionState = it.hotspotProvisionState.copy(
                    statusMessage = "Nonaktifkan Mode Aman terlebih dahulu sebelum mengatur ulang koneksi WiFi $vehicleLower.",
                    isError = true,
                    completedProvision = false
                )
            )
        }
        return
    }
    val isKontakOrEngineOn = snapshot.ignitionOn ||
        snapshot.engineStartedInCycle ||
        snapshot.isStarterPressed ||
        (isCar && snapshot.carAcOn)
    if (isKontakOrEngineOn) {
        transientState.update {
            it.copy(
                hotspotProvisionState = it.hotspotProvisionState.copy(
                    statusMessage = "Matikan kontak dan mesin $vehicleLower terlebih dahulu sebelum mengatur ulang koneksi WiFi.",
                    isError = true,
                    completedProvision = false
                )
            )
        }
        return
    }

    val targetIp = snapshot.selectedMotor?.ipAddress?.takeIf { it.isNotBlank() }
        ?: snapshot.settings.activeIp
    val targetPort = snapshot.selectedMotor?.port ?: snapshot.settings.activePort
    val serial = snapshot.selectedMotor?.serialNumber?.takeIf { it.isNotBlank() }
        ?: snapshot.settings.deviceSerial

    if (targetIp.isBlank() || serial.trim().length < 6) {
        transientState.update {
            it.copy(
                hotspotProvisionState = it.hotspotProvisionState.copy(
                    statusMessage = "Alamat koneksi atau Kode Perangkat belum tersedia.",
                    isError = true,
                    completedProvision = false
                )
            )
        }
        return
    }

    viewModelScope.launch {
        transientState.update {
            it.copy(
                hotspotProvisionState = it.hotspotProvisionState.copy(
                    isResettingWifi = true,
                    statusMessage = "Mengatur ulang koneksi WiFi perangkat $vehicleLower...",
                    isError = false,
                    completedProvision = false
                )
            )
        }
        val result = repository.resetModuleWifiToSetupAp(
            ip = targetIp,
            port = targetPort,
            serialNumber = serial.trim()
        )
        when (result) {
            is ProvisionResult.Success -> {
                val successMsg = "Pengaturan Hotspot dihapus. Perangkat $vehicleLower masuk Mode Pengaturan Awal ($setupSsidHint). Sambungkan WiFi HP ke jaringan tersebut lalu ketuk Cek Perangkat."
                transientState.update {
                    it.copy(
                        hotspotProvisionState = HotspotProvisionUiState(
                            isResettingWifi = false,
                            setupApDetected = false,
                            detectedApInfo = null,
                            statusMessage = successMsg,
                            isError = false,
                            completedProvision = false
                        )
                    )
                }
                emitCommandFeedback(
                    message = "Perangkat $vehicleLower masuk Mode Pengaturan Awal ($setupSsidHint).",
                    isError = false
                )
            }
            is ProvisionResult.Failure -> {
                transientState.update {
                    it.copy(
                        hotspotProvisionState = it.hotspotProvisionState.copy(
                            isResettingWifi = false,
                            statusMessage = result.message,
                            isError = true,
                            completedProvision = false
                        )
                    )
                }
            }
        }
    }
}

internal fun WifiMotorViewModel.performClearHotspotProvisionMessage() {
    transientState.update {
        it.copy(
            hotspotProvisionState = it.hotspotProvisionState.copy(
                statusMessage = null,
                isError = false,
                completedProvision = false
            )
        )
    }
}
