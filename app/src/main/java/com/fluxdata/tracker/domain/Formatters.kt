package com.fluxdata.tracker.domain

import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

object Formatters {
    private val oneDecimal = DecimalFormat("0.0")
    private val twoDecimals = DecimalFormat("0.00")
    private val dateShortFr = SimpleDateFormat("d MMM", Locale.FRENCH)
    private val dateFullFr = SimpleDateFormat("d MMM yyyy", Locale.FRENCH)
    private val dateTimeFr = SimpleDateFormat("dd/MM HH:mm", Locale.FRENCH)
    private val hourFr = SimpleDateFormat("HH'h'", Locale.FRENCH)

    private const val KB = 1024.0
    private const val MB = KB * 1024.0
    private const val GB = MB * 1024.0

    fun formatBytes(bytes: Long, unit: DataUnit = DataUnit.AUTO): String {
        val safe = bytes.coerceAtLeast(0L).toDouble()
        return when (unit) {
            DataUnit.MB -> "${oneDecimal.format(safe / MB)} Mo"
            DataUnit.GB -> "${twoDecimals.format(safe / GB)} Go"
            DataUnit.AUTO -> when {
                safe >= GB -> "${twoDecimals.format(safe / GB)} Go"
                safe >= MB -> "${oneDecimal.format(safe / MB)} Mo"
                safe >= KB -> "${oneDecimal.format(safe / KB)} Ko"
                else -> "${bytes.coerceAtLeast(0L)} o"
            }
        }
    }

    fun formatSpeed(bytesPerSecond: Long): String {
        val safe = bytesPerSecond.coerceAtLeast(0L).toDouble()
        return when {
            safe >= MB -> "${oneDecimal.format(safe / MB)} Mo/s"
            safe >= KB -> "${oneDecimal.format(safe / KB)} Ko/s"
            else -> "${bytesPerSecond.coerceAtLeast(0L)} o/s"
        }
    }

    fun formatPercent(value: Float): String = "${oneDecimal.format(value)} %"

    fun formatTrend(percent: Float?): String {
        if (percent == null) return "N/D"
        val sign = if (percent >= 0f) "+" else "−"
        return "$sign${oneDecimal.format(abs(percent))} %"
    }

    fun formatShortDate(ms: Long): String = if (ms <= 0L) "--" else dateShortFr.format(Date(ms))
    fun formatFullDate(ms: Long): String = if (ms <= 0L) "--" else dateFullFr.format(Date(ms))
    fun formatDateTime(ms: Long): String = if (ms <= 0L) "--" else dateTimeFr.format(Date(ms))
    fun formatHour(ms: Long): String = if (ms <= 0L) "--" else hourFr.format(Date(ms))

    fun startOfDay(ms: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = ms
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun computeCycleBounds(settings: PlanSettings, nowMs: Long = System.currentTimeMillis()): Pair<Long, Long> {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        return when (settings.cycleType) {
            CycleType.DAILY -> {
                val start = startOfDay(nowMs)
                start to (start + 24L * 3600_000L)
            }
            CycleType.WEEKLY -> {
                val targetDow = Calendar.MONDAY
                val startCal = Calendar.getInstance().apply {
                    timeInMillis = startOfDay(nowMs)
                    while (get(Calendar.DAY_OF_WEEK) != targetDow) {
                        add(Calendar.DAY_OF_MONTH, -1)
                    }
                }
                val start = startCal.timeInMillis
                start to (start + 7L * 24L * 3600_000L)
            }
            CycleType.MONTHLY -> {
                val day = settings.renewalDay.coerceIn(1, 28)
                val startCal = Calendar.getInstance().apply {
                    timeInMillis = startOfDay(nowMs)
                    if (get(Calendar.DAY_OF_MONTH) < day) {
                        add(Calendar.MONTH, -1)
                    }
                    set(Calendar.DAY_OF_MONTH, day)
                }
                val endCal = (startCal.clone() as Calendar).apply {
                    add(Calendar.MONTH, 1)
                }
                startCal.timeInMillis to endCal.timeInMillis
            }
        }
    }

    fun computePeriodBounds(
        period: TimePeriod,
        settings: PlanSettings,
        customStartMs: Long?,
        customEndMs: Long?,
        nowMs: Long = System.currentTimeMillis()
    ): Pair<Long, Long> {
        return when (period) {
            TimePeriod.TODAY -> startOfDay(nowMs) to nowMs
            TimePeriod.WEEK -> (nowMs - 7L * 24L * 3600_000L) to nowMs
            TimePeriod.MONTH -> (nowMs - 30L * 24L * 3600_000L) to nowMs
            TimePeriod.BILLING_CYCLE -> {
                val (start, _) = computeCycleBounds(settings, nowMs)
                start to nowMs
            }
            TimePeriod.CUSTOM -> {
                val s = customStartMs ?: (nowMs - 7L * 24L * 3600_000L)
                val e = customEndMs ?: nowMs
                if (s <= e) s to e else e to s
            }
        }
    }

    fun computeTrendPercent(current: Long, previous: Long): Float? {
        if (previous <= 0L) return if (current > 0L) 100f else null
        return ((current - previous).toFloat() / previous.toFloat()) * 100f
    }
}
