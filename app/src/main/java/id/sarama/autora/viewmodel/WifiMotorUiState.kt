package id.sarama.autora.viewmodel

import androidx.compose.runtime.Immutable
import id.sarama.autora.data.AppSettings
import id.sarama.autora.data.MotorEntity
import id.sarama.autora.network.DiscoveredHost
import id.sarama.autora.network.EspHandshakeConfig
import id.sarama.autora.network.LocalNetworkSnapshot
import id.sarama.autora.network.ProvisioningApInfo
import id.sarama.autora.network.RfLearnOutcome
import id.sarama.autora.network.RfRemoteStateSnapshot
import id.sarama.autora.service.DiscoveryServiceState

@Immutable
sealed class ConnectionBannerState {
    data object Idle : ConnectionBannerState()
    data class Sending(val label: String) : ConnectionBannerState()
    data class Online(val message: String, val latencyMs: Long) : ConnectionBannerState()
    data class Offline(val message: String) : ConnectionBannerState()
}

@Immutable
data class CommandFeedbackToast(
    val message: String,
    val isError: Boolean = false,
    val showScanAction: Boolean = false,
    val nonce: Long = 0L
)

@Immutable
data class ConnectionStatusToast(
    val isConnected: Boolean,
    val motorName: String = "",
    val ipAddress: String = "",
    val nonce: Long = 0L
)

internal fun resolveConnectionToastTransition(
    wasConnected: Boolean,
    isNowConnected: Boolean,
    isInitialEmission: Boolean,
    suppressDisconnect: Boolean,
    motorName: String,
    ipAddress: String,
    nextNonce: () -> Long
): ConnectionStatusToast? {
    if (isInitialEmission) {
        return null
    }
    if (isNowConnected && !wasConnected) {
        // Cukup gunakan indikator status di kokpit — tidak perlu popup toast "Terhubung"
        return null
    }
    if (!isNowConnected && wasConnected && !suppressDisconnect) {
        return ConnectionStatusToast(
            isConnected = false,
            motorName = motorName,
            ipAddress = ipAddress,
            nonce = nextNonce()
        )
    }
    return null
}

@Immutable
data class ScanUiState(
    val isScanning: Boolean = false,
    val scannedCount: Int = 0,
    val totalCount: Int = 1,
    val discoveredHosts: List<DiscoveredHost> = emptyList(),
    val statusNote: String? = null,
    val autoSavedIp: String? = null
)

@Immutable
data class WarmUpTimerState(
    val isRunning: Boolean = false,
    val totalSeconds: Int = 180,
    val remainingSeconds: Int = 0,
    val motorName: String = ""
) {
    val progress: Float
        get() = if (totalSeconds <= 0) 0f else ((totalSeconds - remainingSeconds).toFloat() / totalSeconds).coerceIn(0f, 1f)

    val formattedRemaining: String
        get() {
            val mins = remainingSeconds / 60
            val secs = remainingSeconds % 60
            return "%02d:%02d".format(mins, secs)
        }
}

@Immutable
data class OtaUpdateUiState(
    val isUploading: Boolean = false,
    val progress: Float = 0f,
    val statusMessage: String? = null,
    val isError: Boolean = false,
    val succeeded: Boolean = false
)

@Immutable
data class RfPairingUiState(
    val isLoading: Boolean = false,
    val snapshot: RfRemoteStateSnapshot = RfRemoteStateSnapshot(),
    val statusMessage: String? = null,
    val isError: Boolean = false,
    /** Hasil perekaman terakhir. [outcomeId] naik setiap ada hasil baru, supaya layar bisa lanjut ke tombol berikutnya. */
    val outcome: RfLearnOutcome? = null,
    val outcomeId: Int = 0
)

@Immutable
data class StarterCalibrationUiState(
    val isSaving: Boolean = false,
    val statusMessage: String? = null,
    val isError: Boolean = false,
    val savedSuccess: Boolean = false
)

