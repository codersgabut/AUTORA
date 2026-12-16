package com.sarama.autora.network

import android.app.Activity
import android.content.Context
import android.media.AudioAttributes
import android.os.Build
import android.os.SystemClock
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import java.lang.ref.WeakReference

object HapticHelper {

    const val LIGHT_TICK_DURATION_MS = 65L
    const val FIRM_TICK_DURATION_MS = 110L
    private const val DEBOUNCE_WINDOW_MS = 55L

    @Volatile
    var isHapticEnabled: Boolean = true

    @Volatile
    var lastVibrationDurationMs: Long = 0L
        private set

    @Volatile
    private var lastVibrationTriggerAtMs: Long = 0L

    @Volatile
    private var attachedActivityRef: WeakReference<Activity>? = null

    fun attachActivity(activity: Activity) {
        attachedActivityRef = WeakReference(activity)
    }

    private fun resolveActiveContext(fallback: Context): Context {
        val act = attachedActivityRef?.get()
        return if (act != null && !act.isDestroyed && !act.isFinishing) act else fallback
    }

    private fun resolveVibrator(context: Context): Vibrator? {
        val activeCtx = resolveActiveContext(context)
        val managerVibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = activeCtx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            manager?.defaultVibrator
        } else {
            null
        }
        @Suppress("DEPRECATION")
        val legacyVibrator = activeCtx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        return managerVibrator?.takeIf { it.hasVibrator() }
            ?: legacyVibrator?.takeIf { it.hasVibrator() }
            ?: managerVibrator
            ?: legacyVibrator
    }

    /**
     * Getar sentuhan responsif di aplikasi saat tombol kendali atau saklar ditekan.
     * Menggunakan USAGE_ALARM + DEFAULT_AMPLITUDE agar tetap bergetar di semua merek HP
     * meskipun getar sentuhan sistem Android dimatikan, Mode Senyap aktif, atau Penghemat Baterai aktif.
     */
    fun vibrateTick(context: Context, strong: Boolean = false, force: Boolean = false) {
        if (!force && !isHapticEnabled) return
        val duration = if (strong) FIRM_TICK_DURATION_MS else LIGHT_TICK_DURATION_MS
        val nowMs = SystemClock.elapsedRealtime()
        if (!force && !strong && (nowMs - lastVibrationTriggerAtMs) in 1 until DEBOUNCE_WINDOW_MS) {
            return
        }
        lastVibrationTriggerAtMs = nowMs
        lastVibrationDurationMs = duration

        val activeCtx = resolveActiveContext(context)
        val vibrator = resolveVibrator(activeCtx)
        if (vibrator == null) {
            triggerViewHapticFallback()
            return
        }

        val effect = VibrationEffect.createOneShot(duration, VibrationEffect.DEFAULT_AMPLITUDE)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val attrs = VibrationAttributes.Builder()
                    .setUsage(VibrationAttributes.USAGE_ALARM)
                    .build()
                vibrator.vibrate(effect, attrs)
            } else {
                @Suppress("DEPRECATION")
                val audioAttrs = AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .build()
                @Suppress("DEPRECATION")
                vibrator.vibrate(effect, audioAttrs)
            }
        }.onFailure {
            runCatching { vibrator.vibrate(effect) }.onFailure {
                triggerViewHapticFallback()
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun triggerViewHapticFallback() {
        val view = attachedActivityRef?.get()?.window?.decorView ?: return
        runCatching {
            view.performHapticFeedback(
                HapticFeedbackConstants.LONG_PRESS,
                HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING or
                    HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING
            )
        }
    }

    fun vibrateAlertPattern(context: Context) {
        val activeCtx = resolveActiveContext(context)
        val vibrator = resolveVibrator(activeCtx) ?: return
        val timings = longArrayOf(0L, 380L, 140L, 380L, 140L, 480L)
        val effect = VibrationEffect.createWaveform(timings, -1)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val attrs = VibrationAttributes.Builder()
                    .setUsage(VibrationAttributes.USAGE_ALARM)
                    .build()
                vibrator.vibrate(effect, attrs)
            } else {
                @Suppress("DEPRECATION")
                val audioAttrs = AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .build()
                @Suppress("DEPRECATION")
                vibrator.vibrate(effect, audioAttrs)
            }
        }.onFailure {
            runCatching { vibrator.vibrate(effect) }
        }
    }
}
