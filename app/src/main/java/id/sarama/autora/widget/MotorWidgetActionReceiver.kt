package id.sarama.autora.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import id.sarama.autora.WifiMotorApp
import id.sarama.autora.data.MotorAction
import id.sarama.autora.network.MotorCommandResult
import id.sarama.autora.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Private (android:exported="false") receiver that handles home-screen widget & notification
 * action taps safely without exposing motorcycle control intents to third-party apps.
 */
class MotorWidgetActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val incomingAction = intent.action ?: return
        val isToggleSecurity = incomingAction == ACTION_TOGGLE_SECURITY
        val isStarterCrank = incomingAction == ACTION_STARTER
        val fixedMotorAction = when (incomingAction) {
            ACTION_IGNITION_ON -> MotorAction.IGNITION_ON
            ACTION_IGNITION_OFF -> MotorAction.IGNITION_OFF
            else -> null
        }
        if (!isToggleSecurity && !isStarterCrank && fixedMotorAction == null) return

        // Per-action debounce so Kontak -> Starter or emergency Mati is never dropped by another button.
        val nowMs = System.currentTimeMillis()
        if (incomingAction != ACTION_IGNITION_OFF) {
            val prevAt = lastActionAtByKey[incomingAction] ?: 0L
            if ((nowMs - prevAt) < PER_ACTION_DEBOUNCE_MS) return
            lastActionAtByKey[incomingAction] = nowMs
        } else {
            val prevOff = lastActionAtByKey[ACTION_IGNITION_OFF] ?: 0L
            if ((nowMs - prevOff) < 250L) return
            lastActionAtByKey[ACTION_IGNITION_OFF] = nowMs
        }

        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                withTimeoutOrNull(8_500L) {
                val repo = (context.applicationContext as WifiMotorApp).repository
                val bg = id.sarama.autora.service.BackgroundCommandGuard.resolveContext(repo)
                val motor = bg.motor
                val settings = bg.settings
                val activeSerial = bg.activeSerial
                val ipLabel = bg.activeIp
                val title = motor?.name ?: context.getString(R.string.widget_title)
                var snap = bg.snapshot
                val isCarMode = bg.isCarMode
                val wsConnected = bg.isWsConnected
                var isLiveSnapshotFresh = id.sarama.autora.service.BackgroundCommandGuard.isSnapshotFresh(
                    repo = repo,
                    activeIp = ipLabel,
                    snapshot = snap,
                    nowMs = nowMs
                )
                val resolvedFixedAction = when (fixedMotorAction) {
                    MotorAction.IGNITION_ON -> if (isCarMode) MotorAction.CAR_KONTAK_ON else MotorAction.IGNITION_ON
                    MotorAction.IGNITION_OFF -> if (isCarMode) MotorAction.CAR_ENGINE_STOP else MotorAction.IGNITION_OFF
                    else -> fixedMotorAction
                }

                fun pushWidgetStatus(text: String, color: Int) {
                    MotorWidgetProvider.updateAllWidgetsNow(
                        context = context,
                        title = title,
                        snapshot = repo.liveSnapshot.value,
                        isCarMode = isCarMode,
                        overrideStatusText = text,
                        overrideStatusColor = color
                    )
                }

                if (activeSerial.trim().length < 6) {
                    pushWidgetStatus("Atur Kode Perangkat", ContextCompat.getColor(context, R.color.widget_warning))
                    return@withTimeoutOrNull
                }
                if (id.sarama.autora.service.BackgroundCommandGuard.isHardwareModeMismatch(
                        isCarMode = isCarMode,
                        detectedVehicleType = snap.detectedVehicleType
                    )
                ) {
                    pushWidgetStatus("Mode tidak cocok", ContextCompat.getColor(context, R.color.widget_warning))
                    return@withTimeoutOrNull
                }

                val appLockEnforced = bg.appLockEnforced
                if (appLockEnforced && (isStarterCrank || incomingAction == ACTION_IGNITION_ON)) {
                    pushWidgetStatus("Kunci Aplikasi Aktif", ContextCompat.getColor(context, R.color.widget_warning))
                    return@withTimeoutOrNull
                }
                if (settings.fingerprintMotorControlEnabled && (isStarterCrank || incomingAction == ACTION_IGNITION_ON)) {
                    pushWidgetStatus("Wajib Sidik Jari", ContextCompat.getColor(context, R.color.widget_warning))
                    return@withTimeoutOrNull
                }
                if (isStarterCrank && motor?.isManualTransmission == true) {
                    pushWidgetStatus("Manual: Pakai Kokpit", ContextCompat.getColor(context, R.color.widget_warning))
                    return@withTimeoutOrNull
                }

                val netSnap = repo.inspectLocalNetwork()
                val activePort = bg.activePort
                val hostTrustedOnCurrentNet = id.sarama.autora.service.BackgroundCommandGuard.isHostTrusted(
                    repo = repo,
                    activeIp = ipLabel,
                    activePort = activePort,
                    netSnap = netSnap
                )
                if (!hostTrustedOnCurrentNet) {
                    pushWidgetStatus("Terputus", ContextCompat.getColor(context, R.color.widget_danger))
                    return@withTimeoutOrNull
                }

                // Keep live WebSocket link warm for instant RF remote / physical key synchronization.
                if (ipLabel.isNotBlank() && !wsConnected && netSnap.hasLocalLan) {
                    repo.connectWebSocket(ip = ipLabel, serialNumber = activeSerial.trim())
                }

                if (isStarterCrank) {
                    if (!starterCrankInProgress.compareAndSet(false, true)) {
                        return@withTimeoutOrNull
                    }
                    try {
                        if (isCarMode) {
                            if (isLiveSnapshotFresh && snap.ignitionOn && snap.engineStartedInCycle && !snap.lockModeAman) {
                                pushWidgetStatus(
                                    "Mobil Sudah Hidup",
                                    ContextCompat.getColor(context, R.color.widget_safe_accent)
                                )
                            } else {
                                pushWidgetStatus("Menghidupkan…", ContextCompat.getColor(context, R.color.widget_warning))
                                when (
                                    val carStartResult = repo.executeAction(
                                        action = MotorAction.CAR_ENGINE_START,
                                        overrideTimeoutMs = 2500,
                                        allowMdnsFallback = true
                                    )
                                ) {
                                    is MotorCommandResult.Success -> pushWidgetStatus(
                                        // Balasan pertama datang saat dinamo baru mulai berputar, belum tentu mesin sudah hidup
                                        if (carStartResult.parsedStatus?.engineRunning == true) "Mobil Hidup" else "Starter Berjalan",
                                        ContextCompat.getColor(context, R.color.widget_safe_accent)
                                    )
                                    is MotorCommandResult.Failure -> {
                                        pushWidgetStatus(carStartResult.toShortStatusMessage(), ContextCompat.getColor(context, R.color.widget_danger))
                                    }
                                }
                            }
                            return@withTimeoutOrNull
                        }
                        if (isLiveSnapshotFresh && !snap.ignitionOn) {
                            pushWidgetStatus("Kontak Belum ON", ContextCompat.getColor(context, R.color.widget_warning))
                            return@withTimeoutOrNull
                        }
                        // Bounded short timeout so total goAsync() execution stays well under Android's 10s limit
                        when (
                            val pressResult = repo.executeAction(
                                action = MotorAction.STARTER_PRESS,
                                overrideTimeoutMs = 950,
                                allowMdnsFallback = false
                            )
                        ) {
                            is MotorCommandResult.Success -> {
                                if (pressResult.parsedStatus != null && !pressResult.parsedStatus.ignitionOn) {
                                    pushWidgetStatus("Kontak Belum ON", ContextCompat.getColor(context, R.color.widget_warning))
                                } else {
                                    val calibratedCrankMs = settings.starterCrankMs.coerceIn(400, 2200).toLong()
                                    val holdBudgetMs = (WIDGET_PRE_STARTER_DELAY_MS + calibratedCrankMs).coerceAtMost(2400L)
                                    pushWidgetStatus("Menghidupkan…", ContextCompat.getColor(context, R.color.widget_warning))
                                    var releaseSucceeded = false
                                    try {
                                        kotlinx.coroutines.withTimeoutOrNull(holdBudgetMs) {
                                            delay(holdBudgetMs)
                                        }
                                    } finally {
                                        withContext(NonCancellable) {
                                            val releaseResult = repo.executeAction(
                                                action = MotorAction.STARTER_RELEASE,
                                                overrideTimeoutMs = 800,
                                                allowMdnsFallback = false
                                            )
                                            if (releaseResult is MotorCommandResult.Success) {
                                                releaseSucceeded = true
                                            } else {
                                                delay(100L)
                                                val retryRelease = repo.executeAction(
                                                    action = MotorAction.STARTER_RELEASE,
                                                    overrideTimeoutMs = 800,
                                                    allowMdnsFallback = false
                                                )
                                                releaseSucceeded = retryRelease is MotorCommandResult.Success
                                            }
                                        }
                                    }
                                    if (releaseSucceeded) {
                                        pushWidgetStatus(
                                            "Starter Berhasil",
                                            ContextCompat.getColor(context, R.color.widget_safe_accent)
                                        )
                                    } else {
                                        pushWidgetStatus(
                                            "Cek Starter!",
                                            ContextCompat.getColor(context, R.color.widget_danger)
                                        )
                                    }
                                }
                            }
                            is MotorCommandResult.Failure -> {
                                val errText = when (pressResult.statusCode) {
                                    401, 404 -> "Kode ditolak"
                                    429 -> "Terkunci 20 detik"
                                    else -> "Terputus"
                                }
                                pushWidgetStatus(errText, ContextCompat.getColor(context, R.color.widget_danger))
                            }
                        }
                    } finally {
                        starterCrankInProgress.set(false)
                    }
                    return@withTimeoutOrNull
                }

                // Refresh stale snapshot before deciding Mode Aman vs Mode Normal so parked >30s unlocks properly
                if (isToggleSecurity && !isLiveSnapshotFresh) {
                    val statusCheck = repo.executeAction(
                        action = MotorAction.STATUS,
                        triggerHaptic = false,
                        overrideTimeoutMs = 1200,
                        allowMdnsFallback = false
                    )
                    if (statusCheck is MotorCommandResult.Success) {
                        snap = repo.liveSnapshot.value
                        isLiveSnapshotFresh = snap.updatedAtMs > 0L
                    }
                }

                val motorAction = if (isToggleSecurity) {
                    // Fail-safe toggle: unlock to Mode Normal when confirmed parked & locked; otherwise lock safely to Mode Aman.
                    if (isLiveSnapshotFresh && snap.lockModeAman && !snap.ignitionOn) {
                        if (isCarMode) MotorAction.CAR_MODE_NORMAL else MotorAction.MODE_NORMAL
                    } else {
                        if (isCarMode) MotorAction.CAR_MODE_AMAN else MotorAction.MODE_AMAN
                    }
                } else {
                    resolvedFixedAction ?: return@withTimeoutOrNull
                }

                if (appLockEnforced && (motorAction == MotorAction.MODE_NORMAL || motorAction == MotorAction.CAR_MODE_NORMAL)) {
                    pushWidgetStatus("Buka di Aplikasi", ContextCompat.getColor(context, R.color.widget_warning))
                    return@withTimeoutOrNull
                }
                if (settings.fingerprintMotorControlEnabled && (motorAction == MotorAction.MODE_NORMAL || motorAction == MotorAction.CAR_MODE_NORMAL)) {
                    pushWidgetStatus("Wajib Sidik Jari", ContextCompat.getColor(context, R.color.widget_warning))
                    return@withTimeoutOrNull
                }

                // Widget mudah tersentuh di saku atau dudukan HP. Saat kontak menyala, perintah yang mematikan mesin wajib diketuk dua kali.
                val stopsEngine = motorAction == MotorAction.MODE_AMAN || motorAction == MotorAction.CAR_MODE_AMAN ||
                    motorAction == MotorAction.IGNITION_OFF || motorAction == MotorAction.CAR_ENGINE_STOP
                if (stopsEngine && snap.ignitionOn && !confirmStopTap(incomingAction)) {
                    pushWidgetStatus("Ketuk lagi: mesin mati", ContextCompat.getColor(context, R.color.widget_warning))
                    return@withTimeoutOrNull
                }

                val blockedStatusText = when {
                    isLiveSnapshotFresh &&
                        (motorAction == MotorAction.IGNITION_ON || motorAction == MotorAction.CAR_KONTAK_ON) &&
                        snap.ignitionOn &&
                        !snap.lockModeAman ->
                        "Kontak Sudah ON"
                    else -> null
                }

                val (statusText, statusColor) = if (blockedStatusText != null) {
                    blockedStatusText to ContextCompat.getColor(context, R.color.widget_safe_accent)
                } else {
                    when (val result = repo.executeAction(motorAction, allowMdnsFallback = true)) {
                        is MotorCommandResult.Success -> {
                            val shortLabel = when (motorAction) {
                                MotorAction.MODE_AMAN, MotorAction.CAR_MODE_AMAN -> "Mode Aman"
                                MotorAction.MODE_NORMAL, MotorAction.CAR_MODE_NORMAL -> "Mode Normal"
                                else -> motorAction.label
                            }
                            val accent = if (motorAction == MotorAction.MODE_NORMAL || motorAction == MotorAction.CAR_MODE_NORMAL) {
                                ContextCompat.getColor(context, R.color.widget_info)
                            } else {
                                ContextCompat.getColor(context, R.color.widget_safe_accent)
                            }
                            shortLabel to accent
                        }
                        is MotorCommandResult.Failure -> {
                            val errText = when (result.statusCode) {
                                401, 404 -> "Kode ditolak"
                                429 -> "Terkunci 20 detik"
                                else -> "Terputus"
                            }
                            errText to ContextCompat.getColor(context, R.color.widget_danger)
                        }
                    }
                }

                pushWidgetStatus(statusText, statusColor)
                }
            } catch (_: Throwable) {
                // Cegah crash BroadcastReceiver latar belakang bila terjadi error sistem/jaringan tak terduga.
            } finally {
                runCatching { pendingResult.finish() }
            }
        }
    }

    companion object {
        const val ACTION_IGNITION_ON = "id.sarama.autora.wifimotor.WIDGET_IGNITION_ON"
        const val ACTION_IGNITION_OFF = "id.sarama.autora.wifimotor.WIDGET_IGNITION_OFF"
        const val ACTION_STARTER = "id.sarama.autora.wifimotor.WIDGET_STARTER"
        const val ACTION_TOGGLE_SECURITY = "id.sarama.autora.wifimotor.WIDGET_TOGGLE_SECURITY"

        private const val WIDGET_PRE_STARTER_DELAY_MS = 180L
        private const val PER_ACTION_DEBOUNCE_MS = 900L
        private const val STOP_CONFIRM_WINDOW_MS = 5_000L

        @Volatile
        private var pendingStop: Pair<String, Long>? = null

        /** true = ketukan kedua pada tombol yang sama dalam 5 detik. */
        internal fun confirmStopTap(key: String, nowMs: Long = System.currentTimeMillis()): Boolean {
            val prev = pendingStop
            val confirmed = prev != null && prev.first == key && nowMs - prev.second in 0L..STOP_CONFIRM_WINDOW_MS
            pendingStop = if (confirmed) null else key to nowMs
            return confirmed
        }
        private val lastActionAtByKey = ConcurrentHashMap<String, Long>()
        private val starterCrankInProgress = AtomicBoolean(false)
    }
}