@Immutable
data class HotspotProvisionUiState(
    val isCheckingSetupAp: Boolean = false,
    val isSubmitting: Boolean = false,
    val isResettingWifi: Boolean = false,
    val detectedApInfo: ProvisioningApInfo? = null,
    val statusMessage: String? = null,
    val isError: Boolean = false,
    val completedProvision: Boolean = false
)

@Immutable
data class WifiMotorUiState(
    val motors: List<MotorEntity> = emptyList(),
    val selectedMotor: MotorEntity? = null,
    val settings: AppSettings = AppSettings(),
    val hasLoadedSettings: Boolean = false,
    val lastCommandLatencyMs: Long? = null,
    val localNetwork: LocalNetworkSnapshot = LocalNetworkSnapshot(
        isWifiConnected = false,
        isHotspotActive = false,
        deviceIp = null,
        ownIps = emptySet(),
        subnetPrefix = null,
        suggestedGatewayIp = null
    ),
    val connectionState: ConnectionBannerState = ConnectionBannerState.Idle,
    val isModuleConnected: Boolean = false,
    val isWebSocketConnected: Boolean = false,
    val moduleRssi: Int? = null,
    val moduleBatteryVolts: Float? = null,
    val moduleCrankMinVolts: Float? = null,
    val moduleTempC: Float? = null,
    val moduleTempHigh: Boolean = false,
    val lastAlarmReason: String? = null,
    val isBleActive: Boolean = false,
    val rssiThresholdDbm: Int = WifiMotorViewModel.DEFAULT_RSSI_THRESHOLD_DBM,
    val lastTriggeredActionId: String? = null,
    val lastTriggeredActionNonce: Long = 0L,
    val ignitionOn: Boolean = false,
    val physicalKeyOn: Boolean = false,
    val vibrationSensitivityLevel: Int = 2,
    val antiBegalKeySec: Int = 0,
    val rfAllowNoPhone: Boolean = false,
    val emergencyPinSet: Boolean = false,
    val lending: id.sarama.autora.network.LendingStatus? = null,
    val phoneAccess: id.sarama.autora.network.PhoneAccessStatus? = null,
    val localPhoneSlot: Int = 0,
    val carExtras: id.sarama.autora.network.CarExtras? = null,
    val motorKeylessStart: Boolean? = null,
    val motorStandTest: id.sarama.autora.network.StandTest? = null,
    val moduleCrankHistory: List<Float> = emptyList(),
    val lockModeAman: Boolean = false,
    val hasExtendedRemote: Boolean = false,
    val remoteFisikOn: Boolean = true,
    val isStarterPressed: Boolean = false,
    val moduleBatOffsetMv: Int = 0,
    val starterCooldownSeconds: Int = 0,
    val moduleResetReason: String? = null,
    val moduleBootCount: Int? = null,
    val moduleChargingWeak: Boolean = false,
    val moduleOvercharge: Boolean = false,
    val moduleParasiticDrainV: Float? = null,
    val moduleLearnedCrankMs: Int? = null,
    val lastVehicleSnapshot: id.sarama.autora.data.ModuleHealth.LastVehicleSnapshot? = null,
    val smartClickCount: Int = 0,
    val isSmartProcessing: Boolean = false,
    val engineStartedInCycle: Boolean = false,
    val alarmVibrationAlert: String? = null,
    val walkAwayAlertMessage: String? = null,
    val lowBatteryAlertMessage: String? = null,
    val isCapturingParking: Boolean = false,
    val parkingCaptureStatus: String? = null,
    val isQuickReconnecting: Boolean = false,
    val isAutoReconnecting: Boolean = false,
    val autoReconnectAttempt: Int = 0,
    val isWebSocketReconnecting: Boolean = false,
    val wsReconnectAttempt: Int = 0,
    val otaState: OtaUpdateUiState = OtaUpdateUiState(),
    val rfPairingState: RfPairingUiState = RfPairingUiState(),
    val starterCalibrationState: StarterCalibrationUiState = StarterCalibrationUiState(),
    val hotspotProvisionState: HotspotProvisionUiState = HotspotProvisionUiState(),
    val openWifiProvisioningPrompt: Boolean = false,
    val warmUpTimer: WarmUpTimerState = WarmUpTimerState(),
    val pendingTtsAnnouncement: String? = null,
    val scanState: ScanUiState = ScanUiState(),
    val isPinUnlocked: Boolean = true,
    val lockFailedAttempts: Int = 0,
    val lockoutUntilElapsedMs: Long = 0L,
    val gloveModeActive: Boolean = false,
    val espHandshakeConfig: EspHandshakeConfig? = null,
    val isSyncingHandshake: Boolean = false,
    val handshakeStatusNote: String? = null,
    val commandFeedback: CommandFeedbackToast? = null,
    val connectionToast: ConnectionStatusToast? = null,
    val backgroundDiscoveryState: DiscoveryServiceState = DiscoveryServiceState(),
    val carAcOn: Boolean = false,
    val carDoorsLocked: Boolean = false,
    val carHazardOn: Boolean = false,
    val carAlarmDoor: Boolean = false,
    val carAlarmBrake: Boolean = false,
    val carAlarmBrakeRinging: Boolean = false,
    val carHandbrakeOn: Boolean = false,
    val carAutoLockRemOn: Boolean = false,
    val carAntiBegalOn: Boolean = true,
    val carRemoteStartAllowed: Boolean = true,
    val carHijackStage: Int = 0,
    val carImmoCutActive: Boolean = false,
    val carIgnTamperActive: Boolean = false,
    val detectedVehicleType: String = "",
    val availableAppUpdate: id.sarama.autora.network.GitHubReleaseInfo? = null,
    val appUpdateDismissed: Boolean = false,
    val latestOnlineRelease: id.sarama.autora.network.GitHubReleaseInfo? = null,
    val firmwareUpdateDismissed: Boolean = false
) {
    val availableFirmwareUpdate: AvailableFirmwareUpdate?
        get() {
            if (!isModuleConnected || isVehicleModeHardwareMismatch) return null
            val variant = resolvedConnectedOtaVariant ?: return null
            val release = latestOnlineRelease ?: return null
            if (release.firmwareFor(variant) == null) return null
            val handshake = espHandshakeConfig ?: return null
            if (!handshake.handshakeDetected) return null
            val rawCurrentFw = handshake.firmwareVersion.trim().takeIf { it.isNotBlank() } ?: return null
            if (id.sarama.autora.network.GitHubReleaseChecker.isPlaceholderFirmwareVersion(rawCurrentFw)) return null
            val rawTargetFw = release.firmwareVersions[variant]?.takeIf { it.isNotBlank() } ?: return null
            val currentFw = id.sarama.autora.network.GitHubReleaseChecker.normalizeVersion(rawCurrentFw)
            val targetFw = id.sarama.autora.network.GitHubReleaseChecker.normalizeVersion(rawTargetFw)
            if (currentFw.isBlank() || targetFw.isBlank()) return null
            return if (id.sarama.autora.network.GitHubReleaseChecker.isNewerVersion(targetFw, currentFw)) {
                AvailableFirmwareUpdate(
                    variant = variant,
                    currentVersion = currentFw,
                    targetVersion = targetFw,
                    release = release
                )
            } else {
                null
            }
        }

    val isAppUpdateDismissed: Boolean
        get() = appUpdateDismissed ||
            (availableAppUpdate != null && settings.dismissedAppUpdateTag.equals(availableAppUpdate.tagName, ignoreCase = true))

    val isFirmwareUpdateDismissed: Boolean
        get() {
            if (firmwareUpdateDismissed) return true
            val fw = availableFirmwareUpdate ?: return false
            return settings.dismissedFirmwareUpdateKey == "${fw.variant.name}:${fw.targetVersion}"
        }

    val effectiveVehicleMode: id.sarama.autora.data.VehicleMode
        get() = id.sarama.autora.data.VehicleMode.resolveEffective(
            preferred = settings.vehicleMode,
            motor = selectedMotor,
            liveVehicleType = detectedVehicleType,
            deviceSerialFallback = settings.deviceSerial
        )

    val isCarMode: Boolean
        get() = effectiveVehicleMode == id.sarama.autora.data.VehicleMode.CAR

    val activeParkingSpot: id.sarama.autora.data.ParkingSpot?
        get() = if (isCarMode) {
            settings.carParkingSpot
        } else {
            settings.motorParkingSpot ?: settings.lastParkingSpot
        }

    val matchingSelectedMotor: id.sarama.autora.data.MotorEntity?
        get() = selectedMotor?.takeIf {
            id.sarama.autora.data.GarageAutoSelector.isCarProfile(it) == isCarMode
        }

    val hasMissingProfileForActiveMode: Boolean
        get() = motors.none {
            id.sarama.autora.data.GarageAutoSelector.isCarProfile(it) == isCarMode
        }

    /** Modul ESP8266 (tidak punya Bluetooth) menurut data perangkat yang terakhir terbaca. */
    val isEsp8266Board: Boolean
        get() {
            val board = espHandshakeConfig?.board.orEmpty()
            return listOf("wemos", "esp8266", "d1 mini").any { board.contains(it, ignoreCase = true) }
        }

    /**
     * Resolves whether the currently connected physical hardware is a Car module (`true`),
     * a Motor module (`false`), or unknown/disconnected (`null`).
     */
    val connectedHardwareIsCar: Boolean?
        get() {
            if (!isModuleConnected && !isWebSocketConnected) return null
            val board = espHandshakeConfig?.board.orEmpty()
            val liveType = detectedVehicleType.trim()
            return when {
                liveType.equals("car", ignoreCase = true) ||
                    board.contains("car", ignoreCase = true) -> true
                liveType.equals("motor", ignoreCase = true) ||
                    isEsp8266Board ||
                    board.contains("motor", ignoreCase = true) -> false
                else -> null
            }
        }

    /**
     * True when the live connected hardware does NOT match the active UI vehicle mode.
     * Enforces strict architectural isolation so Motor commands cannot actuate Car hardware
     * and Car commands cannot actuate Motor hardware.
     */
    val isVehicleModeHardwareMismatch: Boolean
        get() {
            val hwIsCar = connectedHardwareIsCar ?: return false
            return hwIsCar != isCarMode
        }

    /**
     * Hardware-first OTA target resolver.
     * Prioritizes live firmware telemetry (board / detectedVehicleType / BLE / battery ADC)
     * over manual UI VehicleMode overrides so toggling the UI preview cannot download
     * or accept the wrong hardware binary.
     */
    val resolvedConnectedOtaVariant: id.sarama.autora.network.FirmwareHardwareVariant?
        get() {
            if (!isModuleConnected) return null
            val board = espHandshakeConfig?.board.orEmpty()
            val liveType = detectedVehicleType.trim()
            val isExplicitCarHardware = liveType.equals("car", ignoreCase = true) ||
                board.contains("car", ignoreCase = true)
            if (isExplicitCarHardware) {
                return id.sarama.autora.network.FirmwareHardwareVariant.ESP32C3_CAR
            }
            if (isEsp8266Board) {
                return id.sarama.autora.network.FirmwareHardwareVariant.ESP8266_MOTOR
            }
            val isEsp32Hardware = isBleActive ||
                moduleBatteryVolts != null ||
                espHandshakeConfig?.capabilities?.ble == true ||
                board.contains("esp32", ignoreCase = true)
            return when {
                isEsp32Hardware && liveType.equals("motor", ignoreCase = true) ->
                    id.sarama.autora.network.FirmwareHardwareVariant.ESP32C3_MOTOR
                isEsp32Hardware && isCarMode ->
                    id.sarama.autora.network.FirmwareHardwareVariant.ESP32C3_CAR
                isEsp32Hardware ->
                    id.sarama.autora.network.FirmwareHardwareVariant.ESP32C3_MOTOR
                else ->
                    id.sarama.autora.network.FirmwareHardwareVariant.ESP8266_MOTOR
            }
        }

    val firmwareCapabilities: FirmwareCapabilities
        get() {
            val caps = FirmwareCapabilities.forVariant(resolvedConnectedOtaVariant, isCarMode)
            // Motor ESP8266 mendukung Wajib/Tanpa HP sejak firmware 3.1.0; versi lamanya tidak melaporkan akses sementara
            return if (lending?.supportsPasses == true) caps.copy(hasRfNoPhone = true) else caps
        }

    val deviceCapabilities: id.sarama.autora.data.DeviceCapabilities
        get() {
            val deviceKey = selectedMotor?.serialNumber?.takeIf { it.isNotBlank() }
                ?: selectedMotor?.id?.toString()
                ?: settings.deviceSerial.takeIf { it.isNotBlank() }
            if (!isModuleConnected) {
                id.sarama.autora.data.DeviceCapabilityCache.get(deviceKey)?.let { cached ->
                    return cached
                }
            }
            return id.sarama.autora.data.DeviceCapabilities.resolve(
                explicitTarget = espHandshakeConfig?.target,
                board = espHandshakeConfig?.board,
                deviceNameOrSsid = selectedMotor?.name ?: espHandshakeConfig?.deviceName,
                detectedVehicleType = detectedVehicleType,
                hasLiveBle = isBleActive || espHandshakeConfig?.capabilities?.ble == true,
                hasBatteryTelemetry = moduleBatteryVolts != null,
                firmwareVersion = espHandshakeConfig?.firmwareVersion.orEmpty(),
                isCarModeFallback = isCarMode
            )
        }

    val hardwareTarget: id.sarama.autora.data.HardwareTarget
        get() = deviceCapabilities.target
}

