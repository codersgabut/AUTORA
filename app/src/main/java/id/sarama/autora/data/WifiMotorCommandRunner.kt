package id.sarama.autora.data

import id.sarama.autora.network.DiscoveredHost
import id.sarama.autora.network.DynamicFeatureItem
import id.sarama.autora.network.EspHandshakeConfig
import id.sarama.autora.network.LocalIpScanner
import id.sarama.autora.network.MotorCommandResult
import id.sarama.autora.network.MotorHttpClient
import id.sarama.autora.network.MotorWebSocketClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.math.roundToInt

data class MotorCommandEvent(
    val action: MotorAction,
    val result: MotorCommandResult.Success
)

data class LiveMotorButtonSnapshot(
    val ignitionOn: Boolean = false,
    val lockModeAman: Boolean = false,
    val remoteFisikOn: Boolean = true,
    val engineStartedInCycle: Boolean = false,
    val acOn: Boolean = false,
    val doorsLocked: Boolean = false,
    val hazardOn: Boolean = false,
    val alarmDoor: Boolean = false,
    val alarmBrake: Boolean = false,
    val handbrakeOn: Boolean = false,
    val autoLockRemOn: Boolean = false,
    val antiBegalOn: Boolean = true,
    val remoteStartAllowed: Boolean = true,
    val hijackStage: Int = 0,
    val immoCutActive: Boolean = false,
    val ignTamperActive: Boolean = false,
    val detectedVehicleType: String = "",
    val batteryVolts: Float = 0f,
    val lastAction: MotorAction? = null,
    val updatedAtMs: Long = 0L
)

