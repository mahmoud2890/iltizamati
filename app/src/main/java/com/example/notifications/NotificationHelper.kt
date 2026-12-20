package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.model.ObligationCategory
import com.example.util.DateUtils

object NotificationHelper {
    const val CHANNEL_ID = "iltizamati_reminders"
    const val ACTION_TRIGGER_REMINDER = "com.example.ACTION_TRIGGER_REMINDER"
    const val ACTION_MARK_PAID = "com.example.ACTION_MARK_PAID"
    const val ACTION_SNOOZE_DAY = "com.example.ACTION_SNOOZE_DAY"

    const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
    const val EXTRA_OBLIGATION_ID = "extra_obligation_id"
    const val EXTRA_TITLE = "extra_title"
    const val EXTRA_AMOUNT = "extra_amount"
    const val EXTRA_CURRENCY = "extra_currency"
    const val EXTRA_CATEGORY = "extra_category"
    const val EXTRA_PERIOD_YEAR = "extra_period_year"
    const val EXTRA_PERIOD_MONTH = "extra_period_month"
    const val EXTRA_DUE_DATE_MILLIS = "extra_due_date_millis"
    const val EXTRA_LEAD_DAYS = "extra_lead_days"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val existing = manager.getNotificationChannel(CHANNEL_ID)
            if (existing == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    context.getString(R.string.notification_channel_name),
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = context.getString(R.string.notification_channel_desc)
                    enableVibration(true)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }

    fun showReminderNotification(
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
        ensureChannel(context)
        if (!hasNotificationPermission(context)) return

        val category = ObligationCategory.fromKey(categoryKey)
        val formattedAmount = DateUtils.formatCurrency(amount, currency)
        val dueDateText = DateUtils.formatArabicDateShort(dueDateMillis)

        val contentTitle = when (leadDays) {
            0 -> "موعد سداد اليوم: $title"
            1 -> "تذكير غداً: $title"
            2 -> "باقي يومان على سداد $title"
            else -> "باقي $leadDays أيام على سداد $title"
        }
        val contentBody = "${category.titleAr} • المبلغ: $formattedAmount • تاريخ الاستحقاق: $dueDateText"

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            context,
            notificationId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val markPaidIntent = Intent(context, ReminderReceiver::class.java).apply {
            action = ACTION_MARK_PAID
            putExtra(EXTRA_NOTIFICATION_ID, notificationId)
            putExtra(EXTRA_OBLIGATION_ID, obligationId)
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_AMOUNT, amount)
            putExtra(EXTRA_CATEGORY, categoryKey)
            putExtra(EXTRA_PERIOD_YEAR, periodYear)
            putExtra(EXTRA_PERIOD_MONTH, periodMonth)
            putExtra(EXTRA_DUE_DATE_MILLIS, dueDateMillis)
        }
        val markPaidPending = PendingIntent.getBroadcast(
            context,
            notificationId + 100_000,
            markPaidIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val snoozeIntent = Intent(context, ReminderReceiver::class.java).apply {
            action = ACTION_SNOOZE_DAY
            putExtra(EXTRA_NOTIFICATION_ID, notificationId)
            putExtra(EXTRA_OBLIGATION_ID, obligationId)
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_AMOUNT, amount)
            putExtra(EXTRA_CURRENCY, currency)
            putExtra(EXTRA_CATEGORY, categoryKey)
            putExtra(EXTRA_PERIOD_YEAR, periodYear)
            putExtra(EXTRA_PERIOD_MONTH, periodMonth)
            putExtra(EXTRA_DUE_DATE_MILLIS, dueDateMillis)
            putExtra(EXTRA_LEAD_DAYS, (leadDays - 1).coerceAtLeast(0))
        }
        val snoozePending = PendingIntent.getBroadcast(
            context,
            notificationId + 200_000,
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle(contentTitle)
            .setContentText(contentBody)
            .setStyle(NotificationCompat.BigTextStyle().bigText(contentBody))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(openPending)
            .addAction(0, context.getString(R.string.action_mark_paid), markPaidPending)
            .addAction(0, context.getString(R.string.action_snooze_day), snoozePending)

        try {
            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
        } catch (_: SecurityException) {
            // Permission may have been revoked between check and notify
        }
    }

    fun showTestNotification(context: Context, currency: String, leadDays: Set<Int>) {
        ensureChannel(context)
        if (!hasNotificationPermission(context)) return

        val leadsText = leadDays.sortedDescending().joinToString("، ") { DateUtils.leadDaysLabel(it) }
        val body = "تنبيهات التزاماتي مفعّلة بنجاح! ستصلك تذكيرات تلقائية ($leadsText) قبل مواعيد دفع الفواتير والأقساط والجمعيات."
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            context,
            999_001,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle("تنبيه تجريبي من التزاماتي")
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openPending)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(999_001, notification)
        } catch (_: SecurityException) {
            // Ignore
        }
    }

    fun cancelNotification(context: Context, notificationId: Int) {
        NotificationManagerCompat.from(context).cancel(notificationId)
    }
}
