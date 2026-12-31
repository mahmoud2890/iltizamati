package com.example.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.example.data.local.AppSettings
import com.example.data.local.ObligationEntity
import com.example.data.local.PaymentRecordEntity
import com.example.util.DateUtils
import com.example.util.YearMonthKey

data class ScheduledAlertPreview(
    val id: Int,
    val obligationId: Long,
    val title: String,
    val categoryKey: String,
    val amount: Double,
    val triggerAtMillis: Long,
    val dueDateMillis: Long,
    val leadDays: Int
)

data class UpcomingDueSummary(
    val key: String,
    val obligationId: Long,
    val title: String,
    val categoryKey: String,
    val amount: Double,
    val dueDateMillis: Long,
    val nextTriggerAtMillis: Long,
    val leadDaysList: List<Int>
)

object ReminderScheduler {
    private const val PREFS_NAME = "iltizamati_alarm_registry"
    private const val KEY_REQUEST_CODES = "scheduled_request_codes"

    fun computeUpcomingAlerts(
        obligations: List<ObligationEntity>,
        payments: List<PaymentRecordEntity>,
        settings: AppSettings,
        nowMillis: Long = System.currentTimeMillis()
    ): List<ScheduledAlertPreview> {
        if (!settings.notificationsEnabled) return emptyList()

        val scheduledPaymentsByOblId = payments
            .filter { !it.isFlexible && it.obligationId != null }
            .groupBy { it.obligationId!! }

        val fromMillis = DateUtils.addDaysNoon(DateUtils.todayNoonMillis(), -1)
        val toMillis = DateUtils.addDaysNoon(DateUtils.todayNoonMillis(), 95)
        val alerts = mutableListOf<ScheduledAlertPreview>()

        obligations.filter { it.isActive && it.reminderEnabled }.forEach { obligation ->
            val leads = obligation.customLeadDays?.let { setOf(it) } ?: settings.reminderLeadDays
            val calcMode = obligation.calcMode
            val occs = DateUtils.upcomingOccurrences(
                startYear = obligation.startYear,
                startMonth = obligation.startMonth,
                dueDayOfMonth = obligation.dueDayOfMonth,
                totalMonths = obligation.totalMonths,
                fromMillis = fromMillis,
                toMillis = toMillis,
                mode = calcMode
            )
            val oblPayments = scheduledPaymentsByOblId[obligation.id].orEmpty()

            occs.forEach { occ ->
                val isPaid = oblPayments.any { p ->
                    val sameDate = kotlin.math.abs(DateUtils.daysDiff(p.dueDateMillis, occ.dueDateMillis)) <= 1
                    if (calcMode == com.example.data.model.MonthCalcMode.FIXED_30) {
                        sameDate
                    } else {
                        sameDate || (p.periodYear == occ.periodYear && p.periodMonth == occ.periodMonth)
                    }
                }
                if (isPaid) return@forEach

                val cal = java.util.Calendar.getInstance().apply { timeInMillis = occ.dueDateMillis }
                val occDay = cal.get(java.util.Calendar.DAY_OF_MONTH)

                leads.forEach { leadDays ->
                    val triggerMillis = DateUtils.reminderTriggerMillisForDate(
                        dueDateMillis = occ.dueDateMillis,
                        leadDays = leadDays,
                        hourOfDay = settings.reminderHour,
                        minute = settings.reminderMinute
                    )
                    if (triggerMillis > nowMillis + 15_000L) {
                        val requestCode = buildRequestCode(
                            obligationId = obligation.id,
                            year = occ.periodYear,
                            month = occ.periodMonth,
                            day = occDay,
                            leadDays = leadDays
                        )
                        alerts.add(
                            ScheduledAlertPreview(
                                id = requestCode,
                                obligationId = obligation.id,
                                title = obligation.title,
                                categoryKey = obligation.category,
                                amount = obligation.amount,
                                triggerAtMillis = triggerMillis,
                                dueDateMillis = occ.dueDateMillis,
                                leadDays = leadDays
                            )
                        )
                    }
                }
            }
        }

        return alerts.sortedBy { it.triggerAtMillis }
    }

    /**
     * Groups raw alarm triggers into one display entry per obligation due within the next 30 days,
     * so multiple reminder lead days (e.g. 3d, 1d, 0d) do not inflate or duplicate the displayed list.
     */
    fun summarizeUpcomingMonth(
        alerts: List<ScheduledAlertPreview>,
        todayNoonMillis: Long = DateUtils.todayNoonMillis(),
        daysAhead: Int = 30
    ): List<UpcomingDueSummary> {
        val minDue = DateUtils.addDaysNoon(todayNoonMillis, -1)
        val maxDue = DateUtils.addDaysNoon(todayNoonMillis, daysAhead)
        return alerts
            .filter { alert ->
                val normalizedDue = DateUtils.normalizeToNoon(alert.dueDateMillis)
                normalizedDue in minDue..maxDue
            }
            .groupBy { alert ->
                "${alert.obligationId}-${DateUtils.normalizeToNoon(alert.dueDateMillis)}"
            }
            .map { (key, groupAlerts) ->
                val first = groupAlerts.minBy { it.triggerAtMillis }
                UpcomingDueSummary(
                    key = key,
                    obligationId = first.obligationId,
                    title = first.title,
                    categoryKey = first.categoryKey,
                    amount = first.amount,
                    dueDateMillis = first.dueDateMillis,
                    nextTriggerAtMillis = first.triggerAtMillis,
                    leadDaysList = groupAlerts.map { it.leadDays }.distinct().sortedDescending()
                )
            }
            .sortedWith(compareBy<UpcomingDueSummary> { it.dueDateMillis }.thenBy { it.title })
    }