enum class MotorAction(
    val label: String,
    val encodedCommand: String
) {
    STATUS("Cek Status", "sistem/status"),
    IGNITION_ON("Kontak Motor ON", "kontak/on"),
    IGNITION_OFF("Kontak Motor OFF", "kontak/off"),
    STARTER_PRESS("Starter (Tekan)", "starter/tekan"),
    STARTER_RELEASE("Starter (Lepas)", "starter/lepas"),
    DIRECT_START("Starter", "mesin/start"),
    ENGINE_START("Starter", "mesin/start"),
    MODE_AMAN("Mode Aman", "keamanan/aman"),
    MODE_NORMAL("Mode Normal", "keamanan/normal"),
    SEAT("Buka Jok", "jok/buka"),
    AUTO_START_ON("Auto-Start ON", "fitur/proximity/on"),
    AUTO_START_OFF("Auto-Start OFF", "fitur/proximity/off"),
    SLEEP("Hemat Daya", "daya/hemat"),
    SILENCE("Mode Senyap", "fitur/senyap/on"),
    SOUND("Mode Bersuara", "fitur/senyap/off"),
    REMOTE_ON("Remote Fisik ON", "fitur/remote_rf/on"),
    REMOTE_OFF("Remote Fisik OFF", "fitur/remote_rf/off"),
    VIBRATION_SENSOR_ON("Sensor Getar ON", "fitur/getar/on"),
    VIBRATION_SENSOR_OFF("Sensor Getar OFF", "fitur/getar/off"),
    VIBRATION_LEVEL_LOW("Getar Rendah", "fitur/getar/level/1"),
    VIBRATION_LEVEL_NORMAL("Getar Normal", "fitur/getar/level/2"),
    VIBRATION_LEVEL_HIGH("Getar Tinggi", "fitur/getar/level/3"),
    ANTI_BEGAL_KEY_OFF("Anti-Begal Kunci OFF", "fitur/anti_begal_kunci/0"),
    ANTI_BEGAL_KEY_10S("Anti-Begal Kunci 10 dtk", "fitur/anti_begal_kunci/10"),
    ANTI_BEGAL_KEY_15S("Anti-Begal Kunci 15 dtk", "fitur/anti_begal_kunci/15"),
    ANTI_BEGAL_KEY_20S("Anti-Begal Kunci 20 dtk", "fitur/anti_begal_kunci/20"),
    RF_ALLOW_NO_PHONE_ON("Remote Fisik Tanpa HP", "fitur/rf_tanpa_hp/on"),
    RF_ALLOW_NO_PHONE_OFF("Remote Fisik Wajib HP", "fitur/rf_tanpa_hp/off"),
    VALET_ON("Mode Bengkel ON", "fitur/bengkel/on"),
    VALET_OFF("Mode Bengkel OFF", "fitur/bengkel/off"),
    WARMUP_START("Pemanasan Mesin", "mesin/pemanasan"),
    WARMUP_CANCEL("Batal Pemanasan", "mesin/pemanasan/batal"),
    JARAK_PLUS("Jarak Auto-Start Jauh", "fitur/proximity/jauh"),
    JARAK_MIN("Jarak Auto-Start Dekat", "fitur/proximity/dekat"),
    FIND_MOTOR("Cari Motor", "pencarian/bunyi"),
    WIFI_ON("Bangunkan WiFi / Hotspot", "wifi/on"),
    WIFI_OFF("Matikan WiFi (Hemat Daya)", "wifi/off"),
    // Aksi Khusus Modul Mobil (BIKORA CAR PRO V4.3 Box X3 — True Immobilizer Opsi 1)
    CAR_LOCK("Kunci Pintu", "pintu/kunci"),
    CAR_UNLOCK("Buka Pintu", "pintu/buka"),
    CAR_ANTI_BEGAL_ON("Anti-Begal ON", "fitur/anti_begal/on"),
    CAR_ANTI_BEGAL_OFF("Anti-Begal OFF", "fitur/anti_begal/off"),
    CAR_REMOTE_START_ON("Izinkan Start Jarak Jauh", "fitur/remote_start/on"),
    CAR_REMOTE_START_OFF("Matikan Start Jarak Jauh", "fitur/remote_start/off"),
    CAR_ENGINE_START("Nyalakan Mesin Mobil", "mesin/start"),
    CAR_ENGINE_STOP("Matikan Mesin Mobil", "mesin/stop"),
    CAR_KONTAK_ON("Kontak Mobil ON", "kontak/on"),
    CAR_KONTAK_OFF("Kontak Mobil OFF", "kontak/off"),
    CAR_AC_ON("AC & Audio ON", "ac/on"),
    CAR_AC_OFF("AC & Audio OFF", "ac/off"),
    CAR_HAZARD_TOGGLE("Lampu Hazard", "lampu/hazard"),
    CAR_MODE_AMAN("Mode Aman Mobil", "keamanan/aman"),
    CAR_MODE_NORMAL("Mode Normal Mobil", "keamanan/normal"),
    CAR_SIRINE_ON("Sirene Mobil ON", "pencarian/sirine/on"),
    CAR_SIRINE_OFF("Sirene Mobil OFF", "pencarian/sirine/off"),
    CAR_AUTOLOCK_ON("Kunci Otomatis ON", "fitur/kunci_otomatis/on"),
    CAR_AUTOLOCK_OFF("Kunci Otomatis OFF", "fitur/kunci_otomatis/off"),
    CAR_ALARM_REM_ON("Alarm Rem ON", "fitur/alarm_rem/on"),
    CAR_ALARM_REM_OFF("Alarm Rem OFF", "fitur/alarm_rem/off"),
    CAR_PROXIMITY_ON("Sensor Dekat Mobil ON", "fitur/proximity/on"),
    CAR_PROXIMITY_OFF("Sensor Dekat Mobil OFF", "fitur/proximity/off"),
    CAR_SILENT_ON("Senyap Mobil ON", "fitur/senyap/on"),
    CAR_SILENT_OFF("Senyap Mobil OFF", "fitur/senyap/off"),
    CAR_VALET_ON("Mode Bengkel Mobil ON", "fitur/bengkel/on"),
    CAR_VALET_OFF("Mode Bengkel Mobil OFF", "fitur/bengkel/off"),
    CAR_WARMUP_CANCEL("Batal Pemanasan Mobil", "mesin/pemanasan/batal");

    val isEngineStartAction: Boolean
        get() = this == DIRECT_START || this == ENGINE_START || this == CAR_ENGINE_START

    val isCarOnlyAction: Boolean
        get() = name.startsWith("CAR_") && this != CAR_HAZARD_TOGGLE

    val isMotorOnlyAction: Boolean
        get() = this == SEAT ||
            this == FIND_MOTOR ||
            this == SLEEP ||
            this == DIRECT_START ||
            this == ENGINE_START ||
            this == IGNITION_ON ||
            this == IGNITION_OFF ||
            this == MODE_AMAN ||
            this == MODE_NORMAL ||
            this == AUTO_START_ON ||
            this == AUTO_START_OFF ||
            this == SILENCE ||
            this == SOUND ||
            this == VIBRATION_SENSOR_ON ||
            this == VIBRATION_SENSOR_OFF ||
            this == ANTI_BEGAL_KEY_OFF ||
            this == ANTI_BEGAL_KEY_10S ||
            this == ANTI_BEGAL_KEY_15S ||
            this == ANTI_BEGAL_KEY_20S ||
            this == VALET_ON ||
            this == VALET_OFF ||
            this == WARMUP_START ||
            this == WARMUP_CANCEL ||
            this == JARAK_PLUS ||
            this == JARAK_MIN ||
            this == WIFI_ON ||
            this == WIFI_OFF
}

