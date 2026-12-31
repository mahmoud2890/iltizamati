package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R

object WidgetSnapshotStore {
    private const val PREFS = "iltizamati_widget_prefs"
    private const val KEY_CYCLE_LABEL = "cycle_label"
    private const val KEY_REMAINING = "remaining_amount"
    private const val KEY_NEXT_DUE = "next_due"

    fun saveAndRefresh(
        context: Context,
        cycleLabel: String,
        remainingText: String,
        nextDueText: String
    ) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_CYCLE_LABEL, cycleLabel)
            .putString(KEY_REMAINING, remainingText)
            .putString(KEY_NEXT_DUE, nextDueText)
            .apply()
        IltizamatiWidgetProvider.refreshAll(context)
    }

    fun read(context: Context): Triple<String, String, String> {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return Triple(
            prefs.getString(KEY_CYCLE_LABEL, "هذا الشهر") ?: "هذا الشهر",
            prefs.getString(KEY_REMAINING, "—") ?: "—",
            prefs.getString(KEY_NEXT_DUE, "افتح التطبيق لعرض التزاماتك") ?: "افتح التطبيق لعرض التزاماتك"
        )
    }
}

class IltizamatiWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        appWidgetIds.forEach { widgetId ->
            updateWidget(context, appWidgetManager, widgetId)
        }
    }

    companion object {
        fun refreshAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, IltizamatiWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            ids.forEach { id ->
                updateWidget(context, manager, id)
            }
        }

        private fun updateWidget(
            context: Context,
            manager: AppWidgetManager,
            widgetId: Int
        ) {
            val (cycleLabel, remainingText, nextDueText) = WidgetSnapshotStore.read(context)
            val views = RemoteViews(context.packageName, R.layout.widget_iltizamati).apply {
                setTextViewText(R.id.widget_cycle_label, cycleLabel)
                setTextViewText(R.id.widget_remaining_amount, remainingText)
                setTextViewText(R.id.widget_next_due, nextDueText)

                val launchIntent = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
                val pendingIntent = PendingIntent.getActivity(
                    context,
                    0,
                    launchIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                setOnClickPendingIntent(R.id.widget_root, pendingIntent)
            }
            manager.updateAppWidget(widgetId, views)
        }
    }
}
