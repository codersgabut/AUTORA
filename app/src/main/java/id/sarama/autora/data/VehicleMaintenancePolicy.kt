package id.sarama.autora.data

import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

data class VehicleMaintenanceStatus(
    val oilNextDueIso: String? = null,
    val oilDaysRemaining: Int? = null,
    val stnkDueIso: String? = null,
    val stnkDaysRemaining: Int? = null
) {
    val isOilDueSoon: Boolean
        get() = oilDaysRemaining != null && oilDaysRemaining <= VehicleMaintenancePolicy.OIL_WARN_DAYS

    val isStnkDueSoon: Boolean
        get() = stnkDaysRemaining != null && stnkDaysRemaining <= VehicleMaintenancePolicy.STNK_WARN_DAYS

    val compactBadgeLabel: String?
        get() {
            val oil = oilDaysRemaining
            val stnk = stnkDaysRemaining
            return when {
                oil != null && oil < 0 -> "Oli Lewat"
                stnk != null && stnk < 0 -> "STNK Lewat"
                oil != null && oil <= VehicleMaintenancePolicy.OIL_WARN_DAYS ->
                    if (oil == 0) "Oli Hari Ini" else "Oli H-$oil"
                stnk != null && stnk <= VehicleMaintenancePolicy.STNK_WARN_DAYS ->
                    if (stnk == 0) "STNK Hari Ini" else "STNK H-$stnk"
                else -> null
            }
        }
}

/**
 * Pure JVM policy for per-vehicle oil/service & STNK tax reminders (no java.time dependency).
 * Uses ISO-8601 `yyyy-MM-dd` strings stored in Room.
 */
object VehicleMaintenancePolicy {
    const val OIL_WARN_DAYS = 7
    const val STNK_WARN_DAYS = 14
    private const val MS_PER_DAY = 86_400_000L

    private val MONTH_LABELS_ID = arrayOf(
        "Jan", "Feb", "Mar", "Apr", "Mei", "Jun",
        "Jul", "Agu", "Sep", "Okt", "Nov", "Des"
    )

    private fun utcCalendar(): Calendar = Calendar.getInstance(TimeZone.getTimeZone("UTC"), Locale.US).apply {
        clear()
        isLenient = false
    }

    fun todayIso(): String {
        val local = Calendar.getInstance()
        return formatIsoDate(
            local.get(Calendar.YEAR),
            local.get(Calendar.MONTH) + 1,
            local.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun formatIsoDate(year: Int, month1to12: Int, day: Int): String =
        String.format(Locale.US, "%04d-%02d-%02d", year, month1to12, day)

    fun parseIsoDate(raw: String?): Triple<Int, Int, Int>? {
        val clean = raw?.trim().orEmpty()
        if (clean.length != 10 || clean[4] != '-' || clean[7] != '-') return null
        val year = clean.substring(0, 4).toIntOrNull() ?: return null
        val month = clean.substring(5, 7).toIntOrNull() ?: return null
        val day = clean.substring(8, 10).toIntOrNull() ?: return null
        if (year !in 2000..2100 || month !in 1..12 || day !in 1..31) return null
        return runCatching {
            val cal = utcCalendar()
            cal.set(year, month - 1, day, 0, 0, 0)
            if (cal.get(Calendar.YEAR) != year ||
                cal.get(Calendar.MONTH) != month - 1 ||
                cal.get(Calendar.DAY_OF_MONTH) != day
            ) {
                null
            } else {
                Triple(year, month, day)
            }
        }.getOrNull()
    }

    fun formatDisplayDate(iso: String?): String? {
        val (year, month, day) = parseIsoDate(iso) ?: return null
        return "$day ${MONTH_LABELS_ID[month - 1]} $year"
    }

    private fun toEpochDay(iso: String): Long? {
        val (year, month, day) = parseIsoDate(iso) ?: return null
        val cal = utcCalendar()
        cal.set(year, month - 1, day, 0, 0, 0)
        return cal.timeInMillis / MS_PER_DAY
    }

    fun daysUntil(targetIso: String?, todayIso: String = todayIso()): Int? {
        val targetDay = targetIso?.let { toEpochDay(it) } ?: return null
        val todayDay = toEpochDay(todayIso) ?: return null
        return (targetDay - todayDay).toInt()
    }

    fun addMonthsIso(iso: String, months: Int): String? {
        val (year, month, day) = parseIsoDate(iso) ?: return null
        val totalMonths = (year * 12) + (month - 1) + months
        val targetYear = Math.floorDiv(totalMonths, 12)
        val targetMonth = Math.floorMod(totalMonths, 12) + 1
        val cal = utcCalendar()
        cal.set(targetYear, targetMonth - 1, 1, 0, 0, 0)
        val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        return formatIsoDate(targetYear, targetMonth, day.coerceAtMost(maxDay))
    }

    fun addYearsIso(iso: String, years: Int): String? = addMonthsIso(iso, years * 12)

    fun computeNextOilDueDate(lastOilChangeDate: String?, intervalMonths: Int): String? {
        if (lastOilChangeDate.isNullOrBlank()) return null
        val safeMonths = intervalMonths.coerceIn(1, 24)
        return addMonthsIso(lastOilChangeDate, safeMonths)
    }

    fun evaluate(motor: MotorEntity?, todayIso: String = todayIso()): VehicleMaintenanceStatus {
        if (motor == null) return VehicleMaintenanceStatus()
        val oilNext = computeNextOilDueDate(motor.lastOilChangeDate, motor.oilIntervalMonths)
        val oilDays = daysUntil(oilNext, todayIso)
        val stnkIso = motor.stnkDueDate.trim().takeIf { parseIsoDate(it) != null }
        val stnkDays = daysUntil(stnkIso, todayIso)
        return VehicleMaintenanceStatus(
            oilNextDueIso = oilNext,
            oilDaysRemaining = oilDays,
            stnkDueIso = stnkIso,
            stnkDaysRemaining = stnkDays
        )
    }

    fun markOilChangedToday(motor: MotorEntity, todayIso: String = todayIso()): MotorEntity =
        motor.copy(lastOilChangeDate = todayIso)

    fun markStnkPaidNextYear(motor: MotorEntity, todayIso: String = todayIso()): MotorEntity {
        var nextIso = motor.stnkDueDate.trim().takeIf { parseIsoDate(it) != null }
            ?.let { addYearsIso(it, 1) }
            ?: addYearsIso(todayIso, 1)
            ?: todayIso
        var guard = 0
        while ((daysUntil(nextIso, todayIso) ?: 1) <= 0 && guard < 10) {
            nextIso = addYearsIso(nextIso, 1) ?: break
            guard++
        }
        return motor.copy(stnkDueDate = nextIso)
    }
}