internal data class ResolvedModuleTarget(
    val settings: AppSettings,
    val ip: String,
    val port: Int,
    val serial: String,
    val motorName: String
)

internal fun computeUpdatedLiveSnapshot(
    prev: LiveMotorButtonSnapshot,
    action: MotorAction,
    result: MotorCommandResult.Success
): LiveMotorButtonSnapshot {
    val parsed = result.parsedStatus
    val nextIgnition = when {
        parsed != null && parsed.triggerAlertVibration && parsed.vehicleType != "car" -> false
        parsed != null -> parsed.ignitionOn
        action == MotorAction.IGNITION_ON || action == MotorAction.CAR_KONTAK_ON ||
            action.isEngineStartAction -> true
        action == MotorAction.IGNITION_OFF || action == MotorAction.MODE_AMAN ||
            action == MotorAction.CAR_MODE_AMAN || action == MotorAction.SLEEP ||
            action == MotorAction.CAR_KONTAK_OFF || action == MotorAction.CAR_ENGINE_STOP -> false
        else -> prev.ignitionOn
    }
    val nextLock = when {
        parsed != null && parsed.triggerAlertVibration && parsed.vehicleType != "car" -> true
        parsed != null -> parsed.lockModeAman
        action == MotorAction.MODE_AMAN || action == MotorAction.CAR_MODE_AMAN -> true
        action == MotorAction.MODE_NORMAL || action == MotorAction.CAR_MODE_NORMAL ||
            action == MotorAction.IGNITION_ON || action == MotorAction.CAR_KONTAK_ON ||
            action.isEngineStartAction -> false
        else -> prev.lockModeAman
    }
    val nextRemote = when {
        parsed != null && !parsed.triggerAlertVibration && parsed.hasExtendedRemote -> parsed.remoteOn
        action == MotorAction.REMOTE_ON -> true
        action == MotorAction.REMOTE_OFF -> false
        else -> prev.remoteFisikOn
    }
    val nextEngineStarted = when {
        parsed != null && parsed.vehicleType == "car" -> parsed.engineRunning
        !nextIgnition -> false
        parsed != null && parsed.triggerAlertVibration -> false
        action.isEngineStartAction || action == MotorAction.STARTER_PRESS -> true
        else -> prev.engineStartedInCycle
    }
    val nextAcOn = when {
        parsed != null && parsed.vehicleType == "car" -> parsed.acOn
        action == MotorAction.CAR_AC_ON || action == MotorAction.CAR_KONTAK_ON -> true
        action == MotorAction.CAR_AC_OFF || action == MotorAction.CAR_ENGINE_STOP || action == MotorAction.CAR_KONTAK_OFF -> false
        else -> prev.acOn
    }
    val nextDoorsLocked = when {
        parsed != null && parsed.vehicleType == "car" -> parsed.doorsLocked
        action == MotorAction.CAR_LOCK || action == MotorAction.CAR_MODE_AMAN -> true
        action == MotorAction.CAR_UNLOCK || action == MotorAction.CAR_MODE_NORMAL -> false
        else -> prev.doorsLocked
    }
    val nextHazard = when {
        parsed != null && (parsed.vehicleType == "car" || parsed.hasHazardField) -> parsed.hazardOn
        action == MotorAction.CAR_HAZARD_TOGGLE -> !prev.hazardOn
        else -> prev.hazardOn
    }
    val nextAlarmBrake = when {
        parsed != null -> parsed.alarmBrake
        action == MotorAction.CAR_ALARM_REM_ON -> true
        action == MotorAction.CAR_ALARM_REM_OFF || action == MotorAction.CAR_SIRINE_OFF -> false
        else -> prev.alarmBrake
    }
    val nextAutoLockRem = when {
        parsed != null -> parsed.autoLockRemOn
        action == MotorAction.CAR_AUTOLOCK_ON -> true
        action == MotorAction.CAR_AUTOLOCK_OFF -> false
        else -> prev.autoLockRemOn
    }
    return LiveMotorButtonSnapshot(
        ignitionOn = nextIgnition,
        lockModeAman = nextLock,
        remoteFisikOn = nextRemote,
        engineStartedInCycle = nextEngineStarted,
        acOn = nextAcOn,
        doorsLocked = nextDoorsLocked,
        hazardOn = nextHazard,
        alarmDoor = parsed?.alarmDoor ?: prev.alarmDoor,
        alarmBrake = nextAlarmBrake,
        handbrakeOn = parsed?.handbrakeOn ?: prev.handbrakeOn,
        autoLockRemOn = nextAutoLockRem,
        antiBegalOn = parsed?.antiBegalOn ?: prev.antiBegalOn,
        remoteStartAllowed = parsed?.remoteStartAllowed ?: prev.remoteStartAllowed,
        hijackStage = parsed?.hijackStage ?: prev.hijackStage,
        immoCutActive = parsed?.immoCutActive ?: prev.immoCutActive,
        ignTamperActive = parsed?.ignTamperActive ?: prev.ignTamperActive,
        detectedVehicleType = parsed?.vehicleType?.takeIf { it.isNotBlank() } ?: prev.detectedVehicleType,
        batteryVolts = parsed?.batteryVolts?.takeIf { it > 0f } ?: prev.batteryVolts,
        lastAction = if (action == MotorAction.STATUS) prev.lastAction else action,
        updatedAtMs = System.currentTimeMillis()
    )
}

