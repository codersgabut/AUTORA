package id.sarama.autora.data

import java.util.Calendar

/**
 * Pure policy for automatic Night Silence Mode (22:00–06:00 local time).
 * Only mutes confirmation chirps; alarm sirens and hazard blinkers stay 100% active.
 * Manual toggles always override the current window so the user stays in control.
 */
object QuietHoursPolicy {
    const val NIGHT_START_HOUR = 22
    const val NIGHT_END_HOUR = 6

    enum class QuietHoursAction {
        NONE,
        ENABLE_SILENCE,
        DISABLE_SILENCE
    }

    fun isNightWindow(hourOfDay: Int): Boolean =
        hourOfDay >= NIGHT_START_HOUR || hourOfDay < NIGHT_END_HOUR

    /**
     * Groups 22:00–23:59 and 00:00–05:59 of the following morning into the same night key
     * so manual overrides and auto-activation stay consistent across midnight.
     */
    fun windowKey(year: Int, dayOfYear: Int, hourOfDay: Int): String {
        if (!isNightWindow(hourOfDay)) return "DAY:$year-$dayOfYear"
        return if (hourOfDay >= NIGHT_START_HOUR) {
            "NIGHT:$year-$dayOfYear"
        } else {
            val prev = Calendar.getInstance().apply {
                clear()
                set(Calendar.YEAR, year)
                set(Calendar.DAY_OF_YEAR, dayOfYear)
                add(Calendar.DAY_OF_YEAR, -1)
            }
            "NIGHT:${prev.get(Calendar.YEAR)}-${prev.get(Calendar.DAY_OF_YEAR)}"
        }
    }

    fun currentWindowKey(cal: Calendar = Calendar.getInstance()): String =
        windowKey(
            year = cal.get(Calendar.YEAR),
            dayOfYear = cal.get(Calendar.DAY_OF_YEAR),
            hourOfDay = cal.get(Calendar.HOUR_OF_DAY)
        )

    fun evaluate(
        enabled: Boolean,
        isConnected: Boolean,
        isHardwareMismatch: Boolean,
        isValetMode: Boolean,
        currentSilenceOn: Boolean,
        hourOfDay: Int,
        currentWindowKey: String,
        manualOverrideWindowKey: String?,
        autoActivatedNightWindowKey: String?
    ): QuietHoursAction {
        if (!enabled || !isConnected || isHardwareMismatch || isValetMode) {
            return QuietHoursAction.NONE
        }
        if (manualOverrideWindowKey == currentWindowKey) {
            return QuietHoursAction.NONE
        }
        return if (isNightWindow(hourOfDay)) {
            if (!currentSilenceOn && autoActivatedNightWindowKey != currentWindowKey) {
                QuietHoursAction.ENABLE_SILENCE
            } else {
                QuietHoursAction.NONE
            }
        } else {
            if (currentSilenceOn && autoActivatedNightWindowKey != null) {
                QuietHoursAction.DISABLE_SILENCE
            } else {
                QuietHoursAction.NONE
            }
        }
    }
}
