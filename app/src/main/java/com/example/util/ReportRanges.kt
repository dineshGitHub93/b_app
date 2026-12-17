package com.example.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class ReportPeriod(val label: String) {
    DAY("Day"),
    WEEK("Week"),
    MONTH("Month")
}

/** Inclusive range of date keys (yyyy-MM-dd) shown in Reports. */
data class ReportRange(
    val period: ReportPeriod,
    val startKey: String,
    val endKey: String,
    /** e.g. "Thu, 17 Dec 2026", "14 – 20 Dec 2026", "December 2026" */
    val label: String,
    /** All date keys in the range, oldest first (used for the daily trend chart). */
    val dayKeys: List<String>
) {
    val isSingleDay: Boolean get() = startKey == endKey
    fun containsToday(todayKey: String): Boolean = todayKey in startKey..endKey
    fun fileSuffix(): String = if (isSingleDay) startKey else "${startKey}_to_$endKey"
}

object ReportRanges {
    private fun keyFormat() = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    fun parseKey(key: String): Calendar {
        val cal = Calendar.getInstance()
        val parsed = try { keyFormat().parse(key) } catch (_: Exception) { null }
        cal.time = parsed ?: Date()
        cal.set(Calendar.HOUR_OF_DAY, 12) // midday avoids DST edge cases
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal
    }

    fun toKey(cal: Calendar): String = keyFormat().format(cal.time)

    /** Range for [period] containing [anchorKey]. Weeks run Monday to Sunday. */
    fun compute(period: ReportPeriod, anchorKey: String): ReportRange {
        val start = parseKey(anchorKey)
        val end = parseKey(anchorKey)
        when (period) {
            ReportPeriod.DAY -> Unit
            ReportPeriod.WEEK -> {
                val dow = start.get(Calendar.DAY_OF_WEEK) // Sunday=1 ... Saturday=7
                val daysFromMonday = (dow + 5) % 7
                start.add(Calendar.DAY_OF_MONTH, -daysFromMonday)
                end.timeInMillis = start.timeInMillis
                end.add(Calendar.DAY_OF_MONTH, 6)
            }
            ReportPeriod.MONTH -> {
                start.set(Calendar.DAY_OF_MONTH, 1)
                end.timeInMillis = start.timeInMillis
                end.set(Calendar.DAY_OF_MONTH, end.getActualMaximum(Calendar.DAY_OF_MONTH))
            }
        }

        val days = mutableListOf<String>()
        val cursor = start.clone() as Calendar
        while (!cursor.after(end)) {
            days += toKey(cursor)
            cursor.add(Calendar.DAY_OF_MONTH, 1)
        }

        val label = when (period) {
            ReportPeriod.DAY -> SimpleDateFormat("EEE, dd MMM yyyy", Locale.US).format(start.time)
            ReportPeriod.WEEK -> {
                val sameMonth = start.get(Calendar.MONTH) == end.get(Calendar.MONTH)
                val left = SimpleDateFormat(if (sameMonth) "dd" else "dd MMM", Locale.US).format(start.time)
                val right = SimpleDateFormat("dd MMM yyyy", Locale.US).format(end.time)
                "$left – $right"
            }
            ReportPeriod.MONTH -> SimpleDateFormat("MMMM yyyy", Locale.US).format(start.time)
        }
        return ReportRange(period, toKey(start), toKey(end), label, days)
    }

    /** Anchor moved one period back (-1) or forward (+1). */
    fun shift(period: ReportPeriod, anchorKey: String, direction: Int): String {
        val cal = parseKey(anchorKey)
        when (period) {
            ReportPeriod.DAY -> cal.add(Calendar.DAY_OF_MONTH, direction)
            ReportPeriod.WEEK -> cal.add(Calendar.DAY_OF_MONTH, 7 * direction)
            ReportPeriod.MONTH -> {
                cal.set(Calendar.DAY_OF_MONTH, 1)
                cal.add(Calendar.MONTH, direction)
            }
        }
        return toKey(cal)
    }

    /** "17" for a day key, used under trend chart bars. */
    fun dayOfMonth(key: String): String = parseKey(key).get(Calendar.DAY_OF_MONTH).toString()

    /** "Mon" for a day key. */
    fun shortWeekday(key: String): String =
        SimpleDateFormat("EEE", Locale.US).format(parseKey(key).time)
}