/**
 * Firmware lama membalas "OK" walau starter ditolak (rem tangan turun, pintu terbuka, Mode Aman, pendinginan dinamo).
 * Starter yang diterima selalu menyalakan kontak, jadi kontak OFF pada balasan berarti perintah ditolak.
 */
internal fun rejectStartIfIgnitionStayedOff(result: MotorCommandResult): MotorCommandResult {
    val status = (result as? MotorCommandResult.Success)?.parsedStatus ?: return result
    if (status.ignitionOn) return result
    return MotorCommandResult.Failure(
        message = if (status.vehicleType == "car") {
            "Starter ditolak. Pastikan Mode Normal, rem tangan aktif, dan semua pintu tertutup."
        } else {
            "Starter ditolak. Pastikan Mode Normal lalu tunggu jeda pendinginan starter."
        },
        statusCode = 409,
        latencyMs = result.latencyMs,
        url = result.url
    )
}

internal class WifiMotorCommandRunner(
    private val httpClient: MotorHttpClient,
    private val ipScanner: LocalIpScanner,
    private val webSocketClient: MotorWebSocketClient,
    private val bleClient: id.sarama.autora.network.MotorBleClient? = null,
    private val settingsStore: SettingsDataStore,
    private val bookkeepingScope: CoroutineScope,
    private val liveSnapshot: MutableStateFlow<LiveMotorButtonSnapshot>,
    private val commandEvents: MutableSharedFlow<MotorCommandEvent>,
    private val resolveTarget: suspend (String?, Int?) -> ResolvedModuleTarget,
    private val triggerInstantActionFeedback: (MotorAction) -> Unit,
    private val triggerSoftHaptic: () -> Unit,
    private val discoverUdpModule: suspend (Long) -> DiscoveredHost? = { null },
    private val discoverMdnsModule: suspend (Long) -> DiscoveredHost?,
    private val updateActiveIpAndPort: suspend (String, Int) -> Unit,
    private val triggerVibrationAlertNotification: (AppSettings, String, String) -> Unit,
    private val persistDetectedHandshake: suspend (EspHandshakeConfig) -> Unit
) {
    private val moduleCommandMutex = Mutex()
    private val starterCommandMutex = Mutex()

    private val directStartInFlight = java.util.concurrent.atomic.AtomicBoolean(false)

    fun isCommandPipelineBusy(): Boolean = moduleCommandMutex.isLocked

    private suspend fun sendWithWsFallback(
        target: ResolvedModuleTarget,
        encodedCommand: String,
        allowWebSocket: Boolean = true,
        timeoutMs: Int = MotorHttpClient.DEFAULT_TIMEOUT_MS,
        isRepeatSafe: Boolean = true
    ): Pair<MotorCommandResult, Boolean> {
        val wsPort = MotorWebSocketClient.DEFAULT_WS_PORT
        val activeBleClient = if (allowWebSocket) {
            bleClient?.takeIf { it.isConnected && it.isAuthenticated }
        } else {
            null
        }
        var sentWithoutReply = false
        val wsResult = if (allowWebSocket && webSocketClient.isConnectedTo(target.ip, wsPort)) {
            val wsTimeoutMs = if (activeBleClient != null) {
                minOf(timeoutMs.toLong(), 900L).coerceAtLeast(450L)
            } else {
                MotorWebSocketClient.DEFAULT_CMD_TIMEOUT_MS
            }
            val startedNs = System.nanoTime()
            webSocketClient.sendCommandAndAwaitStatus(
                ip = target.ip,
                wsPort = wsPort,
                serialNumber = target.serial,
                encodedCommand = encodedCommand,
                timeoutMs = wsTimeoutMs
            ).also { res ->
                // null setelah menunggu penuh = perintah sudah terkirim tetapi balasannya hilang
                sentWithoutReply = res == null && (System.nanoTime() - startedNs) / 1_000_000L >= wsTimeoutMs - 50L
            }
        } else {
            null
        }
        if (wsResult != null) {
            return wsResult to true
        }
        if (sentWithoutReply && !isRepeatSafe) return lostReplyFailure() to true

        val bleTimeoutMs = timeoutMs.toLong().coerceIn(1500L, 4000L)
        val bleStartedNs = System.nanoTime()
        val bleResult = activeBleClient?.sendCommandAndAwaitStatus(
            encodedCommand = encodedCommand,
            timeoutMs = bleTimeoutMs
        )
        if (bleResult != null) {
            return bleResult to true
        }
        if (activeBleClient != null && !isRepeatSafe &&
            (System.nanoTime() - bleStartedNs) / 1_000_000L >= bleTimeoutMs - 50L
        ) {
            return lostReplyFailure() to true
        }
        val httpRes = httpClient.sendModuleCommand(
            ip = target.ip,
            port = target.port,
            serialNumber = target.serial,
            encodedCommand = encodedCommand,
            timeoutMs = timeoutMs
        )
        return httpRes to false
    }

    /** Perintah yang efeknya bertumpuk (mis. geser jarak) tidak boleh dikirim ulang lewat jalur lain. */
    private fun lostReplyFailure() = MotorCommandResult.Failure(
        message = "Perintah terkirim, tetapi perangkat belum membalas. Cek status sebelum mengulang.",
        statusCode = 409
    )

    /** Toggle hazard dikirim sebagai ON/OFF eksplisit supaya aman bila terkirim dua kali. */
    private fun wireCommandFor(action: MotorAction): String =
        if (action == MotorAction.CAR_HAZARD_TOGGLE) {
            if (liveSnapshot.value.hazardOn) "lampu/sein/off" else "lampu/sein/on"
        } else {
            action.encodedCommand
        }

    suspend fun executeAction(
        action: MotorAction,
        triggerHaptic: Boolean = true,
        overrideIp: String? = null,
        overridePort: Int? = null,
        overrideTimeoutMs: Int? = null,
        allowMdnsFallback: Boolean = true,
        overrideSerial: String? = null,
        isBackgroundPoll: Boolean = false
    ): MotorCommandResult {
        if (isBackgroundPoll && moduleCommandMutex.isLocked) {
            return MotorCommandResult.Failure("Lewati sinkron latar saat perintah aktif")
        }
        if (action == MotorAction.IGNITION_OFF ||
            action == MotorAction.MODE_AMAN ||
            action == MotorAction.SLEEP ||
            action == MotorAction.CAR_ENGINE_STOP ||
            action == MotorAction.CAR_KONTAK_OFF ||
            action == MotorAction.CAR_MODE_AMAN
        ) {
            liveSnapshot.value = liveSnapshot.value.copy(engineStartedInCycle = false)
        }
        if (action.isEngineStartAction) {
            return executeSafeDirectStart(
                action = action,
                triggerHaptic = triggerHaptic,
                overrideIp = overrideIp,
                overridePort = overridePort,
                overrideTimeoutMs = overrideTimeoutMs,
                allowMdnsFallback = allowMdnsFallback,
                overrideSerial = overrideSerial
            )
        }
        return executeSingleAction(
            action = action,
            triggerHaptic = triggerHaptic,
            overrideIp = overrideIp,
            overridePort = overridePort,
            overrideTimeoutMs = overrideTimeoutMs,
            allowMdnsFallback = allowMdnsFallback,
            overrideSerial = overrideSerial,
            isBackgroundPoll = isBackgroundPoll
        )
    }

    private suspend fun executeSafeDirectStart(
        action: MotorAction,
        triggerHaptic: Boolean,
        overrideIp: String?,
        overridePort: Int?,
        overrideTimeoutMs: Int?,
        allowMdnsFallback: Boolean,
        overrideSerial: String?
    ): MotorCommandResult {
        if (!directStartInFlight.compareAndSet(false, true)) {
            return MotorCommandResult.Failure("Proses menghidupkan mesin sedang berjalan.")
        }
        try {
            val result = executeSingleAction(
                action = action,
                triggerHaptic = triggerHaptic,
                overrideIp = overrideIp,
                overridePort = overridePort,
                overrideTimeoutMs = overrideTimeoutMs,
                allowMdnsFallback = allowMdnsFallback,
                overrideSerial = overrideSerial
            )
            return rejectStartIfIgnitionStayedOff(result)
        } finally {
            directStartInFlight.set(false)
        }
    }

    private suspend fun executeSingleAction(
        action: MotorAction,
        triggerHaptic: Boolean = true,
        overrideIp: String? = null,
        overridePort: Int? = null,
        overrideTimeoutMs: Int? = null,
        allowMdnsFallback: Boolean = true,
        overrideSerial: String? = null,
        isBackgroundPoll: Boolean = false
    ): MotorCommandResult {
        if (triggerHaptic) {
            triggerInstantActionFeedback(action)
        }

        val isEmergencySafetyAction = isBackgroundPoll ||
            action == MotorAction.STARTER_PRESS ||
            action == MotorAction.STARTER_RELEASE ||
            action == MotorAction.IGNITION_OFF ||
            action == MotorAction.MODE_AMAN ||
            action == MotorAction.CAR_ENGINE_STOP ||
            action == MotorAction.CAR_KONTAK_OFF ||
            action == MotorAction.CAR_MODE_AMAN

        suspend fun runCommandBody(): MotorCommandResult {
            var effectiveTarget = resolveTarget(overrideIp, overridePort)
            if (overrideSerial != null) {
                effectiveTarget = effectiveTarget.copy(serial = overrideSerial)
            }

            val wireCommand = wireCommandFor(action)
            val (initialResult, usedWs) = sendWithWsFallback(
                target = effectiveTarget,
                encodedCommand = wireCommand,
                isRepeatSafe = action != MotorAction.SEAT &&
                    action != MotorAction.FIND_MOTOR &&
                    action != MotorAction.JARAK_PLUS &&
                    action != MotorAction.JARAK_MIN,
                allowWebSocket = overrideIp == null,
                timeoutMs = overrideTimeoutMs ?: MotorHttpClient.DEFAULT_TIMEOUT_MS
            )
            var result = initialResult

            val isIdempotentRetryable = action != MotorAction.SEAT &&
                action != MotorAction.FIND_MOTOR &&
                action != MotorAction.JARAK_PLUS &&
                action != MotorAction.JARAK_MIN &&
                action != MotorAction.STARTER_PRESS &&
                action != MotorAction.STARTER_RELEASE

            val isProtocolOrAuthRejection = result is MotorCommandResult.Failure &&
                result.statusCode in setOf(400, 401, 404, 409, 429)

            if (result is MotorCommandResult.Failure &&
                !isProtocolOrAuthRejection &&
                !usedWs &&
                isIdempotentRetryable &&
                overrideIp == null
            ) {
                val sameIpAlive = result.latencyMs < 500L || ipScanner.probeSingleHost(
                    ip = effectiveTarget.ip,
                    port = effectiveTarget.port,
                    timeoutMs = 350,
                    isLastConnected = effectiveTarget.ip == effectiveTarget.settings.lastConnectedIp
                ) != null
                if (sameIpAlive) {
                    delay(100L)
                    result = httpClient.sendModuleCommand(
                        ip = effectiveTarget.ip,
                        port = effectiveTarget.port,
                        serialNumber = effectiveTarget.serial,
                        encodedCommand = wireCommand,
                        timeoutMs = overrideTimeoutMs ?: MotorHttpClient.DEFAULT_TIMEOUT_MS
                    )
                }
            }

            var recoveredNewIp = false
            val stillAuthOrProtoFail = result is MotorCommandResult.Failure &&
                result.statusCode in setOf(400, 401, 404, 409, 429)
            if (result is MotorCommandResult.Failure &&
                !stillAuthOrProtoFail &&
                isIdempotentRetryable &&
                overrideIp == null &&
                allowMdnsFallback
            ) {
                val currentIpStillAlive = ipScanner.probeSingleHost(
                    ip = effectiveTarget.ip,
                    port = effectiveTarget.port,
                    timeoutMs = 350,
                    isLastConnected = effectiveTarget.ip == effectiveTarget.settings.lastConnectedIp
                ) != null
                if (!currentIpStillAlive) {
                    val udpHost = discoverUdpModule(450L)
                        ?.takeIf { it.ip.isNotBlank() && it.ip != effectiveTarget.ip }
                    val mdnsHost = if (udpHost == null) {
                        discoverMdnsModule(650L)
                            ?.takeIf { it.ip.isNotBlank() && it.ip != effectiveTarget.ip }
                    } else null
                    val discoveredHost = udpHost ?: mdnsHost
                    if (discoveredHost != null) {
                        val resolvedPort = discoveredHost.port.takeIf { it in 1..65535 } ?: effectiveTarget.port
                        val identityVerified = udpHost != null ||
                            httpClient.fetchProvisioningInfo(discoveredHost.ip, resolvedPort, timeoutMs = 600).isSuccess
                        if (identityVerified) {
                            val recoveredTarget = effectiveTarget.copy(ip = discoveredHost.ip, port = resolvedPort)
                            val retryResult = httpClient.sendModuleCommand(
                                ip = recoveredTarget.ip,
                                port = recoveredTarget.port,
                                serialNumber = recoveredTarget.serial,
                                encodedCommand = wireCommand,
                                timeoutMs = overrideTimeoutMs ?: MotorHttpClient.DEFAULT_TIMEOUT_MS
                            )
                            if (retryResult is MotorCommandResult.Success) {
                                effectiveTarget = recoveredTarget
                                result = retryResult
                                recoveredNewIp = true
                            }
                        }
                    }
                }
            }

            if (result is MotorCommandResult.Success) {
                liveSnapshot.value = computeUpdatedLiveSnapshot(liveSnapshot.value, action, result)
                commandEvents.tryEmit(MotorCommandEvent(action = action, result = result))
                if (recoveredNewIp) {
                    updateActiveIpAndPort(effectiveTarget.ip, effectiveTarget.port)
                }
                if (result.parsedStatus?.triggerAlertVibration == true) {
                    triggerVibrationAlertNotification(
                        effectiveTarget.settings,
                        effectiveTarget.motorName,
                        effectiveTarget.ip
                    )
                }
                bookkeepingScope.launch {
                    if (effectiveTarget.settings.lastConnectedIp != effectiveTarget.ip ||
                        effectiveTarget.settings.lastConnectedPort != effectiveTarget.port
                    ) {
                        settingsStore.updateLastConnectedIp(effectiveTarget.ip, effectiveTarget.port)
                    }
                    if (result.parsedHandshake != null) {
                        webSocketClient.enableAckCorrelationIfSupported(result.parsedHandshake.rawJson)
                        persistDetectedHandshake(result.parsedHandshake)
                    }
                }
            }
            return result
        }

        return when {
            action == MotorAction.STARTER_PRESS || action == MotorAction.STARTER_RELEASE ->
                starterCommandMutex.withLock { runCommandBody() }
            isEmergencySafetyAction -> runCommandBody()
            else -> moduleCommandMutex.withLock { runCommandBody() }
        }
    }

    suspend fun executeDynamicSwitch(
        item: DynamicFeatureItem,
        targetState: Boolean
    ): MotorCommandResult {
        triggerSoftHaptic()
        return moduleCommandMutex.withLock {
            val target = resolveTarget(null, null)
            sendWithWsFallback(
                target = target,
                encodedCommand = item.resolveCommand(targetState)
            ).first
        }
    }

    suspend fun executeDynamicSlider(
        item: DynamicFeatureItem,
        newValue: Float
    ): MotorCommandResult {
        triggerSoftHaptic()
        return moduleCommandMutex.withLock {
            val target = resolveTarget(null, null)
            val formattedValue = if (item.step >= 1f) {
                newValue.roundToInt().toString()
            } else {
                (((newValue * 10f).roundToInt()) / 10f).toString()
            }

            val cmdPath = item.commandPath.trim().removePrefix("/").ifBlank { item.id }
            httpClient.sendModuleCommand(
                ip = target.ip,
                port = target.port,
                serialNumber = target.serial,
                encodedCommand = cmdPath,
                queryParam = item.valueParam.ifBlank { "value" } to formattedValue
            )
        }
    }

    suspend fun sendRawCommand(rawCommand: String): MotorCommandResult {
        return moduleCommandMutex.withLock {
            val target = resolveTarget(null, null)
            sendWithWsFallback(
                target = target,
                encodedCommand = rawCommand.trim().removePrefix("/")
            ).first
        }
    }
}
