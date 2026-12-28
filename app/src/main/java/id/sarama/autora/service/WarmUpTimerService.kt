package id.sarama.autora.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import id.sarama.autora.MainActivity
import id.sarama.autora.R
import id.sarama.autora.WifiMotorApp
import id.sarama.autora.data.MotorAction
import id.sarama.autora.data.WifiMotorRepository
import id.sarama.autora.network.MotorCommandResult
import id.sarama.autora.network.ModuleStatusBits
import id.sarama.autora.viewmodel.WarmUpTimerState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class WarmUpCompletionEvent(
    val motorName: String,
    val shutdownSucceeded: Boolean,
    val parsedStatus: ModuleStatusBits? = null,
    val latencyMs: Long = 0L,
    val errorMessage: String? = null,
    val takenOverByDriver: Boolean = false
)

/**
 * Foreground Service that keeps the engine warm-up countdown and automatic
 * engine shutdown alive even when the user leaves the app, closes the Activity,
 * or turns off the screen.
 */
class WarmUpTimerService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var countdownJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null

    @Volatile
    private var serviceGeneration: Long = 0L

    @Volatile
    private var endElapsedMs: Long = 0L

    @Volatile
    private var totalSeconds: Int = 0

    @Volatile
    private var motorName: String = "Motor"

    @Volatile
    private var isCarMode: Boolean = false

    private val repository: WifiMotorRepository
        get() = (application as WifiMotorApp).repository

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val durationSec = intent.getIntExtra(EXTRA_DURATION_SECONDS, 180).coerceAtLeast(10)
                val name = intent.getStringExtra(EXTRA_MOTOR_NAME)?.takeIf { it.isNotBlank() } ?: "Motor"
                val carMode = intent.getBooleanExtra(EXTRA_IS_CAR_MODE, false)
                startCountdown(durationSec, name, carMode)
            }
            ACTION_EXTEND -> {
                val extraSec = intent.getIntExtra(EXTRA_EXTRA_SECONDS, 60).coerceAtLeast(10)
                if (_state.value.isRunning && endElapsedMs > 0L) {
                    endElapsedMs += extraSec * 1000L
                    totalSeconds += extraSec
                    val remMs = (endElapsedMs - SystemClock.elapsedRealtime()).coerceAtLeast(1000L)
                    acquireWakeLock(remMs + 30_000L)
                    val remSec = ((remMs + 999L) / 1000L)
                        .toInt()
                        .coerceAtLeast(1)
                    val updated = WarmUpTimerState(
                        isRunning = true,
                        totalSeconds = totalSeconds,
                        remainingSeconds = remSec,
                        motorName = motorName
                    )
                    _state.value = updated
                    updateNotification(updated)
                }
            }
            ACTION_CANCEL_KEEP_RUNNING -> {
                val myGen = ++serviceGeneration
                val cancelFirmware = intent.getBooleanExtra(EXTRA_CANCEL_FIRMWARE, false)
                if (cancelFirmware) {
                    val currentCarMode = intent.getBooleanExtra(EXTRA_IS_CAR_MODE, isCarMode)
                    countdownJob?.cancel()
                    countdownJob = null
                    endElapsedMs = 0L
                    _state.value = WarmUpTimerState()
                    serviceScope.launch {
                        try {
                            val cancelAction = if (currentCarMode) MotorAction.CAR_WARMUP_CANCEL else MotorAction.WARMUP_CANCEL
                            runCatching { repository.executeAction(action = cancelAction, triggerHaptic = false) }
                        } finally {
                            if (serviceGeneration == myGen) {
                                stopForegroundAndSelf()
                            }
                        }
                    }
                } else {
                    stopCountdownAndSelf()
                }
            }
            ACTION_STOP_AND_SHUTDOWN -> {
                val myGen = ++serviceGeneration
                countdownJob?.cancel()
                countdownJob = null
                endElapsedMs = 0L
                val currentName = intent.getStringExtra(EXTRA_MOTOR_NAME)?.takeIf { it.isNotBlank() } ?: motorName
                val currentCarMode = intent.getBooleanExtra(EXTRA_IS_CAR_MODE, isCarMode)
                _state.value = WarmUpTimerState()
                val fgOk = startForegroundCompat(
                    buildNotification(
                        WarmUpTimerState(
                            isRunning = false,
                            totalSeconds = 1,
                            remainingSeconds = 0,
                            motorName = currentName
                        )
                    )
                )
                acquireWakeLock(20_000L)
                serviceScope.launch {
                    try {
                        executeAutoShutdown(currentName, currentCarMode, notifyFinished = false)
                    } finally {
                        if (serviceGeneration == myGen) {
                            if (fgOk) {
                                stopForegroundAndSelf()
                            } else {
                                isStartPendingOrRunning.set(false)
                                releaseWakeLock()
                                stopSelf()
                            }
                        }
                    }
                }
            }
            else -> {
                if (!_state.value.isRunning) {
                    stopForegroundAndSelf()
                }
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        isStartPendingOrRunning.set(false)
        countdownJob?.cancel()
        countdownJob = null
        endElapsedMs = 0L
        _state.value = WarmUpTimerState()
        releaseWakeLock()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun startCountdown(durationSeconds: Int, name: String, carMode: Boolean) {
        val myGen = ++serviceGeneration
        countdownJob?.cancel()
        motorName = name
        isCarMode = carMode
        totalSeconds = durationSeconds
        endElapsedMs = SystemClock.elapsedRealtime() + durationSeconds * 1000L

        val initial = WarmUpTimerState(
            isRunning = true,
            totalSeconds = totalSeconds,
            remainingSeconds = durationSeconds,
            motorName = motorName
        )
        _state.value = initial
        if (!startForegroundCompat(buildNotification(initial))) {
            isStartPendingOrRunning.set(false)
            endElapsedMs = 0L
            _state.value = WarmUpTimerState()
            releaseWakeLock()
            stopSelf()
            return
        }
        acquireWakeLock(durationSeconds * 1000L + 30_000L)

        countdownJob = serviceScope.launch {
            while (isActive && _state.value.isRunning && serviceGeneration == myGen) {
                val remainingMs = endElapsedMs - SystemClock.elapsedRealtime()
                val nextRemSec = ((remainingMs + 999L) / 1000L).toInt().coerceAtLeast(0)
                val current = _state.value
                if (current.isRunning && current.remainingSeconds != nextRemSec) {
                    val updated = current.copy(remainingSeconds = nextRemSec)
                    _state.value = updated
                    updateNotification(updated)
                }
                if (remainingMs <= 0L) break
                delay(minOf(1000L, remainingMs.coerceAtLeast(100L)))
            }

            if (!isActive || !_state.value.isRunning || serviceGeneration != myGen) return@launch

            val finishedName = motorName
            val finishedCarMode = isCarMode
            endElapsedMs = 0L
            _state.value = WarmUpTimerState()
            try {
                val takenOver = checkTakenOverByDriver()
                if (takenOver == null) {
                    // Kondisi kendaraan tidak diketahui: jangan mengirim perintah mati secara buta. Modul punya timer sendiri.
                    repository.notifyWarmUpFinished(motorName = finishedName, shutdownSucceeded = false)
                    _completionEvents.tryEmit(
                        WarmUpCompletionEvent(
                            motorName = finishedName,
                            shutdownSucceeded = false,
                            errorMessage = "Perangkat tidak terjangkau saat timer pemanasan habis."
                        )
                    )
                } else if (takenOver) {
                    repository.notifyWarmUpFinished(
                        motorName = finishedName,
                        shutdownSucceeded = false,
                        takenOverByDriver = true
                    )
                    _completionEvents.tryEmit(
                        WarmUpCompletionEvent(
                            motorName = finishedName,
                            shutdownSucceeded = false,
                            takenOverByDriver = true
                        )
                    )
                } else {
                    executeAutoShutdown(finishedName, finishedCarMode, notifyFinished = true)
                }
            } finally {
                if (serviceGeneration == myGen) {
                    stopForegroundAndSelf()
                }
            }
        }
    }

    /**
     * Timer habis tidak berarti kendaraan masih parkir: pengemudi bisa sudah mengambil alih (injak rem / kunci fisik)
     * sementara layar aplikasi tertutup. Modul lalu melaporkan pemanasan nonaktif dengan kontak tetap ON,
     * dan pada kondisi itu perintah mati TIDAK boleh dikirim. Pemutusan saat parkir juga dilakukan modul sendiri.
     */
    private suspend fun checkTakenOverByDriver(): Boolean? {
        repeat(2) { attempt ->
            val status = repository.executeAction(action = MotorAction.STATUS, triggerHaptic = false)
            if (status is MotorCommandResult.Success) {
                return isWarmUpTakenOver(status.rawBody, status.parsedStatus?.ignitionOn == true)
            }
            if (attempt == 0) delay(700L)
        }
        return null
    }

    private suspend fun executeAutoShutdown(
        targetName: String,
        carMode: Boolean,
        notifyFinished: Boolean
    ) {
        val action = if (carMode) MotorAction.CAR_ENGINE_STOP else MotorAction.IGNITION_OFF
        val stopResult = repository.executeAction(action = action)
        val shutdownOk = stopResult is MotorCommandResult.Success
        if (notifyFinished) {
            repository.notifyWarmUpFinished(motorName = targetName, shutdownSucceeded = shutdownOk)
        }
        val event = when (stopResult) {
            is MotorCommandResult.Success -> WarmUpCompletionEvent(
                motorName = targetName,
                shutdownSucceeded = true,
                parsedStatus = stopResult.parsedStatus,
                latencyMs = stopResult.latencyMs
            )
            is MotorCommandResult.Failure -> WarmUpCompletionEvent(
                motorName = targetName,
                shutdownSucceeded = false,
                errorMessage = stopResult.message
            )
        }
        _completionEvents.tryEmit(event)
    }

    private fun stopCountdownAndSelf() {
        countdownJob?.cancel()
        countdownJob = null
        endElapsedMs = 0L
        _state.value = WarmUpTimerState()
        stopForegroundAndSelf()
    }

    private fun stopForegroundAndSelf() {
        isStartPendingOrRunning.set(false)
        releaseWakeLock()
        try {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } catch (_: Exception) {
        }
        stopSelf()
    }

    private fun acquireWakeLock(timeoutMs: Long) {
        try {
            val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
            val wl = wakeLock ?: pm.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                "SaramaMotor:WarmUpTimerWakeLock"
            ).apply {
                setReferenceCounted(false)
                wakeLock = this
            }
            wl.acquire(timeoutMs.coerceIn(15_000L, 45 * 60 * 1000L))
        } catch (_: Exception) {
        }
    }

    private fun releaseWakeLock() {
        try {
            wakeLock?.let { if (it.isHeld) it.release() }
        } catch (_: Exception) {
        }
    }

    private fun startForegroundCompat(notification: Notification): Boolean {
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
        } catch (_: Exception) {
            false
        }
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Hitung Mundur Pemanasan Mesin",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Menjaga hitung mundur pemanasan mesin dan mematikan mesin otomatis di latar belakang."
                setShowBadge(false)
            }
            nm.createNotificationChannel(channel)
        }
    }

    private fun updateNotification(timerState: WarmUpTimerState) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIFICATION_ID, buildNotification(timerState))
    }

    private fun buildNotification(timerState: WarmUpTimerState): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            REQ_OPEN_APP,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val shutdownIntent = Intent(this, WarmUpTimerService::class.java).apply {
            action = ACTION_STOP_AND_SHUTDOWN
            putExtra(EXTRA_MOTOR_NAME, timerState.motorName)
            putExtra(EXTRA_IS_CAR_MODE, isCarMode)
        }
        val shutdownPending = PendingIntent.getService(
            this,
            REQ_SHUTDOWN,
            shutdownIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val keepRunningIntent = Intent(this, WarmUpTimerService::class.java).apply {
            action = ACTION_CANCEL_KEEP_RUNNING
            putExtra(EXTRA_CANCEL_FIRMWARE, true)
            putExtra(EXTRA_IS_CAR_MODE, isCarMode)
        }
        val keepRunningPending = PendingIntent.getService(
            this,
            REQ_KEEP_RUNNING,
            keepRunningIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val mins = timerState.remainingSeconds / 60
        val secs = timerState.remainingSeconds % 60
        val formatted = "%02d:%02d".format(mins, secs)

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(id.sarama.autora.core.designsystem.R.drawable.ic_motor_notif)
            .setContentTitle("Pemanasan ${timerState.motorName} • $formatted")
            .setContentText("Mesin akan dimatikan otomatis saat waktu habis.")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setProgress(timerState.totalSeconds.coerceAtLeast(1), timerState.remainingSeconds, false)
            .setContentIntent(openPending)
            .addAction(0, "Matikan Mesin", shutdownPending)
            .addAction(0, "Biarkan Menyala", keepRunningPending)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "bikora_warmup_timer"
        private const val NOTIFICATION_ID = 4207
        private const val REQ_OPEN_APP = 42031
        private const val REQ_SHUTDOWN = 42032
        private const val REQ_KEEP_RUNNING = 42033

        private const val ACTION_START = "id.sarama.autora.action.WARMUP_START"
        private const val ACTION_EXTEND = "id.sarama.autora.action.WARMUP_EXTEND"
        private const val ACTION_CANCEL_KEEP_RUNNING = "id.sarama.autora.action.WARMUP_CANCEL_KEEP"
        private const val ACTION_STOP_AND_SHUTDOWN = "id.sarama.autora.action.WARMUP_STOP_SHUTDOWN"

        private const val EXTRA_DURATION_SECONDS = "extra_duration_seconds"
        private const val EXTRA_EXTRA_SECONDS = "extra_extra_seconds"
        private const val EXTRA_MOTOR_NAME = "extra_motor_name"
        private const val EXTRA_IS_CAR_MODE = "extra_is_car_mode"
        private const val EXTRA_CANCEL_FIRMWARE = "extra_cancel_firmware"

        internal fun isWarmUpTakenOver(rawStatusBody: String, ignitionOn: Boolean): Boolean {
            if (!ignitionOn) return false
            val json = runCatching {
                id.sarama.autora.network.SimpleJsonParser.parse(rawStatusBody.trim()) as? Map<*, *>
            }.getOrNull() ?: return false
            val nativeWarmUp = (json["warmup"] as? Boolean) ?: (json["remote_start"] as? Boolean)
            return nativeWarmUp == false
        }

        private val _state = MutableStateFlow(WarmUpTimerState())
        val state: StateFlow<WarmUpTimerState> = _state.asStateFlow()

        private val _completionEvents = MutableSharedFlow<WarmUpCompletionEvent>(extraBufferCapacity = 4)
        val completionEvents: SharedFlow<WarmUpCompletionEvent> = _completionEvents.asSharedFlow()

        private val isStartPendingOrRunning = java.util.concurrent.atomic.AtomicBoolean(false)

        @Volatile
        private var lastIsCarMode: Boolean = false

        fun start(context: Context, durationSeconds: Int, motorName: String, isCarMode: Boolean): Boolean {
            lastIsCarMode = isCarMode
            isStartPendingOrRunning.set(true)
            val intent = Intent(context, WarmUpTimerService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_DURATION_SECONDS, durationSeconds)
                putExtra(EXTRA_MOTOR_NAME, motorName)
                putExtra(EXTRA_IS_CAR_MODE, isCarMode)
            }
            return try {
                ContextCompat.startForegroundService(context, intent)
                true
            } catch (_: Exception) {
                isStartPendingOrRunning.set(false)
                false
            }
        }

        fun extend(context: Context, extraSeconds: Int) {
            if (!isStartPendingOrRunning.get() && !_state.value.isRunning) return
            val intent = Intent(context, WarmUpTimerService::class.java).apply {
                action = ACTION_EXTEND
                putExtra(EXTRA_EXTRA_SECONDS, extraSeconds)
            }
            try {
                context.startService(intent)
            } catch (_: Exception) {
            }
        }

        fun cancelKeepRunning(context: Context) {
            if (!isStartPendingOrRunning.get() && !_state.value.isRunning) return
            isStartPendingOrRunning.set(false)
            val intent = Intent(context, WarmUpTimerService::class.java).apply {
                action = ACTION_CANCEL_KEEP_RUNNING
            }
            try {
                context.startService(intent)
            } catch (_: Exception) {
            }
        }

        fun stopAndShutdown(context: Context) {
            if (!isStartPendingOrRunning.get() && !_state.value.isRunning) return
            isStartPendingOrRunning.set(false)
            val intent = Intent(context, WarmUpTimerService::class.java).apply {
                action = ACTION_STOP_AND_SHUTDOWN
                putExtra(EXTRA_IS_CAR_MODE, lastIsCarMode)
            }
            try {
                context.startService(intent)
            } catch (_: Exception) {
            }
        }
    }
}
