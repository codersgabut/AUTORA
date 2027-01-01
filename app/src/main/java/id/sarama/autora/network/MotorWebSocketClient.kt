package id.sarama.autora.network

import id.sarama.autora.BuildConfig
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.ThreadLocalRandom
import java.util.concurrent.TimeUnit
import kotlin.math.roundToLong

sealed interface WsModuleEvent {
    data class Connected(val ip: String, val wsPort: Int) : WsModuleEvent
    data class Reconnecting(
        val ip: String,
        val wsPort: Int,
        val attempt: Int,
        val delayMs: Long
    ) : WsModuleEvent

    data class StatusPush(
        val ip: String,
        val wsPort: Int,
        val parsedStatus: ModuleStatusBits?,
        val rssi: Int?,
        val silentMode: Boolean?,
        val rawPayload: String,
        val rssiThreshold: Int? = null,
        val autoEvent: String? = null,
        val autoEventSeq: Long? = null,
        val engineOn: Boolean? = null,
        val smartClicks: Int? = null,
        val smartProcessing: Boolean? = null,
        val starterCrankMs: Int? = null,
        val fuelPumpDelayMs: Int? = null,
        val vibrationSensorOn: Boolean? = null,
        val batteryVolts: Float? = null,
        val crankMinVolts: Float? = null,
        val moduleTempC: Float? = null,
        val batteryLow: Boolean? = null,
        val batteryOvercharge: Boolean? = null,
        val bleConnected: Boolean? = null,
        val valetModeOn: Boolean? = null,
        val firmwareWarmupOn: Boolean? = null,
        val vibrationSensitivityLevel: Int? = null,
        val antiBegalKeySec: Int? = null,
        val rfAllowNoPhone: Boolean? = null,
        val emergencyPinSet: Boolean? = null,
        val lending: LendingStatus? = null,
        val phoneAccess: PhoneAccessStatus? = null,
        val carExtras: CarExtras? = null,
        val keylessStart: Boolean? = null,
        val standTest: StandTest? = null,
        val physicalKeyOn: Boolean? = null,
        val moduleTempHigh: Boolean? = null,
        val lastAlarmReason: String? = null,
        val batOffsetMv: Int? = null,
        val starterCooldownSec: Int? = null,
        val resetReason: String? = null,
        val bootCount: Int? = null,
        val protoVer: Int? = null,
        val stateSeq: Long? = null,
        val stateSource: String? = null,
        val warmupRemSec: Int? = null,
        val chargingWeak: Boolean? = null,
        val learnedCrankMs: Int? = null
    ) : WsModuleEvent

    data class HandshakePush(
        val config: EspHandshakeConfig,
        val rawPayload: String
    ) : WsModuleEvent

    data class Error(val message: String) : WsModuleEvent
    data class Disconnected(val reason: String) : WsModuleEvent
}