    fun rescheduleAll(
        context: Context,
        obligations: List<ObligationEntity>,
        payments: List<PaymentRecordEntity>,
        settings: AppSettings
    ) {
        NotificationHelper.ensureChannel(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        // Cancel previously registered alarms cleanly
        val oldCodes = prefs.getStringSet(KEY_REQUEST_CODES, emptySet()).orEmpty()
        oldCodes.forEach { codeStr ->
            codeStr.toIntOrNull()?.let { code ->
                val intent = Intent(context, ReminderReceiver::class.java).apply {
                    action = NotificationHelper.ACTION_TRIGGER_REMINDER
                }
                val pi = PendingIntent.getBroadcast(
                    context,
                    code,
                    intent,
                    PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
                )
                if (pi != null) {
                    alarmManager.cancel(pi)
                    pi.cancel()
                }
            }
        }

        val upcoming = computeUpcomingAlerts(obligations, payments, settings).take(60)
        val newCodes = mutableSetOf<String>()

        upcoming.forEach { alert ->
            val cal = java.util.Calendar.getInstance().apply { timeInMillis = alert.dueDateMillis }
            val periodYear = cal.get(java.util.Calendar.YEAR)
            val periodMonth = cal.get(java.util.Calendar.MONTH) + 1

            val intent = Intent(context, ReminderReceiver::class.java).apply {
                action = NotificationHelper.ACTION_TRIGGER_REMINDER
                putExtra(NotificationHelper.EXTRA_NOTIFICATION_ID, alert.id)
                putExtra(NotificationHelper.EXTRA_OBLIGATION_ID, alert.obligationId)
                putExtra(NotificationHelper.EXTRA_TITLE, alert.title)
                putExtra(NotificationHelper.EXTRA_AMOUNT, alert.amount)
                putExtra(NotificationHelper.EXTRA_CURRENCY, settings.currencySymbol)
                putExtra(NotificationHelper.EXTRA_CATEGORY, alert.categoryKey)
                putExtra(NotificationHelper.EXTRA_PERIOD_YEAR, periodYear)
                putExtra(NotificationHelper.EXTRA_PERIOD_MONTH, periodMonth)
                putExtra(NotificationHelper.EXTRA_DUE_DATE_MILLIS, alert.dueDateMillis)
                putExtra(NotificationHelper.EXTRA_LEAD_DAYS, alert.leadDays)
            }
            val pi = PendingIntent.getBroadcast(
                context,
                alert.id,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                alert.triggerAtMillis,
                pi
            )
            newCodes.add(alert.id.toString())
        }

        prefs.edit().putStringSet(KEY_REQUEST_CODES, newCodes).apply()
    }

    fun scheduleSnoozeDay(
        context: Context,
        notificationId: Int,
        obligationId: Long,
        title: String,
        amount: Double,
        currency: String,
        categoryKey: String,
        periodYear: Int,
        periodMonth: Int,
        dueDateMillis: Long,
        leadDays: Int
    ) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val snoozeTime = System.currentTimeMillis() + 24L * 60L * 60L * 1000L
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = NotificationHelper.ACTION_TRIGGER_REMINDER
            putExtra(NotificationHelper.EXTRA_NOTIFICATION_ID, notificationId)
            putExtra(NotificationHelper.EXTRA_OBLIGATION_ID, obligationId)
            putExtra(NotificationHelper.EXTRA_TITLE, title)
            putExtra(NotificationHelper.EXTRA_AMOUNT, amount)
            putExtra(NotificationHelper.EXTRA_CURRENCY, currency)
            putExtra(NotificationHelper.EXTRA_CATEGORY, categoryKey)
            putExtra(NotificationHelper.EXTRA_PERIOD_YEAR, periodYear)
            putExtra(NotificationHelper.EXTRA_PERIOD_MONTH, periodMonth)
            putExtra(NotificationHelper.EXTRA_DUE_DATE_MILLIS, dueDateMillis)
            putExtra(NotificationHelper.EXTRA_LEAD_DAYS, leadDays)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            snoozeTime,
            pi
        )
    }

    fun isObligationActiveInPeriod(
        obligation: ObligationEntity,
        startYm: YearMonthKey,
        period: YearMonthKey
    ): Boolean {
        val index = startYm.monthsBetween(period) // 0 for start month
        if (index < 0) return false
        val total = obligation.totalMonths
        return total == null || index < total
    }

    private fun buildRequestCode(
        obligationId: Long,
        year: Int,
        month: Int,
        day: Int,
        leadDays: Int
    ): Int {
        val key = "$obligationId-$year-$month-$day-$leadDays"
        return (key.hashCode() and 0x0FFFFFFF) + 1000
    }
}
