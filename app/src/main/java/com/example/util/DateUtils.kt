package com.example.util

import com.example.data.model.MonthCalcMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs

data class YearMonthKey(val year: Int, val month: Int) : Comparable<YearMonthKey> {
    override fun compareTo(other: YearMonthKey): Int {
        return if (year != other.year) year - other.year else month - other.month
    }

    fun plusMonths(delta: Int): YearMonthKey {
        val total = year * 12 + (month - 1) + delta
        val newYear = Math.floorDiv(total, 12)
        val newMonth = Math.floorMod(total, 12) + 1
        return YearMonthKey(newYear, newMonth)
    }

    fun monthsBetween(other: YearMonthKey): Int {
        return (other.year - year) * 12 + (other.month - month)
    }

    fun labelArabic(): String = "${DateUtils.arabicMonthName(month)} $year"
    fun shortLabelArabic(): String = DateUtils.arabicShortMonthName(month)
}

data class CycleRange(
    val key: YearMonthKey,
    val startMillis: Long, // noon millis of first day of cycle (inclusive)
    val endMillis: Long    // noon millis of last day of cycle (inclusive)
) {
    fun contains(millis: Long): Boolean {
        val n = DateUtils.normalizeToNoon(millis)
        return n in startMillis..endMillis
    }

    fun labelArabic(monthStartDay: Int): String {
        return if (monthStartDay == 1) {
            key.labelArabic()
        } else {
            "${DateUtils.formatArabicDateShort(startMillis)} – ${DateUtils.formatArabicDateShort(endMillis)}"
        }
    }

    fun shortLabelArabic(monthStartDay: Int): String {
        return if (monthStartDay == 1) {
            key.shortLabelArabic()
        } else {
            "${DateUtils.formatArabicDateShort(startMillis)}"
        }
    }
}

data class DueOccurrence(
    val index: Int,          // 0-based index from anchor date
    val dueDateMillis: Long, // noon millis
    val periodYear: Int,     // calendar year of this due date
    val periodMonth: Int     // calendar month (1..12) of this due date
)

object DateUtils {
    private val arabicMonths = listOf(
        "يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو",
        "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر"
    )

    private val numberSymbols = DecimalFormatSymbols(Locale.US).apply {
        groupingSeparator = ','
        decimalSeparator = '.'
    }

    fun arabicMonthName(month1To12: Int): String {
        return arabicMonths.getOrElse(month1To12 - 1) { "شهر $month1To12" }
    }

    fun arabicShortMonthName(month1To12: Int): String {
        return arabicMonthName(month1To12)
    }

