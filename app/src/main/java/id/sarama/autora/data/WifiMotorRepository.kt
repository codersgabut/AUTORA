package id.sarama.autora.data

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.SystemClock
import id.sarama.autora.network.DiscoveredHost
import id.sarama.autora.network.EspHandshakeConfig
import id.sarama.autora.network.EspHandshakeFetchResult
import id.sarama.autora.network.HapticHelper
import id.sarama.autora.network.IpScanProgress
import id.sarama.autora.network.LocalIpScanner
import id.sarama.autora.network.LocalNetworkSnapshot
import id.sarama.autora.network.MdnsDiscoveryHelper
import id.sarama.autora.network.ModuleSafety
import id.sarama.autora.network.MotorAlertNotifier
import id.sarama.autora.network.MotorBleClient
import id.sarama.autora.network.MotorCommandResult
import id.sarama.autora.network.MotorHttpClient
import id.sarama.autora.network.MotorWebSocketClient
import id.sarama.autora.network.NetworkValidator
import id.sarama.autora.network.OtaUploadResult
import id.sarama.autora.network.ParkingCaptureResult
import id.sarama.autora.network.ParkingLocationHelper
import id.sarama.autora.network.ProvisionResult
import id.sarama.autora.network.ProvisioningApInfo
import id.sarama.autora.network.RfRemoteStateSnapshot
import id.sarama.autora.network.UdpDiscoveryHelper
import id.sarama.autora.network.WsModuleEvent
import id.sarama.autora.widget.MotorWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

