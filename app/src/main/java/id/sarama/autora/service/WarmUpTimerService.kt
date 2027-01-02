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
import id.sarama.autora.network.WsModuleEvent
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
    val outcome: WarmUpOutcome,
    val parsedStatus: ModuleStatusBits? = null,
    val latencyMs: Long = 0L,
    val errorMessage: String? = null
)

/**
 * Foreground Service yang menampilkan timer pemanasan milik modul walau aplikasi ditutup atau layar mati.
 * Modul yang menghitung dan mematikan mesin; service ini hanya mengikuti statusnya lalu memberitahukan hasilnya.
 * Perintah mati saat waktu habis hanya dikirim untuk firmware lama yang belum punya timer sendiri.
 */
class WarmUpTimerService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var countdownJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null

    @Volatile
    private var serviceGeneration: Long = 0L

    @Volatile
    private var isCarMode: Boolean = false

    /** Pesan pada notifikasi bila perintah dari tombolnya gagal terkirim. */
    @Volatile
    private var notice: String? = null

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
                val durationSec = intent.getIntExtra(EXTRA_DURATION_SECONDS, 180).coerceAtLeast(1)
                val name = intent.getStringExtra(EXTRA_MOTOR_NAME)?.takeIf { it.isNotBlank() } ?: "Motor"
                val carMode = intent.getBooleanExtra(EXTRA_IS_CAR_MODE, false)
                val moduleTimed = intent.getBooleanExtra(EXTRA_MODULE_TIMED, true)
                startCountdown(durationSec, name, carMode, moduleTimed)
            }
            ACTION_CANCEL_KEEP_RUNNING -> {
                val current = tracker
                if (intent.getBooleanExtra(EXTRA_CANCEL_FIRMWARE, false) && current?.moduleTimed == true) {
                    val action = if (isCarMode) MotorAction.CAR_WARMUP_CANCEL else MotorAction.WARMUP_CANCEL
                    sendFromNotification(action, "Belum terkirim. Timer masih berjalan, mesin bisa mati saat waktu habis.")
                } else {
                    ++serviceGeneration
                    stopCountdownAndSelf()
                }
            }
            ACTION_STOP_AND_SHUTDOWN -> {
                if (tracker != null) {
                    val action = if (isCarMode) MotorAction.CAR_ENGINE_STOP else MotorAction.IGNITION_OFF
                    sendFromNotification(action, "Perintah mematikan mesin belum terkirim. Coba lagi.")
                } else {
                    stopForegroundAndSelf()
                }
            }
            ACTION_EXTEND_ONE_MIN -> {
                val current = tracker ?: return START_NOT_STICKY
                val snap = current.snapshot(SystemClock.elapsedRealtime())
                if (current.step == WarmUpTracker.Step.COUNTING &&
                    id.sarama.autora.viewmodel.canExtendWarmUp(snap.remainingSeconds)
                ) {
                    val maxTotalSec = if (isCarMode) 900 else 600
                    val target = (snap.remainingSeconds + 60).coerceAtMost(maxTotalSec)
                    if (target > snap.remainingSeconds) {
                        if (!current.moduleTimed) {
                            setRemaining(target)
                        } else {
                            serviceScope.launch {
                                when (val res = repository.sendRawCommand("mesin/pemanasan/$target")) {
                                    is MotorCommandResult.Success -> {
                                        val status = res.parsedStatus
                                        val confirmedSec = if (status?.warmupOn != null) status.warmupRemSec ?: target else target
                                        if (status?.warmupOn != false && confirmedSec > 0) {
                                            notice = null
                                            setRemaining(confirmedSec)
                                        }
                                    }
                                    is MotorCommandResult.Failure -> {
                                        notice = "Waktu pemanasan belum bertambah. Coba lagi."
                                        updateNotification(current)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            else -> {
                if (tracker == null) {
                    stopForegroundAndSelf()
                }
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        markInactive()
        countdownJob?.cancel()
        countdownJob = null
        follow(null)
        releaseWakeLock()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun startCountdown(durationSeconds: Int, name: String, carMode: Boolean, moduleTimed: Boolean) {
        val myGen = ++serviceGeneration
        countdownJob?.cancel()
        isCarMode = carMode
        notice = null
        val current = WarmUpTracker(SystemClock.elapsedRealtime(), durationSeconds, moduleTimed, name)
        follow(current)
        if (!startForegroundCompat(buildNotification(current))) {
            markInactive()
            follow(null)
            releaseWakeLock()
            stopSelf()
            return
        }

        countdownJob = serviceScope.launch {
            val watchers = listOf(
                launch {
                    repository.wsEvents.collect { event ->
                        if (event is WsModuleEvent.StatusPush) event.parsedStatus?.let { onModuleStatus(current, it) }
                    }
                },
                launch {
                    repository.commandEvents.collect { event ->
                        when (event.action) {
                            in STOPPING_ACTIONS -> current.stopByUser()
                            MotorAction.WARMUP_CANCEL, MotorAction.CAR_WARMUP_CANCEL -> current.timerCancelled()
                            else -> event.result.parsedStatus?.let { onModuleStatus(current, it) }
                        }
                        publish(current)
                    }
                }
            )
            var pollJob: Job? = null
            var lastPollMs = 0L
            var wakeLockEndMs = 0L
            var shown: Any? = null
            while (isActive && serviceGeneration == myGen) {
                val now = SystemClock.elapsedRealtime()
                current.tick(now)
                publish(current)
                val step = current.step
                if (step != WarmUpTracker.Step.COUNTING && step != WarmUpTracker.Step.WAITING_RESULT) break

                val endMs = current.endMs
                if (endMs != wakeLockEndMs) {
                    wakeLockEndMs = endMs
                    acquireWakeLock((endMs - now).coerceAtLeast(0L) + RESULT_MARGIN_MS)
                }
                val visible = listOf(step, current.snapshot(now), notice)
                if (visible != shown) {
                    shown = visible
                    updateNotification(current)
                }
                // Waktu habis: tanyakan keputusan modul. Aplikasi tidak ikut mematikan mesin.
                if (step == WarmUpTracker.Step.WAITING_RESULT && pollJob?.isActive != true && now - lastPollMs >= RESULT_POLL_MS) {
                    lastPollMs = now
                    pollJob = launch {
                        repository.executeAction(
                            action = MotorAction.STATUS,
                            triggerHaptic = false,
                            isBackgroundPoll = true
                        )
                    }
                }
                delay(if (step == WarmUpTracker.Step.COUNTING) (endMs - now).coerceIn(100L, 1000L) else 1000L)
            }
            watchers.forEach { it.cancel() }
            pollJob?.cancel()
            if (!isActive || serviceGeneration != myGen) return@launch

            try {
                if (current.step == WarmUpTracker.Step.LEGACY_SHUTDOWN) {
                    finishLegacyWarmUp(name, carMode)
                } else {
                    current.outcome?.let { report(WarmUpCompletionEvent(motorName = name, outcome = it)) }
                }
            } finally {
                if (serviceGeneration == myGen) {
                    stopForegroundAndSelf()
                }
            }
        }
    }

    private fun onModuleStatus(current: WarmUpTracker, status: ModuleStatusBits) {
        current.onStatus(
            nowMs = SystemClock.elapsedRealtime(),
            warmupOn = status.warmupOn,
            warmupRemSec = status.warmupRemSec,
            ignitionOn = status.ignitionOn && !status.alarmHidesState
        )
        publish(current)
    }

    /** Hitungan baru berhenti setelah modul menerima perintahnya (lihat [STOPPING_ACTIONS]). Bila gagal, timer modul masih berjalan. */
    private fun sendFromNotification(action: MotorAction, failureNotice: String) {
        serviceScope.launch {
            notice = null
            val result = repository.executeAction(action = action)
            if (result is MotorCommandResult.Failure) notice = failureNotice
        }
    }

    private fun report(event: WarmUpCompletionEvent) {
        repository.notifyWarmUpFinished(motorName = event.motorName, outcome = event.outcome)
        _completionEvents.tryEmit(event)
    }

    /** Firmware lama tanpa timer sendiri: aplikasi yang harus mematikan mesin. */
    private suspend fun finishLegacyWarmUp(name: String, carMode: Boolean) {
        val event = when (checkTakenOverByDriver()) {
            null -> WarmUpCompletionEvent(
                motorName = name,
                outcome = WarmUpOutcome.SHUTDOWN_FAILED,
                errorMessage = "Perangkat tidak terjangkau saat timer pemanasan habis."
            )
            true -> WarmUpCompletionEvent(motorName = name, outcome = WarmUpOutcome.STILL_RUNNING)
            false -> {
                val action = if (carMode) MotorAction.CAR_ENGINE_STOP else MotorAction.IGNITION_OFF
                when (val result = repository.executeAction(action = action)) {
                    is MotorCommandResult.Success -> WarmUpCompletionEvent(
                        motorName = name,
                        outcome = WarmUpOutcome.ENGINE_OFF,
                        parsedStatus = result.parsedStatus,
                        latencyMs = result.latencyMs
                    )
                    is MotorCommandResult.Failure -> WarmUpCompletionEvent(
                        motorName = name,
                        outcome = WarmUpOutcome.SHUTDOWN_FAILED,
                        errorMessage = result.message
                    )
                }
            }
        }
        report(event)
    }

    /**
     * Pengaman tambahan untuk firmware lama: bila modul ternyata melaporkan pemanasan nonaktif dengan kontak tetap ON,
     * pengemudi sudah mengambil alih dan perintah mati TIDAK boleh dikirim. Null = modul tidak terjangkau.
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

    private fun stopCountdownAndSelf() {
        countdownJob?.cancel()
        countdownJob = null
        follow(null)
        stopForegroundAndSelf()
    }

    private fun stopForegroundAndSelf() {
        markInactive()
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
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Hitung Mundur Pemanasan Mesin",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Menampilkan sisa waktu pemanasan dari perangkat kendaraan dan memberitahukan hasilnya."
            setShowBadge(false)
        }
        nm.createNotificationChannel(channel)
    }

    private fun updateNotification(current: WarmUpTracker) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIFICATION_ID, buildNotification(current))
    }

    private fun buildNotification(current: WarmUpTracker): Notification {
        val timerState = current.snapshot(SystemClock.elapsedRealtime())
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
        }
        val keepRunningPending = PendingIntent.getService(
            this,
            REQ_KEEP_RUNNING,
            keepRunningIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val extendIntent = Intent(this, WarmUpTimerService::class.java).apply {
            action = ACTION_EXTEND_ONE_MIN
        }
        val extendPending = PendingIntent.getService(
            this,
            REQ_EXTEND,
            extendIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val waitingResult = current.step == WarmUpTracker.Step.WAITING_RESULT
        val title = if (waitingResult) {
            "Waktu pemanasan ${current.motorName} habis"
        } else {
            "Pemanasan ${current.motorName} • ${timerState.formattedRemaining}"
        }
        val text = notice ?: if (waitingResult) {
            "Memeriksa kondisi mesin..."
        } else {
            "Ketuk Lanjut Tanpa Timer sebelum kendaraan dipakai."
        }

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(id.sarama.autora.core.designsystem.R.drawable.ic_motor_notif)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setProgress(timerState.totalSeconds.coerceAtLeast(1), timerState.remainingSeconds, false)
            .setContentIntent(openPending)
            .addAction(0, "Matikan Mesin", shutdownPending)
        if (!waitingResult) {
            builder.addAction(0, "+1 Menit", extendPending)
        }
        return builder
            .addAction(0, "Lanjut Tanpa Timer", keepRunningPending)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "bikora_warmup_timer"
        private const val NOTIFICATION_ID = 4207
        private const val REQ_OPEN_APP = 42031
        private const val REQ_SHUTDOWN = 42032
        private const val REQ_KEEP_RUNNING = 42033
        private const val REQ_EXTEND = 42034

        private const val ACTION_START = "id.sarama.autora.action.WARMUP_START"
        private const val ACTION_CANCEL_KEEP_RUNNING = "id.sarama.autora.action.WARMUP_CANCEL_KEEP"
        private const val ACTION_STOP_AND_SHUTDOWN = "id.sarama.autora.action.WARMUP_STOP_SHUTDOWN"
        private const val ACTION_EXTEND_ONE_MIN = "id.sarama.autora.action.WARMUP_EXTEND_ONE_MIN"

        private const val EXTRA_DURATION_SECONDS = "extra_duration_seconds"
        private const val EXTRA_MOTOR_NAME = "extra_motor_name"
        private const val EXTRA_IS_CAR_MODE = "extra_is_car_mode"
        private const val EXTRA_CANCEL_FIRMWARE = "extra_cancel_firmware"
        private const val EXTRA_MODULE_TIMED = "extra_module_timed"

        private const val RESULT_POLL_MS = 4_000L
        private const val RESULT_MARGIN_MS = 60_000L
        private const val RESTART_GUARD_MS = 5_000L

        /** Perintah yang mengakhiri pemanasan begitu modul menerimanya, dari layar mana pun dikirim. */
        private val STOPPING_ACTIONS = setOf(
            MotorAction.IGNITION_OFF,
            MotorAction.MODE_AMAN,
            MotorAction.SLEEP,
            MotorAction.CAR_ENGINE_STOP,
            MotorAction.CAR_KONTAK_OFF,
            MotorAction.CAR_MODE_AMAN
        )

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
        private var lastInactiveMs = 0L

        @Volatile
        private var tracker: WarmUpTracker? = null

        /** Service sedang mengikuti pemanasan, termasuk saat menunggu keputusan modul setelah waktu habis. */
        val isActive: Boolean get() = isStartPendingOrRunning.get()

        /** False hanya untuk firmware lama yang tidak punya timer pemanasan sendiri. */
        val isModuleTimed: Boolean get() = tracker?.moduleTimed ?: true

        /** Status lama yang datang terlambat tidak boleh menghidupkan lagi hitungan yang baru saja diakhiri. */
        val canFollowModuleTimer: Boolean
            get() = !isActive && (lastInactiveMs == 0L || SystemClock.elapsedRealtime() - lastInactiveMs >= RESTART_GUARD_MS)

        private fun markInactive() {
            if (isStartPendingOrRunning.getAndSet(false)) lastInactiveMs = SystemClock.elapsedRealtime()
        }

        @Synchronized
        private fun follow(next: WarmUpTracker?) {
            tracker = next
            _state.value = next?.snapshot(SystemClock.elapsedRealtime()) ?: WarmUpTimerState()
        }

        @Synchronized
        private fun publish(current: WarmUpTracker) {
            if (tracker === current) _state.value = current.snapshot(SystemClock.elapsedRealtime())
        }

        /** Sisa waktu baru yang sudah diterima modul. */
        fun setRemaining(remainingSeconds: Int) {
            val current = tracker ?: return
            current.setRemaining(SystemClock.elapsedRealtime(), remainingSeconds)
            publish(current)
        }

        /** [moduleTimed]: modul menerima perintah pemanasan, jadi modul yang menghitung dan mematikan mesin. */
        fun start(
            context: Context,
            durationSeconds: Int,
            motorName: String,
            isCarMode: Boolean,
            moduleTimed: Boolean
        ): Boolean {
            isStartPendingOrRunning.set(true)
            val intent = Intent(context, WarmUpTimerService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_DURATION_SECONDS, durationSeconds)
                putExtra(EXTRA_MOTOR_NAME, motorName)
                putExtra(EXTRA_IS_CAR_MODE, isCarMode)
                putExtra(EXTRA_MODULE_TIMED, moduleTimed)
            }
            return try {
                ContextCompat.startForegroundService(context, intent)
                true
            } catch (_: Exception) {
                isStartPendingOrRunning.set(false)
                false
            }
        }

        /** Berhenti mengikuti di ponsel ini saja; tidak mengirim apa pun ke modul. */
        fun cancelKeepRunning(context: Context) {
            if (!isStartPendingOrRunning.get() && !_state.value.isRunning) return
            markInactive()
            val intent = Intent(context, WarmUpTimerService::class.java).apply {
                action = ACTION_CANCEL_KEEP_RUNNING
            }
            try {
                context.startService(intent)
            } catch (_: Exception) {
            }
        }
    }
}
