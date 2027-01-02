package id.sarama.autora.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.BatteryManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import androidx.compose.runtime.Immutable
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import id.sarama.autora.MainActivity
import id.sarama.autora.R
import id.sarama.autora.WifiMotorApp
import id.sarama.autora.data.WifiMotorRepository
import id.sarama.autora.network.DiscoveredHost
import id.sarama.autora.network.MotorCommandResult
import id.sarama.autora.network.NetworkValidator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicBoolean

enum class DiscoveryPhase {
    IDLE,
    WAITING_NETWORK,
    MONITORING_MDNS,
    SCANNING_ARP,
    SCANNING_SUBNET,
    CONNECTED
}

@Immutable
data class DiscoveryServiceState(
    val isRunning: Boolean = false,
    val phase: DiscoveryPhase = DiscoveryPhase.IDLE,
    val statusText: String = "Pencarian otomatis latar belakang nonaktif",
    val lastDiscoveredIp: String? = null,
    val lastDiscoveredPort: Int = 80,
    val lastDiscoveryMethod: String? = null,
    val lastVerifiedAtMs: Long = 0L,
    val scanCycleCount: Int = 0
)

/**
 * Background Foreground Service that continuously discovers the motorcycle's ESP8266/ESP32 IP
 * on the local WiFi or phone Hotspot network using:
 *  1. Continuous mDNS (`NsdManager` + `WifiManager.MulticastLock`) for `_sarama._tcp.` & `_http._tcp.`
 *  2. ARP / Neighbor table scanning (`/proc/net/arp` + `ip neigh show`, prioritizing Espressif MACs)
 *  3. Throttled local `/24` subnet sweep fallback when ARP is restricted by SELinux on Android 11+
 *
 * It also owns the Bluetooth link: while the phone is near the vehicle it keeps reconnecting even when the app UI is closed,
 * because the module treats a missing owner phone as a possible robbery.
 *
 * Whenever a live module is verified, its IP is automatically persisted to DataStore & Room
 * and the WebSocket link is opened for zero-touch connection.
 */
