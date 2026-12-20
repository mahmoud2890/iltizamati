package com.example.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.local.AppDatabase
import com.example.data.local.PaymentRecordEntity
import com.example.data.local.SettingsStore
import com.example.data.model.PaymentMethod
import com.example.util.DateUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            NotificationHelper.ACTION_TRIGGER_REMINDER -> {
                val notificationId = intent.getIntExtra(NotificationHelper.EXTRA_NOTIFICATION_ID, 0)
                val obligationId = intent.getLongExtra(NotificationHelper.EXTRA_OBLIGATION_ID, -1L)
                val title = intent.getStringExtra(NotificationHelper.EXTRA_TITLE) ?: return
                val amount = intent.getDoubleExtra(NotificationHelper.EXTRA_AMOUNT, 0.0)
                val currency = intent.getStringExtra(NotificationHelper.EXTRA_CURRENCY) ?: "ج.م"
                val categoryKey = intent.getStringExtra(NotificationHelper.EXTRA_CATEGORY) ?: "EXPENSE"
                val periodYear = intent.getIntExtra(NotificationHelper.EXTRA_PERIOD_YEAR, 0)
                val periodMonth = intent.getIntExtra(NotificationHelper.EXTRA_PERIOD_MONTH, 0)
                val dueDateMillis = intent.getLongExtra(
                    NotificationHelper.EXTRA_DUE_DATE_MILLIS,
                    DateUtils.todayNoonMillis()
                )
                val leadDays = intent.getIntExtra(NotificationHelper.EXTRA_LEAD_DAYS, 0)

                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val db = AppDatabase.getInstance(context)
                        val alreadyPaid = if (obligationId > 0 && periodYear > 0 && periodMonth > 0) {
                            db.paymentRecordDao().findPayment(obligationId, periodYear, periodMonth) != null
                        } else {
                            false
                        }
                        if (!alreadyPaid) {
                            NotificationHelper.showReminderNotification(
                                context = context,
                                notificationId = notificationId,
                                obligationId = obligationId,
                                title = title,
                                amount = amount,
                                currency = currency,
                                categoryKey = categoryKey,
                                periodYear = periodYear,
                                periodMonth = periodMonth,
                                dueDateMillis = dueDateMillis,
                                leadDays = leadDays
                            )
                        }
                    } finally {
                        pendingResult.finish()
                    }
                }
            }

            NotificationHelper.ACTION_MARK_PAID -> {
                val notificationId = intent.getIntExtra(NotificationHelper.EXTRA_NOTIFICATION_ID, 0)
                val obligationId = intent.getLongExtra(NotificationHelper.EXTRA_OBLIGATION_ID, -1L)
                val title = intent.getStringExtra(NotificationHelper.EXTRA_TITLE) ?: return
                val amount = intent.getDoubleExtra(NotificationHelper.EXTRA_AMOUNT, 0.0)
                val categoryKey = intent.getStringExtra(NotificationHelper.EXTRA_CATEGORY) ?: "EXPENSE"
                val periodYear = intent.getIntExtra(NotificationHelper.EXTRA_PERIOD_YEAR, 0)
                val periodMonth = intent.getIntExtra(NotificationHelper.EXTRA_PERIOD_MONTH, 0)
                val dueDateMillis = intent.getLongExtra(
                    NotificationHelper.EXTRA_DUE_DATE_MILLIS,
                    DateUtils.todayNoonMillis()
                )
                NotificationHelper.cancelNotification(context, notificationId)

                if (obligationId > 0 && periodYear > 0 && periodMonth > 0) {
                    val pendingResult = goAsync()
                    CoroutineScope(Dispatchers.IO).launch {
                        try {
                            val db = AppDatabase.getInstance(context)
                            val existing = db.paymentRecordDao().findPayment(obligationId, periodYear, periodMonth)
                            if (existing == null) {
                                db.paymentRecordDao().insert(
                                    PaymentRecordEntity(
                                        obligationId = obligationId,
                                        obligationTitle = title,
                                        category = categoryKey,
                                        amountPaid = amount,
                                        expectedAmount = amount,
                                        periodYear = periodYear,
                                        periodMonth = periodMonth,
                                        dueDateMillis = dueDateMillis,
                                        paidDateMillis = DateUtils.todayNoonMillis(),
                                        paymentMethod = PaymentMethod.CASH.name,
                                        notes = "تم التسجيل من الإشعار"
                                    )
                                )
                            }
                            val obligations = db.obligationDao().getActiveObligationsOnce()
                            val settings = SettingsStore(context).getSettingsOnce()
                            val currentYm = DateUtils.currentYearMonth()
                            val recentPayments = db.paymentRecordDao().getPaymentsForPeriod(currentYm.year, currentYm.month) +
                                db.paymentRecordDao().getPaymentsForPeriod(currentYm.plusMonths(1).year, currentYm.plusMonths(1).month)
                            ReminderScheduler.rescheduleAll(context, obligations, recentPayments, settings)
                        } finally {
                            pendingResult.finish()
                        }
                    }
                }
            }

            NotificationHelper.ACTION_SNOOZE_DAY -> {
                val notificationId = intent.getIntExtra(NotificationHelper.EXTRA_NOTIFICATION_ID, 0)
                val obligationId = intent.getLongExtra(NotificationHelper.EXTRA_OBLIGATION_ID, -1L)
                val title = intent.getStringExtra(NotificationHelper.EXTRA_TITLE) ?: return
                val amount = intent.getDoubleExtra(NotificationHelper.EXTRA_AMOUNT, 0.0)
                val currency = intent.getStringExtra(NotificationHelper.EXTRA_CURRENCY) ?: "ج.م"
                val categoryKey = intent.getStringExtra(NotificationHelper.EXTRA_CATEGORY) ?: "EXPENSE"
                val periodYear = intent.getIntExtra(NotificationHelper.EXTRA_PERIOD_YEAR, 0)
                val periodMonth = intent.getIntExtra(NotificationHelper.EXTRA_PERIOD_MONTH, 0)
                val dueDateMillis = intent.getLongExtra(
                    NotificationHelper.EXTRA_DUE_DATE_MILLIS,
                    DateUtils.todayNoonMillis()
                )
                val leadDays = intent.getIntExtra(NotificationHelper.EXTRA_LEAD_DAYS, 0)

                NotificationHelper.cancelNotification(context, notificationId)
                ReminderScheduler.scheduleSnoozeDay(
                    context = context,
                    notificationId = notificationId,
                    obligationId = obligationId,
                    title = title,
                    amount = amount,
                    currency = currency,
                    categoryKey = categoryKey,
                    periodYear = periodYear,
                    periodMonth = periodMonth,
                    dueDateMillis = dueDateMillis,
                    leadDays = leadDays
                )
            }
        }
    }
}