class MotorWebSocketClient(
    sharedClient: OkHttpClient = MotorHttpClient.createDefaultSharedClient(),
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
    private val jitterProvider: () -> Double = {
        ThreadLocalRandom.current().nextDouble(-0.15, 0.15)
    },
    private val socketOpener: ((Request, WebSocketListener) -> WebSocket)? = null,
    private val context: android.content.Context? = null
) {

    private val client = sharedClient.newBuilder()
        .connectTimeout(3000L, TimeUnit.MILLISECONDS)
        .readTimeout(0L, TimeUnit.MILLISECONDS) // Long-lived WebSocket stream
        .writeTimeout(3000L, TimeUnit.MILLISECONDS)
        .pingInterval(10_000L, TimeUnit.MILLISECONDS)
        .retryOnConnectionFailure(false)
        .build()

    private val _events = MutableSharedFlow<WsModuleEvent>(
        extraBufferCapacity = 32,
        onBufferOverflow = kotlinx.coroutines.channels.BufferOverflow.DROP_OLDEST
    )
    val events: SharedFlow<WsModuleEvent> = _events.asSharedFlow()

    private val lock = Any()
    private val commandMutex = Mutex()
    private var activeSocket: WebSocket? = null
    private var activeIp: String = ""
    private var activePort: Int = DEFAULT_WS_PORT
    private var desiredIp: String = ""
    private var desiredPort: Int = DEFAULT_WS_PORT
    private var isOpen: Boolean = false
    private var isAuthenticated: Boolean = false
    private var isConnecting: Boolean = false
    private var supportsAckCorrelation: Boolean = false
    private var sessionUsesChallengeAuth: Boolean = false
    private var isAutoReconnectPaused: Boolean = false
    private var manualDisconnectRequested: Boolean = false
    private var reconnectAttempt: Int = 0
    private var reconnectGeneration: Long = 0L
    private var connectionSeq: Long = 0L
    private var consecutiveReplyTimeouts: Int = 0
    private var requestCounter: Long = 0L
    private var openedAtMs: Long = 0L
    private var reconnectJob: Job? = null
    private var authTimeoutJob: Job? = null
    private var legacyAuthFallbackJob: Job? = null
    private var lastSerial: String = ""
    private var pendingReply: CompletableDeferred<WsReplyOutcome?>? = null
    private var pendingReplyReqId: String? = null
    private var sessionUsedAuth2: Boolean = false
    private var sessionUsesCmdSig: Boolean = false
    private var sessionSigningKey: String = ""
    private var sessionCmdSeq: Long = 0L

    private sealed interface WsReplyOutcome {
        data class Status(
            val parsedStatus: ModuleStatusBits?,
            val rssi: Int?,
            val rawPayload: String
        ) : WsReplyOutcome

        data class Handshake(val config: EspHandshakeConfig, val rawPayload: String) : WsReplyOutcome
        data class Rejected(val code: String, val message: String) : WsReplyOutcome
    }

    fun isConnected(): Boolean = synchronized(lock) {
        isOpen && isAuthenticated && activeSocket != null
    }

    fun isConnectedTo(ip: String, wsPort: Int = DEFAULT_WS_PORT): Boolean = synchronized(lock) {
        isOpen && isAuthenticated && activeSocket != null && activeIp == ip.trim() && activePort == wsPort
    }

    fun isReconnecting(): Boolean = synchronized(lock) {
        reconnectJob?.isActive == true
    }

    fun updateSerial(serialNumber: String) {
        val clean = sanitizeToken(serialNumber)
        synchronized(lock) {
            lastSerial = clean
        }
    }

    fun connect(
        ip: String,
        wsPort: Int = DEFAULT_WS_PORT,
        serialNumber: String = ""
    ) {
        val cleanIp = ip.trim()
        if (!NetworkValidator.isPrivateLanIp(cleanIp)) return
        if (!NetworkValidator.isValidPort(wsPort)) return

        val cleanSerial = sanitizeToken(serialNumber)

        val previousSocket: WebSocket?
        val jobToCancel: Job?
        val authJobToCancel: Job?
        val fallbackJobToCancel: Job?
        val stalePending: CompletableDeferred<WsReplyOutcome?>?
        val myConnSeq: Long
        synchronized(lock) {
            val serialChanged = lastSerial != cleanSerial
            lastSerial = cleanSerial
            manualDisconnectRequested = false
            isAutoReconnectPaused = false
            val targetChanged = desiredIp != cleanIp || desiredPort != wsPort || serialChanged
            desiredIp = cleanIp
            desiredPort = wsPort
            val isStuckUnauthenticated = isOpen && !isAuthenticated &&
                openedAtMs > 0L && (System.currentTimeMillis() - openedAtMs) > AUTH_HANDSHAKE_TIMEOUT_MS
            if ((isOpen || isConnecting) && activeIp == cleanIp && activePort == wsPort && !serialChanged && !isStuckUnauthenticated) {
                return
            }
            jobToCancel = reconnectJob
            reconnectJob = null
            authJobToCancel = authTimeoutJob
            authTimeoutJob = null
            fallbackJobToCancel = legacyAuthFallbackJob
            legacyAuthFallbackJob = null
            stalePending = pendingReply
            pendingReply = null
            pendingReplyReqId = null
            reconnectGeneration++
            if (targetChanged || !isOpen) {
                reconnectAttempt = 0
            }
            previousSocket = activeSocket
            activeSocket = null
            isOpen = false
            isAuthenticated = false
            sessionUsesChallengeAuth = false
            sessionUsedAuth2 = false
            isConnecting = true
            if (targetChanged) {
                supportsAckCorrelation = false
            }
            activeIp = cleanIp
            activePort = wsPort
            myConnSeq = ++connectionSeq
        }
        jobToCancel?.cancel()
        authJobToCancel?.cancel()
        fallbackJobToCancel?.cancel()
        stalePending?.complete(null)
        previousSocket?.close(1000, "Switch target")

        launchOpenSocket(cleanIp, wsPort, myConnSeq)
    }

    fun retryNow(resetBackoff: Boolean = true): Boolean {
        val targetIp: String
        val targetPort: Int
        val jobToCancel: Job?
        val authJobToCancel: Job?
        val myConnSeq: Long
        synchronized(lock) {
            if (manualDisconnectRequested ||
                !NetworkValidator.isPrivateLanIp(desiredIp) ||
                !NetworkValidator.isValidPort(desiredPort)
            ) {
                return false
            }
            isAutoReconnectPaused = false
            if ((isOpen || isConnecting) && activeIp == desiredIp && activePort == desiredPort) {
                return true
            }
            jobToCancel = reconnectJob
            reconnectJob = null
            authJobToCancel = authTimeoutJob
            authTimeoutJob = null
            val fallbackToCancel = legacyAuthFallbackJob
            legacyAuthFallbackJob = null
            reconnectGeneration++
            if (resetBackoff) {
                reconnectAttempt = 0
            }
            targetIp = desiredIp
            targetPort = desiredPort
            activeIp = targetIp
            activePort = targetPort
            isOpen = false
            isAuthenticated = false
            sessionUsesChallengeAuth = false
            sessionUsedAuth2 = false
            isConnecting = true
            myConnSeq = ++connectionSeq
            fallbackToCancel?.cancel()
        }
        jobToCancel?.cancel()
        authJobToCancel?.cancel()
        launchOpenSocket(targetIp, targetPort, myConnSeq)
        return true
    }

    fun pauseAutoReconnect() {
        val jobToCancel: Job?
        synchronized(lock) {
            isAutoReconnectPaused = true
            jobToCancel = reconnectJob
            reconnectJob = null
            reconnectGeneration++
        }
        jobToCancel?.cancel()
    }

    fun resumeAutoReconnect(retryImmediately: Boolean = true): Boolean {
        val shouldRetry: Boolean
        synchronized(lock) {
            isAutoReconnectPaused = false
            shouldRetry = retryImmediately &&
                !manualDisconnectRequested &&
                !isOpen &&
                !isConnecting
        }
        return if (shouldRetry) retryNow(resetBackoff = true) else false
    }

    /**
     * Closes the active socket when the phone's WiFi/Hotspot link drops, while preserving
     * desired target IP/port and keeping [manualDisconnectRequested] false so automatic
     * reconnection can resume immediately when the Hotspot/WiFi comes back.
     */
    fun suspendForNetworkLoss(reason: String = "Wi-Fi/Hotspot terputus") {
        val toClose: WebSocket?
        val pending: CompletableDeferred<WsReplyOutcome?>?
        val jobToCancel: Job?
        val authJobToCancel: Job?
        val fallbackJobToCancel: Job?
        synchronized(lock) {
            isAutoReconnectPaused = true
            jobToCancel = reconnectJob
            reconnectJob = null
            authJobToCancel = authTimeoutJob
            authTimeoutJob = null
            fallbackJobToCancel = legacyAuthFallbackJob
            legacyAuthFallbackJob = null
            reconnectGeneration++
            reconnectAttempt = 0
            connectionSeq++
            toClose = activeSocket
            activeSocket = null
            isOpen = false
            isAuthenticated = false
            sessionUsesChallengeAuth = false
            isConnecting = false
            pending = pendingReply
            pendingReply = null
            pendingReplyReqId = null
        }
        jobToCancel?.cancel()
        authJobToCancel?.cancel()
        fallbackJobToCancel?.cancel()
        pending?.complete(null)
        toClose?.close(1000, reason)
    }

    fun disconnect(reason: String = "Manual disconnect", clearTarget: Boolean = true) {
        val toClose: WebSocket?
        val pending: CompletableDeferred<WsReplyOutcome?>?
        val jobToCancel: Job?
        val authJobToCancel: Job?
        val fallbackJobToCancel: Job?
        synchronized(lock) {
            manualDisconnectRequested = true
            isAutoReconnectPaused = false
            jobToCancel = reconnectJob
            reconnectJob = null
            authJobToCancel = authTimeoutJob
            authTimeoutJob = null
            fallbackJobToCancel = legacyAuthFallbackJob
            legacyAuthFallbackJob = null
            reconnectGeneration++
            reconnectAttempt = 0
            connectionSeq++
            if (clearTarget) {
                desiredIp = ""
            }
            toClose = activeSocket
            activeSocket = null
            isOpen = false
            isAuthenticated = false
            sessionUsesChallengeAuth = false
            isConnecting = false
            supportsAckCorrelation = false
            pending = pendingReply
            pendingReply = null
            pendingReplyReqId = null
        }
        jobToCancel?.cancel()
        authJobToCancel?.cancel()
        fallbackJobToCancel?.cancel()
        pending?.complete(null)
        toClose?.close(1000, reason)
    }

    private fun launchOpenSocket(cleanIp: String, wsPort: Int, myConnSeq: Long) {
        val wsUrl = "ws://$cleanIp:$wsPort/"
        val request = Request.Builder()
            .url(wsUrl)
            .header("User-Agent", "Sarama_SmartKey-Android/${BuildConfig.VERSION_NAME}")
            .build()

        val listener = object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                var shouldAbort = false
                var jobToCancel: Job? = null
                val serialToQuery: String
                synchronized(lock) {
                    val isMatchingAttempt = connectionSeq == myConnSeq &&
                        !manualDisconnectRequested &&
                        activeIp == cleanIp &&
                        activePort == wsPort &&
                        (activeSocket == null || activeSocket === webSocket)
                    if (!isMatchingAttempt) {
                        shouldAbort = true
                    } else {
                        activeSocket = webSocket
                        isOpen = true
                        isAuthenticated = false
                        sessionUsesChallengeAuth = false
                        openedAtMs = System.currentTimeMillis()
                        isConnecting = false
                        reconnectAttempt = 0
                        consecutiveReplyTimeouts = 0
                        jobToCancel = reconnectJob
                        reconnectJob = null
                        reconnectGeneration++
                    }
                    serialToQuery = lastSerial
                }
                jobToCancel?.cancel()
                if (shouldAbort) {
                    webSocket.close(1000, "Stale socket")
                    return
                }
                // Firmware v5.4+ langsung mengirim {"type":"challenge","nonce":"..."} begitu terhubung.
                // Jika dalam 550ms belum ada challenge, minta ulang tanpa pernah mengirim Kode Perangkat.
                scheduleLegacyAuthFallback(webSocket, myConnSeq, serialToQuery)
                scheduleAuthTimeoutWatchdog(webSocket, myConnSeq)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                val isCurrent = synchronized(lock) {
                    val ok = activeSocket === webSocket && isOpen
                    if (ok) consecutiveReplyTimeouts = 0
                    ok
                }
                if (!isCurrent) return
                handleIncomingPayload(cleanIp, wsPort, text)
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(1000, null)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                val wasCurrent = clearIfCurrent(webSocket, myConnSeq)
                if (wasCurrent) {
                    _events.tryEmit(WsModuleEvent.Disconnected(reason.ifBlank { "Koneksi langsung terputus ($code)" }))
                    scheduleReconnectIfNeeded()
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                val wasCurrent = clearIfCurrent(webSocket, myConnSeq)
                if (wasCurrent) {
                    val msg = t.localizedMessage ?: "Koneksi langsung gagal"
                    _events.tryEmit(WsModuleEvent.Error(msg))
                    _events.tryEmit(WsModuleEvent.Disconnected(msg))
                    scheduleReconnectIfNeeded()
                }
            }
        }

        val socket = try {
            socketOpener?.invoke(request, listener) ?: client.newWebSocket(request, listener)
        } catch (t: Throwable) {
            val cleared = synchronized(lock) {
                if (connectionSeq == myConnSeq && activeSocket == null && isConnecting) {
                    isConnecting = false
                    connectionSeq++
                    true
                } else {
                    false
                }
            }
            if (cleared) {
                val msg = t.localizedMessage ?: "Gagal membuka koneksi langsung"
                _events.tryEmit(WsModuleEvent.Error(msg))
                _events.tryEmit(WsModuleEvent.Disconnected(msg))
                scheduleReconnectIfNeeded()
            }
            return
        }

        var shouldCloseSuperseded = false
        synchronized(lock) {
            val isStillCurrentAttempt = connectionSeq == myConnSeq &&
                activeIp == cleanIp &&
                activePort == wsPort &&
                !manualDisconnectRequested
            if (isStillCurrentAttempt) {
                if (activeSocket == null && (isConnecting || isOpen)) {
                    activeSocket = socket
                }
            } else if (activeSocket !== socket) {
                shouldCloseSuperseded = true
            }
        }
        if (shouldCloseSuperseded) {
            socket.close(1000, "Superseded")
        }
    }

    private fun scheduleReconnectIfNeeded() {
        val targetIp: String
        val targetPort: Int
        val attempt: Int
        val delayMs: Long
        val gen: Long
        synchronized(lock) {
            if (manualDisconnectRequested || isAutoReconnectPaused) return
            if (isOpen || isConnecting) return
            if (reconnectJob?.isActive == true) return
            if (!NetworkValidator.isPrivateLanIp(desiredIp) || !NetworkValidator.isValidPort(desiredPort)) return

            reconnectAttempt += 1
            attempt = reconnectAttempt
            gen = ++reconnectGeneration
            targetIp = desiredIp
            targetPort = desiredPort
            delayMs = computeReconnectDelayMs(
                attempt = attempt,
                maxDelayMs = HOTSPOT_RECONNECT_CAP_MS,
                jitterRatio = jitterProvider()
            )
        }

        _events.tryEmit(
            WsModuleEvent.Reconnecting(
                ip = targetIp,
                wsPort = targetPort,
                attempt = attempt,
                delayMs = delayMs
            )
        )

        val job = scope.launch {
            delay(delayMs)
            val myConnSeq: Long
            synchronized(lock) {
                if (reconnectGeneration != gen ||
                    manualDisconnectRequested ||
                    isOpen ||
                    isConnecting ||
                    desiredIp != targetIp ||
                    desiredPort != targetPort
                ) {
                    return@launch
                }
                reconnectJob = null
                activeIp = targetIp
                activePort = targetPort
                isConnecting = true
                myConnSeq = ++connectionSeq
            }
            launchOpenSocket(targetIp, targetPort, myConnSeq)
        }

        var shouldCancelJob = false
        synchronized(lock) {
            if (reconnectGeneration != gen) {
                shouldCancelJob = true
            } else if (!job.isCompleted && !manualDisconnectRequested && !isOpen && !isConnecting) {
                reconnectJob = job
            }
        }
        if (shouldCancelJob) {
            job.cancel()
        }
    }

    suspend fun sendCommandAndAwaitStatus(
        ip: String,
        wsPort: Int = DEFAULT_WS_PORT,
        serialNumber: String,
        encodedCommand: String,
        timeoutMs: Long = DEFAULT_CMD_TIMEOUT_MS
    ): MotorCommandResult? = withContext(Dispatchers.IO) {
        val cleanIp = ip.trim()
        if (!NetworkValidator.isPrivateLanIp(cleanIp)) {
            return@withContext null
        }
        if (!NetworkValidator.isValidPort(wsPort)) {
            return@withContext null
        }

        val cleanSerial = sanitizeToken(serialNumber)
        val cleanCmd = sanitizeCommandPath(encodedCommand).replace("%20", " ")
        if (cleanCmd.isBlank() || cleanCmd.contains("..")) return@withContext null

        return@withContext commandMutex.withLock {
            val deferred = CompletableDeferred<WsReplyOutcome?>()
            val socket: WebSocket?
            val basePayload: String
            val wirePayload: String
            synchronized(lock) {
                if (!isOpen || !isAuthenticated || activeSocket == null || activeIp != cleanIp || activePort != wsPort) {
                    return@withLock null
                }
                basePayload = if (sessionUsesChallengeAuth) cleanCmd else "$cleanSerial$cleanCmd"
                socket = activeSocket
                pendingReply = deferred
                val rawWirePayload = if (supportsAckCorrelation) {
                    val reqId = (++requestCounter).toString()
                    pendingReplyReqId = reqId
                    "$basePayload|$reqId"
                } else {
                    pendingReplyReqId = null
                    basePayload
                }
                wirePayload = if (sessionUsesCmdSig && sessionSigningKey.isNotEmpty()) {
                    val seq = ++sessionCmdSeq
                    ProtocolAuthUtils.signSessionCommand(sessionSigningKey, seq, rawWirePayload)
                } else {
                    rawWirePayload
                }
            }

            val startMs = System.currentTimeMillis()
            val queued = socket?.send(wirePayload) == true
            if (!queued) {
                synchronized(lock) {
                    if (pendingReply === deferred) {
                        pendingReply = null
                        pendingReplyReqId = null
                    }
                }
                if (socket != null && clearIfCurrent(socket)) {
                    socket.close(1000, "WS send failed")
                    _events.tryEmit(WsModuleEvent.Disconnected("Gagal mengirim perintah langsung"))
                    scheduleReconnectIfNeeded()
                }
                return@withLock null
            }

            val outcome = try {
                withTimeoutOrNull(timeoutMs) {
                    deferred.await()
                }
            } finally {
                synchronized(lock) {
                    if (pendingReply === deferred) {
                        pendingReply = null
                        pendingReplyReqId = null
                    }
                }
            }
            var shouldDropSocket = false
            synchronized(lock) {
                if (outcome != null) {
                    consecutiveReplyTimeouts = 0
                } else if (socket === activeSocket) {
                    consecutiveReplyTimeouts += 1
                    shouldDropSocket = consecutiveReplyTimeouts >= 3
                }
            }
            if (shouldDropSocket && clearIfCurrent(socket)) {
                socket.close(1000, "WS reply timeout")
                _events.tryEmit(WsModuleEvent.Disconnected("Koneksi langsung tidak merespons"))
                scheduleReconnectIfNeeded()
            }
            val latency = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
            val wsUrl = "ws://$cleanIp:$wsPort/$basePayload"

            when (outcome) {
                is WsReplyOutcome.Status -> MotorCommandResult.Success(
                    statusCode = 200,
                    body = "Terhubung",
                    parsedStatus = outcome.parsedStatus,
                    latencyMs = latency,
                    url = wsUrl,
                    rawBody = outcome.rawPayload
                )
                is WsReplyOutcome.Handshake -> MotorCommandResult.Success(
                    statusCode = 200,
                    body = "Koneksi langsung siap",
                    parsedStatus = null,
                    latencyMs = latency,
                    url = wsUrl,
                    rawBody = outcome.rawPayload,
                    parsedHandshake = outcome.config
                )
                is WsReplyOutcome.Rejected -> MotorCommandResult.Failure(
                    message = when {
                        outcome.code.equals("CMD_SIG_INVALID", ignoreCase = true) ->
                            "Tanda tangan perintah tidak valid"
                        outcome.code.equals("UNAUTHORIZED", ignoreCase = true) ||
                            outcome.code.equals("AUTH_REQUIRED", ignoreCase = true) ->
                            "Kode Perangkat tidak cocok"
                        outcome.code.equals("RATE_LIMITED", ignoreCase = true) ->
                            "Terlalu banyak percobaan Kode salah — tunggu beberapa detik"
                        else -> "Perintah ditolak: ${outcome.message}"
                    },
                    statusCode = when {
                        outcome.code.equals("CMD_SIG_INVALID", ignoreCase = true) ||
                            outcome.code.equals("UNAUTHORIZED", ignoreCase = true) ||
                            outcome.code.equals("AUTH_REQUIRED", ignoreCase = true) -> 401
                        outcome.code.equals("RATE_LIMITED", ignoreCase = true) -> 429
                        outcome.code.equals("STARTER_BUSY", ignoreCase = true) -> 409
                        else -> 400
                    },
                    latencyMs = latency,
                    url = wsUrl
                )
                null -> null // Timeout -> fall back to HTTP safely
            }
        }
    }

    private fun scheduleLegacyAuthFallback(
        webSocket: WebSocket,
        myConnSeq: Long,
        serialToQuery: String
    ) {
        val prevFallbackJob: Job?
        val job = scope.launch {
            delay(LEGACY_AUTH_FALLBACK_DELAY_MS)
            val shouldSendLegacy = synchronized(lock) {
                activeSocket === webSocket &&
                    isOpen &&
                    !isAuthenticated &&
                    !sessionUsesChallengeAuth &&
                    connectionSeq == myConnSeq
            }
            if (shouldSendLegacy && serialToQuery.length >= 6) {
                // Tidak ada challenge: host ini belum terbukti modul Autora. Jangan kirim Kode Perangkat (kunci HMAC)
                // dalam teks biasa; cukup minta challenge ulang, watchdog autentikasi menutup soket bila tetap diam.
                webSocket.send("challenge")
            }
        }
        synchronized(lock) {
            prevFallbackJob = legacyAuthFallbackJob
            legacyAuthFallbackJob = job
        }
        prevFallbackJob?.cancel()
    }

    private fun scheduleAuthTimeoutWatchdog(webSocket: WebSocket, myConnSeq: Long) {
        val prevAuthJob: Job?
        val job = scope.launch {
            delay(AUTH_HANDSHAKE_TIMEOUT_MS)
            val stuck = synchronized(lock) {
                activeSocket === webSocket && isOpen && !isAuthenticated && connectionSeq == myConnSeq
            }
            if (stuck && clearIfCurrent(webSocket, myConnSeq)) {
                webSocket.close(1000, "Auth handshake timeout")
                _events.tryEmit(WsModuleEvent.Error("Koneksi langsung lambat — menyambung ulang..."))
                _events.tryEmit(WsModuleEvent.Disconnected("Verifikasi koneksi lambat"))
                scheduleReconnectIfNeeded()
            }
        }
        synchronized(lock) {
            prevAuthJob = authTimeoutJob
            authTimeoutJob = job
        }
        prevAuthJob?.cancel()
    }

    private fun clearIfCurrent(socket: WebSocket, expectedConnSeq: Long? = null): Boolean {
        val pending: CompletableDeferred<WsReplyOutcome?>?
        val authJobToCancel: Job?
        val fallbackJobToCancel: Job?
        val matched: Boolean
        synchronized(lock) {
            matched = activeSocket === socket ||
                (expectedConnSeq != null && activeSocket == null && isConnecting && connectionSeq == expectedConnSeq)
            if (matched) {
                activeSocket = null
                isOpen = false
                isAuthenticated = false
                sessionUsesChallengeAuth = false
                sessionUsedAuth2 = false
                sessionUsesCmdSig = false
                sessionSigningKey = ""
                sessionCmdSeq = 0L
                isConnecting = false
                connectionSeq++
                authJobToCancel = authTimeoutJob
                authTimeoutJob = null
                fallbackJobToCancel = legacyAuthFallbackJob
                legacyAuthFallbackJob = null
                pending = pendingReply
                pendingReply = null
                pendingReplyReqId = null
            } else {
                authJobToCancel = null
                fallbackJobToCancel = null
                pending = null
            }
        }
        authJobToCancel?.cancel()
        fallbackJobToCancel?.cancel()
        pending?.complete(null)
        return matched
    }

    private fun handleIncomingPayload(ip: String, wsPort: Int, rawText: String) {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) return

        val jsonObj = if (trimmed.startsWith("{")) {
            runCatching { SimpleJsonParser.parse(trimmed) as? Map<*, *> }.getOrNull()
        } else null

        if (jsonObj != null) {
            val type = (jsonObj["type"] as? String)?.trim()?.lowercase()
            if (type == "challenge") {
                val nonce = (jsonObj["nonce"] as? String)?.trim().orEmpty()
                if (nonce.isNotEmpty()) {
                    val socketToReply: WebSocket?
                    val serialForHmac: String
                    val fallbackToCancel: Job?
                    synchronized(lock) {
                        socketToReply = activeSocket
                        serialForHmac = lastSerial
                        sessionUsesChallengeAuth = true
                        fallbackToCancel = legacyAuthFallbackJob
                        legacyAuthFallbackJob = null
                    }
                    fallbackToCancel?.cancel()
                    if (serialForHmac.isBlank()) {
                        pauseAutoReconnect()
                        socketToReply?.close(1000, "Serial belum diatur")
                        _events.tryEmit(WsModuleEvent.Error("UNAUTHORIZED: Kode Perangkat belum diatur"))
                        return
                    }
                    val hasPhoneLock = jsonObj.containsKey("phoneLock")
                    val phoneLock = jsonObj["phoneLock"] as? Boolean ?: false
                    val phonePairMode = (jsonObj["phonePairMode"] as? Number)?.toInt() ?: 0
                    val cmdSig = (jsonObj["cmdSig"] as? Boolean) == true
                    val ctx = context
                    val existingKey = if (hasPhoneLock && ctx != null) {
                        id.sarama.autora.data.PhoneKeyManager.getExisting(ctx, serialForHmac)
                    } else null
                    val sel = id.sarama.autora.data.PhoneKeyManager.selectChallengeReplyDetailed(
                        hasPhoneLockField = hasPhoneLock && ctx != null,
                        phoneLock = phoneLock,
                        phonePairMode = phonePairMode,
                        serial = serialForHmac,
                        nonce = nonce,
                        existingKey = existingKey,
                        getOrCreateKey = {
                            if (ctx != null) id.sarama.autora.data.PhoneKeyManager.getOrCreate(ctx, serialForHmac) else null
                        }
                    )
                    synchronized(lock) {
                        sessionUsedAuth2 = sel.usedAuth2
                        sessionUsesCmdSig = cmdSig
                        sessionSigningKey = if (cmdSig) ProtocolAuthUtils.deriveSessionKey(sel.signingKey, nonce) else ""
                        sessionCmdSeq = 0L
                    }
                    socketToReply?.send(sel.replyCommand)
                }
                return
            }

            if (type == "phone_bound") {
                val slot = (jsonObj["slot"] as? Number)?.toInt() ?: 1
                val serialForBind = synchronized(lock) { lastSerial }
                if (context != null && serialForBind.isNotBlank()) {
                    id.sarama.autora.data.PhoneKeyManager.markEnrolled(context, serialForBind, slot)
                }
                return
            }

            if (type == "error") {
                val code = (jsonObj["code"] as? String)?.trim().orEmpty().ifEmpty { "ERROR" }
                val message = (jsonObj["message"] as? String)?.trim().orEmpty().ifEmpty { "Perintah ditolak perangkat" }
                val isTransientTimeout = code.equals("AUTH_TIMEOUT", ignoreCase = true) ||
                    message.contains("Timeout verifikasi", ignoreCase = true) ||
                    message.contains("Waktu verifikasi", ignoreCase = true)
                if (code.equals("PHONE_LOCKED", ignoreCase = true)) {
                    val (serialLocked, usedAuth2) = synchronized(lock) { lastSerial to sessionUsedAuth2 }
                    if (usedAuth2 && context != null && serialLocked.isNotBlank()) {
                        id.sarama.autora.data.PhoneKeyManager.markUnenrolled(context, serialLocked)
                    }
                }
                if (code.equals("UNAUTHORIZED", ignoreCase = true) ||
                    code.equals("AUTH_REQUIRED", ignoreCase = true) ||
                    code.equals("PHONE_LOCKED", ignoreCase = true) ||
                    code.equals("RATE_LIMITED", ignoreCase = true)
                ) {
                    synchronized(lock) {
                        isAuthenticated = false
                    }
                    if (!isTransientTimeout) {
                        pauseAutoReconnect()
                    }
                }
                completePending(WsReplyOutcome.Rejected(code, message))
                _events.tryEmit(WsModuleEvent.Error("$code: $message"))
                return
            }

            if (type == "status" || type == "pong" || jsonObj.containsKey("code")) {
                val (serialAuthed, usedAuth2) = synchronized(lock) { lastSerial to sessionUsedAuth2 }
                if (usedAuth2 && context != null && serialAuthed.isNotBlank()) {
                    id.sarama.autora.data.PhoneKeyManager.ensureEnrolledIfMissing(context, serialAuthed)
                }
                markAuthenticatedAndNotify(ip, wsPort)
                val ackId = (jsonObj["ackId"] as? String)?.trim()?.takeIf { it.isNotEmpty() }
                if (ackId != null || jsonObj["wsAck"] == true) {
                    synchronized(lock) {
                        supportsAckCorrelation = true
                    }
                }
                val parsedPush = ModuleTelemetryParser.parseStatusPush(
                    jsonObj = jsonObj,
                    rawPayload = trimmed,
                    ip = ip,
                    wsPort = wsPort
                )
                completePending(
                    outcome = WsReplyOutcome.Status(
                        parsedStatus = parsedPush.statusPush.parsedStatus,
                        rssi = parsedPush.statusPush.rssi,
                        rawPayload = trimmed
                    ),
                    incomingAckId = ackId
                )
                _events.tryEmit(parsedPush.statusPush)
                return
            }
        }

        val handshake = EspHandshakeParser.detectAndParseJson(trimmed)
        if (handshake != null) {
            markAuthenticatedAndNotify(ip, wsPort)
            if (trimmed.contains("\"wsAck\":true", ignoreCase = true)) {
                synchronized(lock) { supportsAckCorrelation = true }
            }
            completePending(WsReplyOutcome.Handshake(handshake, trimmed))
            _events.tryEmit(WsModuleEvent.HandshakePush(handshake, trimmed))
            return
        }

        val fallbackParsed = MotorHttpClient.parseModuleResponse(trimmed)
        if (fallbackParsed != null) {
            markAuthenticatedAndNotify(ip, wsPort)
            completePending(
                WsReplyOutcome.Status(
                    parsedStatus = fallbackParsed,
                    rssi = null,
                    rawPayload = trimmed
                )
            )
            _events.tryEmit(
                WsModuleEvent.StatusPush(
                    ip = ip,
                    wsPort = wsPort,
                    parsedStatus = fallbackParsed,
                    rssi = null,
                    silentMode = null,
                    rawPayload = trimmed
                )
            )
        }
    }

    private fun markAuthenticatedAndNotify(ip: String, wsPort: Int) {
        val authJobToCancel: Job?
        val fallbackJobToCancel: Job?
        val becameAuthenticated = synchronized(lock) {
            if (!isAuthenticated && isOpen) {
                isAuthenticated = true
                authJobToCancel = authTimeoutJob
                authTimeoutJob = null
                fallbackJobToCancel = legacyAuthFallbackJob
                legacyAuthFallbackJob = null
                true
            } else {
                authJobToCancel = null
                fallbackJobToCancel = null
                false
            }
        }
        authJobToCancel?.cancel()
        fallbackJobToCancel?.cancel()
        if (becameAuthenticated) {
            _events.tryEmit(WsModuleEvent.Connected(ip, wsPort))
        }
    }

    private fun completePending(
        outcome: WsReplyOutcome,
        incomingAckId: String? = null
    ) {
        val pending: CompletableDeferred<WsReplyOutcome?>?
        synchronized(lock) {
            val expected = pendingReplyReqId
            val shouldResolve = when {
                outcome is WsReplyOutcome.Rejected ->
                    incomingAckId == null || expected == null || incomingAckId == expected
                outcome is WsReplyOutcome.Handshake -> incomingAckId == null || expected == null || incomingAckId == expected
                expected != null -> incomingAckId == expected
                else -> true
            }
            if (shouldResolve) {
                pending = pendingReply
                pendingReply = null
                pendingReplyReqId = null
            } else {
                pending = null
            }
        }
        pending?.complete(outcome)
    }

    fun enableAckCorrelationIfSupported(rawHandshakeJson: String) {
        if (rawHandshakeJson.contains("\"wsAck\":true", ignoreCase = true)) {
            synchronized(lock) {
                supportsAckCorrelation = true
            }
        }
    }

    private fun sanitizeToken(raw: String): String = ProtocolAuthUtils.sanitizePathToken(raw)

    private fun sanitizeCommandPath(raw: String): String = ProtocolAuthUtils.sanitizeCommandPath(raw)

    companion object {
        const val DEFAULT_WS_PORT = 81
        const val DEFAULT_CMD_TIMEOUT_MS = 2600L
        const val AUTH_HANDSHAKE_TIMEOUT_MS = 3_500L
        const val LEGACY_AUTH_FALLBACK_DELAY_MS = 550L
        const val BASE_RECONNECT_DELAY_MS = 1_000L
        const val HOTSPOT_RECONNECT_CAP_MS = 10_000L
        const val MAX_RECONNECT_DELAY_MS = 30_000L

        /**
         * Computes RFC 2104 HMAC-SHA256 hex digest using the uppercase Serial Number as key,
         * matching firmware `computeHmacSha256HexUpperKey()` in `crypto_auth.h`.
         */
        fun computeHmacSha256Hex(rawKey: String, message: String): String =
            ProtocolAuthUtils.computeHmacSha256HexUpperKey(rawKey, message)

        fun computeReconnectDelayMs(
            attempt: Int,
            baseDelayMs: Long = BASE_RECONNECT_DELAY_MS,
            maxDelayMs: Long = MAX_RECONNECT_DELAY_MS,
            jitterRatio: Double = 0.0
        ): Long {
            if (attempt <= 0) return 0L
            val safeBase = baseDelayMs.coerceAtLeast(100L)
            val safeMax = maxDelayMs.coerceAtLeast(safeBase)
            val shift = (attempt - 1).coerceIn(0, 20)
            val exponential = safeBase.toDouble() * (1L shl shift).toDouble()
            val capped = exponential.coerceAtMost(safeMax.toDouble())
            val clampedJitter = jitterRatio.coerceIn(-0.25, 0.25)
            return (capped * (1.0 + clampedJitter)).roundToLong().coerceIn(safeBase, safeMax)
        }
    }
}