class MotorDiscoveryService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var mdnsCollectorJob: Job? = null
    private var udpAnnounceJob: Job? = null
    private var discoveryLoopJob: Job? = null
    private var wsSafetyMonitorJob: Job? = null
    private var bleKeeperJob: Job? = null
    private val bleWakeSignal = Channel<Unit>(capacity = Channel.CONFLATED)

    private var networkCallback: ConnectivityManager.NetworkCallback? = null
    private var hotspotStateReceiver: BroadcastReceiver? = null
    private var wakeEventReceiver: BroadcastReceiver? = null
    private var batteryStateReceiver: BroadcastReceiver? = null

    @Volatile
    private var lastBatteryAlertedThreshold: Int = 0

    @Volatile
    private var lastKnownIgnitionOn: Boolean = false

    @Volatile
    private var lastKnownLockModeAman: Boolean = false

    @Volatile
    private var lastKnownAlarmTriggered: Boolean = false

    private val mdnsCandidates = Channel<DiscoveredHost>(capacity = Channel.BUFFERED)
    private val announceCandidates = Channel<DiscoveredHost>(capacity = Channel.BUFFERED)
    private val wakeSignal = Channel<Unit>(capacity = Channel.CONFLATED)
    private val pendingForceScan = AtomicBoolean(false)

    @Volatile
    private var lastVerifiedIp: String? = null

    @Volatile
    private var lastVerifiedPort: Int = 80

    @Volatile
    private var isModuleReachable: Boolean = false

    @Volatile
    private var lastSubnetSweepAtMs: Long = 0L

    @Volatile
    private var lastObservedPrefix: String? = null

    private val repository: WifiMotorRepository
        get() = (application as WifiMotorApp).repository

    override fun onBind(intent: Intent?): IBinder? = null

    private fun signalWake(forceFullScan: Boolean = false) {
        if (forceFullScan) {
            pendingForceScan.set(true)
            lastSubnetSweepAtMs = 0L
        }
        wakeSignal.trySend(Unit)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                if (!_state.value.isRunning) {
                    // Satisfy Android 12+ foreground contract if a stop arrived right after startForegroundService()
                    ensureForegroundStarted()
                }
                // stop() sudah menurunkan penanda ini; bila naik lagi, ada permintaan mulai yang lebih baru
                if (isStartPendingOrRunning.get()) return START_STICKY
                runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_SCAN_NOW -> {
                isStartPendingOrRunning.set(true)
                if (!ensureForegroundStarted()) {
                    isStartPendingOrRunning.set(false)
                    stopSelf()
                    return START_NOT_STICKY
                }
                startEnginesIfNeeded()
                signalWake(forceFullScan = true)
                return START_STICKY
            }
        }

        isStartPendingOrRunning.set(true)
        if (!ensureForegroundStarted()) {
            isStartPendingOrRunning.set(false)
            stopSelf()
            return START_NOT_STICKY
        }
        startEnginesIfNeeded()
        signalWake(forceFullScan = false)
        return START_STICKY
    }

    /**
     * Menjaga sambungan Bluetooth selama layanan hidup, tidak bergantung pada layar aplikasi. Saat mesin hidup, percobaan
     * dibuat rapat dan CPU dijaga tetap bangun; saat parkir, jeda diperpanjang supaya baterai hemat.
     */
    private suspend fun runBleKeeper() {
        var misses = 0
        var lostWithEngineOnAtMs = 0L
        while (serviceScope.isActive) {
            bleWakeSignal.tryReceive()
            val settings = runCatching { repository.getSettingsOnce() }.getOrNull()
            val motor = runCatching { repository.getSelectedMotorOnce() }.getOrNull()
            val allMotors = runCatching { repository.getAllMotorsOnce() }.getOrDefault(emptyList())
            val bleVehicles = allMotors.filter {
                it.serialNumber.trim().length >= 6 &&
                    it.lastHandshakeJson.contains("ESP8266", ignoreCase = true) != true
            }
            val serial = (motor?.serialNumber?.takeIf { it.isNotBlank() } ?: settings?.deviceSerial.orEmpty()).trim()
            val linked = repository.isBleConnectedAndAuthed() || repository.isWebSocketConnectedNow()
            val urgent = lostWithEngineOnAtMs != 0L &&
                SystemClock.elapsedRealtime() - lostWithEngineOnAtMs < BLE_URGENT_WINDOW_MS
            val canAutoSwitch = shouldAllowVehicleAutoSwitch(
                linked = linked,
                ignitionOn = lastKnownIgnitionOn,
                urgent = urgent,
                bleVehicleCount = bleVehicles.size
            )
            val selectedSupportsBle = serial.length >= 6 &&
                motor?.lastHandshakeJson?.contains("ESP8266", ignoreCase = true) != true
            val possible = !repository.isOtaInProgress &&
                repository.canAttemptBleConnect() &&
                (selectedSupportsBle || canAutoSwitch)

            if (linked || !possible) {
                if (linked) {
                    misses = 0
                    lostWithEngineOnAtMs = 0L
                    releaseBleWakeLock()
                }
                waitBle(if (linked) BLE_LINKED_CHECK_MS else BLE_NOT_POSSIBLE_WAIT_MS)
                continue
            }

            if (lastKnownIgnitionOn && lostWithEngineOnAtMs == 0L) {
                lostWithEngineOnAtMs = SystemClock.elapsedRealtime()
                acquireBleWakeLock()
            }
            val keylessActive = settings?.autoStartEnabled == true
            val urgentNow = lostWithEngineOnAtMs != 0L &&
                SystemClock.elapsedRealtime() - lostWithEngineOnAtMs < BLE_URGENT_WINDOW_MS
            val multiVehicle = shouldAllowVehicleAutoSwitch(
                linked = linked,
                ignitionOn = lastKnownIgnitionOn,
                urgent = urgentNow,
                bleVehicleCount = bleVehicles.size
            )
            val hasKnownBle = selectedSupportsBle && repository.hasKnownBleAddress(serial)
            if (shouldUsePassiveBleReconnect(misses, urgentNow, keylessActive, hasKnownBle, multiVehicle = multiVehicle)) {
                val passiveConnected = runCatching {
                    repository.connectBlePassive(serial, timeoutMs = 30_000L)
                }.getOrDefault(false)
                if (passiveConnected) {
                    misses = 0
                    signalWake(forceFullScan = false)
                    continue
                }
                misses = (misses + 1).coerceAtMost(100)
                waitBle(1_000L)
                continue
            }
            val scanTimeoutMs = when {
                urgentNow -> BLE_URGENT_SCAN_MS
                keylessActive -> BLE_KEYLESS_SCAN_MS
                else -> null
            }
            val connected = if (multiVehicle) {
                val matched = runCatching {
                    repository.connectBleAutoAny(
                        vehicles = bleVehicles,
                        preferredId = motor?.id,
                        timeoutMs = if (keylessActive) 10_000L else 8500L,
                        scanMs = scanTimeoutMs
                    )
                }.getOrNull()
                if (matched != null) {
                    if (matched.id != motor?.id) {
                        runCatching { repository.selectMotorKeepBle(matched) }
                    }
                    true
                } else {
                    false
                }
            } else {
                runCatching {
                    repository.connectBleAuto(
                        serial,
                        timeoutMs = if (urgentNow || keylessActive) 10_000L else 8500L,
                        scanMs = scanTimeoutMs
                    )
                }.getOrDefault(false)
            }
            if (connected) {
                misses = 0
                signalWake(forceFullScan = false)
                continue
            }
            misses = (misses + 1).coerceAtMost(100)
            waitBle(computeBleRetryDelayMs(misses, urgentNow, keylessActive))
        }
    }

    private suspend fun waitBle(delayMs: Long) {
        withTimeoutOrNull(delayMs) { bleWakeSignal.receive() }
    }

    private var bleWakeLock: PowerManager.WakeLock? = null

    private fun acquireBleWakeLock() {
        val lock = bleWakeLock ?: (getSystemService(Context.POWER_SERVICE) as? PowerManager)
            ?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "autora:ble-reconnect")
            ?.apply { setReferenceCounted(false) }
            ?.also { bleWakeLock = it }
        runCatching { lock?.acquire(BLE_URGENT_WINDOW_MS) }
    }

    private fun releaseBleWakeLock() {
        runCatching { bleWakeLock?.takeIf { it.isHeld }?.release() }
    }

    private fun ensureForegroundStarted(): Boolean {
        createNotificationChannel()
        val notification = buildNotification(
            contentText = _state.value.statusText.takeIf { _state.value.isRunning }
                ?: getString(R.string.notif_discovery_scanning)
        )
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            true
        } catch (_: IllegalStateException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }

    private fun startMdnsCollectorIfNeeded() {
        if (mdnsCollectorJob?.isActive == true) return
        mdnsCollectorJob = serviceScope.launch {
            while (isActive) {
                repository.observeMdnsModules()
                    .catch { /* Retry cleanly on transient NsdManager restart */ }
                    .collect { host ->
                        mdnsCandidates.trySend(host)
                        signalWake(forceFullScan = false)
                    }
                delay(5_000L)
            }
        }
    }

    private fun stopMdnsCollector() {
        mdnsCollectorJob?.cancel()
        mdnsCollectorJob = null
    }

    private fun startUdpAnnounceListenerIfNeeded() {
        if (udpAnnounceJob?.isActive == true) return
        udpAnnounceJob = serviceScope.launch {
            while (isActive) {
                var socket: java.net.DatagramSocket? = null
                try {
                    socket = java.net.DatagramSocket(null).apply {
                        reuseAddress = true
                        soTimeout = 3_000
                        bind(java.net.InetSocketAddress(id.sarama.autora.network.UdpDiscoveryHelper.ANNOUNCE_PORT))
                    }
                    val buf = ByteArray(1024)
                    while (isActive) {
                        val packet = java.net.DatagramPacket(buf, buf.size)
                        try {
                            socket.receive(packet)
                            val payload = String(packet.data, packet.offset, packet.length, Charsets.UTF_8)
                            val senderIp = packet.address?.hostAddress.orEmpty()
                            val snapshot = repository.inspectLocalNetwork()
                            val lastIp = runCatching { repository.getSettingsOnce().lastConnectedIp }.getOrDefault("")
                            val host = id.sarama.autora.network.UdpDiscoveryHelper.parseAnnouncePayload(
                                rawPayload = payload,
                                senderIp = senderIp,
                                ownIps = snapshot.ownIps,
                                lastConnectedIp = lastIp
                            )
                            if (host != null) {
                                announceCandidates.trySend(host)
                                signalWake(forceFullScan = false)
                            }
                        } catch (_: java.net.SocketTimeoutException) {
                            // Normal idle poll timeout; check isActive and loop
                        }
                    }
                } catch (_: Exception) {
                    delay(2_000L)
                } finally {
                    runCatching { socket?.close() }
                }
            }
        }
    }

    private fun stopUdpAnnounceListener() {
        udpAnnounceJob?.cancel()
        udpAnnounceJob = null
    }

    private fun registerWakeEventReceiverIfNeeded() {
        if (wakeEventReceiver != null) return
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                when (intent?.action) {
                    android.bluetooth.BluetoothAdapter.ACTION_STATE_CHANGED -> {
                        val state = intent.getIntExtra(
                            android.bluetooth.BluetoothAdapter.EXTRA_STATE,
                            android.bluetooth.BluetoothAdapter.ERROR
                        )
                        if (state == android.bluetooth.BluetoothAdapter.STATE_ON) {
                            bleWakeSignal.trySend(Unit)
                            signalWake(forceFullScan = false)
                        }
                    }
                    Intent.ACTION_USER_PRESENT,
                    Intent.ACTION_SCREEN_ON -> {
                        if (!repository.isBleConnectedAndAuthed() && !repository.isWebSocketConnectedNow()) {
                            repository.cancelBlePassive()
                            bleWakeSignal.trySend(Unit)
                            signalWake(forceFullScan = false)
                        }
                    }
                }
            }
        }
        val filter = IntentFilter().apply {
            addAction(android.bluetooth.BluetoothAdapter.ACTION_STATE_CHANGED)
            addAction(Intent.ACTION_USER_PRESENT)
            addAction(Intent.ACTION_SCREEN_ON)
        }
        runCatching {
            ContextCompat.registerReceiver(
                this,
                receiver,
                filter,
                ContextCompat.RECEIVER_EXPORTED
            )
            wakeEventReceiver = receiver
        }
    }

    private fun startEnginesIfNeeded() {
        if (!_state.value.isRunning) {
            updateState(
                isRunning = true,
                phase = DiscoveryPhase.MONITORING_MDNS,
                statusText = "Memantau koneksi untuk kendaraan..."
            )
        }

        registerNetworkCallbackIfNeeded()
        registerHotspotReceiverIfNeeded()
        registerBatterySafeguardReceiverIfNeeded()
        registerWakeEventReceiverIfNeeded()

        if (discoveryLoopJob?.isActive != true) {
            discoveryLoopJob = serviceScope.launch {
                runContinuousDiscoveryLoop()
            }
        }

        if (wsSafetyMonitorJob?.isActive != true) {
            wsSafetyMonitorJob = serviceScope.launch {
                runWsSafetyMonitor()
            }
        }

        if (bleKeeperJob?.isActive != true) {
            bleKeeperJob = serviceScope.launch {
                runBleKeeper()
            }
        }

    }

    @Volatile
    private var hasObservedConnectedStatus: Boolean = false
    @Volatile
    private var lastKnownSnapshotVehicleKey: String = ""
    @Volatile
    private var lastKnownBatteryVolts: Float? = null
    private var wsDisconnectDebounceJob: Job? = null

    private fun launchBackgroundParkingCaptureIfPermitted() {
        if (!repository.hasLocationPermission()) return
        if (!repository.claimAutoParkingSave()) return
        serviceScope.launch {
            runCatching { repository.captureAndSaveParkingSpot() }
        }
    }

    private suspend fun runWsSafetyMonitor() {
        repository.wsEvents.collect { event ->
            when (event) {
                is id.sarama.autora.network.WsModuleEvent.Connected -> {
                    wsDisconnectDebounceJob?.cancel()
                    wsDisconnectDebounceJob = null
                }
                is id.sarama.autora.network.WsModuleEvent.StatusPush -> {
                    wsDisconnectDebounceJob?.cancel()
                    wsDisconnectDebounceJob = null
                    if (!hasObservedConnectedStatus) {
                        id.sarama.autora.network.MotorAlertNotifier.cancelWalkAwayAlert(applicationContext)
                    }
                    val parsed = event.parsedStatus ?: return@collect
                    val wasConnected = hasObservedConnectedStatus
                    val wasLocked = lastKnownLockModeAman
                    val wasAlarm = lastKnownAlarmTriggered
                    hasObservedConnectedStatus = true
                    lastKnownIgnitionOn = parsed.ignitionOn
                    lastKnownLockModeAman = parsed.lockModeAman
                    lastKnownAlarmTriggered = parsed.triggerAlertVibration

                    if (parsed.triggerAlertVibration && !wasAlarm) {
                        val motorName = repository.getSelectedMotorOnce()?.name ?: "Autora"
                        id.sarama.autora.network.MotorAlertNotifier.notifyVibrationAlert(
                            context = applicationContext,
                            motorName = motorName
                        )
                    }

                    if (!parsed.alarmHidesState) {
                        val selectedMotor = runCatching { repository.getSelectedMotorOnce() }.getOrNull()
                        val vehicleKey = repository.snapshotVehicleKey(selectedMotor?.id, selectedMotor?.serialNumber)
                        val motorName = selectedMotor?.name?.takeIf { it.isNotBlank() } ?: "Autora"
                        if (lastKnownSnapshotVehicleKey != vehicleKey) {
                            lastKnownSnapshotVehicleKey = vehicleKey
                            lastKnownBatteryVolts = null
                        }
                        val validVolt = event.batteryVolts?.takeIf { it > 5.0f }
                        if (validVolt != null) {
                            lastKnownBatteryVolts = validVolt
                        }
                        val snap = id.sarama.autora.data.ModuleHealth.LastVehicleSnapshot(
                            locked = parsed.lockModeAman,
                            batteryVolts = validVolt ?: lastKnownBatteryVolts,
                            timestampMs = System.currentTimeMillis()
                        )
                        runCatching { repository.persistVehicleSnapshotIfChanged(vehicleKey, snap) }

                        val autoSeq = event.autoEventSeq
                        if (autoSeq != null) {
                            if (!wasConnected) {
                                repository.seedObservedAutoEventSeq(autoSeq)
                            } else if (repository.claimKeylessNotification(autoSeq)) {
                                when (event.autoEvent) {
                                    "auto_on" -> repository.notifyKeylessEvent(
                                        motorName,
                                        id.sarama.autora.network.KeylessEvent.ENGINE_STARTED
                                    )
                                    "auto_off" -> {
                                        repository.notifyKeylessEvent(
                                            motorName,
                                            id.sarama.autora.network.KeylessEvent.TURNED_OFF
                                        )
                                        launchBackgroundParkingCaptureIfPermitted()
                                    }
                                    "auto_lock" -> {
                                        repository.notifyKeylessEvent(
                                            motorName,
                                            id.sarama.autora.network.KeylessEvent.CAR_AUTO_LOCK
                                        )
                                        launchBackgroundParkingCaptureIfPermitted()
                                    }
                                    "auto_unlock" -> repository.notifyKeylessEvent(
                                        motorName,
                                        id.sarama.autora.network.KeylessEvent.CAR_AUTO_UNLOCK
                                    )
                                    "engine_left" -> repository.notifyKeylessEvent(
                                        motorName,
                                        id.sarama.autora.network.KeylessEvent.ENGINE_LEFT
                                    )
                                }
                            }
                        }
                        if (event.stateSource == "door_open") {
                            val stSeq = event.stateSeq
                            if (stSeq == null || repository.claimDoorOpenNotification(stSeq)) {
                                repository.notifyKeylessEvent(
                                    motorName,
                                    id.sarama.autora.network.KeylessEvent.CAR_DOOR_OPEN
                                )
                            }
                        }
                        if (wasConnected && !wasLocked && parsed.lockModeAman) {
                            launchBackgroundParkingCaptureIfPermitted()
                        }
                    }
                }
                is id.sarama.autora.network.WsModuleEvent.Disconnected -> {
                    if (repository.isBleConnectedAndAuthed() || repository.isWebSocketConnectedNow()) {
                        return@collect
                    }
                    val wasConnected = hasObservedConnectedStatus
                    val wasIgnitionOn = lastKnownIgnitionOn
                    val wasLocked = lastKnownLockModeAman
                    // Wake discovery loop promptly when WebSocket drops instead of waiting for 60s health interval
                    signalWake(forceFullScan = false)
                    bleWakeSignal.trySend(Unit)

                    wsDisconnectDebounceJob?.cancel()
                    wsDisconnectDebounceJob = serviceScope.launch {
                        delay(LINK_LOST_NOTICE_DELAY_MS) // Putus sesaat biasanya tersambung lagi sebelum ini
                        if (repository.isBleConnectedAndAuthed() ||
                            repository.isWebSocketConnectedNow() ||
                            repository.isOtaInProgress
                        ) {
                            return@launch
                        }
                        val settings = repository.getSettingsOnce()
                        val selectedMotor = repository.getSelectedMotorOnce()
                        val netSnap = repository.inspectLocalNetwork()
                        if (netSnap.hasLocalLan) {
                            val probeIp = lastVerifiedIp
                                ?: selectedMotor?.ipAddress?.takeIf { it.isNotBlank() }
                                ?: settings.activeIp
                            val probePort = selectedMotor?.port ?: settings.activePort
                            if (id.sarama.autora.network.NetworkValidator.isPrivateLanIp(probeIp)) {
                                val reachable = repository.probeSingleHost(
                                    ip = probeIp,
                                    port = probePort,
                                    timeoutMs = 500,
                                    isLastConnected = probeIp == settings.lastConnectedIp
                                ) != null
                                if (reachable) return@launch
                            }
                        }

                        hasObservedConnectedStatus = false
                        isModuleReachable = false
                        val safety = repository.lastModuleSafety
                        if (wasConnected && (wasIgnitionOn || !wasLocked)) {
                            val motorName = selectedMotor?.name ?: "Autora"
                            val reason = safety.connectionLostReason(motorName, wasIgnitionOn)
                            repository.notifyWalkAwayAlert(motorName = motorName, reason = reason)
                        }
                    }
                }
                else -> Unit
            }
        }
    }

    private fun registerHotspotReceiverIfNeeded() {
        if (hotspotStateReceiver != null) return
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                val action = intent?.action ?: return
                if (action == "android.net.wifi.WIFI_AP_STATE_CHANGED") {
                    val apState = intent.getIntExtra("wifi_state", -1)
                    // 11 = WIFI_AP_STATE_DISABLED, 13 = WIFI_AP_STATE_ENABLED (ignore transitional 10/12)
                    if (apState != 11 && apState != 13) return
                    val activeIp = lastVerifiedIp
                    if (apState == 13 && isModuleReachable && !activeIp.isNullOrBlank() &&
                        repository.isWebSocketConnectedTo(activeIp)
                    ) {
                        return
                    }
                } else if (action == "android.net.conn.TETHER_STATE_CHANGED") {
                    val activeIp = lastVerifiedIp
                    if (isModuleReachable && !activeIp.isNullOrBlank() &&
                        repository.isWebSocketConnectedTo(activeIp)
                    ) {
                        return
                    }
                }
                id.sarama.autora.network.LocalSubnetBinder.invalidateCache()
                offlineMissCount = 0
                signalWake(forceFullScan = false)
            }
        }
        val filter = IntentFilter().apply {
            addAction("android.net.wifi.WIFI_AP_STATE_CHANGED")
            addAction("android.net.conn.TETHER_STATE_CHANGED")
        }
        runCatching {
            ContextCompat.registerReceiver(this, receiver, filter, ContextCompat.RECEIVER_EXPORTED)
            hotspotStateReceiver = receiver
        }
    }

    private fun registerBatterySafeguardReceiverIfNeeded() {
        if (batteryStateReceiver != null) return
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (intent?.action != Intent.ACTION_BATTERY_CHANGED) return
                val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
                if (level < 0 || scale <= 0) return
                val batteryPct = (level * 100) / scale
                if (batteryPct <= 0) return

                val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                    status == BatteryManager.BATTERY_STATUS_FULL

                if (isCharging || batteryPct > 15) {
                    lastBatteryAlertedThreshold = 0
                    return
                }

                val shouldMonitor = isModuleReachable || lastKnownIgnitionOn
                if (!shouldMonitor) return

                val targetThreshold = when {
                    batteryPct <= 5 -> 5
                    batteryPct <= 10 -> 10
                    else -> 0
                }

                if (targetThreshold > 0 &&
                    (lastBatteryAlertedThreshold == 0 || targetThreshold < lastBatteryAlertedThreshold)
                ) {
                    lastBatteryAlertedThreshold = targetThreshold
                    val ignitionSnapshot = lastKnownIgnitionOn
                    serviceScope.launch {
                        repository.notifyLowBatterySafeguard(
                            batteryPct = batteryPct,
                            isIgnitionOn = ignitionSnapshot
                        )
                    }
                }
            }
        }
        runCatching {
            ContextCompat.registerReceiver(
                this,
                receiver,
                IntentFilter(Intent.ACTION_BATTERY_CHANGED),
                ContextCompat.RECEIVER_EXPORTED
            )
            batteryStateReceiver = receiver
        }
    }

    private fun registerNetworkCallbackIfNeeded() {
        if (networkCallback != null) return
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                id.sarama.autora.network.LocalSubnetBinder.invalidateCache()
                offlineMissCount = 0
                signalWake(forceFullScan = false)
            }

            override fun onLinkPropertiesChanged(network: Network, linkProperties: LinkProperties) {
                id.sarama.autora.network.LocalSubnetBinder.invalidateCache()
                offlineMissCount = 0
                signalWake(forceFullScan = false)
            }

            override fun onLost(network: Network) {
                id.sarama.autora.network.LocalSubnetBinder.invalidateCache()
                val activeIp = lastVerifiedIp
                if (activeIp.isNullOrBlank() || !repository.isWebSocketConnectedTo(activeIp)) {
                    isModuleReachable = false
                }
                offlineMissCount = 0
                signalWake(forceFullScan = false)
            }
        }
        val request = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .build()
        runCatching {
            cm.registerNetworkCallback(request, callback)
            networkCallback = callback
        }
    }

    @Volatile
    private var offlineMissCount: Int = 0

    private suspend fun runContinuousDiscoveryLoop() {
        while (serviceScope.isActive) {
            val forceFullScan = pendingForceScan.getAndSet(false)
            if (forceFullScan) {
                offlineMissCount = 0
            }
            // Consume any queued wake signal so we don't double-fire immediately
            wakeSignal.tryReceive()

            val settings = runCatching { repository.getSettingsOnce() }.getOrNull()
            if (repository.isOtaInProgress) {
                stopMdnsCollector()
                waitUntilNextCycle(ONLINE_HEALTH_INTERVAL_MS)
                continue
            }

            val selectedMotor = runCatching { repository.getSelectedMotorOnce() }.getOrNull()
            val activeSerial = selectedMotor?.serialNumber?.takeIf { it.isNotBlank() }
                ?: settings?.deviceSerial.orEmpty()
            if (activeSerial.trim().length < 6) {
                stopMdnsCollector()
                stopUdpAnnounceListener()
                isModuleReachable = false
                updateState(
                    isRunning = true,
                    phase = DiscoveryPhase.IDLE,
                    statusText = "Atur Kode Perangkat agar pencarian otomatis aktif"
                )
                waitUntilNextCycle(SERIAL_UNCONFIGURED_WAIT_MS)
                continue
            }

            val snapshot = repository.inspectLocalNetwork()
            if (!snapshot.isHotspotActive) {
                stopMdnsCollector()
                stopUdpAnnounceListener()
                isModuleReachable = false
                lastObservedPrefix = null
                offlineMissCount = 0
                val bleLinked = repository.isBleConnectedAndAuthed()
                updateState(
                    isRunning = true,
                    phase = if (bleLinked) DiscoveryPhase.CONNECTED else DiscoveryPhase.WAITING_NETWORK,
                    statusText = when {
                        bleLinked -> "Terhubung lewat Bluetooth"
                        repository.canAttemptBleConnect() -> "Menunggu kendaraan di dekat ponsel..."
                        else -> "Nyalakan Bluetooth atau Hotspot ponsel"
                    }
                )
                waitUntilNextCycle(OFFLINE_WAIT_MS)
                continue
            }
            startUdpAnnounceListenerIfNeeded()

            val currentPrefix = snapshot.subnetPrefix ?: snapshot.allLocalSubnets.firstOrNull()
            val prefixChanged = currentPrefix != null && currentPrefix != lastObservedPrefix
            if (prefixChanged) {
                lastObservedPrefix = currentPrefix
                offlineMissCount = 0
                val activeIp = lastVerifiedIp ?: settings?.activeIp
                val stillOnAnyLocalSubnet = !activeIp.isNullOrBlank() &&
                    snapshot.allLocalSubnets.any { activeIp.startsWith("$it.") }
                if (!stillOnAnyLocalSubnet || activeIp.isNullOrBlank() || !repository.isWebSocketConnectedTo(activeIp)) {
                    isModuleReachable = false
                }
            }

            val activeIp = settings?.activeIp?.takeIf { it.isNotBlank() } ?: lastVerifiedIp
            if (activeIp != null && lastVerifiedIp != null && activeIp != lastVerifiedIp) {
                lastVerifiedIp = null
                isModuleReachable = false
            }
            val activePort = settings?.activePort?.takeIf { NetworkValidator.isValidPort(it) } ?: lastVerifiedPort
            val activeIpOnLocalSubnet = !activeIp.isNullOrBlank() && (
                currentPrefix == null ||
                    activeIp.startsWith("$currentPrefix.") ||
                    snapshot.allLocalSubnets.any { activeIp.startsWith("$it.") }
                )

            // Fast path: if already connected via WebSocket on an active local subnet, release MulticastLock & skip polling
            if (!forceFullScan &&
                activeIpOnLocalSubnet &&
                !activeIp.isNullOrBlank() &&
                repository.isWebSocketConnectedTo(activeIp)
            ) {
                stopMdnsCollector()
                stopUdpAnnounceListener()
                offlineMissCount = 0
                isModuleReachable = true
                lastVerifiedIp = activeIp
                lastVerifiedPort = activePort
                if (_state.value.phase != DiscoveryPhase.CONNECTED ||
                    _state.value.lastDiscoveredIp != activeIp ||
                    _state.value.lastDiscoveredPort != activePort
                ) {
                    updateState(
                        isRunning = true,
                        phase = DiscoveryPhase.CONNECTED,
                        statusText = "Terhubung ke kendaraan",
                        lastDiscoveredIp = activeIp,
                        lastDiscoveredPort = activePort
                    )
                }
                waitUntilNextCycle(ONLINE_WS_HEALTH_INTERVAL_MS)
                continue
            }

            // Fallback path: if already reachable via HTTP on any active local subnet, gently check health every 15s
            if (isModuleReachable &&
                !forceFullScan &&
                !activeIp.isNullOrBlank() &&
                activeIpOnLocalSubnet
            ) {
                val health = repository.verifyModuleStatus(activeIp, activePort, timeoutMs = 1100, isBackgroundPoll = true)
                if (health is MotorCommandResult.Success) {
                    stopMdnsCollector()
                    offlineMissCount = 0
                    if (activeSerial.trim().length >= 6 && !repository.isWebSocketConnectedTo(activeIp)) {
                        repository.connectWebSocket(ip = activeIp, serialNumber = activeSerial.trim())
                    }
                    if (_state.value.phase != DiscoveryPhase.CONNECTED ||
                        _state.value.lastDiscoveredIp != activeIp ||
                        _state.value.lastDiscoveredPort != activePort
                    ) {
                        updateState(
                            isRunning = true,
                            phase = DiscoveryPhase.CONNECTED,
                            statusText = "Terhubung ke kendaraan",
                            lastDiscoveredIp = activeIp,
                            lastDiscoveredPort = activePort
                        )
                    }
                    waitUntilNextCycle(ONLINE_HEALTH_INTERVAL_MS)
                    continue
                } else if (health is MotorCommandResult.Failure && health.message.startsWith("Lewati sinkron latar")) {
                    waitUntilNextCycle(ONLINE_HEALTH_INTERVAL_MS)
                    continue
                } else {
                    isModuleReachable = false
                }
            }

            val keylessActive = settings?.autoStartEnabled == true
            // Only hold mDNS MulticastLock during initial Hotspot/WiFi search attempts (release during long idle away from bike),
            // except when Keyless is active so ESP8266 reconnects immediately on approach.
            if (keylessActive || (snapshot.isHotspotActive && offlineMissCount < 5) || offlineMissCount < 3 || forceFullScan) {
                startMdnsCollectorIfNeeded()
            } else {
                stopMdnsCollector()
            }

            // Discovery Cycle: 1) UDP -> 2) mDNS -> 3) ARP Table -> 4) Saved IP -> 5) Hotspot/Forced Subnet Sweep
            val found = executeDiscoveryCycle(
                snapshot = snapshot,
                savedActiveIp = settings?.activeIp.orEmpty(),
                lastConnectedIp = settings?.lastConnectedIp.orEmpty(),
                port = activePort,
                forceSubnetSweep = forceFullScan || prefixChanged
            )

            if (found) {
                offlineMissCount = 0
                stopMdnsCollector()
                stopUdpAnnounceListener()
            } else {
                offlineMissCount = (offlineMissCount + 1).coerceAtMost(10)
            }

            val waitMs = if (found) ONLINE_HEALTH_INTERVAL_MS else computeOfflineBackoffMs(offlineMissCount, keylessActive)
            waitUntilNextCycle(waitMs)
        }
    }

    private suspend fun waitUntilNextCycle(delayMs: Long) {
        withTimeoutOrNull(delayMs) {
            wakeSignal.receive()
        }
    }

    private suspend fun executeDiscoveryCycle(
        snapshot: id.sarama.autora.network.LocalNetworkSnapshot,
        savedActiveIp: String,
        lastConnectedIp: String,
        port: Int,
        forceSubnetSweep: Boolean
    ): Boolean {
        _state.update { it.copy(scanCycleCount = it.scanCycleCount + 1) }

        // Phase 0: Passive UDP Announce burst sent by module right after joining Hotspot
        val announceQueue = mutableListOf<DiscoveredHost>()
        while (true) {
            val next = announceCandidates.tryReceive().getOrNull() ?: break
            announceQueue.add(next)
        }
        for (candidate in announceQueue.distinctBy { it.ip }) {
            if (verifyAndPersistCandidate(candidate.ip, candidate.port, "Otomatis", requireIdentityPrecheck = true)) {
                return true
            }
        }

        // Phase 1: Active UDP Broadcast discovery (< 200ms across dynamic Android Hotspot subnets)
        updateState(
            isRunning = true,
            phase = DiscoveryPhase.MONITORING_MDNS,
            statusText = "Mencari kendaraan otomatis..."
        )
        val udpCandidates = repository.discoverUdpModules(
            snapshot = snapshot,
            timeoutMs = 350L,
            stopOnFirst = false
        )
        for (candidate in udpCandidates) {
            if (verifyAndPersistCandidate(candidate.ip, candidate.port, "Otomatis")) {
                return true
            }
        }

        // Phase 2: Instant mDNS candidates from live NsdManager stream (avoid spawning duplicate one-shot listeners while stream is active)
        val mdnsQueue = mutableListOf<DiscoveredHost>()
        while (true) {
            val next = mdnsCandidates.tryReceive().getOrNull() ?: break
            mdnsQueue.add(next)
        }
        if (mdnsQueue.isEmpty() && mdnsCollectorJob?.isActive != true && (snapshot.isHotspotActive || forceSubnetSweep)) {
            repository.discoverMdnsModule(timeoutMs = 700L)?.let { mdnsQueue.add(it) }
        }
        for (candidate in mdnsQueue.distinctBy { it.ip }) {
            if (udpCandidates.any { it.ip == candidate.ip }) continue
            if (verifyAndPersistCandidate(candidate.ip, candidate.port, "Otomatis", requireIdentityPrecheck = true)) {
                return true
            }
        }

        // Phase 3: ARP / Neighbor table scan (Espressif MACs sorted first!)
        updateState(
            isRunning = true,
            phase = DiscoveryPhase.SCANNING_ARP,
            statusText = "Memeriksa perangkat terhubung (${snapshot.arpCandidateIps.size} perangkat)..."
        )
        val arpCandidates = snapshot.arpCandidateIps
            .filter { NetworkValidator.isPrivateLanIp(it) && !snapshot.ownIps.contains(it) }
            .distinct()

        for (candidateIp in arpCandidates) {
            val open = repository.probeSingleHost(candidateIp, port, timeoutMs = 400)
            if (open != null && verifyAndPersistCandidate(candidateIp, port, "Jaringan Lokal", requireIdentityPrecheck = true)) {
                return true
            }
        }

        // Phase 4: Check saved last-connected / active IP if it belongs to a live local subnet
        val liveSubnets = buildList {
            snapshot.subnetPrefix?.let { add(it) }
            addAll(snapshot.allLocalSubnets)
        }.distinct()

        val savedCandidates = listOf(lastConnectedIp, savedActiveIp)
            .filter { ip ->
                ip.isNotBlank() &&
                    NetworkValidator.isPrivateLanIp(ip) &&
                    !snapshot.ownIps.contains(ip) &&
                    !arpCandidates.contains(ip) &&
                    (liveSubnets.isEmpty() || liveSubnets.any { ip.startsWith("$it.") })
            }
            .distinct()

        for (candidateIp in savedCandidates) {
            val open = repository.probeSingleHost(candidateIp, port, timeoutMs = 450)
            if (open != null && verifyAndPersistCandidate(candidateIp, port, "Koneksi Tersimpan", requireIdentityPrecheck = !snapshot.isHotspotActive)) {
                return true
            }
        }

        // Phase 5: Throttled /24 subnet sweep ONLY on Hotspot or explicit/prefix-changed trigger
        // (Avoids spamming 254-IP port-80 scans every 20s on home/office WiFi while away from the motorcycle)
        val now = System.currentTimeMillis()
        val allowBackgroundSweep = forceSubnetSweep ||
            (snapshot.isHotspotActive && (now - lastSubnetSweepAtMs >= SUBNET_SWEEP_COOLDOWN_MS))
        if (allowBackgroundSweep && liveSubnets.isNotEmpty()) {
            lastSubnetSweepAtMs = now
            val sweepSubnets = if (snapshot.isHotspotActive && !snapshot.subnetPrefix.isNullOrBlank()) {
                listOf(snapshot.subnetPrefix)
            } else {
                liveSubnets
            }
            for (prefix in sweepSubnets) {
                updateState(
                    isRunning = true,
                    phase = DiscoveryPhase.SCANNING_SUBNET,
                    statusText = "Mencari kendaraan di Hotspot ponsel..."
                )
                val tested = mutableSetOf<String>()
                var matched = false
                try {
                    repository.scanSubnet(
                        subnetPrefix = prefix,
                        port = port,
                        excludeIps = snapshot.ownIps,
                        priorityIps = arpCandidates + savedCandidates,
                        lastConnectedIp = lastConnectedIp,
                        timeoutMs = 200,
                        fullHotspotSweep = snapshot.isHotspotActive
                    ).collect { progress ->
                        for (host in progress.discoveredHosts) {
                            if (!tested.add(host.ip)) continue
                            if (verifyAndPersistCandidate(host.ip, host.port, "Pindai Jaringan", requireIdentityPrecheck = true)) {
                                matched = true
                                throw ModuleFoundStopScanException()
                            }
                        }
                    }
                } catch (_: ModuleFoundStopScanException) {
                    // Found immediately; exit sweep early
                }
                if (matched) return true
            }
        }

        updateState(
            isRunning = true,
            phase = DiscoveryPhase.MONITORING_MDNS,
            statusText = "Siaga • menunggu kendaraan menyala"
        )
        return false
    }

    private suspend fun verifyAndPersistCandidate(
        ip: String,
        port: Int,
        method: String,
        requireIdentityPrecheck: Boolean = false
    ): Boolean {
        val currentSettings = repository.getSettingsOnce()
        val selectedMotor = repository.getSelectedMotorOnce()
        val activeSerial = selectedMotor?.serialNumber?.takeIf { it.isNotBlank() }
            ?: currentSettings.deviceSerial
        if (activeSerial.trim().length < 6) {
            updateState(
                isRunning = true,
                phase = DiscoveryPhase.MONITORING_MDNS,
                statusText = "Atur Kode Perangkat agar bisa terhubung"
            )
            return false
        }

        // Security: never send the secret Device Serial to an unverified third-party LAN port-80 server
        // (routers, printers, CCTV, NAS). Verify Bikora/Sarama identity via secret-free /setup/info first.
        if (requireIdentityPrecheck && !repository.isGenuineSmartKeyModule(ip, port, timeoutMs = 650)) {
            return false
        }

        val result = repository.verifyModuleStatus(ip, port, timeoutMs = 1100, isBackgroundPoll = true)
        if (result is MotorCommandResult.Failure) {
            if (result.statusCode == 401 || result.statusCode == 404) {
                if (!isModuleReachable && !repository.isBleConnectedAndAuthed()) {
                    val info = repository.probeModuleIdentityInfo(ip, port, timeoutMs = 650)
                    val allMotors = runCatching { repository.getAllMotorsOnce() }.getOrDefault(emptyList())
                    val altMatch = id.sarama.autora.data.GarageAutoSelector.findProfileMatchingModuleHint(
                        motors = allMotors,
                        currentSelectedId = selectedMotor?.id,
                        serialHint = info?.serialHint,
                        apSsid = info?.apSsid
                    )
                    if (altMatch != null) {
                        val altSerial = altMatch.serialNumber.trim()
                        val altVerify = repository.verifyModuleStatusWithSerial(
                            ip = ip,
                            port = port,
                            serialNumber = altSerial,
                            timeoutMs = 1100
                        )
                        if (altVerify is MotorCommandResult.Success) {
                            repository.selectMotorAutoMatchedOverWifi(altMatch, ip, port)
                            repository.connectWebSocket(ip = ip, serialNumber = altSerial)
                            lastVerifiedIp = ip
                            lastVerifiedPort = port
                            isModuleReachable = true
                            updateState(
                                isRunning = true,
                                phase = DiscoveryPhase.CONNECTED,
                                statusText = "Terhubung ke ${altMatch.name}",
                                lastDiscoveredIp = ip,
                                lastDiscoveredPort = port,
                                lastDiscoveryMethod = method,
                                lastVerifiedAtMs = System.currentTimeMillis()
                            )
                            return true
                        }
                    }
                }
                isModuleReachable = false
                updateState(
                    isRunning = true,
                    phase = DiscoveryPhase.MONITORING_MDNS,
                    statusText = "Kode Perangkat di aplikasi tidak cocok dengan kendaraan"
                )
            } else if (result.statusCode == 429) {
                isModuleReachable = false
                updateState(
                    isRunning = true,
                    phase = DiscoveryPhase.MONITORING_MDNS,
                    statusText = "Perangkat mengunci sementara (terlalu banyak salah Kode)"
                )
            }
            return false
        }

        val ipChanged = currentSettings.activeIp != ip || currentSettings.activePort != port
        if (ipChanged && currentSettings.autoIpMode) {
            repository.updateActiveIpAndPort(ip, port)
        }
        repository.connectWebSocket(
            ip = ip,
            serialNumber = activeSerial
        )

        lastVerifiedIp = ip
        lastVerifiedPort = port
        isModuleReachable = true

        val verifiedNow = System.currentTimeMillis()
        val statusMsg = "Terhubung ke kendaraan"
        updateState(
            isRunning = true,
            phase = DiscoveryPhase.CONNECTED,
            statusText = statusMsg,
            lastDiscoveredIp = ip,
            lastDiscoveredPort = port,
            lastDiscoveryMethod = method,
            lastVerifiedAtMs = verifiedNow
        )
        return true
    }

    private fun updateState(
        isRunning: Boolean,
        phase: DiscoveryPhase,
        statusText: String,
        lastDiscoveredIp: String? = _state.value.lastDiscoveredIp,
        lastDiscoveredPort: Int = _state.value.lastDiscoveredPort,
        lastDiscoveryMethod: String? = _state.value.lastDiscoveryMethod,
        lastVerifiedAtMs: Long = _state.value.lastVerifiedAtMs
    ) {
        val prevText = _state.value.statusText
        _state.update {
            it.copy(
                isRunning = isRunning,
                phase = phase,
                statusText = statusText,
                lastDiscoveredIp = lastDiscoveredIp,
                lastDiscoveredPort = lastDiscoveredPort,
                lastDiscoveryMethod = lastDiscoveryMethod,
                lastVerifiedAtMs = lastVerifiedAtMs
            )
        }
        if (isRunning && prevText != statusText) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            nm?.notify(NOTIFICATION_ID, buildNotification(statusText))
        }
    }

    private fun buildNotification(contentText: String): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            10,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val scanNowIntent = PendingIntent.getService(
            this,
            11,
            Intent(this, MotorDiscoveryService::class.java).apply { action = ACTION_SCAN_NOW },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(id.sarama.autora.core.designsystem.R.drawable.ic_motor_notif)
            .setContentTitle(getString(R.string.notif_discovery_title))
            .setContentText(contentText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openAppIntent)
            .addAction(0, getString(R.string.action_scan_now), scanNowIntent)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun createNotificationChannel() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        runCatching { manager.deleteNotificationChannel(LEGACY_CHANNEL_ID) }
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notif_channel_discovery),
            NotificationManager.IMPORTANCE_LOW
        )
        manager.createNotificationChannel(channel)
    }

    override fun onDestroy() {
        isStartPendingOrRunning.set(false)
        networkCallback?.let { cb ->
            val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            runCatching { cm?.unregisterNetworkCallback(cb) }
        }
        networkCallback = null
        hotspotStateReceiver?.let { r -> runCatching { unregisterReceiver(r) } }
        hotspotStateReceiver = null
        batteryStateReceiver?.let { r -> runCatching { unregisterReceiver(r) } }
        batteryStateReceiver = null
        wakeEventReceiver?.let { r -> runCatching { unregisterReceiver(r) } }
        wakeEventReceiver = null
        stopMdnsCollector()
        stopUdpAnnounceListener()
        discoveryLoopJob?.cancel()
        mdnsCandidates.close()
        announceCandidates.close()
        wakeSignal.close()
        bleKeeperJob?.cancel()
        bleWakeSignal.close()
        releaseBleWakeLock()
        serviceScope.cancel()
        _state.update {
            it.copy(
                isRunning = false,
                phase = DiscoveryPhase.IDLE,
                statusText = "Pencarian otomatis latar belakang nonaktif"
            )
        }
        super.onDestroy()
    }

    private class ModuleFoundStopScanException : RuntimeException()

    companion object {
        private const val LEGACY_CHANNEL_ID = "sarama_motor_discovery_channel"
        const val CHANNEL_ID = "autora_discovery_channel"
        const val NOTIFICATION_ID = 2049
        const val ACTION_START = "id.sarama.autora.action.START_MOTOR_DISCOVERY"
        const val ACTION_SCAN_NOW = "id.sarama.autora.action.SCAN_MOTOR_DISCOVERY_NOW"
        const val ACTION_STOP = "id.sarama.autora.action.STOP_MOTOR_DISCOVERY"

        private const val ONLINE_HEALTH_INTERVAL_MS = 15_000L
        private const val ONLINE_WS_HEALTH_INTERVAL_MS = 60_000L
        private const val OFFLINE_WAIT_MS = 180_000L
        private const val SERIAL_UNCONFIGURED_WAIT_MS = 300_000L
        private const val SUBNET_SWEEP_COOLDOWN_MS = 300_000L

        private const val BLE_LINKED_CHECK_MS = 30_000L
        private const val BLE_NOT_POSSIBLE_WAIT_MS = 60_000L
        private const val BLE_URGENT_WINDOW_MS = 180_000L
        private const val BLE_URGENT_SCAN_MS = 8_000L // Pindai panjang supaya batas 5 pindaian per 30 detik tidak membuat jeda
        private const val BLE_KEYLESS_SCAN_MS = 6_000L
        private const val LINK_LOST_NOTICE_DELAY_MS = 4_000L

        /** [urgent] = sambungan putus saat mesin hidup, [keylessActive] = Mode Keyless aktif supaya cepat nyambung di jarak ~3 m. */
        internal fun computeBleRetryDelayMs(
            consecutiveMisses: Int,
            urgent: Boolean,
            keylessActive: Boolean = false
        ): Long = when {
            urgent -> 1_500L
            keylessActive -> 2_000L
            consecutiveMisses <= 2 -> 5_000L
            consecutiveMisses <= 5 -> 15_000L
            consecutiveMisses <= 15 -> 30_000L
            else -> 60_000L
        }

        internal fun shouldUsePassiveBleReconnect(
            consecutiveMisses: Int,
            urgent: Boolean,
            keylessActive: Boolean,
            hasKnownAddress: Boolean,
            multiVehicle: Boolean = false
        ): Boolean = keylessActive && !urgent && !multiVehicle && hasKnownAddress && consecutiveMisses >= 2

        internal fun shouldAllowVehicleAutoSwitch(
            linked: Boolean,
            ignitionOn: Boolean,
            urgent: Boolean,
            bleVehicleCount: Int
        ): Boolean = !linked && !ignitionOn && !urgent && bleVehicleCount >= 2

        internal fun computeOfflineBackoffMs(
            consecutiveMisses: Int,
            keylessActive: Boolean = false
        ): Long = when {
            keylessActive -> 1_500L
            consecutiveMisses <= 2 -> 2_000L
            consecutiveMisses <= 10 -> 3_000L
            else -> 5_000L
        }

        private val isStartPendingOrRunning = AtomicBoolean(false)
        private val _state = MutableStateFlow(DiscoveryServiceState())
        val state: StateFlow<DiscoveryServiceState> = _state.asStateFlow()

        val isRunning: Boolean
            get() = _state.value.isRunning

        fun start(context: Context) {
            isStartPendingOrRunning.set(true)
            val intent = Intent(context, MotorDiscoveryService::class.java).apply {
                action = ACTION_START
            }
            runCatching {
                ContextCompat.startForegroundService(context, intent)
            }.onFailure {
                isStartPendingOrRunning.set(false)
            }
        }

        fun stop(context: Context) {
            val wasActiveOrPending = isStartPendingOrRunning.getAndSet(false) || isRunning
            if (!wasActiveOrPending) return
            val intent = Intent(context, MotorDiscoveryService::class.java).apply {
                action = ACTION_STOP
            }
            runCatching {
                context.startService(intent)
            }.onFailure {
                runCatching { context.stopService(Intent(context, MotorDiscoveryService::class.java)) }
            }
        }
    }
}