    fun currentYearMonth(): YearMonthKey {
        val cal = Calendar.getInstance()
        return YearMonthKey(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
    }

    fun currentCycleKey(monthStartDay: Int): YearMonthKey {
        val cal = Calendar.getInstance()
        return cycleKeyForDate(cal.timeInMillis, monthStartDay)
    }

    fun cycleKeyForDate(millis: Long, monthStartDay: Int): YearMonthKey {
        val cal = Calendar.getInstance().apply { timeInMillis = normalizeToNoon(millis) }
        val y = cal.get(Calendar.YEAR)
        val m = cal.get(Calendar.MONTH) + 1
        val d = cal.get(Calendar.DAY_OF_MONTH)
        val start = clampedDay(y, m, monthStartDay)
        return if (d >= start) YearMonthKey(y, m) else YearMonthKey(y, m).plusMonths(-1)
    }

    fun cycleRange(cycleKey: YearMonthKey, monthStartDay: Int, mode: MonthCalcMode): CycleRange {
        val startMillis = dateToNoonMillis(cycleKey.year, cycleKey.month, monthStartDay)
        val endMillis = if (monthStartDay == 1 && mode == MonthCalcMode.CALENDAR) {
            dateToNoonMillis(cycleKey.year, cycleKey.month, maxDayInMonth(cycleKey.year, cycleKey.month))
        } else if (mode == MonthCalcMode.FIXED_30 && monthStartDay > 1) {
            // 30-day cycle starting at startDay? Keep contiguous non-overlapping ranges:
            // Actually compute start..nextStart-1 so zero days are ever dropped or double-counted!
            val next = cycleKey.plusMonths(1)
            addDaysNoon(dateToNoonMillis(next.year, next.month, monthStartDay), -1)
        } else {
            val next = cycleKey.plusMonths(1)
            addDaysNoon(dateToNoonMillis(next.year, next.month, monthStartDay), -1)
        }
        return CycleRange(cycleKey, startMillis, endMillis)
    }

    /**
     * Computes the exact due occurrence for a scheduled obligation within [range].
     * - In [MonthCalcMode.CALENDAR]: falls on [dueDayOfMonth] (clamped) inside [range].
     * - In [MonthCalcMode.FIXED_30]: advances by exact +30-day steps from ([startYear], [startMonth], [dueDayOfMonth]).
     */
    fun dueOccurrenceInRange(
        startYear: Int,
        startMonth: Int,
        dueDayOfMonth: Int,
        totalMonths: Int?,
        range: CycleRange,
        mode: MonthCalcMode
    ): DueOccurrence? {
        val anchorMillis = dateToNoonMillis(startYear, startMonth, dueDayOfMonth)
        return when (mode) {
            MonthCalcMode.CALENDAR -> {
                val startYm = YearMonthKey(startYear, startMonth)
                val candidates = listOf(range.key, range.key.plusMonths(1))
                for (ym in candidates) {
                    val candMillis = dateToNoonMillis(ym.year, ym.month, dueDayOfMonth)
                    if (candMillis in range.startMillis..range.endMillis) {
                        val idx = startYm.monthsBetween(ym)
                        if (idx < 0) continue
                        if (totalMonths != null && idx >= totalMonths) continue
                        return DueOccurrence(
                            index = idx,
                            dueDateMillis = candMillis,
                            periodYear = ym.year,
                            periodMonth = ym.month
                        )
                    }
                }
                null
            }

            MonthCalcMode.FIXED_30 -> {
                val diffFromAnchor = daysDiff(anchorMillis, range.startMillis)
                val startK = if (diffFromAnchor <= 0) 0 else diffFromAnchor / 30
                // Check a small window of k values around startK
                for (k in (startK - 1).coerceAtLeast(0)..startK + 2) {
                    if (totalMonths != null && k >= totalMonths) break
                    val occMillis = addDaysNoon(anchorMillis, k * 30)
                    if (occMillis in range.startMillis..range.endMillis) {
                        val cal = Calendar.getInstance().apply { timeInMillis = occMillis }
                        return DueOccurrence(
                            index = k,
                            dueDateMillis = occMillis,
                            periodYear = cal.get(Calendar.YEAR),
                            periodMonth = cal.get(Calendar.MONTH) + 1
                        )
                    }
                }
                null
            }
        }
    }

    /**
     * Generates upcoming occurrences of a scheduled obligation inside [fromMillis, toMillis].
     */
    fun upcomingOccurrences(
        startYear: Int,
        startMonth: Int,
        dueDayOfMonth: Int,
        totalMonths: Int?,
        fromMillis: Long,
        toMillis: Long,
        mode: MonthCalcMode
    ): List<DueOccurrence> {
        val anchorMillis = dateToNoonMillis(startYear, startMonth, dueDayOfMonth)
        val results = mutableListOf<DueOccurrence>()
        when (mode) {
            MonthCalcMode.CALENDAR -> {
                val startYm = YearMonthKey(startYear, startMonth)
                val fromYm = YearMonthKey(
                    Calendar.getInstance().apply { timeInMillis = fromMillis }.get(Calendar.YEAR),
                    Calendar.getInstance().apply { timeInMillis = fromMillis }.get(Calendar.MONTH) + 1
                )
                for (offset in -1..4) {
                    val ym = fromYm.plusMonths(offset)
                    val idx = startYm.monthsBetween(ym)
                    if (idx < 0) continue
                    if (totalMonths != null && idx >= totalMonths) continue
                    val occMillis = dateToNoonMillis(ym.year, ym.month, dueDayOfMonth)
                    if (occMillis in fromMillis..toMillis) {
                        results.add(DueOccurrence(idx, occMillis, ym.year, ym.month))
                    }
                }
            }

            MonthCalcMode.FIXED_30 -> {
                val diff = daysDiff(anchorMillis, fromMillis)
                val startK = if (diff <= 0) 0 else (diff / 30 - 1).coerceAtLeast(0)
                for (k in startK..startK + 6) {
                    if (totalMonths != null && k >= totalMonths) break
                    val occMillis = addDaysNoon(anchorMillis, k * 30)
                    if (occMillis > toMillis) break
                    if (occMillis >= fromMillis) {
                        val cal = Calendar.getInstance().apply { timeInMillis = occMillis }
                        results.add(
                            DueOccurrence(
                                index = k,
                                dueDateMillis = occMillis,
                                periodYear = cal.get(Calendar.YEAR),
                                periodMonth = cal.get(Calendar.MONTH) + 1
                            )
                        )
                    }
                }
            }
        }
        return results
    }

    fun addDaysNoon(millis: Long, days: Int): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = normalizeToNoon(millis)
        cal.add(Calendar.DAY_OF_MONTH, days)
        cal.set(Calendar.HOUR_OF_DAY, 12)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun todayStartMillis(): Long {
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun todayNoonMillis(): Long {
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 12)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun maxDayInMonth(year: Int, month1To12: Int): Int {
        val cal = Calendar.getInstance()
        cal.set(Calendar.YEAR, year)
        cal.set(Calendar.MONTH, month1To12 - 1)
        cal.set(Calendar.DAY_OF_MONTH, 1)
        return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    fun clampedDay(year: Int, month1To12: Int, dueDay: Int): Int {
        val maxDay = maxDayInMonth(year, month1To12)
        return dueDay.coerceIn(1, maxDay)
    }

    fun dateToNoonMillis(year: Int, month1To12: Int, day: Int): Long {
        val cal = Calendar.getInstance()
        cal.clear()
        cal.set(Calendar.YEAR, year)
        cal.set(Calendar.MONTH, month1To12 - 1)
        cal.set(Calendar.DAY_OF_MONTH, clampedDay(year, month1To12, day))
        cal.set(Calendar.HOUR_OF_DAY, 12)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun reminderTriggerMillisForDate(
        dueDateMillis: Long,
        leadDays: Int,
        hourOfDay: Int,
        minute: Int
    ): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = normalizeToNoon(dueDateMillis)
        cal.set(Calendar.HOUR_OF_DAY, hourOfDay.coerceIn(0, 23))
        cal.set(Calendar.MINUTE, minute.coerceIn(0, 59))
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        cal.add(Calendar.DAY_OF_MONTH, -leadDays)
        return cal.timeInMillis
    }

    fun reminderTriggerMillis(
        year: Int,
        month1To12: Int,
        dueDay: Int,
        leadDays: Int,
        hourOfDay: Int,
        minute: Int
    ): Long {
        return reminderTriggerMillisForDate(
            dueDateMillis = dateToNoonMillis(year, month1To12, dueDay),
            leadDays = leadDays,
            hourOfDay = hourOfDay,
            minute = minute
        )
    }

    fun normalizeToNoon(millis: Long): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = millis
        cal.set(Calendar.HOUR_OF_DAY, 12)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun daysDiff(fromMillis: Long, toMillis: Long): Int {
        val start = normalizeToNoon(fromMillis)
        val end = normalizeToNoon(toMillis)
        return Math.round((end - start).toDouble() / (24L * 60L * 60L * 1000L)).toInt()
    }

    fun formatArabicDate(millis: Long): String {
        val cal = Calendar.getInstance()
        cal.timeInMillis = millis
        val d = cal.get(Calendar.DAY_OF_MONTH)
        val m = cal.get(Calendar.MONTH) + 1
        val y = cal.get(Calendar.YEAR)
        return "$d ${arabicMonthName(m)} $y"
    }

    fun formatArabicDateShort(millis: Long): String {
        val cal = Calendar.getInstance()
        cal.timeInMillis = millis
        val d = cal.get(Calendar.DAY_OF_MONTH)
        val m = cal.get(Calendar.MONTH) + 1
        return "$d ${arabicMonthName(m)}"
    }

    fun formatDateTimeArabic(millis: Long): String {
        val cal = Calendar.getInstance()
        cal.timeInMillis = millis
        val hour24 = cal.get(Calendar.HOUR_OF_DAY)
        val minute = cal.get(Calendar.MINUTE)
        return "${formatArabicDateShort(millis)} - ${formatTimeArabic(hour24, minute)}"
    }

    fun formatTimeArabic(hour24: Int, minute: Int): String {
        val period = if (hour24 < 12) "ص" else "م"
        val hour12 = when {
            hour24 == 0 -> 12
            hour24 > 12 -> hour24 - 12
            else -> hour24
        }
        return String.format(Locale.US, "%d:%02d %s", hour12, minute, period)
    }

    fun formatAmount(amount: Double): String {
        val pattern = if (abs(amount - amount.toLong()) < 0.005) "#,##0" else "#,##0.##"
        return DecimalFormat(pattern, numberSymbols).format(amount)
    }

    fun formatCurrency(amount: Double, currency: String): String {
        return "${formatAmount(amount)} $currency"
    }

    fun leadDaysLabel(leadDays: Int): String {
        return when (leadDays) {
            0 -> "في نفس اليوم"
            1 -> "قبل يوم"
            2 -> "قبل يومين"
            in 3..10 -> "قبل $leadDays أيام"
            else -> "قبل $leadDays يوماً"
        }
    }

    fun daysRemainingLabel(daysUntilDue: Int): String {
        return when {
            daysUntilDue == 0 -> "يستحق اليوم"
            daysUntilDue == 1 -> "يستحق غداً"
            daysUntilDue == 2 -> "باقي يومان"
            daysUntilDue in 3..10 -> "باقي $daysUntilDue أيام"
            daysUntilDue > 10 -> "باقي $daysUntilDue يوماً"
            daysUntilDue == -1 -> "متأخر يوم"
            daysUntilDue == -2 -> "متأخر يومين"
            daysUntilDue in -10..-3 -> "متأخر ${abs(daysUntilDue)} أيام"
            else -> "متأخر ${abs(daysUntilDue)} يوماً"
        }
    }

    fun punctualityLabel(dueDateMillis: Long, paidDateMillis: Long): Pair<String, Int> {
        val diff = daysDiff(dueDateMillis, paidDateMillis) // >0 late, 0 on time, <0 early
        val label = when {
            diff == 0 -> "في الموعد"
            diff == -1 -> "مبكر بيوم"
            diff == -2 -> "مبكر بيومين"
            diff in -10..-3 -> "مبكر ${abs(diff)} أيام"
            diff < -10 -> "مبكر ${abs(diff)} يوماً"
            diff == 1 -> "متأخر يوم"
            diff == 2 -> "متأخر يومين"
            diff in 3..10 -> "متأخر $diff أيام"
            else -> "متأخر $diff يوماً"
        }
        return label to diff
    }
}
