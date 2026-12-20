package com.example.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.local.AppDatabase
import com.example.data.local.SettingsStore
import com.example.util.DateUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (
            action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_TIME_CHANGED &&
            action != Intent.ACTION_TIMEZONE_CHANGED
        ) {
            return
        }

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val db = AppDatabase.getInstance(context)
                val obligations = db.obligationDao().getActiveObligationsOnce()
                val settings = SettingsStore(context).getSettingsOnce()
                val currentYm = DateUtils.currentYearMonth()
                val nextYm = currentYm.plusMonths(1)
                val afterYm = currentYm.plusMonths(2)
                val payments = db.paymentRecordDao().getPaymentsForPeriod(currentYm.year, currentYm.month) +
                    db.paymentRecordDao().getPaymentsForPeriod(nextYm.year, nextYm.month) +
                    db.paymentRecordDao().getPaymentsForPeriod(afterYm.year, afterYm.month)
                ReminderScheduler.rescheduleAll(context, obligations, payments, settings)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
