package id.sarama.autora.viewmodel

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import id.sarama.autora.data.AccentTheme
import id.sarama.autora.data.AppLockMethod
import id.sarama.autora.data.AppThemeMode
import id.sarama.autora.data.AutoLockDelay
import id.sarama.autora.data.MotorAction
import id.sarama.autora.data.MotorEntity
import id.sarama.autora.data.NavMenuPosition
import id.sarama.autora.data.WifiMotorRepository
import id.sarama.autora.network.DynamicFeatureItem
import id.sarama.autora.network.EspHandshakeConfig
import id.sarama.autora.network.EspHandshakeParser
import id.sarama.autora.network.MotorCommandResult
import id.sarama.autora.network.NetworkValidator
import id.sarama.autora.service.DiscoveryPhase
import id.sarama.autora.service.MotorDiscoveryService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.pow
import kotlin.math.roundToInt

class WifiMotorViewModel(
    internal val repository: WifiMotorRepository
) : ViewModel() {

    internal val transientState = MutableStateFlow(TransientState())
    internal var scanJob: Job? = null
    internal var warmUpJob: Job? = null
    internal var autoReconnectJob: Job? = null
    internal var parkingCaptureJob: Job? = null
    internal var refreshNetworkJob: Job? = null
    internal var disconnectVerifyJob: Job? = null
    internal var concurrentWifiVerifyJob: Job? = null
    internal var rfRefreshJob: Job? = null
    private var starterRestartHoldJob: Job? = null
    private var starterMaxCrankSafetyJob: Job? = null
    @Volatile internal var rfStateGeneration = 0L
    @Volatile internal var sessionGeneration = 0L
    @Volatile internal var activeCommandCount = 0
    @Volatile internal var lastWsStatusPushAtMs = 0L
    @Volatile internal var ignitionSeq = 0L
    @Volatile internal var lockSeq = 0L
    @Volatile internal var remoteSeq = 0L
    @Volatile internal var autoStartSeq = 0L
    @Volatile internal var silenceSeq = 0L
    @Volatile internal var vibrationSensorSeq = 0L
    @Volatile internal var rssiThresholdSeq = 0L
    @Volatile internal var inFlightIgnitionSeq = 0L
    @Volatile internal var inFlightLockSeq = 0L
    @Volatile internal var inFlightRemoteSeq = 0L
    @Volatile internal var inFlightAutoStartSeq = 0L
    @Volatile internal var inFlightSilenceSeq = 0L
    @Volatile internal var inFlightVibrationSensorSeq = 0L
    @Volatile internal var lastJarakClickAtMs = 0L
    @Volatile internal var lastFindMotorClickAtMs = 0L
    @Volatile internal var lastSeatClickAtMs = 0L
    @Volatile private var lastGloveToggleAtMs = 0L
    @Volatile internal var lastHandledAutoEventSeq = -1L
    @Volatile internal var lastAppliedStateSeq = -1L
    @Volatile internal var actionPulseNonce = 0L
    @Volatile private var feedbackNonce = 0L
    @Volatile private var connectionToastNonce = 0L
    @Volatile private var suppressNextDisconnectToast = false
    @Volatile internal var dynamicSeq = 0L
    internal val activeDynamicSeqs = java.util.concurrent.ConcurrentHashMap<String, Long>()
    internal val committedDynamicValues = java.util.concurrent.ConcurrentHashMap<String, Float>()
    internal var consecutivePollFailures = 0
    internal var hadActiveConnection = false
    private data class HandshakeCacheEntry(
        val rawJson: String,
        val parsed: EspHandshakeConfig?
    )

    private val handshakeCacheLock = Any()
    @Volatile private var handshakeCache: HandshakeCacheEntry? = null
    internal var lastObservedHotspotPrefix: String? = null
    internal var lastObservedArpClients: List<String> = emptyList()
    internal var lastForegroundAutoScanAtMs: Long = 0L
    private var lastHandledDiscoveryTimestamp: Long = 0L
    private var lastHandledDiscoveryIp: String? = null
    @Volatile internal var engineStartedInCycle = false
    @Volatile internal var directStartInFlight = false
    @Volatile internal var warmUpAutoShutdownInFlight = false
    @Volatile internal var warmUpEndElapsedMs: Long = 0L
    @Volatile private var lastBackgroundedAtElapsedMs = 0L
    @Volatile private var hasShownKeystoreRecoveryNotice = false
    @Volatile internal var hasSyncedHandshakeThisSession = false
    @Volatile internal var forceHandshakeRefreshOnConnect = false

    @Volatile private var suppressNextBackgroundLock = false

    fun suppressNextBackgroundLock() {
        suppressNextBackgroundLock = true
    }

    internal fun resolveCachedHandshake(rawHandshake: String): EspHandshakeConfig? {
        handshakeCache?.takeIf { it.rawJson == rawHandshake }?.let { return it.parsed }
        val parsed = when {
            rawHandshake == "NONE" -> null
            rawHandshake.isNotBlank() -> EspHandshakeParser.detectAndParseJson(rawHandshake)
                ?: EspHandshakeParser.defaultEsp8266RemotConfig
            else -> EspHandshakeParser.defaultEsp8266RemotConfig
        }
        synchronized(handshakeCacheLock) {
            handshakeCache = HandshakeCacheEntry(rawHandshake, parsed)
        }
        return parsed
    }

    internal fun updateCachedHandshake(rawJson: String, parsed: EspHandshakeConfig?) {
        synchronized(handshakeCacheLock) {
            handshakeCache = HandshakeCacheEntry(rawJson, parsed)
        }
    }

    internal fun clearCachedHandshake() {
        synchronized(handshakeCacheLock) {
            handshakeCache = null
        }
    }

    val uiState: StateFlow<WifiMotorUiState> = combine(
        repository.motorsFlow,
        repository.selectedMotorFlow,
        repository.settingsFlow,
        combine(transientState, repository.liveSnapshot) { local, snap -> local to snap },
        MotorDiscoveryService.state
    ) { motors, selectedMotor, settings, localAndSnap, discoveryState ->
        val (local, liveSnap) = localAndSnap
        val activeMotor = selectedMotor ?: motors.firstOrNull()
        val effectiveSerial = activeMotor?.serialNumber?.takeIf { it.isNotBlank() } ?: settings.deviceSerial
        val effectiveFirstRunCompleted =
            settings.firstRunSetupCompleted || effectiveSerial.length >= 6 || settings.hasAnyAppLockCredential
        val effectiveSettings = settings.copy(
            deviceSerial = effectiveSerial,
            firstRunSetupCompleted = effectiveFirstRunCompleted,
            autoStartEnabled = local.optimisticAutoStart ?: settings.autoStartEnabled,
            silenceMode = local.optimisticSilenceMode ?: settings.silenceMode,
            vibrationSensorEnabled = local.optimisticVibrationSensor ?: settings.vibrationSensorEnabled
        )
        val pinRequired = effectiveSettings.requireAppPin &&
            effectiveSettings.hasAnyAppLockCredential &&
            !local.pinUnlockedSession

        val rawHandshake = activeMotor?.lastHandshakeJson.orEmpty()
        val mergedHandshake = resolveCachedHandshake(rawHandshake)?.let { config ->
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

        val uiState = WifiMotorUiState(
            motors = motors,
            selectedMotor = activeMotor,
            settings = effectiveSettings,
            hasLoadedSettings = true,
            lastCommandLatencyMs = local.lastCommandLatencyMs,
            localNetwork = local.localNetwork,
            connectionState = local.connectionState,
            isModuleConnected = local.isModuleConnected,
            isWebSocketConnected = local.isWebSocketConnected,
            moduleRssi = local.moduleRssi,
            rssiThresholdDbm = local.rssiThresholdDbm,
            lastTriggeredActionId = local.lastTriggeredActionId,
            lastTriggeredActionNonce = local.lastTriggeredActionNonce,
            ignitionOn = local.ignitionOn,
            physicalKeyOn = local.isModuleConnected && local.physicalKeyOn,
            vibrationSensitivityLevel = local.vibrationSensitivityLevel ?: settings.vibrationSensitivityLevel,
            antiBegalKeySec = local.antiBegalKeySec ?: settings.antiBegalKeySec,
            rfAllowNoPhone = local.rfAllowNoPhone ?: settings.rfAllowNoPhone,
            emergencyPinSet = local.emergencyPinSet ?: settings.emergencyPinSet,
            lending = local.lending,
            lockModeAman = local.lockModeAman,
            hasExtendedRemote = local.hasExtendedRemote,
            remoteFisikOn = local.remoteFisikOn,
            isStarterPressed = local.isStarterPressed,
            moduleBatOffsetMv = local.moduleBatOffsetMv,
            starterCooldownSeconds = local.starterCooldownSeconds,
            moduleResetReason = local.moduleResetReason,
            moduleBootCount = local.moduleBootCount,
            smartClickCount = local.smartClickCount,
            isSmartProcessing = local.isSmartProcessing,
            engineStartedInCycle = local.engineStartedInCycle,
            alarmVibrationAlert = local.alarmVibrationAlert,
            walkAwayAlertMessage = local.walkAwayAlertMessage,
            lowBatteryAlertMessage = local.lowBatteryAlertMessage,
            isCapturingParking = local.isCapturingParking,
            parkingCaptureStatus = local.parkingCaptureStatus,
            isQuickReconnecting = local.isQuickReconnecting,
            isAutoReconnecting = local.isAutoReconnecting,
            autoReconnectAttempt = local.autoReconnectAttempt,
            isWebSocketReconnecting = local.isWebSocketReconnecting,
            wsReconnectAttempt = local.wsReconnectAttempt,
            otaState = local.otaState,
            rfPairingState = local.rfPairingState,
            starterCalibrationState = local.starterCalibrationState,
            hotspotProvisionState = local.hotspotProvisionState,
            openWifiProvisioningPrompt = local.openWifiProvisioningPrompt,
            warmUpTimer = local.warmUpTimer,
            pendingTtsAnnouncement = local.pendingTtsAnnouncement,
            scanState = local.scanState,
            isPinUnlocked = !pinRequired,
            lockFailedAttempts = local.lockFailedAttempts,
            lockoutUntilElapsedMs = local.lockoutUntilElapsedMs,
            gloveModeActive = local.gloveModeActive,
            espHandshakeConfig = mergedHandshake,
            moduleBatteryVolts = if (local.isModuleConnected) {
                local.moduleBatteryVolts ?: liveSnap.batteryVolts.takeIf { it > 0f }
            } else null,
            moduleCrankMinVolts = if (local.isModuleConnected) local.moduleCrankMinVolts else null,
            moduleTempC = if (local.isModuleConnected) local.moduleTempC else null,
            moduleTempHigh = local.isModuleConnected && local.moduleTempHigh,
            lastAlarmReason = if (local.isModuleConnected) local.lastAlarmReason else null,
            isBleActive = local.isModuleConnected && local.isBleActive,
            isSyncingHandshake = local.isSyncingHandshake,
            handshakeStatusNote = local.handshakeStatusNote,
            commandFeedback = local.commandFeedback,
            connectionToast = local.connectionToast,
            backgroundDiscoveryState = discoveryState,
            carAcOn = liveSnap.acOn,
            carDoorsLocked = liveSnap.doorsLocked,
            carHazardOn = liveSnap.hazardOn,
            carAlarmDoor = liveSnap.alarmDoor,
            carAlarmBrake = liveSnap.alarmBrake,
            carHandbrakeOn = liveSnap.handbrakeOn,
            carAutoLockRemOn = liveSnap.autoLockRemOn,
            carAntiBegalOn = liveSnap.antiBegalOn,
            carRemoteStartAllowed = liveSnap.remoteStartAllowed,
            carHijackStage = liveSnap.hijackStage,
            carImmoCutActive = liveSnap.immoCutActive,
            carIgnTamperActive = liveSnap.ignTamperActive,
            detectedVehicleType = liveSnap.detectedVehicleType,
            availableAppUpdate = local.availableAppUpdate,
            appUpdateBannerDismissed = local.appUpdateBannerDismissed,
            latestOnlineRelease = local.latestOnlineRelease,
            firmwareUpdateBannerDismissed = local.firmwareUpdateBannerDismissed
        )
        if (local.isModuleConnected) {
            val deviceKey = activeMotor?.serialNumber?.takeIf { it.isNotBlank() }
                ?: activeMotor?.id?.toString()
                ?: effectiveSettings.deviceSerial.takeIf { it.isNotBlank() }
            val caps = uiState.deviceCapabilities
            if (caps.target != id.sarama.autora.data.HardwareTarget.UNKNOWN) {
                id.sarama.autora.data.DeviceCapabilityCache.put(deviceKey, caps)
            }
        }
        uiState
    }.distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = WifiMotorUiState()
        )

    init {
        viewModelScope.launch {
            repository.ensureDefaultMotorsSeeded()
            val savedSettings = repository.getSettingsOnce()
            val initiallyUnlocked = !(savedSettings.requireAppPin && savedSettings.hasAnyAppLockCredential)
            repository.updateAppLockSessionState(unlocked = initiallyUnlocked)
            val nowElapsedMs = SystemClock.elapsedRealtime()
            val nowWallMs = System.currentTimeMillis()
            val elapsedRemainingMs = if (savedSettings.lockoutUntilElapsedMs > nowElapsedMs &&
                (savedSettings.lockoutUntilElapsedMs - nowElapsedMs) <= LOCKOUT_DURATION_MS
            ) {
                savedSettings.lockoutUntilElapsedMs - nowElapsedMs
            } else {
                0L
            }
            val wallRemainingMs = if (savedSettings.lockoutUntilWallMs > nowWallMs) {
                (savedSettings.lockoutUntilWallMs - nowWallMs).coerceIn(0L, LOCKOUT_DURATION_MS)
            } else {
                0L
            }
            val remainingMs = maxOf(elapsedRemainingMs, wallRemainingMs)
            if (remainingMs > 0L) {
                transientState.update {
                    it.copy(
                        lockFailedAttempts = 0,
                        lockoutUntilElapsedMs = nowElapsedMs + remainingMs
                    )
                }
            } else if (savedSettings.lockFailedAttempts > 0) {
                val clampedAttempts = savedSettings.lockFailedAttempts.coerceIn(0, MAX_LOCK_ATTEMPTS - 1)
                transientState.update { it.copy(lockFailedAttempts = clampedAttempts) }
                if (savedSettings.lockoutUntilWallMs > 0L || savedSettings.lockoutUntilElapsedMs > 0L) {
                    repository.updateAppLockoutState(clampedAttempts, 0L, 0L)
                }
            } else if (savedSettings.lockoutUntilWallMs > 0L || savedSettings.lockoutUntilElapsedMs > 0L) {
                repository.updateAppLockoutState(0, 0L, 0L)
            }
            refreshLocalNetworkNow()
        }
        viewModelScope.launch {
            delay(2500L)
            refreshAppUpdateSilently()
        }
        viewModelScope.launch {
            repository.settingsFlow
                .map { it.keystoreRecoveryNeeded }
                .distinctUntilChanged()
                .collect { recoveryNeeded ->
                    if (recoveryNeeded && !hasShownKeystoreRecoveryNotice) {
                        hasShownKeystoreRecoveryNotice = true
                        emitCommandFeedback(
                            message = "Keamanan sistem perangkat berubah — silakan masukkan ulang Kode Perangkat Anda.",
                            isError = true
                        )
                    }
                }
        }
        viewModelScope.launch {
            startBatterySafeguardLoop()
        }
        viewModelScope.launch {
            repository.wsEvents.collect { event ->
                handleWsEvent(event)
            }
        }
        viewModelScope.launch {
            repository.settingsFlow
                .map { it.autoReconnectEnabled }
                .distinctUntilChanged()
                .collect { enabled ->
                    repository.setWebSocketAutoReconnect(enabled)
                }
        }
        viewModelScope.launch {
            repository.commandEvents.collect { event ->
                syncExternalCommandEvent(event.action, event.result)
            }
        }
        viewModelScope.launch {
            id.sarama.autora.service.WarmUpTimerService.state.collect { serviceTimer ->
                transientState.update { current ->
                    if (current.warmUpTimer != serviceTimer) {
                        current.copy(warmUpTimer = serviceTimer)
                    } else {
                        current
                    }
                }
            }
        }
        viewModelScope.launch {
            id.sarama.autora.service.WarmUpTimerService.completionEvents.collect { event ->
                warmUpEndElapsedMs = 0L
                if (event.shutdownSucceeded) {
                    engineStartedInCycle = false
                    applyParsedStatus(event.parsedStatus, event.latencyMs, "Pemanasan selesai — mesin dimatikan")
                    if (event.parsedStatus == null) {
                        transientState.update { it.copy(ignitionOn = false, engineStartedInCycle = false) }
                    }
                } else if (!event.errorMessage.isNullOrBlank()) {
                    transientState.update {
                        it.copy(
                            isModuleConnected = false,
                            isWebSocketConnected = false,
                            connectionState = ConnectionBannerState.Offline(event.errorMessage)
                        )
                    }
                }
                transientState.update {
                    it.copy(
                        warmUpTimer = WarmUpTimerState(),
                        pendingTtsAnnouncement = if (event.takenOverByDriver) {
                            null
                        } else if (event.shutdownSucceeded) {
                            "Pemanasan mesin selesai, kendaraan sudah dimatikan otomatis."
                        } else {
                            "Pemanasan selesai, namun gagal mematikan mesin. Mohon periksa kendaraan Anda."
                        }
                    )
                }
            }
        }
        viewModelScope.launch {
            var isInitialEmission = true
            var wasConnectedBefore = false
            transientState
                .map { it.isModuleConnected }
                .distinctUntilChanged()
                .collect { connected ->
                    val shouldSuppressDisconnect = suppressNextDisconnectToast
                    if (!connected && shouldSuppressDisconnect) {
                        suppressNextDisconnectToast = false
                    } else if (connected) {
                        suppressNextDisconnectToast = false
                    }
                    val motor = repository.getSelectedMotorOnce()
                    val settings = repository.getSettingsOnce()
                    val activeIp = if (settings.autoIpMode) {
                        settings.activeIp
                    } else {
                        motor?.ipAddress?.takeIf { it.isNotBlank() } ?: settings.activeIp
                    }
                    val toast = resolveConnectionToastTransition(
                        wasConnected = wasConnectedBefore,
                        isNowConnected = connected,
                        isInitialEmission = isInitialEmission,
                        suppressDisconnect = shouldSuppressDisconnect,
                        motorName = motor?.name.orEmpty(),
                        ipAddress = activeIp,
                        nextNonce = { ++connectionToastNonce }
                    )
                    if (connected && !wasConnectedBefore) {
                        repository.triggerLightHaptic()
                    }
                    if (toast != null) {
                        transientState.update { it.copy(connectionToast = toast) }
                    }
                    wasConnectedBefore = connected
                    isInitialEmission = false
                }
        }
        viewModelScope.launch {
            MotorDiscoveryService.state.collect { discovery ->
                val discoveredIp = discovery.lastDiscoveredIp
                if (discovery.phase == DiscoveryPhase.CONNECTED &&
                    !discoveredIp.isNullOrBlank() &&
                    discovery.lastVerifiedAtMs > lastHandledDiscoveryTimestamp
                ) {
                    lastHandledDiscoveryTimestamp = discovery.lastVerifiedAtMs
                    val current = transientState.value
                    val alreadyConnectedSameIp = current.isModuleConnected &&
                        current.isWebSocketConnected &&
                        lastHandledDiscoveryIp == discoveredIp
                    lastHandledDiscoveryIp = discoveredIp
                    if (alreadyConnectedSameIp) {
                        // Sudah stabil di IP yang sama via WebSocket — jangan memicu refresh UI.
                        return@collect
                    }
                    val wasOfflineOrChanged = !current.isModuleConnected ||
                        current.connectionState !is ConnectionBannerState.Online
                    hadActiveConnection = true
                    consecutivePollFailures = 0
                    disconnectVerifyJob?.cancel()
                    stopAutoReconnectLoop()
                    ensureWebSocketConnected(discoveredIp)
                    transientState.update {
                        it.copy(
                            isModuleConnected = true,
                            connectionState = if (it.isModuleConnected && it.connectionState is ConnectionBannerState.Online) {
                                it.connectionState
                            } else {
                                ConnectionBannerState.Online(
                                    message = "Terhubung otomatis",
                                    latencyMs = it.lastCommandLatencyMs ?: 1L
                                )
                            },
                            scanState = it.scanState.copy(
                                isScanning = false,
                                autoSavedIp = discoveredIp,
                                statusNote = "Pencarian otomatis latar belakang aktif"
                            )
                        )
                    }
                    if (wasOfflineOrChanged) {
                        pollStatusSilently()
                    }
                } else if (discovery.phase == DiscoveryPhase.WAITING_NETWORK &&
                    transientState.value.isModuleConnected
                ) {
                    val liveNet = refreshLocalNetworkNow()
                    if (!liveNet.hasLocalLan) {
                        stopAutoReconnectLoop()
                        repository.suspendWebSocketForNetworkLoss("Hotspot / WiFi nonaktif")
                        if (repository.isBleConnectedAndAuthed()) {
                            transientState.update {
                                it.copy(
                                    isModuleConnected = true,
                                    isBleActive = true,
                                    isWebSocketConnected = false,
                                    isWebSocketReconnecting = false
                                )
                            }
                        } else {
                            handleConfirmedDisconnect(
                                networkDropped = true,
                                settings = repository.getSettingsOnce()
                            )
                        }
                    }
                }
            }
        }
    }

    // --- Koneksi, Jaringan & Handshake ---
    fun refreshLocalNetwork() {
        refreshNetworkJob?.cancel()
        refreshNetworkJob = viewModelScope.launch {
            refreshLocalNetworkNow()
        }
    }

    fun quickReconnect(autoFallbackScan: Boolean = true) = performQuickReconnect(autoFallbackScan)

    fun syncEspHandshake(silent: Boolean = false) = performSyncEspHandshake(silent)

    fun shouldResumeAutoReconnect(): Boolean {
        val local = transientState.value
        return !local.isModuleConnected && local.localNetwork.hasLocalLan
    }

    fun pollStatusSilently() = performPollStatusSilently()

    fun onNetworkAvailabilityChanged(available: Boolean) = performOnNetworkAvailabilityChanged(available)

    fun onAppBackgrounded(keepWebSocketAlive: Boolean, shouldLockApp: Boolean = true) {
        ensureStarterReleasedSafety()
        stopAutoReconnectLoop()
        if (!keepWebSocketAlive) {
            repository.pauseWebSocketAutoReconnect()
            transientState.update {
                if (it.isWebSocketReconnecting) it.copy(isWebSocketReconnecting = false) else it
            }
        }
        val effectiveShouldLock = shouldLockApp && !suppressNextBackgroundLock
        suppressNextBackgroundLock = false
        val settings = uiState.value.settings
        if (effectiveShouldLock && settings.requireAppPin && settings.hasAnyAppLockCredential) {
            if (settings.autoLockDelay == AutoLockDelay.IMMEDIATE) {
                lastBackgroundedAtElapsedMs = 0L
                lockAppIfProtected()
            } else {
                val bgAt = SystemClock.elapsedRealtime()
                lastBackgroundedAtElapsedMs = bgAt
                repository.updateAppLockSessionState(
                    unlocked = transientState.value.pinUnlockedSession,
                    backgroundedAtElapsedMs = bgAt
                )
            }
        } else {
            lastBackgroundedAtElapsedMs = 0L
        }
    }

    fun onAppForegrounded() {
        suppressNextBackgroundLock = false
        val bgAt = lastBackgroundedAtElapsedMs
        lastBackgroundedAtElapsedMs = 0L
        if (bgAt <= 0L) return
        val settings = uiState.value.settings
        if (settings.requireAppPin && settings.hasAnyAppLockCredential) {
            val elapsed = SystemClock.elapsedRealtime() - bgAt
            if (elapsed >= settings.autoLockDelay.delayMs) {
                lockAppIfProtected()
            } else {
                repository.updateAppLockSessionState(
                    unlocked = transientState.value.pinUnlockedSession,
                    backgroundedAtElapsedMs = 0L
                )
            }
        }
    }

    fun lockAppIfProtected() {
        val settings = uiState.value.settings
        if (settings.requireAppPin && settings.hasAnyAppLockCredential) {
            lastBackgroundedAtElapsedMs = 0L
            repository.updateAppLockSessionState(unlocked = false)
            transientState.update {
                if (it.pinUnlockedSession) it.copy(pinUnlockedSession = false) else it
            }
        }
    }

    fun resumeConnectionOnForeground() = performResumeConnectionOnForeground()

    fun startAutoReconnectLoop(immediate: Boolean = false) = performStartAutoReconnectLoop(immediate)

    fun stopAutoReconnectLoop() = performStopAutoReconnectLoop()

    // --- Pemindaian Subnet & Auto-Scan Hotspot ---
    fun startSubnetScan(
        customPrefix: String? = null,
        port: Int = 80,
        autoBindFirstResult: Boolean = false
    ) = performStartSubnetScan(customPrefix, port, autoBindFirstResult)

    fun stopSubnetScan() = performStopSubnetScan()

    suspend fun runForegroundHotspotAutoDetectCycle(forceScan: Boolean) =
        performForegroundHotspotAutoDetectCycle(forceScan)

    fun autoScanAndSaveModuleIp(
        customPrefix: String? = null,
        port: Int = 80,
        silent: Boolean = false
    ) = performAutoScanAndSaveModuleIp(customPrefix, port, silent)

    // --- Kontrol Motor, Dynamic ESP & Starter ---
    fun toggleDynamicSwitch(item: DynamicFeatureItem, targetState: Boolean) =
        performToggleDynamicSwitch(item, targetState)

    fun previewDynamicSlider(itemId: String, value: Float) {
        val currentState = transientState.value
        if (!currentState.isModuleConnected && !currentState.isWebSocketConnected) return
        transientState.update { current ->
            val prev = current.dynamicOverrides[itemId] ?: DynamicFeatureOverride()
            current.copy(
                dynamicOverrides = current.dynamicOverrides + (itemId to prev.copy(currentValue = value))
            )
        }
    }

    fun commitDynamicSlider(item: DynamicFeatureItem, value: Float) =
        performCommitDynamicSlider(item, value)

    fun executeAction(action: MotorAction) {
        when (action) {
            MotorAction.RF_ALLOW_NO_PHONE_ON -> setRfAllowNoPhone(true)
            MotorAction.RF_ALLOW_NO_PHONE_OFF -> setRfAllowNoPhone(false)
            else -> performExecuteAction(action)
        }
    }

    fun toggleIgnition() {
        val current = transientState.value
        if (uiState.value.isCarMode) {
            executeAction(if (current.ignitionOn) MotorAction.CAR_KONTAK_OFF else MotorAction.CAR_KONTAK_ON)
        } else {
            executeAction(if (current.ignitionOn) MotorAction.IGNITION_OFF else MotorAction.IGNITION_ON)
        }
    }

    private var smartClickTimeoutJob: Job? = null
    internal var lastActionDispatchAtMs: Long = 0L
    internal val lastActionDispatchByActionMs = mutableMapOf<MotorAction, Long>()

    fun registerSmartStarterClick(count: Int, processing: Boolean = false) {
        smartClickTimeoutJob?.cancel()
        val isProc = processing || count >= 3
        transientState.update { current ->
            current.copy(
                smartClickCount = count,
                isSmartProcessing = isProc
            )
        }
        if (count > 0 || isProc) {
            smartClickTimeoutJob = viewModelScope.launch {
                delay(if (isProc) 1500L else 750L)
                transientState.update { current ->
                    current.copy(
                        smartClickCount = 0,
                        isSmartProcessing = false
                    )
                }
            }
        }
    }

    fun promptConnectDevice() {
        notifyModuleNotConnected()
    }

    internal fun buildOfflinePromptMessage(
        hasLocalLan: Boolean = transientState.value.localNetwork.hasLocalLan
    ): String {
        return if (!hasLocalLan) {
            "Motor belum terhubung. Aktifkan Hotspot HP lalu sambungkan perangkat."
        } else {
            "Motor belum terhubung. Sambungkan perangkat terlebih dahulu."
        }
    }

    internal fun notifyModuleNotConnected(customMessage: String? = null) {
        emitCommandFeedback(
            message = customMessage ?: buildOfflinePromptMessage(),
            isError = true,
            showScanAction = true
        )
    }

    @Volatile
    private var starterPressAttempted: Boolean = false

    fun onStarterPressDown() {
        val current = transientState.value
        if (current.isStarterPressed || directStartInFlight) return
        if (uiState.value.isVehicleModeHardwareMismatch) {
            executeAction(MotorAction.STARTER_PRESS)
            return
        }
        if (!current.isModuleConnected && !current.isWebSocketConnected) {
            notifyModuleNotConnected()
            return
        }

        if (!current.ignitionOn) {
            val tip = "Nyalakan Kontak terlebih dahulu sebelum menekan Starter."
            transientState.update {
                it.copy(
                    isStarterPressed = false,
                    connectionState = if (it.isModuleConnected) {
                        ConnectionBannerState.Online(
                            message = tip,
                            latencyMs = it.lastCommandLatencyMs ?: 0L
                        )
                    } else {
                        ConnectionBannerState.Offline(tip)
                    }
                )
            }
            emitCommandFeedback(
                message = tip,
                isError = true,
                showScanAction = !current.isModuleConnected
            )
            return
        }

        starterRestartHoldJob?.cancel()
        starterRestartHoldJob = null
        starterMaxCrankSafetyJob?.cancel()
        starterPressAttempted = true
        transientState.update { it.copy(isStarterPressed = true) }
        starterMaxCrankSafetyJob = viewModelScope.launch {
            delay(6_000L)
            if (transientState.value.isStarterPressed || starterPressAttempted) {
                onStarterRelease()
            }
        }
        performExecuteAction(
            action = MotorAction.STARTER_PRESS,
            onFinished = { ok ->
                if (!ok) {
                    // Jangan matikan starterPressAttempted saat ACK timeout agar onStarterRelease()
                    // tetap mengirim STARTER_RELEASE bila relay fisik sempat tertarik saat tegangan crank drop.
                    transientState.update { it.copy(isStarterPressed = false) }
                }
            }
        )
    }

    fun onStarterRelease() {
        starterRestartHoldJob?.cancel()
        starterRestartHoldJob = null
        starterMaxCrankSafetyJob?.cancel()
        starterMaxCrankSafetyJob = null
        val wasHeldOrAttempted = transientState.value.isStarterPressed || starterPressAttempted
        starterPressAttempted = false
        if (!wasHeldOrAttempted) return
        transientState.update { it.copy(isStarterPressed = false) }
        executeAction(MotorAction.STARTER_RELEASE)
    }

    fun ensureStarterReleasedSafety() {
        onStarterRelease()
    }

    fun toggleAutoStart() {
        val effectiveAutoStart = transientState.value.optimisticAutoStart ?: uiState.value.settings.autoStartEnabled
        val isCar = uiState.value.isCarMode
        executeAction(
            when {
                isCar && !effectiveAutoStart -> MotorAction.CAR_PROXIMITY_ON
                isCar -> MotorAction.CAR_PROXIMITY_OFF
                !effectiveAutoStart -> MotorAction.AUTO_START_ON
                else -> MotorAction.AUTO_START_OFF
            }
        )
    }

    fun toggleSilenceMode() {
        val effectiveSilence = transientState.value.optimisticSilenceMode ?: uiState.value.settings.silenceMode
        val isCar = uiState.value.isCarMode
        executeAction(
            when {
                isCar && !effectiveSilence -> MotorAction.CAR_SILENT_ON
                isCar -> MotorAction.CAR_SILENT_OFF
                !effectiveSilence -> MotorAction.SILENCE
                else -> MotorAction.SOUND
            }
        )
    }

    fun toggleRemoteFisik() {
        executeAction(if (transientState.value.remoteFisikOn) MotorAction.REMOTE_OFF else MotorAction.REMOTE_ON)
    }

    fun toggleVibrationSensor() {
        val effectiveVib = transientState.value.optimisticVibrationSensor ?: uiState.value.settings.vibrationSensorEnabled
        executeAction(if (!effectiveVib) MotorAction.VIBRATION_SENSOR_ON else MotorAction.VIBRATION_SENSOR_OFF)
    }

    fun setVibrationSensorEnabled(enabled: Boolean) {
        executeAction(if (enabled) MotorAction.VIBRATION_SENSOR_ON else MotorAction.VIBRATION_SENSOR_OFF)
    }

    fun setVibrationSensitivityLevel(level: Int) {
        val safeLevel = level.coerceIn(1, 3)
        transientState.update { it.copy(vibrationSensitivityLevel = safeLevel) }
        viewModelScope.launch {
            repository.updateVibrationSensitivityLevel(safeLevel)
        }
        val action = when (safeLevel) {
            1 -> MotorAction.VIBRATION_LEVEL_LOW
            3 -> MotorAction.VIBRATION_LEVEL_HIGH
            else -> MotorAction.VIBRATION_LEVEL_NORMAL
        }
        executeAction(action)
    }

    fun setAntiBegalKeySec(sec: Int) {
        val safeSec = id.sarama.autora.data.SettingsDataStore.normalizeAntiBegalKeySec(sec)
        transientState.update { it.copy(antiBegalKeySec = safeSec) }
        viewModelScope.launch {
            repository.updateAntiBegalKeySec(safeSec)
        }
        val action = when (safeSec) {
            10 -> MotorAction.ANTI_BEGAL_KEY_10S
            15 -> MotorAction.ANTI_BEGAL_KEY_15S
            20 -> MotorAction.ANTI_BEGAL_KEY_20S
            else -> MotorAction.ANTI_BEGAL_KEY_OFF
        }
        executeAction(action)
    }

    fun setRfAllowNoPhone(allow: Boolean) {
        val cmd = if (allow) {
            MotorAction.RF_ALLOW_NO_PHONE_ON.encodedCommand
        } else {
            MotorAction.RF_ALLOW_NO_PHONE_OFF.encodedCommand
        }
        viewModelScope.launch {
            when (val res = repository.sendRawCommand(cmd)) {
                is MotorCommandResult.Success -> {
                    val confirmed = id.sarama.autora.network.MotorHttpClient.parseRfAllowNoPhoneFromRawJson(res.rawBody)
                    if (confirmed != null) {
                        transientState.update { it.copy(rfAllowNoPhone = confirmed) }
                        repository.updateRfAllowNoPhone(confirmed)
                        val msg = if (confirmed) {
                            "Remote bisa dipakai tanpa HP selama 1 hari, lalu kembali ke Wajib dengan HP."
                        } else if (uiState.value.emergencyPinSet) {
                            "Remote kembali ke Wajib dengan HP. Bila HP mati, buka dengan PIN Darurat."
                        } else {
                            "Remote kembali ke Wajib dengan HP. Buat PIN Darurat supaya Anda tidak terkunci saat HP mati."
                        }
                        emitCommandFeedback(msg, isError = false)
                    } else {
                        emitCommandFeedback(
                            "Firmware ESP32-C3 belum mendukung opsi ini. Perbarui firmware terlebih dahulu.",
                            isError = true
                        )
                    }
                }
                is MotorCommandResult.Failure -> {
                    emitCommandFeedback("Gagal mengubah Akses Remote Fisik: ${res.message}", isError = true)
                }
            }
        }
    }

    /** Perintah PIN tamu, izin remote sementara, dan remote rolling code. Statusnya kembali lewat telemetri modul. */
    fun sendLendingCommand(command: String, successMessage: String) {
        viewModelScope.launch {
            when (val res = repository.sendRawCommand(command)) {
                is MotorCommandResult.Success -> emitCommandFeedback(successMessage, isError = false)
                is MotorCommandResult.Failure -> emitCommandFeedback("Perintah ditolak: ${res.message}", isError = true)
            }
        }
    }

    fun setBatteryOffsetMv(offsetMv: Int) {
        val clamped = offsetMv.coerceIn(-500, 500)
        viewModelScope.launch {
            when (val res = repository.sendRawCommand("fitur/kalibrasi_aki/$clamped")) {
                is MotorCommandResult.Success -> {
                    val confirmedMv = res.parsedStatus?.batOffsetMv ?: clamped
                    val updatedVolts = res.parsedStatus?.batteryVolts?.takeIf { it > 0.1f }
                    transientState.update {
                        it.copy(
                            moduleBatOffsetMv = confirmedMv,
                            moduleBatteryVolts = updatedVolts ?: it.moduleBatteryVolts
                        )
                    }
                    val sign = if (confirmedMv > 0) "+" else ""
                    val vLabel = String.format(java.util.Locale.US, "%s%.2f V", sign, confirmedMv / 1000f)
                    emitCommandFeedback("Kalibrasi tegangan aki disimpan ($vLabel).", isError = false)
                }
                is MotorCommandResult.Failure -> {
                    emitCommandFeedback("Gagal menyimpan kalibrasi aki: ${res.message}", isError = true)
                }
            }
        }
    }

    fun setEmergencyPin(pin4: String) {
        val clean = pin4.trim()
        if (clean.length != 4 || !clean.all { it in '1'..'5' }) {
            emitCommandFeedback("PIN darurat harus 4 digit angka 1 sampai 5.", isError = true)
            return
        }
        viewModelScope.launch {
            when (val res = repository.sendRawCommand("fitur/pin_darurat/set/$clean")) {
                is MotorCommandResult.Success -> {
                    transientState.update { it.copy(emergencyPinSet = true) }
                    repository.updateEmergencyPinSet(true)
                    emitCommandFeedback("PIN Darurat 4 digit tersimpan aman di modul motor.", isError = false)
                }
                is MotorCommandResult.Failure -> {
                    emitCommandFeedback("Gagal menyimpan PIN Darurat: ${res.message}", isError = true)
                }
            }
        }
    }

    fun disableEmergencyPin() {
        viewModelScope.launch {
            when (val res = repository.sendRawCommand("fitur/pin_darurat/off")) {
                is MotorCommandResult.Success -> {
                    transientState.update { it.copy(emergencyPinSet = false) }
                    repository.updateEmergencyPinSet(false)
                    emitCommandFeedback("PIN Darurat dinonaktifkan.", isError = false)
                }
                is MotorCommandResult.Failure -> {
                    emitCommandFeedback("Gagal menonaktifkan PIN Darurat: ${res.message}", isError = true)
                }
            }
        }
    }

    fun clearSecurityEventLog() {
        viewModelScope.launch {
            repository.clearSecurityEventLog()
        }
    }

    // --- Pemanasan Mesin & Lokasi Parkir ---
    fun startWarmUpTimer(durationMinutes: Int) = performStartWarmUpTimer(durationMinutes)
    fun extendWarmUpTimer(extraMinutes: Int = 1) = performExtendWarmUpTimer(extraMinutes)
    fun stopWarmUpAndKillEngine() = performStopWarmUpAndKillEngine()
    fun cancelWarmUpKeepRunning() = performCancelWarmUpKeepRunning()

    fun captureParkingSpotNow(note: String = "", silent: Boolean = false) =
        performCaptureParkingSpotNow(note, silent)
    fun updateParkingSpotNote(note: String) = performUpdateParkingSpotNote(note)
    fun clearParkingSpot() = performClearParkingSpot()

    // --- Update Firmware WiFi OTA & Pairing Remote Fisik RF ---
    fun startOtaFirmwareUpdate(firmwareBytes: ByteArray, fileName: String) =
        performStartOtaFirmwareUpdate(firmwareBytes, fileName)
    fun resetOtaState() = performResetOtaState()

    fun refreshRfPairingState(silent: Boolean = false) = performRefreshRfPairingState(silent)
    fun startRfLearnSlot(slot: Int) = performStartRfLearnSlot(slot)
    fun cancelRfLearn() = performCancelRfLearn()
    fun clearRfRemoteCodes() = performClearRfRemoteCodes()

    // --- Kalibrasi Starter & Pompa Bensin (Multi-Merk) ---
    fun saveStarterCalibration(crankMs: Int, pumpDelayMs: Int) {
        if (transientState.value.starterCalibrationState.isSaving) return
        if (!transientState.value.isModuleConnected) {
            val msg = "Perangkat motor belum terhubung. Sambungkan terlebih dahulu untuk menyimpan setelan."
            transientState.update {
                it.copy(
                    starterCalibrationState = StarterCalibrationUiState(
                        isSaving = false,
                        statusMessage = msg,
                        isError = true,
                        savedSuccess = false
                    )
                )
            }
            emitCommandFeedback(message = msg, isError = true, showScanAction = true)
            return
        }
        transientState.update {
            it.copy(
                starterCalibrationState = StarterCalibrationUiState(
                    isSaving = true,
                    statusMessage = "Menyimpan setelan ke perangkat...",
                    isError = false,
                    savedSuccess = false
                )
            )
        }
        viewModelScope.launch {
            val result = repository.saveStarterCalibrationToModule(crankMs, pumpDelayMs)
            result.onSuccess { (savedCrank, savedPump) ->
                val crankSec = String.format(java.util.Locale.forLanguageTag("id-ID"), "%.1f", savedCrank / 1000f)
                val pumpText = if (savedPump == 0) {
                    "Karburator (0 dtk)"
                } else {
                    String.format(java.util.Locale.forLanguageTag("id-ID"), "%.1f dtk", savedPump / 1000f)
                }
                val okMsg = "Tersimpan ke perangkat • Starter $crankSec dtk, Pompa $pumpText"
                transientState.update {
                    it.copy(
                        starterCalibrationState = StarterCalibrationUiState(
                            isSaving = false,
                            statusMessage = okMsg,
                            isError = false,
                            savedSuccess = true
                        )
                    )
                }
                emitCommandFeedback(message = okMsg, isError = false)
            }.onFailure { err ->
                val errMsg = err.message?.takeIf { it.isNotBlank() }
                    ?: "Gagal menyimpan setelan. Pastikan mesin tidak sedang distarter."
                transientState.update {
                    it.copy(
                        starterCalibrationState = StarterCalibrationUiState(
                            isSaving = false,
                            statusMessage = errMsg,
                            isError = true,
                            savedSuccess = false
                        )
                    )
                }
                emitCommandFeedback(message = errMsg, isError = true)
            }
        }
    }

    fun clearStarterCalibrationStatus() {
        transientState.update {
            it.copy(starterCalibrationState = StarterCalibrationUiState())
        }
    }

    // --- Provisioning Hotspot Modul Baru / Ganti HP ---
    fun requestOpenWifiProvisioning() {
        transientState.update { it.copy(openWifiProvisioningPrompt = true) }
    }
    fun consumeOpenWifiProvisioning() {
        transientState.update { it.copy(openWifiProvisioningPrompt = false) }
    }
    fun detectSetupApModule() = performDetectSetupApModule()
    fun provisionModuleHotspot(serialNumber: String, ssid: String, password: String) =
        performProvisionModuleHotspot(serialNumber, ssid, password)
    fun resetModuleWifiToSetupAp() = performResetModuleWifiToSetupAp()
    fun clearHotspotProvisionMessage() = performClearHotspotProvisionMessage()

    // --- Feedback Toast & Alert ---
    fun dismissWalkAwayAlert() {
        transientState.update { it.copy(walkAwayAlertMessage = null) }
    }

    fun dismissLowBatteryAlert() {
        transientState.update { it.copy(lowBatteryAlertMessage = null) }
    }




    fun dismissAlarmAlert() {
        transientState.update { it.copy(alarmVibrationAlert = null) }
    }

    fun consumeTtsAnnouncement() {
        transientState.update { it.copy(pendingTtsAnnouncement = null) }
    }

    fun dismissCommandFeedback() {
        transientState.update { it.copy(commandFeedback = null) }
    }

    fun dismissConnectionToast() {
        transientState.update { it.copy(connectionToast = null) }
    }

    internal fun emitCommandFeedback(
        message: String,
        isError: Boolean = false,
        showScanAction: Boolean = false
    ) {
        val nextNonce = ++feedbackNonce
        transientState.update {
            it.copy(
                connectionToast = null,
                commandFeedback = CommandFeedbackToast(
                    message = message,
                    isError = isError,
                    showScanAction = showScanAction,
                    nonce = nextNonce
                )
            )
        }
    }

    // --- Profil Motor, Serial Number & Setelan Aplikasi ---
    private fun resetTransientConnectionAndJobs() {
        stopAutoReconnectLoop()
        scanJob?.cancel()
        scanJob = null
        refreshNetworkJob?.cancel()
        refreshNetworkJob = null
        rfRefreshJob?.cancel()
        rfRefreshJob = null
        rfStateGeneration++
        sessionGeneration++
        warmUpJob?.cancel()
        warmUpJob = null
        warmUpEndElapsedMs = 0L
        id.sarama.autora.service.WarmUpTimerService.cancelKeepRunning(repository.appContext)
        starterRestartHoldJob?.cancel()
        starterRestartHoldJob = null
        starterMaxCrankSafetyJob?.cancel()
        starterMaxCrankSafetyJob = null
        disconnectVerifyJob?.cancel()
        disconnectVerifyJob = null
        concurrentWifiVerifyJob?.cancel()
        concurrentWifiVerifyJob = null
        smartClickTimeoutJob?.cancel()
        smartClickTimeoutJob = null
        engineStartedInCycle = false
        directStartInFlight = false
        hadActiveConnection = false
        consecutivePollFailures = 0
        lastHandledAutoEventSeq = -1L
        lastAppliedStateSeq = -1L
        inFlightIgnitionSeq = 0L
        inFlightLockSeq = 0L
        inFlightRemoteSeq = 0L
        inFlightAutoStartSeq = 0L
        inFlightSilenceSeq = 0L
        inFlightVibrationSensorSeq = 0L
        if (transientState.value.isModuleConnected) {
            suppressNextDisconnectToast = true
        }
        transientState.update {
            it.copy(
                isModuleConnected = false,
                isBleActive = false,
                isWebSocketConnected = false,
                isWebSocketReconnecting = false,
                wsReconnectAttempt = 0,
                moduleRssi = null,
                moduleBatteryVolts = null,
                moduleCrankMinVolts = null,
                moduleTempC = null,
                lastCommandLatencyMs = null,
                ignitionOn = false,
                lockModeAman = false,
                engineStartedInCycle = false,
                isStarterPressed = false,
                smartClickCount = 0,
                isSmartProcessing = false,
                connectionToast = null,
                warmUpTimer = WarmUpTimerState(),
                alarmVibrationAlert = null,
                walkAwayAlertMessage = null,
                optimisticAutoStart = null,
                optimisticSilenceMode = null,
                optimisticVibrationSensor = null,
                connectionState = ConnectionBannerState.Idle,
                scanState = it.scanState.copy(isScanning = false, statusNote = null),
                rfPairingState = RfPairingUiState(),
                starterCalibrationState = StarterCalibrationUiState(),
                hotspotProvisionState = HotspotProvisionUiState(),
                dynamicOverrides = emptyMap(),
                handshakeStatusNote = null
            )
        }
    }

    /**
     * Memutus sambungan ke kendaraan yang mesinnya hidup membuat modul mengira pemiliknya hilang. Sirine berbunyi, dan bila
     * pemutusan otomatis aktif mesin ikut mati, jadi pindah kendaraan ditolak sampai mesin dimatikan.
     */
    private fun rejectIfEngineRunning(action: String): Boolean {
        val s = transientState.value
        if (!s.isModuleConnected || !s.ignitionOn) return false
        emitCommandFeedback("Kontak masih menyala. Matikan dulu sebelum $action.", isError = true)
        return true
    }

    fun selectMotor(motor: MotorEntity) {
        if (motor.id != uiState.value.selectedMotor?.id && rejectIfEngineRunning("pindah kendaraan")) return
        viewModelScope.launch {
            resetTransientConnectionAndJobs()
            repository.disconnectWebSocket("Ganti profil motor")
            repository.selectMotor(motor)
            val pickedIsCar = id.sarama.autora.data.GarageAutoSelector.isCarProfile(motor)
            val preferredMode = uiState.value.settings.vehicleMode
            if (preferredMode != id.sarama.autora.data.VehicleMode.AUTO) {
                val targetMode = if (pickedIsCar) {
                    id.sarama.autora.data.VehicleMode.CAR
                } else {
                    id.sarama.autora.data.VehicleMode.MOTOR
                }
                if (preferredMode != targetMode) {
                    repository.updateVehicleMode(targetMode)
                }
            }
        }
    }

    fun saveMotor(motor: MotorEntity, makeActive: Boolean = true) {
        if (motor.name.isBlank()) return
        if (!NetworkValidator.isPrivateLanIp(motor.ipAddress)) return
        if (!NetworkValidator.isValidPort(motor.port)) return
        val cleanSerial = motor.serialNumber.trim()
        if (cleanSerial.isNotEmpty() && cleanSerial.length < 6) return
        val active = uiState.value.selectedMotor
        val replacesActiveLink = (makeActive || motor.isSelected) &&
            (active == null || active.id != motor.id || active.serialNumber.trim() != cleanSerial)
        if (replacesActiveLink && rejectIfEngineRunning("mengganti kendaraan aktif")) return
        viewModelScope.launch {
            val connectionChanged = repository.saveMotor(
                motor.copy(serialNumber = cleanSerial),
                makeActive = makeActive
            )
            if ((makeActive || motor.isSelected) && connectionChanged) {
                verifyConnectionWithUpdatedSerial()
            }
        }
    }

    fun deleteMotor(motor: MotorEntity) {
        val deletingSelected = motor.isSelected || uiState.value.selectedMotor?.id == motor.id
        if (deletingSelected && rejectIfEngineRunning("menghapus kendaraan ini")) return
        viewModelScope.launch {
            if (deletingSelected) {
                resetTransientConnectionAndJobs()
                repository.disconnectWebSocket("Profil motor dihapus")
            }
            repository.deleteMotor(motor.id, motor.photoPath)
        }
    }

    fun saveActiveIpConfig(ip: String, portText: String) {
        val cleanIp = ip.trim()
        val parsedPort = portText.trim().toIntOrNull()
        if (!NetworkValidator.isValidIpv4(cleanIp)) {
            emitCommandFeedback(
                message = "Alamat koneksi tidak valid (contoh: 192.168.43.10).",
                isError = true
            )
            return
        }
        if (!NetworkValidator.isPrivateLanIp(cleanIp)) {
            emitCommandFeedback(
                message = "Gunakan alamat IP jaringan lokal (192.168.x.x / 10.x.x.x / 172.16-31.x.x).",
                isError = true
            )
            return
        }
        if (parsedPort == null || !NetworkValidator.isValidPort(parsedPort)) {
            emitCommandFeedback(
                message = "Port tidak valid (gunakan angka 1–65535, bawaan 80).",
                isError = true
            )
            return
        }
        viewModelScope.launch {
            repository.updateAutoIpMode(false)
            repository.updateActiveIpAndPort(cleanIp, parsedPort)
            repository.disconnectWebSocket("IP manual diperbarui")
            transientState.update {
                it.copy(
                    isModuleConnected = false,
                    isWebSocketConnected = false,
                    connectionState = ConnectionBannerState.Sending("Menyambungkan ke $cleanIp:$parsedPort...")
                )
            }
            emitCommandFeedback(
                message = "IP manual $cleanIp:$parsedPort disimpan — menyambungkan...",
                isError = false
            )
            quickReconnect(autoFallbackScan = false)
        }
    }

    fun saveDeviceSerial(serial: String): Boolean {
        val clean = serial.trim()
        if (clean.length < 6) return false
        if (clean != uiState.value.selectedMotor?.serialNumber?.trim() && rejectIfEngineRunning("mengganti Kode Perangkat")) return false
        viewModelScope.launch {
            repository.updateDeviceSerial(clean)
            verifyConnectionWithUpdatedSerial()
        }
        return true
    }

    fun completeFirstRunSecuritySetup(
        serial: String,
        pin: String,
        pinConfirm: String,
        requirePinOnLaunch: Boolean,
        safeHoldEnabled: Boolean,
        alarmNotifEnabled: Boolean
    ): String? {
        val cleanSerial = serial.trim()
        val cleanPin = pin.trim()
        val cleanPinConfirm = pinConfirm.trim()

        if (cleanSerial.isNotEmpty() && cleanSerial.length < 6) {
            return "Kode Perangkat minimal 6 karakter (atau kosongkan jika ingin diisi nanti)."
        }
        if (cleanPin.isNotEmpty() || cleanPinConfirm.isNotEmpty()) {
            if (cleanPin.length != 4 || cleanPin.any { !it.isDigit() }) {
                return "PIN Aplikasi harus tepat 4 digit angka."
            }
            if (cleanPin != cleanPinConfirm) {
                return "Konfirmasi PIN tidak cocok."
            }
        }

        if (cleanPin.length == 4) {
            transientState.update { it.copy(pinUnlockedSession = true) }
        }
        viewModelScope.launch {
            if (cleanSerial.length >= 6) {
                repository.updateDeviceSerial(cleanSerial)
            }
            if (cleanPin.length == 4) {
                repository.updateAppPin(cleanPin, requirePinOnLaunch)
            }
            repository.updateSafeHoldButtons(safeHoldEnabled)
            repository.updateAlarmNotificationEnabled(alarmNotifEnabled)
            repository.updateFirstRunSetupCompleted(true)
            if (cleanSerial.length >= 6) {
                verifyConnectionWithUpdatedSerial()
            }
            emitCommandFeedback(
                message = when {
                    cleanSerial.length >= 6 && cleanPin.length == 4 ->
                        "Keamanan awal aktif: Kode Perangkat & PIN aplikasi tersimpan."
                    cleanSerial.length >= 6 ->
                        "Kode Perangkat & pengaman awal tersimpan."
                    cleanPin.length == 4 ->
                        "PIN aplikasi & pengaman awal tersimpan."
                    else ->
                        "Setelan keamanan awal diterapkan."
                },
                isError = false
            )
        }
        return null
    }

    fun skipFirstRunSecuritySetup() {
        viewModelScope.launch { repository.updateFirstRunSetupCompleted(true) }
    }

    fun toggleBackgroundDiscovery(enabled: Boolean) {
        if (uiState.value.settings.backgroundDiscoveryEnabled == enabled) return
        viewModelScope.launch { repository.updateBackgroundDiscoveryEnabled(enabled) }
    }

    fun saveAppPinWithConfirm(pin1: String, pin2: String, requireOnLaunch: Boolean): Boolean {
        val clean1 = pin1.trim()
        val clean2 = pin2.trim()
        if (clean1.isEmpty() && clean2.isEmpty()) {
            transientState.update { it.copy(pinUnlockedSession = true) }
            viewModelScope.launch {
                repository.updateAppPin("", false)
            }
            return true
        }
        val keepingExistingHash = id.sarama.autora.data.LocalCryptoHelper.isHashedSecret(clean1) && clean1 == clean2
        if (!keepingExistingHash) {
            if (clean1.length != 4 || clean1.any { !it.isDigit() }) return false
            if (clean1 != clean2) return false
        }
        transientState.update { it.copy(pinUnlockedSession = true) }
        viewModelScope.launch {
            repository.updateAppPin(clean1, requireOnLaunch)
        }
        return true
    }

    fun saveAppPattern(pattern: String, requireOnLaunch: Boolean): Boolean {
        val clean = pattern.trim()
        if (clean.isEmpty()) {
            transientState.update { it.copy(pinUnlockedSession = true) }
            viewModelScope.launch {
                repository.updateAppPattern("", false)
            }
            return true
        }
        val targetPattern = if (id.sarama.autora.data.LocalCryptoHelper.isHashedSecret(clean)) {
            clean
        } else {
            val nodes = clean.split('-').mapNotNull { it.toIntOrNull() }
            if (nodes.size < 4 || nodes.any { it !in 0..8 } || nodes.distinct().size != nodes.size) {
                return false
            }
            nodes.joinToString("-")
        }
        transientState.update { it.copy(pinUnlockedSession = true) }
        viewModelScope.launch {
            repository.updateAppPattern(targetPattern, requireOnLaunch)
        }
        return true
    }

    fun setPreferredLockMethod(method: AppLockMethod) {
        if (uiState.value.settings.preferredLockMethod == method) return
        viewModelScope.launch { repository.updatePreferredLockMethod(method) }
    }

    fun toggleRequireAppPin(enabled: Boolean) {
        if (uiState.value.settings.requireAppPin == enabled) return
        if (enabled && !uiState.value.settings.hasAnyAppLockCredential) return
        if (enabled) {
            transientState.update { it.copy(pinUnlockedSession = true) }
        }
        repository.updateAppLockSessionState(unlocked = true)
        viewModelScope.launch { repository.updateRequireAppPin(enabled) }
    }

    fun toggleBiometricUnlock(enabled: Boolean) {
        if (uiState.value.settings.biometricUnlockEnabled == enabled) return
        viewModelScope.launch { repository.updateBiometricUnlock(enabled) }
    }

    fun toggleFingerprintUnlock(enabled: Boolean) {
        if (uiState.value.settings.fingerprintUnlockEnabled == enabled) return
        val shouldActivateLock = enabled && !uiState.value.settings.requireAppPin
        val shouldDisableLock = !enabled && !uiState.value.settings.hasAppPin && !uiState.value.settings.hasAppPattern
        if (shouldActivateLock) {
            transientState.update { it.copy(pinUnlockedSession = true) }
            repository.updateAppLockSessionState(unlocked = true)
        }
        viewModelScope.launch {
            repository.updateFingerprintUnlock(enabled)
            if (shouldActivateLock) {
                repository.updateRequireAppPin(true)
            } else if (shouldDisableLock && uiState.value.settings.requireAppPin) {
                repository.updateRequireAppPin(false)
            }
        }
    }

    fun toggleFingerprintMotorControl(enabled: Boolean) {
        if (uiState.value.settings.fingerprintMotorControlEnabled == enabled) return
        viewModelScope.launch {
            repository.updateFingerprintMotorControlEnabled(enabled)
        }
    }

    fun setAutoLockDelay(delay: AutoLockDelay) {
        if (uiState.value.settings.autoLockDelay == delay) return
        viewModelScope.launch { repository.updateAutoLockDelay(delay) }
    }

    fun toggleSafeHoldButtons(enabled: Boolean) {
        if (uiState.value.settings.safeHoldButtonsEnabled == enabled) return
        viewModelScope.launch { repository.updateSafeHoldButtons(enabled) }
    }

    fun toggleAlarmNotification(enabled: Boolean) {
        if (uiState.value.settings.alarmNotificationEnabled == enabled) return
        viewModelScope.launch { repository.updateAlarmNotificationEnabled(enabled) }
    }

    fun toggleWalkAwayAlert(enabled: Boolean) {
        if (uiState.value.settings.walkAwayAlertEnabled == enabled) return
        viewModelScope.launch {
            repository.updateWalkAwayAlertEnabled(enabled)
            if (!enabled) {
                transientState.update { it.copy(walkAwayAlertMessage = null) }
            }
        }
    }

    private fun isCurrentlyLockedOut(): Boolean {
        val nowElapsed = SystemClock.elapsedRealtime()
        if (nowElapsed < transientState.value.lockoutUntilElapsedMs) return true
        val persistedElapsed = uiState.value.settings.lockoutUntilElapsedMs
        val elapsedRem = if (persistedElapsed > nowElapsed && (persistedElapsed - nowElapsed) <= LOCKOUT_DURATION_MS) {
            persistedElapsed - nowElapsed
        } else {
            0L
        }
        val persistedLockoutWallMs = uiState.value.settings.lockoutUntilWallMs
        val nowWall = System.currentTimeMillis()
        val wallRem = if (persistedLockoutWallMs > nowWall) {
            (persistedLockoutWallMs - nowWall).coerceIn(0L, LOCKOUT_DURATION_MS)
        } else {
            0L
        }
        val remaining = maxOf(elapsedRem, wallRem)
        if (remaining > 0L) {
            transientState.update { it.copy(lockoutUntilElapsedMs = nowElapsed + remaining) }
            return true
        }
        return false
    }

    private fun recordFailedLockAttempt() {
        val nowElapsedMs = SystemClock.elapsedRealtime()
        val nowWallMs = System.currentTimeMillis()
        val updated = transientState.updateAndGet { state ->
            val nextAttempts = state.lockFailedAttempts + 1
            if (nextAttempts >= MAX_LOCK_ATTEMPTS) {
                state.copy(
                    lockFailedAttempts = 0,
                    lockoutUntilElapsedMs = nowElapsedMs + LOCKOUT_DURATION_MS
                )
            } else {
                state.copy(lockFailedAttempts = nextAttempts)
            }
        }
        val persistedLockoutWallMs = if (updated.lockoutUntilElapsedMs > nowElapsedMs) {
            nowWallMs + (updated.lockoutUntilElapsedMs - nowElapsedMs)
        } else {
            0L
        }
        val persistedLockoutElapsedMs = if (updated.lockoutUntilElapsedMs > nowElapsedMs) {
            updated.lockoutUntilElapsedMs
        } else {
            0L
        }
        viewModelScope.launch {
            repository.updateAppLockoutState(
                updated.lockFailedAttempts,
                persistedLockoutWallMs,
                persistedLockoutElapsedMs
            )
        }
    }

    private fun markAppUnlocked() {
        repository.updateAppLockSessionState(unlocked = true)
        transientState.update {
            it.copy(
                pinUnlockedSession = true,
                lockFailedAttempts = 0,
                lockoutUntilElapsedMs = 0L
            )
        }
        viewModelScope.launch {
            repository.updateAppLockoutState(0, 0L, 0L)
        }
        quickReconnect(autoFallbackScan = false)
    }

    fun verifyAppPinAsync(enteredPin: String, onResult: (Boolean) -> Unit) {
        if (isCurrentlyLockedOut()) {
            onResult(false)
            return
        }
        val storedPin = uiState.value.settings.appPin
        val requireOnLaunch = uiState.value.settings.requireAppPin
        viewModelScope.launch {
            val valid = withContext(Dispatchers.Default) {
                id.sarama.autora.data.LocalCryptoHelper.verifySecret(enteredPin, storedPin)
            }
            if (valid) {
                if (!id.sarama.autora.data.LocalCryptoHelper.isHashedSecret(storedPin)) {
                    repository.updateAppPin(enteredPin, requireOnLaunch)
                }
                markAppUnlocked()
            } else {
                recordFailedLockAttempt()
            }
            onResult(valid)
        }
    }

    fun verifyAppPatternAsync(enteredPattern: String, onResult: (Boolean) -> Unit) {
        if (isCurrentlyLockedOut()) {
            onResult(false)
            return
        }
        val expected = uiState.value.settings.appPattern
        val requireOnLaunch = uiState.value.settings.requireAppPin
        viewModelScope.launch {
            val valid = withContext(Dispatchers.Default) {
                id.sarama.autora.data.LocalCryptoHelper.verifySecret(enteredPattern, expected)
            }
            if (valid) {
                if (!id.sarama.autora.data.LocalCryptoHelper.isHashedSecret(expected)) {
                    repository.updateAppPattern(enteredPattern, requireOnLaunch)
                }
                markAppUnlocked()
            } else {
                recordFailedLockAttempt()
            }
            onResult(valid)
        }
    }

    fun verifyOwnerPinAsync(enteredPin: String, onResult: (Boolean) -> Unit) {
        if (isCurrentlyLockedOut()) {
            onResult(false)
            return
        }
        val storedPin = uiState.value.settings.appPin
        val requireOnLaunch = uiState.value.settings.requireAppPin
        viewModelScope.launch {
            val valid = withContext(Dispatchers.Default) {
                id.sarama.autora.data.LocalCryptoHelper.verifySecret(enteredPin, storedPin)
            }
            if (valid) {
                if (!id.sarama.autora.data.LocalCryptoHelper.isHashedSecret(storedPin)) {
                    repository.updateAppPin(enteredPin, requireOnLaunch)
                }
                transientState.update { it.copy(lockFailedAttempts = 0, lockoutUntilElapsedMs = 0L) }
                repository.updateAppLockoutState(0, 0L, 0L)
            } else {
                recordFailedLockAttempt()
            }
            onResult(valid)
        }
    }

    fun verifyOwnerPatternAsync(enteredPattern: String, onResult: (Boolean) -> Unit) {
        if (isCurrentlyLockedOut()) {
            onResult(false)
            return
        }
        val expected = uiState.value.settings.appPattern
        val requireOnLaunch = uiState.value.settings.requireAppPin
        viewModelScope.launch {
            val valid = withContext(Dispatchers.Default) {
                id.sarama.autora.data.LocalCryptoHelper.verifySecret(enteredPattern, expected)
            }
            if (valid) {
                if (!id.sarama.autora.data.LocalCryptoHelper.isHashedSecret(expected)) {
                    repository.updateAppPattern(enteredPattern, requireOnLaunch)
                }
                transientState.update { it.copy(lockFailedAttempts = 0, lockoutUntilElapsedMs = 0L) }
                repository.updateAppLockoutState(0, 0L, 0L)
            } else {
                recordFailedLockAttempt()
            }
            onResult(valid)
        }
    }

    fun unlockViaBiometric() {
        if (isCurrentlyLockedOut()) return
        markAppUnlocked()
    }

    fun toggleHaptic(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateHaptic(enabled)
            emitCommandFeedback(
                message = if (enabled) {
                    "Getaran Sentuhan diaktifkan"
                } else {
                    "Getaran Sentuhan dimatikan"
                },
                isError = false
            )
        }
    }

    fun toggleDarkTheme(enabled: Boolean) {
        val targetMode = if (enabled) AppThemeMode.DARK else AppThemeMode.LIGHT
        if (uiState.value.settings.themeMode == targetMode) return
        viewModelScope.launch { repository.updateDarkTheme(enabled) }
    }

    fun setThemeMode(mode: AppThemeMode) {
        if (uiState.value.settings.themeMode == mode) return
        viewModelScope.launch { repository.updateThemeMode(mode) }
    }

    fun setNavMenuPosition(position: NavMenuPosition) {
        if (uiState.value.settings.navMenuPosition == position) return
        viewModelScope.launch { repository.updateNavMenuPosition(position) }
    }

    fun setMenuLayoutStyle(style: id.sarama.autora.data.MenuLayoutStyle) {
        if (uiState.value.settings.menuLayoutStyle == style) return
        viewModelScope.launch { repository.updateMenuLayoutStyle(style) }
    }

    fun setVehicleMode(mode: id.sarama.autora.data.VehicleMode) {
        val currentPreferred = uiState.value.settings.vehicleMode
        val effectiveAlreadyMatches = currentPreferred == mode
        if (effectiveAlreadyMatches) return
        viewModelScope.launch {
            val outcome = repository.updateVehicleMode(mode)
            val modeLabel = if (outcome.targetIsCar) "Mode Mobil" else "Mode Motor"
            val nounLower = if (outcome.targetIsCar) "mobil" else "motor"
            when {
                outcome.switchedProfile != null -> {
                    resetTransientConnectionAndJobs()
                    emitCommandFeedback(
                        message = "$modeLabel • Otomatis pilih ${outcome.switchedProfile.name}",
                        isError = false
                    )
                }
                outcome.missingTargetProfile && (mode == id.sarama.autora.data.VehicleMode.MOTOR || mode == id.sarama.autora.data.VehicleMode.CAR) -> {
                    emitCommandFeedback(
                        message = "$modeLabel aktif • Belum ada profil $nounLower di Garasi",
                        isError = false
                    )
                }
            }
        }
    }

    fun setAccentTheme(accent: AccentTheme) {
        if (uiState.value.settings.accentTheme == accent) return
        viewModelScope.launch { repository.updateAccentTheme(accent) }
    }

    fun setMotorTheme(theme: id.sarama.autora.ui.theme.MotorCockpitTheme) {
        if (uiState.value.settings.motorTheme == theme) return
        viewModelScope.launch { repository.updateMotorTheme(theme) }
    }

    fun setCarTheme(theme: id.sarama.autora.ui.theme.CarCockpitTheme) {
        if (uiState.value.settings.carTheme == theme) return
        viewModelScope.launch { repository.updateCarTheme(theme) }
    }

    fun saveCarAuxConfig(
        aux1: id.sarama.autora.data.AuxChannelConfig,
        aux2: id.sarama.autora.data.AuxChannelConfig
    ) {
        viewModelScope.launch {
            repository.updateCarAuxConfig(aux1, aux2)
            emitCommandFeedback(
                message = "Preferensi AUX tersimpan di HP (modul Mobil V4.3 X3 menggunakan jalur True Immobilizer).",
                isError = false
            )
        }
    }

    fun toggleValetMode() {
        val snapshot = uiState.value
        if (snapshot.isVehicleModeHardwareMismatch) {
            val hwIsCar = snapshot.connectedHardwareIsCar == true
            emitCommandFeedback(
                if (hwIsCar) "Modul Mobil sedang terhubung — Mode Bengkel Motor diblokir."
                else "Modul Motor sedang terhubung — Mode Bengkel Mobil diblokir.",
                isError = true
            )
            return
        }
        val next = !snapshot.settings.valetModeEnabled
        val isCar = snapshot.isCarMode
        val isConnectedLive = snapshot.isModuleConnected || snapshot.isWebSocketConnected
        val effectiveAutoStart = transientState.value.optimisticAutoStart ?: snapshot.settings.autoStartEnabled
        val effectiveVib = transientState.value.optimisticVibrationSensor ?: snapshot.settings.vibrationSensorEnabled
        viewModelScope.launch {
            repository.updateValetModeEnabled(next)
            if (isConnectedLive) {
                val nativeAction = when {
                    isCar && next -> MotorAction.CAR_VALET_ON
                    isCar -> MotorAction.CAR_VALET_OFF
                    next -> MotorAction.VALET_ON
                    else -> MotorAction.VALET_OFF
                }
                val nativeRes = repository.executeAction(action = nativeAction)
                if (nativeRes is id.sarama.autora.network.MotorCommandResult.Success) {
                    applyParsedStatus(
                        nativeRes.parsedStatus,
                        nativeRes.latencyMs,
                        if (next) "Mode Bengkel aktif di modul" else "Mode Bengkel dinonaktifkan"
                    )
                } else {
                    // Fallback aman untuk firmware lama yang belum mendukung fitur/bengkel/on|off
                    if (next) {
                        executeAction(if (isCar) MotorAction.CAR_MODE_NORMAL else MotorAction.MODE_NORMAL)
                        if (effectiveAutoStart) {
                            delay(380L)
                            executeAction(if (isCar) MotorAction.CAR_PROXIMITY_OFF else MotorAction.AUTO_START_OFF)
                        }
                        if (!isCar && effectiveVib) {
                            delay(380L)
                            executeAction(MotorAction.VIBRATION_SENSOR_OFF)
                        }
                    } else if (!isCar && !effectiveVib) {
                        executeAction(MotorAction.VIBRATION_SENSOR_ON)
                    }
                }
            }
        }
    }

    fun toggleKeepScreenOn(enabled: Boolean) {
        if (uiState.value.settings.keepScreenOn == enabled) return
        viewModelScope.launch { repository.updateKeepScreenOn(enabled) }
    }

    fun updateCustomBackgroundPath(path: String) {
        viewModelScope.launch { repository.updateCustomBackgroundPath(path) }
    }

    fun resetCustomBackground() {
        viewModelScope.launch { repository.resetCustomBackground() }
    }

    fun updateBackgroundDimLevel(level: Float) {
        viewModelScope.launch { repository.updateBackgroundDimLevel(level) }
    }

    fun toggleAutoReconnect(enabled: Boolean) {
        if (uiState.value.settings.autoReconnectEnabled == enabled) return
        viewModelScope.launch {
            repository.updateAutoReconnect(enabled)
            repository.setWebSocketAutoReconnect(enabled)
            if (enabled) {
                val snapshot = refreshLocalNetworkNow()
                if (!transientState.value.isWebSocketConnected &&
                    (snapshot.isHotspotActive || transientState.value.isModuleConnected)
                ) {
                    if (!repository.retryWebSocketNow(resetBackoff = true) && transientState.value.isModuleConnected) {
                        ensureWebSocketConnected()
                    }
                }
                if (shouldResumeAutoReconnect()) {
                    startAutoReconnectLoop(immediate = true)
                }
            } else {
                stopAutoReconnectLoop()
                transientState.update {
                    it.copy(isWebSocketReconnecting = false, wsReconnectAttempt = 0)
                }
            }
        }
    }

    fun toggleGloveMode() {
        val nowMs = System.currentTimeMillis()
        if ((nowMs - lastGloveToggleAtMs) < TOGGLE_COOLDOWN_MS) return
        lastGloveToggleAtMs = nowMs
        transientState.update { it.copy(gloveModeActive = !it.gloveModeActive) }
    }

    fun setGloveMode(active: Boolean) {
        if (transientState.value.gloveModeActive == active) return
        transientState.update { it.copy(gloveModeActive = active) }
    }

    fun connectViaBle() {
        viewModelScope.launch {
            val settings = repository.getSettingsOnce()
            val motor = repository.getSelectedMotorOnce()
            val serial = (motor?.serialNumber?.takeIf { it.isNotBlank() } ?: settings.deviceSerial).trim()
            if (serial.length < 6) {
                emitCommandFeedback("Kode perangkat belum diatur.", isError = true)
                return@launch
            }
            if (!repository.canAttemptBleConnect()) {
                emitCommandFeedback("Aktifkan Bluetooth & izin Perangkat Terdekat terlebih dahulu.", isError = true)
                return@launch
            }
            transientState.update {
                it.copy(connectionState = ConnectionBannerState.Sending("Menyambungkan Bluetooth..."))
            }
            val ok = repository.connectBleAuto(serial, timeoutMs = 5000L)
            if (ok) {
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
            } else {
                transientState.update {
                    it.copy(
                        connectionState = ConnectionBannerState.Offline(
                            "Perangkat tidak ditemukan di dekat HP. Pastikan Bluetooth aktif."
                        )
                    )
                }
                emitCommandFeedback("Perangkat Bluetooth tidak merespons.", isError = true)
            }
        }
    }

    @Volatile
    private var lastAppUpdateCheckAtMs: Long = 0L

    fun dismissAppUpdateBanner() {
        val tag = transientState.value.availableAppUpdate?.tagName.orEmpty()
        transientState.update { it.copy(appUpdateBannerDismissed = true) }
        if (tag.isNotBlank()) {
            viewModelScope.launch {
                repository.updateDismissedAppUpdateTag(tag)
            }
        }
    }

    fun dismissFirmwareUpdateBanner() {
        val fw = uiState.value.availableFirmwareUpdate
        val key = fw?.let { "${it.variant.name}:${it.targetVersion}" }.orEmpty()
        transientState.update { it.copy(firmwareUpdateBannerDismissed = true) }
        if (key.isNotBlank()) {
            viewModelScope.launch {
                repository.updateDismissedFirmwareUpdateKey(key)
            }
        }
    }

    fun refreshAppUpdateSilently(force: Boolean = false) {
        val nowMs = System.currentTimeMillis()
        if (!force && transientState.value.latestOnlineRelease != null && (nowMs - lastAppUpdateCheckAtMs) < 60_000L) {
            return
        }
        lastAppUpdateCheckAtMs = nowMs
        viewModelScope.launch {
            val res = id.sarama.autora.network.GitHubReleaseChecker.checkLatestRelease(
                id.sarama.autora.BuildConfig.VERSION_NAME
            )
            when (res) {
                is id.sarama.autora.network.ReleaseCheckResult.UpdateAvailable -> {
                    val isStrictlyNewerApp = id.sarama.autora.network.GitHubReleaseChecker.isNewerVersion(
                        res.release.normalizedVersion,
                        id.sarama.autora.BuildConfig.VERSION_NAME
                    )
                    val hasTrustedApk = isStrictlyNewerApp && res.release.apkDownloadUrl?.let {
                        id.sarama.autora.network.ApkUpdateInstaller.isTrustedApkDownloadUrl(it)
                    } == true
                    transientState.update {
                        val isNewTag = it.availableAppUpdate?.tagName != res.release.tagName
                        val hasNewerFwOnline = res.release.firmwareVersions.isNotEmpty() && (
                            it.latestOnlineRelease == null ||
                                id.sarama.autora.network.GitHubReleaseChecker.hasNewerFirmwareThan(
                                    res.release,
                                    it.latestOnlineRelease
                                )
                            )
                        val mergedLatest = if (res.release.firmwareVersions.isNotEmpty() || it.latestOnlineRelease == null) {
                            res.release
                        } else {
                            res.release.copy(firmwareVersions = it.latestOnlineRelease.firmwareVersions)
                        }
                        it.copy(
                            latestOnlineRelease = mergedLatest,
                            availableAppUpdate = if (hasTrustedApk) res.release else null,
                            appUpdateBannerDismissed = when {
                                !hasTrustedApk -> true
                                isNewTag -> false
                                else -> it.appUpdateBannerDismissed
                            },
                            firmwareUpdateBannerDismissed = if (hasNewerFwOnline) false else it.firmwareUpdateBannerDismissed
                        )
                    }
                }
                is id.sarama.autora.network.ReleaseCheckResult.UpToDate -> {
                    transientState.update {
                        val hasNewerFwOnline = res.release.firmwareVersions.isNotEmpty() && (
                            it.latestOnlineRelease == null ||
                                id.sarama.autora.network.GitHubReleaseChecker.hasNewerFirmwareThan(
                                    res.release,
                                    it.latestOnlineRelease
                                )
                            )
                        val mergedLatest = if (res.release.firmwareVersions.isNotEmpty() || it.latestOnlineRelease == null) {
                            res.release
                        } else {
                            res.release.copy(firmwareVersions = it.latestOnlineRelease.firmwareVersions)
                        }
                        it.copy(
                            latestOnlineRelease = mergedLatest,
                            availableAppUpdate = null,
                            appUpdateBannerDismissed = true,
                            firmwareUpdateBannerDismissed = if (hasNewerFwOnline) false else it.firmwareUpdateBannerDismissed
                        )
                    }
                }
                is id.sarama.autora.network.ReleaseCheckResult.Error -> Unit
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        if (starterPressAttempted || transientState.value.isStarterPressed) {
            val repo = repository
            kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
                runCatching {
                    repo.executeAction(
                        action = MotorAction.STARTER_RELEASE,
                        overrideTimeoutMs = 900,
                        allowMdnsFallback = false
                    )
                }
            }
        }
        if (!id.sarama.autora.service.MotorDiscoveryService.isRunning && !repository.hasActiveHomeWidgets()) {
            repository.disconnectWebSocket("ViewModel cleared")
            // Menutup layar aplikasi tidak boleh memutus kendaraan yang mesinnya sedang hidup
            if (!transientState.value.ignitionOn) repository.disconnectBle()
        }
    }

    class Factory(private val repository: WifiMotorRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return WifiMotorViewModel(repository) as T
        }
    }

    companion object {
        internal const val DISCONNECT_FAILURE_THRESHOLD = 1
        const val MIN_RSSI_THRESHOLD_DBM = -77
        const val MAX_RSSI_THRESHOLD_DBM = -47
        const val DEFAULT_RSSI_THRESHOLD_DBM = -65
        const val RSSI_STEP_DBM = 3
        const val JARAK_COOLDOWN_MS = 450L
        const val FIND_MOTOR_COOLDOWN_MS = 1400L
        const val SEAT_COOLDOWN_MS = 1300L
        const val TOGGLE_COOLDOWN_MS = 380L
        const val MAX_LOCK_ATTEMPTS = 5
        const val LOCKOUT_DURATION_MS = 30_000L

        fun stepRssiThreshold(currentDbm: Int, isIncrease: Boolean): Int {
            val delta = if (isIncrease) -RSSI_STEP_DBM else RSSI_STEP_DBM
            return (currentDbm + delta).coerceIn(MIN_RSSI_THRESHOLD_DBM, MAX_RSSI_THRESHOLD_DBM)
        }

        fun estimateMetersFromRssi(dbm: Int): Float {
            val exp = (-52f - dbm.toFloat()) / 25f
            return 10.0.pow(exp.toDouble()).toFloat().coerceIn(0.3f, 35.0f)
        }

        fun formatMeterEstimate(meters: Float): String {
            val tenths = (meters * 10f).roundToInt().coerceAtLeast(3)
            return if (tenths >= 95) {
                "~${(tenths + 5) / 10} m"
            } else {
                "~${tenths / 10},${tenths % 10} m"
            }
        }

        fun describeRssiThreshold(dbm: Int): String {
            val est = formatMeterEstimate(estimateMetersFromRssi(dbm))
            return when {
                dbm <= -74 -> "Sangat Jauh ($est)"
                dbm <= -68 -> "Jauh ($est)"
                dbm <= -59 -> "Ideal ($est)"
                dbm <= -51 -> "Dekat ($est)"
                else -> "Sangat Dekat ($est)"
            }
        }

        internal fun actionPulseIdFor(action: MotorAction): String? = when (action) {
            MotorAction.SEAT -> "seat"
            MotorAction.JARAK_PLUS -> "jarak_plus"
            MotorAction.JARAK_MIN -> "jarak_min"
            MotorAction.FIND_MOTOR -> "find_motor"
            MotorAction.DIRECT_START, MotorAction.ENGINE_START, MotorAction.CAR_ENGINE_START -> "direct_start"
            MotorAction.CAR_LOCK -> "car_lock"
            MotorAction.CAR_UNLOCK -> "car_unlock"
            else -> null
        }

        fun computeAutoReconnectDelayMs(attempt: Int): Long = when {
            attempt <= 1 -> 3_000L
            attempt == 2 -> 4_000L
            attempt == 3 -> 5_000L
            attempt == 4 -> 7_000L
            else -> 10_000L
        }
    }
}
