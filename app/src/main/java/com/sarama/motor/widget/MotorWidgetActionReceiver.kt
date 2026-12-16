package com.sarama.motor.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.sarama.motor.WifiMotorApp
import com.sarama.motor.data.MotorAction
import com.sarama.motor.network.MotorCommandResult
import com.sarama.motor.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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
            ACTION_SEAT -> MotorAction.SEAT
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
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val repo = (context.applicationContext as WifiMotorApp).repository
                val motor = repo.getSelectedMotorOnce()
                val settings = repo.getSettingsOnce()
                val activeSerial = motor?.serialNumber?.takeIf { it.isNotBlank() } ?: settings.deviceSerial
                val ipLabel = motor?.ipAddress?.takeIf { it.isNotBlank() } ?: settings.activeIp
                val title = motor?.name ?: context.getString(R.string.widget_title)
                var snap = repo.liveSnapshot.value
                val isCarMode = com.sarama.motor.data.VehicleMode.resolveEffective(
                    preferred = settings.vehicleMode,
                    motor = motor,
                    liveVehicleType = snap.detectedVehicleType,
                    deviceSerialFallback = settings.deviceSerial
                ) == com.sarama.motor.data.VehicleMode.CAR
                val showSeat = !isCarMode && (motor?.hasSeatActuator ?: false)
                val bleAuthed = repo.isBleConnectedAndAuthed()
                val wsConnected = ipLabel.isNotBlank() && repo.isWebSocketConnectedTo(ipLabel)
                var isLiveSnapshotFresh = snap.updatedAtMs > 0L &&
                    (bleAuthed || wsConnected || (nowMs - snap.updatedAtMs) < 30_000L)
                val resolvedFixedAction = when (fixedMotorAction) {
                    MotorAction.IGNITION_ON -> if (isCarMode) MotorAction.CAR_KONTAK_ON else MotorAction.IGNITION_ON
                    MotorAction.IGNITION_OFF -> if (isCarMode) MotorAction.CAR_ENGINE_STOP else MotorAction.IGNITION_OFF
                    else -> fixedMotorAction
                }

                fun pushWidgetStatus(text: String, color: Int) {
                    MotorWidgetProvider.updateAllWidgetsNow(
                        context = context,
                        title = title,
                        ipLabel = ipLabel,
                        showSeatButton = showSeat,
                        snapshot = repo.liveSnapshot.value,
                        isCarMode = isCarMode,
                        overrideStatusText = text,
                        overrideStatusColor = color
                    )
                }

                if (activeSerial.trim().length < 6) {
                    pushWidgetStatus("Atur Kode Perangkat", ContextCompat.getColor(context, R.color.widget_warning))
                    return@launch
                }

                val appLockEnforced = settings.requireAppPin && settings.hasAnyAppLockCredential
                if (appLockEnforced && (isStarterCrank || incomingAction == ACTION_IGNITION_ON || incomingAction == ACTION_SEAT)) {
                    pushWidgetStatus("Kunci Aplikasi Aktif", ContextCompat.getColor(context, R.color.widget_warning))
                    return@launch
                }
                if (settings.fingerprintMotorControlEnabled && (isStarterCrank || incomingAction == ACTION_IGNITION_ON)) {
                    pushWidgetStatus("Wajib Sidik Jari", ContextCompat.getColor(context, R.color.widget_warning))
                    return@launch
                }
                if (isStarterCrank && motor?.isManualTransmission == true) {
                    pushWidgetStatus("Manual: Pakai Kokpit", ContextCompat.getColor(context, R.color.widget_warning))
                    return@launch
                }

                val netSnap = repo.inspectLocalNetwork()
                val activePort = motor?.port ?: settings.activePort
                val hostTrustedOnCurrentNet = bleAuthed ||
                    wsConnected ||
                    netSnap.isHotspotActive ||
                    (netSnap.hasLocalLan && ipLabel.isNotBlank() && repo.isGenuineSmartKeyModule(ipLabel, activePort, timeoutMs = 600))
                if (!hostTrustedOnCurrentNet) {
                    pushWidgetStatus("Terputus", ContextCompat.getColor(context, R.color.widget_danger))
                    return@launch
                }

                // Keep live WebSocket link warm for instant RF remote / physical key synchronization.
                if (ipLabel.isNotBlank() && !wsConnected && settings.autoReconnectEnabled && netSnap.hasLocalLan) {
                    repo.connectWebSocket(ip = ipLabel, serialNumber = activeSerial.trim())
                }

                if (isStarterCrank) {
                    if (!starterCrankInProgress.compareAndSet(false, true)) {
                        return@launch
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
                                        "Mobil Hidup",
                                        ContextCompat.getColor(context, R.color.widget_safe_accent)
                                    )
                                    is MotorCommandResult.Failure -> {
                                        val errText = when (carStartResult.statusCode) {
                                            401, 404 -> "Kode ditolak"
                                            429 -> "Terkunci 20 dtk"
                                            else -> "Terputus"
                                        }
                                        pushWidgetStatus(errText, ContextCompat.getColor(context, R.color.widget_danger))
                                    }
                                }
                            }
                            return@launch
                        }
                        if (isLiveSnapshotFresh && !snap.ignitionOn) {
                            pushWidgetStatus("Kontak Belum ON", ContextCompat.getColor(context, R.color.widget_warning))
                            return@launch
                        }
                        // Bounded short timeout so total goAsync() execution stays well under Android's 10s limit
                        when (
                            val pressResult = repo.executeAction(
                                action = MotorAction.STARTER_PRESS,
                                overrideTimeoutMs = 1500,
                                allowMdnsFallback = false
                            )
                        ) {
                            is MotorCommandResult.Success -> {
                                if (pressResult.parsedStatus != null && !pressResult.parsedStatus.ignitionOn) {
                                    pushWidgetStatus("Kontak Belum ON", ContextCompat.getColor(context, R.color.widget_warning))
                                } else {
                                    val calibratedCrankMs = settings.starterCrankMs.coerceIn(400, 2500).toLong()
                                    pushWidgetStatus("Menstarter…", ContextCompat.getColor(context, R.color.widget_warning))
                                    var releaseSucceeded = false
                                    try {
                                        delay(WIDGET_PRE_STARTER_DELAY_MS + calibratedCrankMs)
                                    } finally {
                                        withContext(NonCancellable) {
                                            val releaseResult = repo.executeAction(
                                                action = MotorAction.STARTER_RELEASE,
                                                overrideTimeoutMs = 1000,
                                                allowMdnsFallback = false
                                            )
                                            if (releaseResult is MotorCommandResult.Success) {
                                                releaseSucceeded = true
                                            } else {
                                                delay(120L)
                                                val retryRelease = repo.executeAction(
                                                    action = MotorAction.STARTER_RELEASE,
                                                    overrideTimeoutMs = 1000,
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
                                    429 -> "Terkunci 20 dtk"
                                    else -> "Terputus"
                                }
                                pushWidgetStatus(errText, ContextCompat.getColor(context, R.color.widget_danger))
                            }
                        }
                    } finally {
                        starterCrankInProgress.set(false)
                    }
                    return@launch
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
                    resolvedFixedAction!!
                }

                if (appLockEnforced && (motorAction == MotorAction.MODE_NORMAL || motorAction == MotorAction.CAR_MODE_NORMAL)) {
                    pushWidgetStatus("Buka di Aplikasi", ContextCompat.getColor(context, R.color.widget_warning))
                    return@launch
                }
                if (settings.fingerprintMotorControlEnabled && (motorAction == MotorAction.MODE_NORMAL || motorAction == MotorAction.CAR_MODE_NORMAL)) {
                    pushWidgetStatus("Wajib Sidik Jari", ContextCompat.getColor(context, R.color.widget_warning))
                    return@launch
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
                                429 -> "Terkunci 20 dtk"
                                else -> "Terputus"
                            }
                            errText to ContextCompat.getColor(context, R.color.widget_danger)
                        }
                    }
                }

                pushWidgetStatus(statusText, statusColor)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_IGNITION_ON = "com.sarama.motor.wifimotor.WIDGET_IGNITION_ON"
        const val ACTION_IGNITION_OFF = "com.sarama.motor.wifimotor.WIDGET_IGNITION_OFF"
        const val ACTION_STARTER = "com.sarama.motor.wifimotor.WIDGET_STARTER"
        const val ACTION_SEAT = "com.sarama.motor.wifimotor.WIDGET_SEAT"
        const val ACTION_TOGGLE_SECURITY = "com.sarama.motor.wifimotor.WIDGET_TOGGLE_SECURITY"

        private const val WIDGET_PRE_STARTER_DELAY_MS = 180L
        private const val PER_ACTION_DEBOUNCE_MS = 900L
        private val lastActionAtByKey = ConcurrentHashMap<String, Long>()
        private val starterCrankInProgress = AtomicBoolean(false)
    }
}
