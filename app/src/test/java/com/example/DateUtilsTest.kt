package com.example

import com.example.data.model.MonthCalcMode
import com.example.util.DateUtils
import com.example.util.YearMonthKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class DateUtilsTest {

    @Test
    fun `cycleKeyForDate respects salary day boundary`() {
        val dec23 = DateUtils.dateToNoonMillis(2026, 12, 23)
        val dec24 = DateUtils.dateToNoonMillis(2026, 12, 24)
        val jan23 = DateUtils.dateToNoonMillis(2027, 1, 23)

        assertEquals(YearMonthKey(2026, 11), DateUtils.cycleKeyForDate(dec23, 24))
        assertEquals(YearMonthKey(2026, 12), DateUtils.cycleKeyForDate(dec24, 24))
        assertEquals(YearMonthKey(2026, 12), DateUtils.cycleKeyForDate(jan23, 24))
    }

    @Test
    fun `cycleRange for start day 24 spans contiguous days without overlap`() {
        val novCycle = DateUtils.cycleRange(YearMonthKey(2026, 11), 24, MonthCalcMode.CALENDAR)
        val decCycle = DateUtils.cycleRange(YearMonthKey(2026, 12), 24, MonthCalcMode.CALENDAR)

        assertTrue(novCycle.contains(DateUtils.dateToNoonMillis(2026, 11, 24)))
        assertTrue(novCycle.contains(DateUtils.dateToNoonMillis(2026, 12, 23)))
        assertTrue(!novCycle.contains(DateUtils.dateToNoonMillis(2026, 12, 24)))
        assertTrue(decCycle.contains(DateUtils.dateToNoonMillis(2026, 12, 24)))
        assertTrue(decCycle.contains(DateUtils.dateToNoonMillis(2027, 1, 23)))
        assertEquals(1, DateUtils.daysDiff(novCycle.endMillis, decCycle.startMillis))
    }

    @Test
    fun `FIXED_30 shifts occurrences by exact 30 days across varying month lengths`() {
        val from = DateUtils.dateToNoonMillis(2026, 10, 1)
        val to = DateUtils.dateToNoonMillis(2027, 3, 5)
        val occs = DateUtils.upcomingOccurrences(
            startYear = 2026,
            startMonth = 10,
            dueDayOfMonth = 1,
            totalMonths = null,
            fromMillis = from,
            toMillis = to,
            mode = MonthCalcMode.FIXED_30
        )

        val formatted = occs.map { occ ->
            val cal = Calendar.getInstance().apply { timeInMillis = occ.dueDateMillis }
            Triple(
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH) + 1,
                cal.get(Calendar.DAY_OF_MONTH)
            )
        }

        assertEquals(
            listOf(
                Triple(2026, 10, 1),
                Triple(2026, 10, 31),
                Triple(2026, 11, 30),
                Triple(2026, 12, 30),
                Triple(2027, 1, 29),
                Triple(2027, 2, 28)
            ),
            formatted
        )
    }

    @Test
    fun `dueOccurrenceInRange finds CALENDAR due date crossing month boundary in salary cycle`() {
        val novCycle = DateUtils.cycleRange(YearMonthKey(2026, 11), 24, MonthCalcMode.CALENDAR)
        val occ = DateUtils.dueOccurrenceInRange(
            startYear = 2026,
            startMonth = 1,
            dueDayOfMonth = 10,
            totalMonths = null,
            range = novCycle,
            mode = MonthCalcMode.CALENDAR
        )
        assertNotNull(occ)
        assertEquals(2026, occ!!.periodYear)
        assertEquals(12, occ.periodMonth)
        assertEquals(DateUtils.dateToNoonMillis(2026, 12, 10), occ.dueDateMillis)
    }

    @Test
    fun `per-bill CALENDAR and FIXED_30 coexist cleanly inside same salary cycle`() {
        val novCycle = DateUtils.cycleRange(YearMonthKey(2026, 11), 24, MonthCalcMode.CALENDAR)
        val rentOcc = DateUtils.dueOccurrenceInRange(
            startYear = 2026,
            startMonth = 10,
            dueDayOfMonth = 1,
            totalMonths = null,
            range = novCycle,
            mode = MonthCalcMode.CALENDAR
        )
        val mobileOcc = DateUtils.dueOccurrenceInRange(
            startYear = 2026,
            startMonth = 10,
            dueDayOfMonth = 1,
            totalMonths = null,
            range = novCycle,
            mode = MonthCalcMode.FIXED_30
        )
        assertNotNull(rentOcc)
        assertNotNull(mobileOcc)
        assertEquals(DateUtils.dateToNoonMillis(2026, 12, 1), rentOcc!!.dueDateMillis)
        assertEquals(DateUtils.dateToNoonMillis(2026, 11, 30), mobileOcc!!.dueDateMillis)
    }

    @Test
    fun `CustomDateRange includes boundary days and excludes outside days`() {
        val start = DateUtils.dateToNoonMillis(2026, 12, 5)
        val end = DateUtils.dateToNoonMillis(2026, 12, 12)
        val range = com.example.ui.viewmodel.CustomDateRange(start, end)

        assertTrue(!range.contains(DateUtils.dateToNoonMillis(2026, 12, 4)))
        assertTrue(range.contains(DateUtils.dateToNoonMillis(2026, 12, 5)))
        assertTrue(range.contains(DateUtils.dateToNoonMillis(2026, 12, 8)))
        assertTrue(range.contains(DateUtils.dateToNoonMillis(2026, 12, 12)))
        assertTrue(!range.contains(DateUtils.dateToNoonMillis(2026, 12, 13)))

        val singleDay = com.example.ui.viewmodel.CustomDateRange(start, start)
        assertTrue(singleDay.contains(start))
        assertEquals(DateUtils.formatArabicDate(start), singleDay.labelArabic())
    }
}