/**
 * Compatibility facade backed by canonical [id.sarama.autora.data.DeviceCapabilities]
 * so existing UI call sites stay strictly isolated across ESP8266 Motor, ESP32-C3 Motor, and ESP32-C3 Car.
 */
data class FirmwareCapabilities(
    val variant: id.sarama.autora.network.FirmwareHardwareVariant?,
    val badgeLabel: String,
    val hasBatteryAdc: Boolean,
    val hasTempSensor: Boolean,
    val hasLastAlarmReason: Boolean,
    val hasRfNoPhone: Boolean,
    val hasBle: Boolean,
    val hasHandbrakeSensor: Boolean
) {
    companion object {
        fun forVariant(
            variant: id.sarama.autora.network.FirmwareHardwareVariant?,
            isCarMode: Boolean
        ): FirmwareCapabilities {
            val target = variant?.toHardwareTarget() ?: id.sarama.autora.data.HardwareTarget.UNKNOWN
            val caps = id.sarama.autora.data.DeviceCapabilities.forTarget(
                target = target,
                isCarModeFallback = isCarMode
            )
            return FirmwareCapabilities(
                variant = variant,
                badgeLabel = caps.badgeLabel,
                hasBatteryAdc = caps.hasBatteryAdc,
                hasTempSensor = caps.hasTempSensor,
                hasLastAlarmReason = caps.hasLastAlarmReason,
                hasRfNoPhone = caps.hasRfNoPhone,
                hasBle = caps.hasBle,
                hasHandbrakeSensor = caps.hasHandbrakeSensor
            )
        }
    }
}

