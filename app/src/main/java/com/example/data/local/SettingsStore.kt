package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "iltizamati_settings")

data class AppSettings(
    val notificationsEnabled: Boolean = true,
    val reminderLeadDays: Set<Int> = setOf(3, 1, 0),
    val reminderHour: Int = 9,
    val reminderMinute: Int = 0,
    val currencySymbol: String = "ج.م",
    val monthlyIncome: Double = 0.0,
    val darkModePref: String = "SYSTEM",
    val monthStartDay: Int = 1,
    val appLockEnabled: Boolean = false,
    val backupReminderEnabled: Boolean = true,
    val lastBackupTimestampMillis: Long = 0L
)

class SettingsStore(private val context: Context) {

    private object Keys {
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val REMINDER_LEAD_DAYS = stringSetPreferencesKey("reminder_lead_days")
        val REMINDER_HOUR = intPreferencesKey("reminder_hour")
        val REMINDER_MINUTE = intPreferencesKey("reminder_minute")
        val CURRENCY_SYMBOL = stringPreferencesKey("currency_symbol")
        val MONTHLY_INCOME = doublePreferencesKey("monthly_income")
        val DARK_MODE_PREF = stringPreferencesKey("dark_mode_pref")
        val MONTH_START_DAY = intPreferencesKey("month_start_day")
        val APP_LOCK_ENABLED = booleanPreferencesKey("app_lock_enabled")
        val BACKUP_REMINDER_ENABLED = booleanPreferencesKey("backup_reminder_enabled")
        val LAST_BACKUP_TIMESTAMP = longPreferencesKey("last_backup_timestamp_millis")
    }

    val settingsFlow: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        val rawLeads = prefs[Keys.REMINDER_LEAD_DAYS]
        val parsedLeads = rawLeads
            ?.mapNotNull { it.toIntOrNull() }
            ?.toSet()
            ?.ifEmpty { setOf(0) }
            ?: setOf(3, 1, 0)

        AppSettings(
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
            reminderLeadDays = parsedLeads,
            reminderHour = prefs[Keys.REMINDER_HOUR] ?: 9,
            reminderMinute = prefs[Keys.REMINDER_MINUTE] ?: 0,
            currencySymbol = prefs[Keys.CURRENCY_SYMBOL] ?: "ج.م",
            monthlyIncome = prefs[Keys.MONTHLY_INCOME] ?: 0.0,
            darkModePref = prefs[Keys.DARK_MODE_PREF] ?: "SYSTEM",
            monthStartDay = (prefs[Keys.MONTH_START_DAY] ?: 1).coerceIn(1, 31),
            appLockEnabled = prefs[Keys.APP_LOCK_ENABLED] ?: false,
            backupReminderEnabled = prefs[Keys.BACKUP_REMINDER_ENABLED] ?: true,
            lastBackupTimestampMillis = prefs[Keys.LAST_BACKUP_TIMESTAMP] ?: 0L
        )
    }

    suspend fun getSettingsOnce(): AppSettings = settingsFlow.first()

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.NOTIFICATIONS_ENABLED] = enabled }
    }

    suspend fun toggleLeadDay(day: Int) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.REMINDER_LEAD_DAYS]
                ?.mapNotNull { it.toIntOrNull() }
                ?.toMutableSet()
                ?: mutableSetOf(3, 1, 0)
            if (current.contains(day)) {
                if (current.size > 1) current.remove(day)
            } else {
                current.add(day)
            }
            prefs[Keys.REMINDER_LEAD_DAYS] = current.map { it.toString() }.toSet()
        }
    }

    suspend fun setReminderTime(hour: Int, minute: Int) {
        context.dataStore.edit {
            it[Keys.REMINDER_HOUR] = hour.coerceIn(0, 23)
            it[Keys.REMINDER_MINUTE] = minute.coerceIn(0, 59)
        }
    }

    suspend fun setCurrencySymbol(symbol: String) {
        context.dataStore.edit { it[Keys.CURRENCY_SYMBOL] = symbol }
    }

    suspend fun setMonthlyIncome(income: Double) {
        context.dataStore.edit { it[Keys.MONTHLY_INCOME] = income.coerceAtLeast(0.0) }
    }

    suspend fun setDarkModePref(pref: String) {
        context.dataStore.edit { it[Keys.DARK_MODE_PREF] = pref }
    }

    suspend fun setMonthStartDay(day: Int) {
        context.dataStore.edit { it[Keys.MONTH_START_DAY] = day.coerceIn(1, 31) }
    }

    suspend fun setAppLockEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.APP_LOCK_ENABLED] = enabled }
    }

    suspend fun setBackupReminderEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.BACKUP_REMINDER_ENABLED] = enabled }
    }

    suspend fun setLastBackupTimestampMillis(timestampMillis: Long) {
        context.dataStore.edit { it[Keys.LAST_BACKUP_TIMESTAMP] = timestampMillis }
    }

    suspend fun applySettings(settings: AppSettings) {
        context.dataStore.edit { prefs ->
            prefs[Keys.NOTIFICATIONS_ENABLED] = settings.notificationsEnabled
            prefs[Keys.REMINDER_LEAD_DAYS] = settings.reminderLeadDays
                .ifEmpty { setOf(0) }
                .map { it.toString() }
                .toSet()
            prefs[Keys.REMINDER_HOUR] = settings.reminderHour.coerceIn(0, 23)
            prefs[Keys.REMINDER_MINUTE] = settings.reminderMinute.coerceIn(0, 59)
            prefs[Keys.CURRENCY_SYMBOL] = settings.currencySymbol.ifBlank { "ج.م" }
            prefs[Keys.MONTHLY_INCOME] = settings.monthlyIncome.coerceAtLeast(0.0)
            prefs[Keys.DARK_MODE_PREF] = settings.darkModePref.ifBlank { "SYSTEM" }
            prefs[Keys.MONTH_START_DAY] = settings.monthStartDay.coerceIn(1, 31)
            prefs[Keys.APP_LOCK_ENABLED] = settings.appLockEnabled
            prefs[Keys.BACKUP_REMINDER_ENABLED] = settings.backupReminderEnabled
            if (settings.lastBackupTimestampMillis > 0L) {
                prefs[Keys.LAST_BACKUP_TIMESTAMP] = settings.lastBackupTimestampMillis
            }
        }
    }
}
