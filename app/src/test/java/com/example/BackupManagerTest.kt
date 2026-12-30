package com.example

import com.example.data.local.AppSettings
import com.example.data.local.ObligationEntity
import com.example.data.local.ObligationGroupEntity
import com.example.data.local.PaymentEntryType
import com.example.data.local.PaymentRecordEntity
import com.example.data.model.MonthCalcMode
import com.example.util.BackupManager
import com.example.util.DateUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupManagerTest {

    @Test
    fun `exportToCsv and parseCsv round-trip preserves Arabic text, commas, quotes, and settings`() {
        val groups = listOf(
            ObligationGroupEntity(
                id = 1L,
                name = "مصاريف منزلية, خاصة",
                iconKey = "home",
                colorValue = 0xFF1E6F8C,
                defaultType = "EXPENSE",
                sortOrder = 0,
                isSystem = true
            )
        )
        val obligations = listOf(
            ObligationEntity(
                id = 10L,
                groupId = 1L,
                title = "فاتورة \"الموبايل\"",
                amount = 350.5,
                category = "EXPENSE",
                dueDayOfMonth = 15,
                startYear = 2026,
                startMonth = 12,
                recurrenceMode = MonthCalcMode.FIXED_30.name,
                notes = "ملاحظة سطر أول\nسطر ثاني"
            )
        )
        val dueMillis = DateUtils.dateToNoonMillis(2026, 12, 15)
        val paidMillis = DateUtils.dateToNoonMillis(2026, 12, 14)
        val payments = listOf(
            PaymentRecordEntity(
                id = 100L,
                obligationId = 10L,
                groupId = 1L,
                entryType = PaymentEntryType.SCHEDULED,
                obligationTitle = "فاتورة \"الموبايل\"",
                category = "EXPENSE",
                amountPaid = 350.5,
                expectedAmount = 350.5,
                periodYear = 2026,
                periodMonth = 12,
                dueDateMillis = dueMillis,
                paidDateMillis = paidMillis,
                paymentMethod = "CARD",
                notes = "تم الدفع, إيصال رقم 99"
            )
        )
        val settings = AppSettings(
            notificationsEnabled = true,
            reminderLeadDays = setOf(5, 1, 0),
            reminderHour = 10,
            reminderMinute = 30,
            currencySymbol = "ر.س",
            monthlyIncome = 12000.0,
            darkModePref = "DARK",
            monthStartDay = 24
        )

        val csv = BackupManager.exportToCsv(groups, obligations, payments, settings)
        assertTrue(csv.startsWith("\uFEFF"))

        val result = BackupManager.parseCsv(csv)
        assertTrue(result.isSuccess)
        val payload = result.getOrThrow()

        assertEquals(1, payload.groups.size)
        assertEquals("مصاريف منزلية, خاصة", payload.groups[0].name)

        assertEquals(1, payload.obligations.size)
        assertEquals("فاتورة \"الموبايل\"", payload.obligations[0].title)
        assertEquals(MonthCalcMode.FIXED_30.name, payload.obligations[0].recurrenceMode)
        assertEquals("ملاحظة سطر أول\nسطر ثاني", payload.obligations[0].notes)

        assertEquals(1, payload.payments.size)
        assertEquals(350.5, payload.payments[0].amountPaid, 0.001)
        assertEquals(dueMillis, payload.payments[0].dueDateMillis)
        assertEquals(paidMillis, payload.payments[0].paidDateMillis)
        assertEquals("تم الدفع, إيصال رقم 99", payload.payments[0].notes)

        assertNotNull(payload.settings)
        assertEquals("ر.س", payload.settings!!.currencySymbol)
        assertEquals(24, payload.settings!!.monthStartDay)
        assertEquals(setOf(0, 1, 5), payload.settings!!.reminderLeadDays)
    }

    @Test
    fun `parseCsv rejects empty or invalid files`() {
        val result = BackupManager.parseCsv("مرحبا,عالم\n1,2,3")
        assertTrue(result.isFailure)
    }
}