internal data class DynamicFeatureOverride(
    val boolState: Boolean? = null,
    val currentValue: Float? = null
)

internal data class TransientState(
    val localNetwork: LocalNetworkSnapshot = LocalNetworkSnapshot(false, false, null, emptySet(), null, null),
    val connectionState: ConnectionBannerState = ConnectionBannerState.Idle,
    val isModuleConnected: Boolean = false,
    val isWebSocketConnected: Boolean = false,
    val moduleRssi: Int? = null,
    val moduleBatteryVolts: Float? = null,
    val moduleCrankMinVolts: Float? = null,
    val moduleTempC: Float? = null,
    val moduleTempHigh: Boolean = false,
    val lastAlarmReason: String? = null,
    val isBleActive: Boolean = false,
    val rssiThresholdDbm: Int = WifiMotorViewModel.DEFAULT_RSSI_THRESHOLD_DBM,
    val lastTriggeredActionId: String? = null,
    val lastTriggeredActionNonce: Long = 0L,
    val ignitionOn: Boolean = false,
    val physicalKeyOn: Boolean = false,
    val vibrationSensitivityLevel: Int? = null,
    val antiBegalKeySec: Int? = null,
    val rfAllowNoPhone: Boolean? = null,
    val emergencyPinSet: Boolean? = null,
    val lending: id.sarama.autora.network.LendingStatus? = null,
    val phoneAccess: id.sarama.autora.network.PhoneAccessStatus? = null,
    val carExtras: id.sarama.autora.network.CarExtras? = null,
    val motorKeylessStart: Boolean? = null,
    val motorStandTest: id.sarama.autora.network.StandTest? = null,
    val moduleCrankHistory: List<Float> = emptyList(),
    val lockModeAman: Boolean = false,
    val hasExtendedRemote: Boolean = false,
    val remoteFisikOn: Boolean = true,
    val isStarterPressed: Boolean = false,
    val moduleBatOffsetMv: Int = 0,
    val starterCooldownSeconds: Int = 0,
    val moduleResetReason: String? = null,
    val moduleBootCount: Int? = null,
    val moduleChargingWeak: Boolean = false,
    val moduleOvercharge: Boolean = false,
    val moduleParasiticDrainV: Float? = null,
    val moduleLearnedCrankMs: Int? = null,
    val lastVehicleSnapshot: id.sarama.autora.data.ModuleHealth.LastVehicleSnapshot? = null,
    val smartClickCount: Int = 0,
    val isSmartProcessing: Boolean = false,
    val engineStartedInCycle: Boolean = false,
    val alarmVibrationAlert: String? = null,
    val walkAwayAlertMessage: String? = null,
    val lowBatteryAlertMessage: String? = null,
    val isCapturingParking: Boolean = false,
    val parkingCaptureStatus: String? = null,
    val isQuickReconnecting: Boolean = false,
    val isAutoReconnecting: Boolean = false,
    val autoReconnectAttempt: Int = 0,
    val isWebSocketReconnecting: Boolean = false,
    val wsReconnectAttempt: Int = 0,
    val otaState: OtaUpdateUiState = OtaUpdateUiState(),
    val rfPairingState: RfPairingUiState = RfPairingUiState(),
    val starterCalibrationState: StarterCalibrationUiState = StarterCalibrationUiState(),
    val hotspotProvisionState: HotspotProvisionUiState = HotspotProvisionUiState(),
    val openWifiProvisioningPrompt: Boolean = false,
    val warmUpTimer: WarmUpTimerState = WarmUpTimerState(),
    val pendingTtsAnnouncement: String? = null,
    val scanState: ScanUiState = ScanUiState(),
    val pinUnlockedSession: Boolean = false,
    val lockFailedAttempts: Int = 0,
    val lockoutUntilElapsedMs: Long = 0L,
    val gloveModeActive: Boolean = false,
    val isSyncingHandshake: Boolean = false,
    val handshakeStatusNote: String? = null,
    val dynamicOverrides: Map<String, DynamicFeatureOverride> = emptyMap(),
    val optimisticAutoStart: Boolean? = null,
    val optimisticSilenceMode: Boolean? = null,
    val optimisticVibrationSensor: Boolean? = null,
    val lastCommandLatencyMs: Long? = null,
    val commandFeedback: CommandFeedbackToast? = null,
    val connectionToast: ConnectionStatusToast? = null,
    val availableAppUpdate: id.sarama.autora.network.GitHubReleaseInfo? = null,
    val appUpdateDismissed: Boolean = false,
    val latestOnlineRelease: id.sarama.autora.network.GitHubReleaseInfo? = null,
    val firmwareUpdateDismissed: Boolean = false
)

@Immutable
data class AvailableFirmwareUpdate(
    val variant: id.sarama.autora.network.FirmwareHardwareVariant,
    val currentVersion: String,
    val targetVersion: String,
    val release: id.sarama.autora.network.GitHubReleaseInfo
)