class WifiMotorRepository(
    private val context: Context,
    private val dao: WifiMotorDao,
    private val settingsStore: SettingsDataStore,
    private val httpClient: MotorHttpClient,
    private val ipScanner: LocalIpScanner,
    private val webSocketClient: MotorWebSocketClient = MotorWebSocketClient(context = context),
    private val bleClient: MotorBleClient = MotorBleClient(context),
    private val mdnsDiscovery: MdnsDiscoveryHelper = MdnsDiscoveryHelper(context),
    private val mdnsDiscoverOverride: (suspend (Long) -> DiscoveredHost?)? = null,
    private val udpDiscovery: UdpDiscoveryHelper = UdpDiscoveryHelper(context),
    private val udpDiscoverOverride: (suspend (LocalNetworkSnapshot, Long) -> List<DiscoveredHost>)? = null
) {
    internal val appContext: Context
        get() = context.applicationContext

    private val bookkeepingScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val motorsFlow: Flow<List<MotorEntity>> = dao.observeMotors().map { list ->
        list.map { it.withDecryptedSerial() }
    }
    val selectedMotorFlow: Flow<MotorEntity?> = dao.observeSelectedMotor().map { it?.withDecryptedSerial() }
    val settingsFlow: Flow<AppSettings> = settingsStore.settingsFlow
    val wsEvents: Flow<WsModuleEvent> = merge(webSocketClient.events, bleClient.events)
        .onEach { if (it is WsModuleEvent.StatusPush) lastModuleSafety = ModuleSafety.from(it) }

    /** Setelan anti-begal terakhir dari modul, untuk peringatan saat sambungan putus. */
    @Volatile
    var lastModuleSafety: ModuleSafety = ModuleSafety()
        private set

    private val _commandEvents = MutableSharedFlow<MotorCommandEvent>(extraBufferCapacity = 32)
    val commandEvents: SharedFlow<MotorCommandEvent> = _commandEvents.asSharedFlow()

    private val _autoSwitchedVehicleEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val autoSwitchedVehicleEvents: SharedFlow<String> = _autoSwitchedVehicleEvents.asSharedFlow()

    private val _liveSnapshot = MutableStateFlow(LiveMotorButtonSnapshot())
    val liveSnapshot: StateFlow<LiveMotorButtonSnapshot> = _liveSnapshot.asStateFlow()

    @Volatile
    private var cachedHapticEnabled: Boolean = true

    @Volatile
    private var cachedSettings: AppSettings? = null

    @Volatile
    private var cachedSelectedMotor: MotorEntity? = null

    @Volatile
    private var hasCachedSelectedMotor: Boolean = false

    private val commandRunner = WifiMotorCommandRunner(
        httpClient = httpClient,
        ipScanner = ipScanner,
        webSocketClient = webSocketClient,
        bleClient = bleClient,
        settingsStore = settingsStore,
        bookkeepingScope = bookkeepingScope,
        liveSnapshot = _liveSnapshot,
        commandEvents = _commandEvents,
        resolveTarget = ::resolveTarget,
        triggerInstantActionFeedback = ::triggerInstantActionFeedback,
        discoverUdpModule = { timeout -> discoverUdpModule(snapshot = null, timeoutMs = timeout) },
        discoverMdnsModule = ::discoverMdnsModule,
        updateActiveIpAndPort = ::updateActiveIpAndPort,
        triggerVibrationAlertNotification = ::triggerVibrationAlertNotification,
        persistDetectedHandshake = ::persistDetectedHandshake
    )

    @Volatile
    var isOtaInProgress: Boolean = false
        private set

    fun isCommandPipelineBusy(): Boolean = commandRunner.isCommandPipelineBusy()

    init {
        bookkeepingScope.launch {
            settingsFlow.collect { latest ->
                cachedSettings = latest
                cachedHapticEnabled = latest.hapticEnabled
                HapticHelper.isHapticEnabled = latest.hapticEnabled
            }
        }
        bookkeepingScope.launch {
            selectedMotorFlow.collect { latestMotor ->
                cachedSelectedMotor = latestMotor
                hasCachedSelectedMotor = true
            }
        }
        // Real-time repository-level WebSocket + BLE 5.0 status collector: keeps liveSnapshot & Home Screen widget
        // synced instantaneously when RF Remote / physical key / vibration sensor / AUX timers change state.
        bookkeepingScope.launch {
            wsEvents.collect { event ->
                if (event is WsModuleEvent.StatusPush && event.parsedStatus != null) {
                    val parsed = event.parsedStatus
                    val prev = _liveSnapshot.value
                    val nextIgnition = if (parsed.alarmHidesState) false else parsed.ignitionOn
                    val nextLockAman = if (parsed.alarmHidesState) true else parsed.lockModeAman
                    val nextEngine = when {
                        parsed.vehicleType == "car" -> parsed.engineRunning
                        !nextIgnition -> false
                        event.engineOn != null -> event.engineOn
                        else -> prev.engineStartedInCycle
                    }
                    publishLiveSnapshot(
                        ignitionOn = nextIgnition,
                        lockModeAman = nextLockAman,
                        remoteFisikOn = if (parsed.hasExtendedRemote) parsed.remoteOn else prev.remoteFisikOn,
                        engineStartedInCycle = nextEngine,
                        parsedStatus = parsed
                    )
                    if (event.starterCrankMs != null || event.fuelPumpDelayMs != null) {
                        val current = cachedSettings
                        val nextCrank = (event.starterCrankMs ?: current?.starterCrankMs ?: AppSettings.DEFAULT_STARTER_CRANK_MS)
                            .coerceIn(AppSettings.MIN_STARTER_CRANK_MS, AppSettings.MAX_STARTER_CRANK_MS)
                        val nextPump = (event.fuelPumpDelayMs ?: current?.fuelPumpDelayMs ?: AppSettings.DEFAULT_FUEL_PUMP_DELAY_MS)
                            .coerceIn(AppSettings.MIN_FUEL_PUMP_DELAY_MS, AppSettings.MAX_FUEL_PUMP_DELAY_MS)
                        if (current == null || current.starterCrankMs != nextCrank || current.fuelPumpDelayMs != nextPump) {
                            cachedSettings = (current ?: runCatching { getSettingsOnce() }.getOrNull())?.copy(
                                starterCrankMs = nextCrank,
                                fuelPumpDelayMs = nextPump
                            )
                            runCatching { settingsStore.updateStarterCalibration(nextCrank, nextPump) }
                        }
                    }
                    if (parsed.triggerAlertVibration) {
                        val settings = cachedSettings ?: runCatching { getSettingsOnce() }.getOrNull()
                        val motorName = cachedSelectedMotor?.name
                            ?: runCatching { getSelectedMotorOnce()?.name }.getOrNull()
                            ?: context.getString(id.sarama.autora.R.string.widget_title)
                        if (settings != null) {
                            triggerVibrationAlertNotification(settings, motorName)
                        }
                        refreshWidgets(
                            overrideStatusText = "ALARM!",
                            overrideStatusColor = android.graphics.Color.parseColor("#FF6B6B")
                        )
                    }
                }
            }
        }
        // Observe every _liveSnapshot update (from WS push, HTTP command, or ViewModel) and push directly to widgets.
        bookkeepingScope.launch {
            var lastWidgetKey: String? = null
            _liveSnapshot.collect { snap ->
                val key = "${snap.updatedAtMs > 0L}:${snap.ignitionOn}:${snap.lockModeAman}:${snap.engineStartedInCycle}"
                if (snap.updatedAtMs > 0L && key != lastWidgetKey) {
                    lastWidgetKey = key
                    refreshWidgets()
                }
            }
        }
    }

    /**
     * Synchronous 0ms short light tactile vibration on tap
     * BEFORE any DataStore, Room, or network suspension.
     * Audio beep is focused exclusively on the ESP8266 motorcycle module.
     */
    fun triggerInstantActionFeedback(action: MotorAction) {
        if (action == MotorAction.STATUS || action == MotorAction.STARTER_RELEASE) return
        if (cachedHapticEnabled) {
            HapticHelper.vibrateTick(context, strong = false)
        }
    }

    fun triggerLightHaptic() {
        if (cachedHapticEnabled) {
            HapticHelper.vibrateTick(context, strong = false)
        }
    }

    fun publishLiveSnapshot(
        ignitionOn: Boolean,
        lockModeAman: Boolean,
        remoteFisikOn: Boolean,
        engineStartedInCycle: Boolean = _liveSnapshot.value.engineStartedInCycle,
        lastAction: MotorAction? = _liveSnapshot.value.lastAction,
        parsedStatus: id.sarama.autora.network.ModuleStatusBits? = null
    ) {
        val normalizedEngine = if (ignitionOn || parsedStatus?.vehicleType == "car") {
            if (parsedStatus?.vehicleType == "car") parsedStatus.engineRunning else engineStartedInCycle
        } else {
            false
        }
        val prev = _liveSnapshot.value
        val carPayload = parsedStatus?.takeIf { it.vehicleType == "car" }
        val nextAcOn = carPayload?.acOn ?: prev.acOn
        val nextDoorsLocked = carPayload?.doorsLocked ?: prev.doorsLocked
        val nextHazardOn = if (parsedStatus != null && (parsedStatus.vehicleType == "car" || parsedStatus.hasHazardField)) {
            parsedStatus.hazardOn
        } else {
            prev.hazardOn
        }
        val nextAlarmDoor = carPayload?.alarmDoor ?: prev.alarmDoor
        val nextAlarmBrake = carPayload?.alarmBrake ?: prev.alarmBrake
        val nextAlarmBrakeRinging = carPayload?.alarmBrakeRinging ?: prev.alarmBrakeRinging
        val nextHandbrakeOn = carPayload?.handbrakeOn ?: prev.handbrakeOn
        val nextAutoLockRemOn = carPayload?.autoLockRemOn ?: prev.autoLockRemOn
        val nextAntiBegalOn = carPayload?.antiBegalOn ?: prev.antiBegalOn
        val nextRemoteStartAllowed = carPayload?.remoteStartAllowed ?: prev.remoteStartAllowed
        val nextHijackStage = carPayload?.hijackStage ?: prev.hijackStage
        val nextImmoCutActive = carPayload?.immoCutActive ?: prev.immoCutActive
        val nextIgnTamperActive = carPayload?.ignTamperActive ?: prev.ignTamperActive
        val nextDetectedType = parsedStatus?.vehicleType?.takeIf { it.isNotBlank() } ?: prev.detectedVehicleType
        val nextBatteryVolts = parsedStatus?.batteryVolts?.takeIf { it > 0f } ?: prev.batteryVolts

        if (prev.updatedAtMs > 0L &&
            prev.ignitionOn == ignitionOn &&
            prev.lockModeAman == lockModeAman &&
            prev.remoteFisikOn == remoteFisikOn &&
            prev.engineStartedInCycle == normalizedEngine &&
            prev.lastAction == lastAction &&
            prev.acOn == nextAcOn &&
            prev.doorsLocked == nextDoorsLocked &&
            prev.hazardOn == nextHazardOn &&
            prev.alarmDoor == nextAlarmDoor &&
            prev.alarmBrake == nextAlarmBrake &&
            prev.alarmBrakeRinging == nextAlarmBrakeRinging &&
            prev.handbrakeOn == nextHandbrakeOn &&
            prev.autoLockRemOn == nextAutoLockRemOn &&
            prev.antiBegalOn == nextAntiBegalOn &&
            prev.remoteStartAllowed == nextRemoteStartAllowed &&
            prev.hijackStage == nextHijackStage &&
            prev.immoCutActive == nextImmoCutActive &&
            prev.ignTamperActive == nextIgnTamperActive &&
            prev.detectedVehicleType == nextDetectedType &&
            prev.batteryVolts == nextBatteryVolts
        ) {
            return
        }
        _liveSnapshot.value = prev.copy(
            ignitionOn = ignitionOn,
            lockModeAman = lockModeAman,
            remoteFisikOn = remoteFisikOn,
            engineStartedInCycle = normalizedEngine,
            acOn = nextAcOn,
            doorsLocked = nextDoorsLocked,
            hazardOn = nextHazardOn,
            alarmDoor = nextAlarmDoor,
            alarmBrake = nextAlarmBrake,
            alarmBrakeRinging = nextAlarmBrakeRinging,
            handbrakeOn = nextHandbrakeOn,
            autoLockRemOn = nextAutoLockRemOn,
            antiBegalOn = nextAntiBegalOn,
            remoteStartAllowed = nextRemoteStartAllowed,
            hijackStage = nextHijackStage,
            immoCutActive = nextImmoCutActive,
            ignTamperActive = nextIgnTamperActive,
            detectedVehicleType = nextDetectedType,
            batteryVolts = nextBatteryVolts,
            lastAction = lastAction,
            updatedAtMs = System.currentTimeMillis()
        )
    }

    suspend fun ensureDefaultMotorsSeeded() {
        runCatching { settingsStore.reEncryptPlaintextSerialIfNeeded() }
        val removedPlaceholders = dao.deleteLegacySeededPlaceholders()
        val count = dao.getMotorCount()
        if (count == 0) {
            cachedSelectedMotor = null
            hasCachedSelectedMotor = true
            if (removedPlaceholders > 0) {
                refreshWidgets()
            }
        } else if (dao.getSelectedMotorOnce() == null) {
            dao.getFirstMotorOnce()?.let { first ->
                val decrypted = first.withDecryptedSerial().copy(isSelected = true)
                dao.selectMotor(first.id)
                cachedSelectedMotor = decrypted
                hasCachedSelectedMotor = true
                val isCar = GarageAutoSelector.isCarProfile(decrypted)
                settingsStore.updateLastVehicleProfileId(isCar = isCar, vehicleId = decrypted.id)
                cachedSettings = cachedSettings?.let {
                    if (isCar) it.copy(lastCarProfileId = decrypted.id) else it.copy(lastMotorProfileId = decrypted.id)
                }
                refreshWidgets()
            }
        }
    }

    suspend fun selectMotor(motor: MotorEntity) {
        selectMotorInternal(motor, disconnectBleLink = true)
    }

    /**
     * Beralih ke profil kendaraan yang baru saja tersambung lewat BLE tanpa memutus sambungan BLE tersebut.
     */
    suspend fun selectMotorKeepBle(motor: MotorEntity) {
        selectMotorInternal(motor, disconnectBleLink = false, alignVehicleMode = true)
        _autoSwitchedVehicleEvents.tryEmit(motor.name)
    }

    /**
     * Beralih ke profil kendaraan yang terverifikasi otomatis lewat Wi-Fi/Hotspot tanpa campur tangan pengguna.
     */
    suspend fun selectMotorAutoMatchedOverWifi(motor: MotorEntity, ip: String, port: Int) {
        val cleanIp = ip.trim()
        val updated = if (motor.ipAddress != cleanIp || motor.port != port) {
            val copy = motor.copy(ipAddress = cleanIp, port = port)
            dao.updateMotor(copy.withEncryptedSerial())
            copy
        } else {
            motor
        }
        selectMotorInternal(updated, disconnectBleLink = true, alignVehicleMode = true)
        _autoSwitchedVehicleEvents.tryEmit(updated.name)
    }

    private suspend fun selectMotorInternal(
        motor: MotorEntity,
        disconnectBleLink: Boolean,
        alignVehicleMode: Boolean = false
    ) {
        val cleanIp = motor.ipAddress.trim()
        val cleanSerial = motor.serialNumber.trim()
        val updatedMotor = motor.copy(isSelected = true, ipAddress = cleanIp, serialNumber = cleanSerial)
        val isCar = GarageAutoSelector.isCarProfile(updatedMotor)
        dao.selectMotor(motor.id)
        cachedSelectedMotor = updatedMotor
        hasCachedSelectedMotor = true
        settingsStore.updateMotorConnectionSettings(
            ip = cleanIp,
            port = motor.port,
            serial = cleanSerial
        )
        settingsStore.updateLastVehicleProfileId(isCar = isCar, vehicleId = motor.id)
        val currentMode = (cachedSettings ?: settingsStore.getSettingsOnce()).vehicleMode
        val alignedMode = if (alignVehicleMode && currentMode != VehicleMode.AUTO && (currentMode == VehicleMode.CAR) != isCar) {
            val targetMode = if (isCar) VehicleMode.CAR else VehicleMode.MOTOR
            settingsStore.updateVehicleMode(targetMode)
            targetMode
        } else {
            currentMode
        }
        cachedSettings = cachedSettings?.let { prev ->
            val withConn = prev.copy(
                activeIp = cleanIp,
                activePort = motor.port,
                deviceSerial = cleanSerial,
                vehicleMode = alignedMode
            )
            if (isCar) withConn.copy(lastCarProfileId = motor.id) else withConn.copy(lastMotorProfileId = motor.id)
        }
        webSocketClient.updateSerial(cleanSerial)
        webSocketClient.disconnect("Motor switched", clearTarget = false)
        if (disconnectBleLink) {
            bleClient.disconnect()
        }
        _liveSnapshot.value = LiveMotorButtonSnapshot()
        refreshWidgets()
    }

    /** Sambungan Bluetooth hanya perlu diputus bila modulnya memang berbeda. */
    private fun dropBleIfSerialChanged(oldSerial: String?, newSerial: String) {
        if (!oldSerial?.trim().equals(newSerial.trim(), ignoreCase = true)) bleClient.disconnect()
    }

    suspend fun saveMotor(motor: MotorEntity, makeActive: Boolean = false): Boolean {
        val cleanMotor = motor.copy(
            ipAddress = motor.ipAddress.trim(),
            serialNumber = motor.serialNumber.trim()
        )
        val previousActive = getSelectedMotorOnce()
        val encryptedForDb = cleanMotor.withEncryptedSerial()
        val savedId = if (cleanMotor.id == 0L) {
            dao.insertMotor(encryptedForDb)
        } else {
            dao.updateMotor(encryptedForDb)
            cleanMotor.id
        }
        var connectionChanged = false
        if (makeActive || cleanMotor.isSelected) {
            val switchedMotor = previousActive == null || previousActive.id != savedId
            val connectionFieldsChanged = switchedMotor ||
                previousActive.ipAddress.trim() != cleanMotor.ipAddress ||
                previousActive.port != cleanMotor.port ||
                previousActive.serialNumber.trim() != cleanMotor.serialNumber

            dao.selectMotor(savedId)
            val savedActive = cleanMotor.copy(id = savedId, isSelected = true)
            cachedSelectedMotor = savedActive
            hasCachedSelectedMotor = true
            val isCar = GarageAutoSelector.isCarProfile(savedActive)
            settingsStore.updateLastVehicleProfileId(isCar = isCar, vehicleId = savedId)
            cachedSettings = cachedSettings?.let { prev ->
                if (isCar) prev.copy(lastCarProfileId = savedId) else prev.copy(lastMotorProfileId = savedId)
            }
            if (connectionFieldsChanged) {
                connectionChanged = true
                settingsStore.updateMotorConnectionSettings(
                    ip = cleanMotor.ipAddress,
                    port = cleanMotor.port,
                    serial = cleanMotor.serialNumber
                )
                cachedSettings = cachedSettings?.copy(
                    activeIp = cleanMotor.ipAddress,
                    activePort = cleanMotor.port,
                    deviceSerial = cleanMotor.serialNumber
                )
                webSocketClient.updateSerial(cleanMotor.serialNumber)
                webSocketClient.disconnect("Motor serial updated", clearTarget = false)
                dropBleIfSerialChanged(previousActive?.serialNumber, cleanMotor.serialNumber)
                _liveSnapshot.value = LiveMotorButtonSnapshot()
            }
        }
        refreshWidgets()
        return connectionChanged
    }

    suspend fun exportEncryptedGarageBackup(password: String): ByteArray {
        val currentSettings = settingsFlow.first()
        val vehicles = dao.getAllMotorsOnce().map { entity ->
            val plain = entity.withDecryptedSerial()
            GarageBackupVehicle(
                name = plain.name,
                brandModel = plain.brandModel,
                plateNumber = plain.plateNumber,
                category = plain.category,
                ipAddress = plain.ipAddress,
                port = plain.port,
                serialNumber = plain.serialNumber,
                isManualTransmission = plain.isManualTransmission,
                lastOilChangeDate = plain.lastOilChangeDate,
                lastOilChangeKm = plain.lastOilChangeKm,
                oilIntervalKm = plain.oilIntervalKm,
                oilIntervalMonths = plain.oilIntervalMonths,
                stnkDueDate = plain.stnkDueDate,
                serviceNotes = plain.serviceNotes,
                isSelected = plain.isSelected
            )
        }
        val payload = GarageBackupPayload(
            exportedAtMs = System.currentTimeMillis(),
            vehicles = vehicles,
            preferences = GarageBackupPreferences(
                vehicleMode = currentSettings.vehicleMode.name,
                themeMode = currentSettings.themeMode.name,
                motorTheme = currentSettings.motorTheme.name,
                carTheme = currentSettings.carTheme.name,
                hapticEnabled = currentSettings.hapticEnabled,
                autoNightSilenceEnabled = currentSettings.autoNightSilenceEnabled
            )
        )
        return kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            GarageBackupCodec.encode(payload, password)
        }
    }

    suspend fun restoreEncryptedGarageBackup(bytes: ByteArray, password: String): GarageBackupDecodeResult {
        val decoded = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            GarageBackupCodec.decode(bytes, password)
        }
        if (decoded !is GarageBackupDecodeResult.Success) return decoded

        val payload = decoded.payload
        val existingList = dao.getAllMotorsOnce().map { it.withDecryptedSerial() }.toMutableList()
        var anySelectedAfter = existingList.any { it.isSelected }

        payload.vehicles.forEach { bv ->
            val normSerial = bv.serialNumber.trim().uppercase()
            val match = existingList.firstOrNull { existing ->
                val exSerial = existing.serialNumber.trim().uppercase()
                if (normSerial.isNotEmpty() && exSerial.isNotEmpty()) {
                    exSerial == normSerial
                } else {
                    existing.name.trim().equals(bv.name.trim(), ignoreCase = true) &&
                        existing.plateNumber.trim().equals(bv.plateNumber.trim(), ignoreCase = true)
                }
            }
            val safeIp = bv.ipAddress.trim().takeIf { NetworkValidator.isPrivateLanIp(it) } ?: "192.168.43.100"
            val safePort = bv.port.takeIf { NetworkValidator.isValidPort(it) } ?: 80
            if (match != null) {
                val merged = match.copy(
                    name = bv.name,
                    brandModel = bv.brandModel.ifBlank { match.brandModel },
                    plateNumber = bv.plateNumber,
                    category = bv.category,
                    ipAddress = safeIp,
                    port = safePort,
                    serialNumber = bv.serialNumber.trim().ifBlank { match.serialNumber },
                    isManualTransmission = bv.isManualTransmission,
                    lastOilChangeDate = bv.lastOilChangeDate,
                    lastOilChangeKm = bv.lastOilChangeKm,
                    oilIntervalKm = bv.oilIntervalKm,
                    oilIntervalMonths = bv.oilIntervalMonths,
                    stnkDueDate = bv.stnkDueDate,
                    serviceNotes = bv.serviceNotes
                )
                dao.updateMotor(merged.withEncryptedSerial())
            } else {
                val selectNew = !anySelectedAfter && bv.isSelected
                val inserted = MotorEntity(
                    name = bv.name,
                    brandModel = bv.brandModel.ifBlank { bv.category },
                    plateNumber = bv.plateNumber,
                    category = bv.category,
                    ipAddress = safeIp,
                    port = safePort,
                    serialNumber = bv.serialNumber.trim(),
                    isManualTransmission = bv.isManualTransmission,
                    hasAlarmModule = false,
                    hasAutoStartModule = true,
                    lastOilChangeDate = bv.lastOilChangeDate,
                    lastOilChangeKm = bv.lastOilChangeKm,
                    oilIntervalKm = bv.oilIntervalKm,
                    oilIntervalMonths = bv.oilIntervalMonths,
                    stnkDueDate = bv.stnkDueDate,
                    serviceNotes = bv.serviceNotes,
                    isSelected = selectNew
                )
                val newId = dao.insertMotor(inserted.withEncryptedSerial())
                existingList.add(inserted.copy(id = newId))
                if (selectNew) anySelectedAfter = true
            }
        }

        if (!anySelectedAfter && existingList.isNotEmpty()) {
            dao.selectMotor(existingList.first().id)
        }

        // Restore non-secret UI/appearance preferences only (never PIN/Pattern/PhoneKey)
        val p = payload.preferences
        settingsStore.updateVehicleMode(VehicleMode.fromStored(p.vehicleMode))
        settingsStore.updateThemeMode(AppThemeMode.fromStored(p.themeMode))
        if (p.motorTheme.isNotBlank()) {
            settingsStore.updateMotorTheme(id.sarama.autora.ui.theme.MotorCockpitTheme.fromStored(p.motorTheme))
        }
        if (p.carTheme.isNotBlank()) {
            settingsStore.updateCarTheme(id.sarama.autora.ui.theme.CarCockpitTheme.fromStored(p.carTheme))
        }
        settingsStore.updateHaptic(p.hapticEnabled)
        settingsStore.updateAutoNightSilenceEnabled(p.autoNightSilenceEnabled)
        refreshWidgets()
        return decoded
    }

    suspend fun deleteMotor(motorId: Long, photoPath: String = "") {
        LocalPhotoHelper.deletePhotoFile(photoPath)
        dao.deleteMotorById(motorId)
        val remaining = dao.getSelectedMotorOnce()?.withDecryptedSerial()
        if (remaining == null) {
            if (dao.getMotorCount() > 0) {
                dao.getFirstMotorOnce()?.let { fallback ->
                    dao.selectMotor(fallback.id)
                }
            }
            val activeAfterDelete = dao.getSelectedMotorOnce()?.withDecryptedSerial()
            cachedSelectedMotor = activeAfterDelete
            hasCachedSelectedMotor = true
            if (activeAfterDelete != null) {
                val cleanIp = activeAfterDelete.ipAddress.trim()
                val cleanSerial = activeAfterDelete.serialNumber.trim()
                settingsStore.updateMotorConnectionSettings(
                    ip = cleanIp,
                    port = activeAfterDelete.port,
                    serial = cleanSerial
                )
                cachedSettings = cachedSettings?.copy(
                    activeIp = cleanIp,
                    activePort = activeAfterDelete.port,
                    deviceSerial = cleanSerial
                )
                webSocketClient.updateSerial(cleanSerial)
                webSocketClient.disconnect("Motor deleted", clearTarget = false)
                bleClient.disconnect()
                _liveSnapshot.value = LiveMotorButtonSnapshot()
            } else {
                settingsStore.updateDeviceSerial("")
                cachedSettings = cachedSettings?.copy(deviceSerial = "")
                webSocketClient.updateSerial("")
                webSocketClient.disconnect("All motors deleted", clearTarget = true)
                bleClient.disconnect()
                _liveSnapshot.value = LiveMotorButtonSnapshot()
            }
        } else {
            cachedSelectedMotor = remaining
            hasCachedSelectedMotor = true
        }
        refreshWidgets()
    }

    suspend fun updateActiveIpAndPort(ip: String, port: Int) {
        val cleanIp = ip.trim()
        settingsStore.updateIpAndPort(cleanIp, port)
        cachedSettings = cachedSettings?.copy(activeIp = cleanIp, activePort = port)
        val current = getSelectedMotorOnce()
        if (current != null && (current.ipAddress != cleanIp || current.port != port)) {
            val updated = current.copy(ipAddress = cleanIp, port = port)
            dao.updateMotor(updated.withEncryptedSerial())
            cachedSelectedMotor = updated
            hasCachedSelectedMotor = true
        }
        refreshWidgets()
    }

    suspend fun updateAutoIpMode(enabled: Boolean) {
        if (cachedSettings?.autoIpMode == enabled) return
        cachedSettings = cachedSettings?.copy(autoIpMode = enabled)
        settingsStore.updateAutoIpMode(enabled)
    }

    suspend fun updateDeviceSerial(serial: String) {
        val clean = serial.trim()
        settingsStore.updateDeviceSerial(clean)
        cachedSettings = cachedSettings?.copy(deviceSerial = clean)
        val current = getSelectedMotorOnce()
        val oldSerial = current?.serialNumber
        if (current != null && current.serialNumber != clean) {
            val updated = current.copy(serialNumber = clean)
            dao.updateMotor(updated.withEncryptedSerial())
            cachedSelectedMotor = updated
            hasCachedSelectedMotor = true
        }
        webSocketClient.updateSerial(clean)
        webSocketClient.disconnect("Serial changed", clearTarget = false)
        dropBleIfSerialChanged(oldSerial, clean)
    }

    suspend fun updateAppPin(pin: String, requireOnLaunch: Boolean) {
        val storedPin = LocalCryptoHelper.hashPinIfNeeded(pin)
        val hasPin = LocalCryptoHelper.isValidStoredPin(storedPin)
        val hasPattern = cachedSettings?.hasAppPattern == true
        val effectiveRequire = if (!hasPin) {
            if (hasPattern) (cachedSettings?.requireAppPin ?: false) else false
        } else {
            requireOnLaunch
        }
        val nextPreferred = when {
            !hasPin && hasPattern -> AppLockMethod.PATTERN
            hasPin && !hasPattern -> AppLockMethod.PIN
            else -> cachedSettings?.preferredLockMethod ?: AppLockMethod.PIN
        }
        cachedSettings = cachedSettings?.copy(
            appPin = storedPin,
            requireAppPin = effectiveRequire,
            preferredLockMethod = nextPreferred
        )
        settingsStore.updateAppPin(storedPin, requireOnLaunch)
    }

    suspend fun updateAppPattern(pattern: String, requireOnLaunch: Boolean) {
        val storedPattern = LocalCryptoHelper.hashPatternIfNeeded(pattern)
        val validPattern = LocalCryptoHelper.isValidStoredPattern(storedPattern)
        val hasPin = cachedSettings?.hasAppPin == true
        val effectiveRequire = if (!validPattern) {
            if (hasPin) (cachedSettings?.requireAppPin ?: false) else false
        } else {
            requireOnLaunch
        }
        val nextPreferred = when {
            validPattern -> AppLockMethod.PATTERN
            hasPin -> AppLockMethod.PIN
            else -> AppLockMethod.PIN
        }
        cachedSettings = cachedSettings?.copy(
            appPattern = storedPattern,
            requireAppPin = effectiveRequire,
            preferredLockMethod = nextPreferred
        )
        settingsStore.updateAppPattern(storedPattern, requireOnLaunch)
    }

    suspend fun updateRequireAppPin(enabled: Boolean) {
        cachedSettings = cachedSettings?.copy(requireAppPin = enabled)
        settingsStore.updateRequireAppPin(enabled)
    }

    suspend fun updateFingerprintUnlock(enabled: Boolean) {
        cachedSettings = cachedSettings?.copy(fingerprintUnlockEnabled = enabled)
        settingsStore.updateFingerprintUnlock(enabled)
    }

    suspend fun updateFingerprintMotorControlEnabled(enabled: Boolean) {
        cachedSettings = cachedSettings?.copy(fingerprintMotorControlEnabled = enabled)
        settingsStore.updateFingerprintMotorControlEnabled(enabled)
    }

    suspend fun updateAutoLockDelay(delay: AutoLockDelay) {
        cachedSettings = cachedSettings?.copy(autoLockDelay = delay)
        settingsStore.updateAutoLockDelay(delay)
    }

    suspend fun updateFirstRunSetupCompleted(completed: Boolean) {
        cachedSettings = cachedSettings?.copy(firstRunSetupCompleted = completed)
        settingsStore.updateFirstRunSetupCompleted(completed)
    }

    suspend fun updateAutoStart(enabled: Boolean) {
        if (cachedSettings?.autoStartEnabled == enabled) return
        cachedSettings = cachedSettings?.copy(autoStartEnabled = enabled)
        settingsStore.updateAutoStart(enabled)
    }

    suspend fun updateSilenceMode(enabled: Boolean) {
        if (cachedSettings?.silenceMode == enabled) return
        cachedSettings = cachedSettings?.copy(silenceMode = enabled)
        settingsStore.updateSilenceMode(enabled)
    }

    suspend fun updateAutoNightSilenceEnabled(enabled: Boolean) {
        if (cachedSettings?.autoNightSilenceEnabled == enabled) return
        cachedSettings = cachedSettings?.copy(autoNightSilenceEnabled = enabled)
        settingsStore.updateAutoNightSilenceEnabled(enabled)
    }

    suspend fun updateVoiceCommandEnabled(enabled: Boolean) {
        if (cachedSettings?.voiceCommandEnabled == enabled) return
        cachedSettings = cachedSettings?.copy(voiceCommandEnabled = enabled)
        settingsStore.updateVoiceCommandEnabled(enabled)
    }

    suspend fun updateVoiceReplyTtsEnabled(enabled: Boolean) {
        if (cachedSettings?.voiceReplyTtsEnabled == enabled) return
        cachedSettings = cachedSettings?.copy(voiceReplyTtsEnabled = enabled)
        settingsStore.updateVoiceReplyTtsEnabled(enabled)
    }

    suspend fun updateVibrationSensorEnabled(enabled: Boolean) {
        if (cachedSettings?.vibrationSensorEnabled == enabled) return
        cachedSettings = cachedSettings?.copy(vibrationSensorEnabled = enabled)
        settingsStore.updateVibrationSensorEnabled(enabled)
    }

    suspend fun updateHaptic(enabled: Boolean) {
        cachedHapticEnabled = enabled
        HapticHelper.isHapticEnabled = enabled
        if (enabled) {
            HapticHelper.vibrateTick(context, strong = false, force = true)
        }
        if (cachedSettings?.hapticEnabled == enabled) return
        cachedSettings = cachedSettings?.copy(hapticEnabled = enabled)
        settingsStore.updateHaptic(enabled)
    }

    fun isSystemDarkMode(): Boolean {
        return (context.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES
    }

    suspend fun updateThemeMode(mode: AppThemeMode) {
        cachedSettings = cachedSettings?.copy(
            themeMode = mode,
            darkTheme = when (mode) {
                AppThemeMode.DARK -> true
                AppThemeMode.LIGHT -> false
                AppThemeMode.SYSTEM -> isSystemDarkMode()
            }
        )
        settingsStore.updateThemeMode(mode)
    }

    suspend fun updateVehicleMode(mode: VehicleMode): VehicleModeSwitchOutcome {
        val currentSelected = getSelectedMotorOnce()
        if (currentSelected != null) {
            val currentIsCar = GarageAutoSelector.isCarProfile(currentSelected)
            settingsStore.updateLastVehicleProfileId(isCar = currentIsCar, vehicleId = currentSelected.id)
            cachedSettings = cachedSettings?.let { prev ->
                if (currentIsCar) prev.copy(lastCarProfileId = currentSelected.id)
                else prev.copy(lastMotorProfileId = currentSelected.id)
            }
        }
        cachedSettings = cachedSettings?.copy(vehicleMode = mode)
        settingsStore.updateVehicleMode(mode)
        if (mode != VehicleMode.MOTOR && mode != VehicleMode.CAR) {
            return VehicleModeSwitchOutcome()
        }
        val latestSettings = cachedSettings ?: settingsStore.getSettingsOnce()
        val allMotors = dao.getAllMotorsOnce().map { it.withDecryptedSerial() }
        val selection = GarageAutoSelector.selectTargetProfileForMode(
            targetMode = mode,
            motors = allMotors,
            currentSelected = currentSelected,
            lastMotorProfileId = latestSettings.lastMotorProfileId,
            lastCarProfileId = latestSettings.lastCarProfileId
        )
        val matched = selection.matched
        if (matched != null && !selection.alreadyMatched) {
            selectMotor(matched)
        }
        return VehicleModeSwitchOutcome(
            switchedProfile = matched?.takeIf { !selection.alreadyMatched },
            missingTargetProfile = selection.missingTargetProfile,
            targetIsCar = mode == VehicleMode.CAR
        )
    }

    suspend fun updateMotorTheme(theme: id.sarama.autora.ui.theme.MotorCockpitTheme) {
        cachedSettings = cachedSettings?.copy(motorTheme = theme)
        settingsStore.updateMotorTheme(theme)
    }

    suspend fun updateCarTheme(theme: id.sarama.autora.ui.theme.CarCockpitTheme) {
        cachedSettings = cachedSettings?.copy(carTheme = theme)
        settingsStore.updateCarTheme(theme)
    }

    suspend fun updateDismissedAppUpdateTag(tag: String) {
        val clean = tag.trim()
        cachedSettings = cachedSettings?.copy(dismissedAppUpdateTag = clean)
        settingsStore.updateDismissedAppUpdateTag(clean)
    }

    suspend fun updateDismissedFirmwareUpdateKey(key: String) {
        val clean = key.trim()
        cachedSettings = cachedSettings?.copy(dismissedFirmwareUpdateKey = clean)
        settingsStore.updateDismissedFirmwareUpdateKey(clean)
    }

    suspend fun sendRawCommand(rawCommand: String): MotorCommandResult {
        return commandRunner.sendRawCommand(rawCommand)
    }

    suspend fun updateValetModeEnabled(enabled: Boolean) {
        cachedSettings = cachedSettings?.copy(valetModeEnabled = enabled)
        settingsStore.updateValetModeEnabled(enabled)
    }

    fun hasLocationPermission(): Boolean = ParkingLocationHelper.hasLocationPermission(context)

    private suspend fun resolveEffectiveIsCarMode(
        currentSettings: AppSettings? = null
    ): Boolean {
        val settings = currentSettings ?: settingsStore.getSettingsOnce()
        val selectedMotor = dao.getSelectedMotorOnce()?.withDecryptedSerial()
        return VehicleMode.resolveEffective(
            preferred = settings.vehicleMode,
            motor = selectedMotor,
            liveVehicleType = _liveSnapshot.value.detectedVehicleType,
            deviceSerialFallback = settings.deviceSerial
        ) == VehicleMode.CAR
    }

    suspend fun captureAndSaveParkingSpot(
        note: String = "",
        onAccuracyUpdate: (Float) -> Unit = {}
    ): ParkingCaptureResult {
        val result = ParkingLocationHelper.captureAccurateLocation(
            context = context,
            maxAccuracyMeters = ParkingLocationHelper.TARGET_ACCURACY_METERS,
            onAccuracyUpdate = onAccuracyUpdate
        )
        if (result is ParkingCaptureResult.Locked) {
            val captured = result.location
            val currentSettings = settingsStore.getSettingsOnce()
            val selectedMotor = dao.getSelectedMotorOnce()?.withDecryptedSerial()
            val isCarMode = VehicleMode.resolveEffective(
                preferred = currentSettings.vehicleMode,
                motor = selectedMotor,
                liveVehicleType = _liveSnapshot.value.detectedVehicleType,
                deviceSerialFallback = currentSettings.deviceSerial
            ) == VehicleMode.CAR
            val defaultLabel = "Autora"
            val vehicleName = selectedMotor?.name?.takeIf { it.isNotBlank() } ?: defaultLabel
            val existingSpot = if (isCarMode) currentSettings.carParkingSpot else currentSettings.motorParkingSpot
            val (resolvedPhotoPath, stalePhotoToDelete) = ParkingLocationHelper.resolveParkingPhotoForNewFix(
                existingSpot = existingSpot,
                newLat = captured.latitude,
                newLng = captured.longitude
            )
            val spot = ParkingSpot(
                latitude = captured.latitude,
                longitude = captured.longitude,
                accuracyMeters = captured.accuracyMeters,
                savedAtMs = System.currentTimeMillis(),
                motorName = vehicleName,
                note = ParkingLocationHelper.resolveParkingNoteForNewFix(
                    explicitNote = note,
                    existingSpot = existingSpot,
                    newLat = captured.latitude,
                    newLng = captured.longitude
                ),
                photoPath = resolvedPhotoPath
            )
            settingsStore.saveParkingSpot(spot, isCarMode = isCarMode)
            if (!stalePhotoToDelete.isNullOrBlank()) {
                LocalPhotoHelper.deletePhotoFile(stalePhotoToDelete)
            }
        }
        return result
    }

    suspend fun updateParkingNote(note: String) =
        settingsStore.updateParkingNote(note, isCarMode = resolveEffectiveIsCarMode())

    suspend fun updateParkingPhoto(photoPath: String) {
        val isCarMode = resolveEffectiveIsCarMode()
        val currentSettings = settingsFlow.first()
        val previousPath = (if (isCarMode) currentSettings.carParkingSpot else currentSettings.motorParkingSpot)
            ?.photoPath.orEmpty()
        settingsStore.updateParkingPhoto(photoPath, isCarMode = isCarMode)
        if (previousPath.isNotBlank() && previousPath != photoPath.trim()) {
            LocalPhotoHelper.deletePhotoFile(previousPath)
        }
    }

    suspend fun clearParkingSpot() {
        val isCarMode = resolveEffectiveIsCarMode()
        val currentSettings = settingsFlow.first()
        val previousPath = (if (isCarMode) currentSettings.carParkingSpot else currentSettings.motorParkingSpot)
            ?.photoPath.orEmpty()
        settingsStore.clearParkingSpot(isCarMode = isCarMode)
        if (previousPath.isNotBlank()) {
            LocalPhotoHelper.deletePhotoFile(previousPath)
        }
    }

    fun inspectLocalNetwork(): LocalNetworkSnapshot = ipScanner.inspectLocalNetwork()

    suspend fun probeSingleHost(
        ip: String,
        port: Int,
        timeoutMs: Int = 450,
        isLastConnected: Boolean = false
    ): DiscoveredHost? = ipScanner.probeSingleHost(
        ip = ip,
        port = port,
        timeoutMs = timeoutMs,
        isLastConnected = isLastConnected
    )

    fun observeMdnsModules(): Flow<DiscoveredHost> = mdnsDiscovery.observeModules()

    /**
     * Verifies whether a candidate local IP hosts a live Sarama/ESP8266 module using the active 6-digit serial.
     */
    suspend fun verifyModuleStatus(
        ip: String,
        port: Int,
        timeoutMs: Int = 1100,
        isBackgroundPoll: Boolean = true
    ): MotorCommandResult {
        return executeAction(
            action = MotorAction.STATUS,
            triggerHaptic = false,
            overrideIp = ip,
            overridePort = port,
            overrideTimeoutMs = timeoutMs,
            allowMdnsFallback = false,
            isBackgroundPoll = isBackgroundPoll
        )
    }

    fun scanSubnet(
        subnetPrefix: String,
        port: Int,
        excludeIps: Set<String> = emptySet(),
        priorityIps: List<String> = emptyList(),
        lastConnectedIp: String = "",
        timeoutMs: Int = 300,
        fullHotspotSweep: Boolean = false
    ): Flow<IpScanProgress> = ipScanner.scanSubnet(
        subnetPrefix = subnetPrefix,
        port = port,
        excludeIps = excludeIps,
        priorityIps = priorityIps,
        lastConnectedIp = lastConnectedIp,
        timeoutMs = timeoutMs,
        fullHotspotSweep = fullHotspotSweep
    )

    private suspend fun resolveTarget(
        overrideIp: String? = null,
        overridePort: Int? = null
    ): ResolvedModuleTarget {
        val settings = getSettingsOnce()
        val motor = getSelectedMotorOnce()
        val targetIp = overrideIp ?: if (settings.autoIpMode) {
            settings.activeIp
        } else {
            motor?.ipAddress ?: settings.activeIp
        }
        val targetPort = overridePort ?: motor?.port ?: settings.activePort
        val targetSerial = motor?.serialNumber?.takeIf { it.isNotBlank() } ?: settings.deviceSerial
        val motorName = motor?.name ?: "Autora"
        return ResolvedModuleTarget(
            settings = settings,
            ip = targetIp,
            port = targetPort,
            serial = targetSerial,
            motorName = motorName
        )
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
    ): MotorCommandResult = commandRunner.executeAction(
        action = action,
        triggerHaptic = triggerHaptic,
        overrideIp = overrideIp,
        overridePort = overridePort,
        overrideTimeoutMs = overrideTimeoutMs,
        allowMdnsFallback = allowMdnsFallback,
        overrideSerial = overrideSerial,
        isBackgroundPoll = isBackgroundPoll
    )

    fun connectWebSocket(
        ip: String,
        wsPort: Int = MotorWebSocketClient.DEFAULT_WS_PORT,
        serialNumber: String
    ) {
        webSocketClient.connect(ip = ip, wsPort = wsPort, serialNumber = serialNumber)
    }

    fun disconnectWebSocket(reason: String = "Session closed", clearTarget: Boolean = true) {
        webSocketClient.disconnect(reason = reason, clearTarget = clearTarget)
    }

    fun suspendWebSocketForNetworkLoss(reason: String = "Wi-Fi/Hotspot terputus") {
        webSocketClient.suspendForNetworkLoss(reason = reason)
    }

    fun retryWebSocketNow(resetBackoff: Boolean = true): Boolean {
        return webSocketClient.retryNow(resetBackoff = resetBackoff)
    }

    fun pauseWebSocketAutoReconnect() {
        webSocketClient.pauseAutoReconnect()
    }

    fun resumeWebSocketAutoReconnect(retryImmediately: Boolean = true): Boolean {
        return webSocketClient.resumeAutoReconnect(retryImmediately)
    }

    fun isWebSocketConnectedNow(): Boolean = webSocketClient.isConnected()

    fun isBleConnectedAndAuthed(): Boolean = bleClient.isConnected && bleClient.isAuthenticated

    fun canAttemptBleConnect(): Boolean = bleClient.isBluetoothReady() && bleClient.hasBlePermissions()

    suspend fun connectBleAuto(serialNumber: String, timeoutMs: Long = 8500L, scanMs: Long? = null): Boolean {
        return bleClient.scanAndConnect(serialNumber = serialNumber, timeoutMs = timeoutMs, scanMs = scanMs)
    }

    suspend fun connectBleAutoAny(
        vehicles: List<MotorEntity>,
        preferredId: Long?,
        timeoutMs: Long = 8500L,
        scanMs: Long? = null
    ): MotorEntity? {
        val bleVehicles = vehicles.filter {
            it.serialNumber.trim().length >= 6 &&
                it.lastHandshakeJson.contains("ESP8266", ignoreCase = true) != true
        }
        if (bleVehicles.isEmpty()) return null
        val matchedId = bleClient.scanAndConnectAny(
            candidates = bleVehicles.map { it.id to it.serialNumber.trim() },
            preferredId = preferredId,
            timeoutMs = timeoutMs,
            scanMs = scanMs
        ) ?: return null
        return bleVehicles.firstOrNull { it.id == matchedId }
    }

    fun getKnownBleAddress(serialNumber: String): String? = bleClient.getKnownAddress(serialNumber)

    fun hasKnownBleAddress(serialNumber: String): Boolean = bleClient.hasKnownAddress(serialNumber)

    suspend fun connectBlePassive(serialNumber: String, timeoutMs: Long = 45_000L): Boolean =
        bleClient.connectPassive(serialNumber, timeoutMs)

    fun cancelBlePassive() {
        bleClient.cancelPassiveConnect()
    }

    fun disconnectBle() {
        bleClient.disconnect()
    }

    suspend fun discoverUdpModules(
        snapshot: LocalNetworkSnapshot? = null,
        timeoutMs: Long = UdpDiscoveryHelper.DEFAULT_TIMEOUT_MS,
        stopOnFirst: Boolean = false
    ): List<DiscoveredHost> {
        val net = snapshot ?: ipScanner.inspectLocalNetwork()
        udpDiscoverOverride?.let { return it(net, timeoutMs) }
        val lastIp = cachedSettings?.lastConnectedIp.orEmpty()
        return udpDiscovery.discoverModules(
            snapshot = net,
            timeoutMs = timeoutMs,
            lastConnectedIp = lastIp,
            stopOnFirst = stopOnFirst
        )
    }

    suspend fun discoverUdpModule(
        snapshot: LocalNetworkSnapshot? = null,
        timeoutMs: Long = UdpDiscoveryHelper.DEFAULT_TIMEOUT_MS
    ): DiscoveredHost? {
        return discoverUdpModules(
            snapshot = snapshot,
            timeoutMs = timeoutMs,
            stopOnFirst = true
        ).firstOrNull()
    }

    suspend fun discoverMdnsModule(timeoutMs: Long = 750L): DiscoveredHost? {
        mdnsDiscoverOverride?.let { return it(timeoutMs) }
        val discovered = mdnsDiscovery.discoverFirstModule(timeoutMs = timeoutMs) ?: return null
        return ipScanner.probeSingleHost(
            ip = discovered.ip,
            port = discovered.port,
            timeoutMs = 300,
            isLastConnected = false
        ) ?: discovered
    }

    fun isWebSocketConnectedTo(ip: String, wsPort: Int = MotorWebSocketClient.DEFAULT_WS_PORT): Boolean {
        return webSocketClient.isConnectedTo(ip, wsPort)
    }

    fun triggerVibrationAlertNotification(
        settings: AppSettings,
        motorName: String
    ) {
        MotorAlertNotifier.notifyVibrationAlert(
            context = context,
            motorName = motorName
        )
    }

    suspend fun performEspHandshake(): EspHandshakeFetchResult {
        val target = resolveTarget()
        val result = httpClient.fetchEspHandshake(
            ip = target.ip,
            port = target.port,
            serialNumber = target.serial
        )
        if (result is EspHandshakeFetchResult.Detected) {
            persistDetectedHandshake(result.config)
        }
        return result
    }

    suspend fun uploadOtaFirmware(
        firmwareBytes: ByteArray,
        fileName: String,
        onProgress: (Float) -> Unit
    ): OtaUploadResult {
        isOtaInProgress = true
        try {
            val target = resolveTarget()
            return httpClient.uploadOtaFirmware(
                ip = target.ip,
                port = target.port,
                serialNumber = target.serial,
                firmwareBytes = firmwareBytes,
                fileName = fileName,
                onProgress = onProgress
            )
        } finally {
            isOtaInProgress = false
        }
    }

    /** Hanya Bluetooth yang tersambung: perintah yang biasanya lewat Wi-Fi harus dikirim lewat jalur itu. */
    private fun usesBluetoothOnly(target: ResolvedModuleTarget): Boolean =
        isBleConnectedAndAuthed() && !webSocketClient.isConnectedTo(target.ip)

    private fun MotorCommandResult.Failure.asBluetoothFailure(): Throwable = IllegalStateException(
        if (isUnknownCommand) OLD_FIRMWARE_BLUETOOTH_MESSAGE else message
    )

    private var rfLearnSeenSlot = 0
    private var rfLearnSeenAtMs = 0L

    private fun rfLearnRemainingSec(slot: Int): Int {
        val nowMs = android.os.SystemClock.elapsedRealtime()
        if (slot != rfLearnSeenSlot) {
            rfLearnSeenSlot = slot
            rfLearnSeenAtMs = nowMs
        }
        return if (slot == 0) 0 else (15 - ((nowMs - rfLearnSeenAtMs) / 1000L).toInt()).coerceIn(0, 15)
    }

    suspend fun fetchRfRemoteState(): Result<RfRemoteStateSnapshot> {
        val target = resolveTarget()
        if (usesBluetoothOnly(target)) {
            return when (val res = sendRawCommand("sistem/status")) {
                is MotorCommandResult.Success ->
                    RfRemoteStateSnapshot.fromStatusJson(res.rawBody, ::rfLearnRemainingSec)
                        ?.let { Result.success(it) }
                        ?: Result.failure(IllegalStateException(OLD_FIRMWARE_BLUETOOTH_MESSAGE))
                is MotorCommandResult.Failure -> Result.failure(res.asBluetoothFailure())
            }
        }
        return httpClient.fetchRfRemoteState(
            ip = target.ip,
            port = target.port,
            serialNumber = target.serial
        )
    }

    private suspend fun sendRfPairing(subCommand: String, slot: Int? = null): Result<Unit> {
        val target = resolveTarget()
        if (usesBluetoothOnly(target)) {
            return when (val res = sendRawCommand(if (slot != null) "$subCommand/$slot" else subCommand)) {
                is MotorCommandResult.Success -> Result.success(Unit)
                is MotorCommandResult.Failure -> Result.failure(res.asBluetoothFailure())
            }
        }
        return httpClient.sendRfPairingAction(
            ip = target.ip,
            port = target.port,
            serialNumber = target.serial,
            subCommand = subCommand,
            slot = slot
        )
    }

    suspend fun startRfLearnSlot(slot: Int): Result<Unit> = sendRfPairing("rflearn", slot)

    suspend fun cancelRfLearn(): Result<Unit> = sendRfPairing("rfcancel")

    /** [remote] 1 = Utama, 2 = Cadangan, null = semua (satu-satunya pilihan di firmware lama). */
    suspend fun clearRfRemoteCodes(remote: Int? = null): Result<Unit> = sendRfPairing("rfclear", remote)

    suspend fun saveStarterCalibrationToModule(
        crankMs: Int,
        pumpDelayMs: Int
    ): Result<Pair<Int, Int>> {
        val safeCrank = crankMs.coerceIn(AppSettings.MIN_STARTER_CRANK_MS, AppSettings.MAX_STARTER_CRANK_MS)
        val safePump = pumpDelayMs.coerceIn(AppSettings.MIN_FUEL_PUMP_DELAY_MS, AppSettings.MAX_FUEL_PUMP_DELAY_MS)
        val target = resolveTarget()
        val result = if (usesBluetoothOnly(target)) {
            when (val res = sendRawCommand("startercal/$safeCrank/$safePump")) {
                is MotorCommandResult.Success -> Result.success(safeCrank to safePump)
                is MotorCommandResult.Failure -> Result.failure(res.asBluetoothFailure())
            }
        } else {
            httpClient.saveStarterCalibration(
                ip = target.ip,
                port = target.port,
                serialNumber = target.serial,
                crankMs = safeCrank,
                pumpDelayMs = safePump
            )
        }
        result.onSuccess { (confirmedCrank, confirmedPump) ->
            cachedSettings = (cachedSettings ?: getSettingsOnce()).copy(
                starterCrankMs = confirmedCrank,
                fuelPumpDelayMs = confirmedPump
            )
            settingsStore.updateStarterCalibration(confirmedCrank, confirmedPump)
        }
        return result
    }

    suspend fun fetchSetupApInfo(
        ip: String = DEFAULT_SETUP_AP_IP,
        port: Int = 80,
        timeoutMs: Int = 1800
    ): Result<ProvisioningApInfo> {
        return httpClient.fetchProvisioningInfo(ip = ip, port = port, timeoutMs = timeoutMs)
    }

    /**
     * Strictly verifies whether a discovered local LAN host is an authentic Bikora/Sarama
     * SmartKey motorcycle module rather than a generic router, printer, CCTV, or smart TV on port 80.
     *
     * Security: Only probes the secret-free `/setup/info` endpoint (served in both Setup AP and STA modes)
     * and NEVER transmits the motorcycle's secret Device Serial to an unverified host.
     */
    suspend fun isGenuineSmartKeyModule(
        ip: String,
        port: Int = 80,
        timeoutMs: Int = 750
    ): Boolean {
        return httpClient.fetchProvisioningInfo(ip = ip, port = port, timeoutMs = timeoutMs).isSuccess
    }

    suspend fun probeModuleIdentityInfo(
        ip: String,
        port: Int = 80,
        timeoutMs: Int = 750
    ): ProvisioningApInfo? {
        return httpClient.fetchProvisioningInfo(ip = ip, port = port, timeoutMs = timeoutMs).getOrNull()
    }

    suspend fun verifyModuleStatusWithSerial(
        ip: String,
        port: Int,
        serialNumber: String,
        timeoutMs: Int = 1100
    ): MotorCommandResult {
        return httpClient.sendModuleCommand(
            ip = ip,
            port = port,
            serialNumber = serialNumber,
            encodedCommand = MotorAction.STATUS.encodedCommand,
            timeoutMs = timeoutMs
        )
    }

    suspend fun provisionModuleWifi(
        ip: String = DEFAULT_SETUP_AP_IP,
        port: Int = 80,
        serialNumber: String,
        ssid: String,
        password: String,
        authSerial: String = serialNumber
    ): ProvisionResult {
        return httpClient.provisionModuleWifi(
            ip = ip,
            port = port,
            serialNumber = serialNumber,
            ssid = ssid,
            password = password,
            authSerial = authSerial
        )
    }

    suspend fun resetModuleWifiToSetupAp(
        ip: String,
        port: Int = 80,
        serialNumber: String
    ): ProvisionResult {
        return httpClient.resetModuleWifiToSetupAp(
            ip = ip,
            port = port,
            serialNumber = serialNumber
        )
    }

    suspend fun persistDetectedHandshake(config: EspHandshakeConfig) {
        val current = getSelectedMotorOnce()
        if (current != null) {
            val updated = current.copy(
                hasAlarmModule = false,
                hasAutoStartModule = config.capabilities.autoStart,
                lastHandshakeJson = config.rawJson
            )
            if (updated != current) {
                dao.updateMotor(updated.withEncryptedSerial())
                cachedSelectedMotor = updated
                hasCachedSelectedMotor = true
            }
        }
    }

    suspend fun clearSelectedMotorHandshakeCache() {
        val current = getSelectedMotorOnce()
        if (current != null && current.lastHandshakeJson.isNotEmpty()) {
            val updated = current.copy(lastHandshakeJson = "")
            dao.updateMotor(updated.withEncryptedSerial())
            cachedSelectedMotor = updated
            hasCachedSelectedMotor = true
        }
    }

    suspend fun getSelectedMotorOnce(): MotorEntity? {
        if (hasCachedSelectedMotor) return cachedSelectedMotor
        return dao.getSelectedMotorOnce()?.withDecryptedSerial().also {
            cachedSelectedMotor = it
            hasCachedSelectedMotor = true
        }
    }

    suspend fun getAllMotorsOnce(): List<MotorEntity> =
        dao.getAllMotorsOnce().map { it.withDecryptedSerial() }

    private fun MotorEntity.withEncryptedSerial(): MotorEntity {
        if (serialNumber.isBlank()) return this
        val encrypted = LocalCryptoHelper.encryptAtRest(serialNumber.trim())
        if (encrypted.isEmpty()) {
            throw IllegalStateException("Keystore gagal mengenkripsi Kode Perangkat; penulisan dibatalkan agar data tidak hilang.")
        }
        return copy(serialNumber = encrypted)
    }

    private fun MotorEntity.withDecryptedSerial(): MotorEntity =
        if (serialNumber.isBlank()) this else copy(serialNumber = LocalCryptoHelper.decryptAtRest(serialNumber))

    suspend fun getSettingsOnce(): AppSettings {
        cachedSettings?.let { return it }
        return settingsStore.getSettingsOnce().also {
            cachedSettings = it
            cachedHapticEnabled = it.hapticEnabled
            HapticHelper.isHapticEnabled = it.hapticEnabled
        }
    }

    fun notifyWarmUpFinished(motorName: String, outcome: id.sarama.autora.service.WarmUpOutcome) {
        MotorAlertNotifier.notifyWarmUpFinished(context, motorName, outcome)
    }

    fun notifyWalkAwayAlert(motorName: String, reason: String) {
        MotorAlertNotifier.notifyWalkAwayAlert(context, motorName, reason)
    }

    fun notifyKeylessEvent(vehicleName: String, event: id.sarama.autora.network.KeylessEvent) {
        MotorAlertNotifier.notifyKeylessEvent(context, vehicleName, event)
    }

    suspend fun updateAppLockoutState(
        failedAttempts: Int,
        lockoutUntilWallMs: Long,
        lockoutUntilElapsedMs: Long = 0L
    ) {
        cachedSettings = cachedSettings?.copy(
            lockFailedAttempts = failedAttempts.coerceAtLeast(0),
            lockoutUntilWallMs = lockoutUntilWallMs.coerceAtLeast(0L),
            lockoutUntilElapsedMs = lockoutUntilElapsedMs.coerceAtLeast(0L)
        )
        settingsStore.updateAppLockoutState(failedAttempts, lockoutUntilWallMs, lockoutUntilElapsedMs)
    }

    fun notifyLowBatterySafeguard(batteryPct: Int, isIgnitionOn: Boolean) {
        MotorAlertNotifier.notifyLowBatterySafeguard(
            context = context,
            batteryPct = batteryPct,
            advice = lastModuleSafety.lowBatteryAdvice(batteryPct, isIgnitionOn)
        )
    }

    fun getBatteryStatus(): Pair<Int, Boolean> {
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val pct = if (level >= 0 && scale > 0) {
            (level * 100) / scale
        } else {
            bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
        }
        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        return pct to isCharging
    }

    fun hasActiveHomeWidgets(): Boolean = MotorWidgetProvider.hasActiveWidgets(context)

    fun refreshWidgets(
        overrideStatusText: String? = null,
        overrideStatusColor: Int? = null
    ) {
        if (!MotorWidgetProvider.hasActiveWidgets(context)) return
        val motor = cachedSelectedMotor
        val settings = cachedSettings
        val title = motor?.name ?: context.getString(id.sarama.autora.R.string.widget_title)
        val isCarMode = VehicleMode.resolveEffective(
            preferred = settings?.vehicleMode ?: VehicleMode.MOTOR,
            motor = motor,
            liveVehicleType = _liveSnapshot.value.detectedVehicleType,
            deviceSerialFallback = settings?.deviceSerial.orEmpty()
        ) == VehicleMode.CAR
        MotorWidgetProvider.updateAllWidgetsNow(
            context = context,
            title = title,
            snapshot = _liveSnapshot.value,
            isCarMode = isCarMode,
            overrideStatusText = overrideStatusText,
            overrideStatusColor = overrideStatusColor
        )
    }

    suspend fun updateVibrationSensitivityLevel(level: Int) =
        settingsStore.updateVibrationSensitivityLevel(level)

    suspend fun updateAntiBegalKeySec(sec: Int) =
        settingsStore.updateAntiBegalKeySec(sec)

    suspend fun updateRfAllowNoPhone(allow: Boolean) =
        settingsStore.updateRfAllowNoPhone(allow)

    suspend fun updateEmergencyPinSet(enabled: Boolean) =
        settingsStore.updateEmergencyPinSet(enabled)

    suspend fun appendSecurityEvent(vehicleLabel: String, title: String, severity: String = "INFO") =
        settingsStore.appendSecurityEvent(vehicleLabel, title, severity)

    suspend fun recordCrankVolts(vehicleKey: String, volts: Float) =
        settingsStore.recordCrankVolts(vehicleKey, volts)

    suspend fun swapModuleSeen(vehicleKey: String, seen: ModuleHealth.Seen) =
        settingsStore.swapModuleSeen(vehicleKey, seen)

    suspend fun readParkedRestVoltage(vehicleKey: String) =
        settingsStore.readParkedRestVoltage(vehicleKey)

    suspend fun saveParkedRestVoltage(vehicleKey: String, parked: ModuleHealth.ParkedVoltage) =
        settingsStore.saveParkedRestVoltage(vehicleKey, parked)

    fun snapshotVehicleKey(motorId: Long?, serial: String?): String =
        motorId?.takeIf { it > 0L }?.let { "m_$it" }
            ?: serial?.trim()?.takeIf { it.isNotBlank() }
            ?: "default"

    suspend fun readLastVehicleSnapshot(vehicleKey: String) =
        settingsStore.readLastVehicleSnapshot(vehicleKey)

    suspend fun saveLastVehicleSnapshot(vehicleKey: String, snapshot: ModuleHealth.LastVehicleSnapshot) =
        settingsStore.saveLastVehicleSnapshot(vehicleKey, snapshot)

    private val keylessDedupeLock = Any()
    private var lastNotifiedAutoEventSeq: Long = -1L
    private var lastNotifiedDoorOpenStateSeq: Long = -1L
    private var lastAutoParkingSavedAtMs: Long = 0L
    private var lastPersistedSnapshotKey: String = ""
    private var lastPersistedSnapshot: ModuleHealth.LastVehicleSnapshot? = null

    fun seedObservedAutoEventSeq(seq: Long) {
        synchronized(keylessDedupeLock) {
            if (lastNotifiedAutoEventSeq < 0L) {
                lastNotifiedAutoEventSeq = seq
            }
        }
    }

    fun claimKeylessNotification(seq: Long): Boolean {
        synchronized(keylessDedupeLock) {
            if (lastNotifiedAutoEventSeq < 0L) {
                lastNotifiedAutoEventSeq = seq
                return false
            }
            if (seq <= lastNotifiedAutoEventSeq) return false
            lastNotifiedAutoEventSeq = seq
            return true
        }
    }

    fun claimDoorOpenNotification(stateSeq: Long): Boolean {
        synchronized(keylessDedupeLock) {
            if (stateSeq <= lastNotifiedDoorOpenStateSeq) return false
            lastNotifiedDoorOpenStateSeq = stateSeq
            return true
        }
    }

    fun claimAutoParkingSave(nowMs: Long = System.currentTimeMillis()): Boolean {
        synchronized(keylessDedupeLock) {
            if (nowMs - lastAutoParkingSavedAtMs < 15_000L) return false
            lastAutoParkingSavedAtMs = nowMs
            return true
        }
    }

    fun resetObservedKeylessState() {
        synchronized(keylessDedupeLock) {
            lastNotifiedAutoEventSeq = -1L
            lastNotifiedDoorOpenStateSeq = -1L
            lastPersistedSnapshotKey = ""
            lastPersistedSnapshot = null
        }
    }

    suspend fun persistVehicleSnapshotIfChanged(vehicleKey: String, snapshot: ModuleHealth.LastVehicleSnapshot) {
        val shouldPersist = synchronized(keylessDedupeLock) {
            if (ModuleHealth.shouldPersistSnapshot(
                    prevKey = lastPersistedSnapshotKey,
                    prev = lastPersistedSnapshot,
                    newKey = vehicleKey,
                    next = snapshot
                )
            ) {
                lastPersistedSnapshotKey = vehicleKey
                lastPersistedSnapshot = snapshot
                true
            } else {
                false
            }
        }
        if (shouldPersist) {
            settingsStore.saveLastVehicleSnapshot(vehicleKey, snapshot)
        }
    }

    suspend fun clearSecurityEventLog() =
        settingsStore.clearSecurityEventLog()

    fun hasValidatedInternetConnection(): Boolean {
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        return runCatching {
            val network = cm.activeNetwork ?: return@runCatching false
            val caps = cm.getNetworkCapabilities(network) ?: return@runCatching false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        }.getOrDefault(false)
    }

    companion object {
        const val DEFAULT_SETUP_AP_IP = "192.168.4.1"
        private const val OLD_FIRMWARE_BLUETOOTH_MESSAGE =
            "Perangkat lunak kendaraan belum mendukung ini lewat Bluetooth. Perbarui perangkat lunak, atau hubungkan lewat Hotspot ponsel."
    }
}
