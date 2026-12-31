package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Upcoming
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.model.DarkModePref
import com.example.data.model.MonthCalcMode
import com.example.ui.components.BackupManagementSheet
import com.example.ui.components.CurrencyBudgetSheet
import com.example.ui.components.FinancialMonthSheet
import com.example.ui.components.NotificationSettingsSheet
import com.example.ui.components.UpcomingAlertsSheet
import com.example.notifications.ReminderScheduler
import com.example.ui.viewmodel.AppUiState
import com.example.util.DateUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    state: AppUiState,
    hasNotificationPermission: Boolean,
    onRequestPermission: () -> Unit,
    onToggleNotifications: (Boolean) -> Unit,
    onToggleLeadDay: (Int) -> Unit,
    onSelectReminderTime: (Int, Int) -> Unit,
    onSendTestNotification: () -> Unit,
    onSelectCurrency: (String) -> Unit,
    onSaveMonthlyIncome: (Double) -> Unit,
    onSelectDarkMode: (String) -> Unit,
    onSelectMonthStartDay: (Int) -> Unit,
    onToggleAppLock: (Boolean) -> Unit = {},
    onToggleBackupReminder: (Boolean) -> Unit = {},
    onExportSaveToDevice: () -> Unit,
    onExportShare: () -> Unit,
    onImportBackup: () -> Unit,
    modifier: Modifier = Modifier
) {
    val settings = state.settings
    var showTimePicker by remember { mutableStateOf(false) }
    var showFinancialMonthSheet by remember { mutableStateOf(false) }
    var showNotificationSettingsSheet by remember { mutableStateOf(false) }
    var showUpcomingAlertsSheet by remember { mutableStateOf(false) }
    var showCurrencyBudgetSheet by remember { mutableStateOf(false) }
    var showBackupSheet by remember { mutableStateOf(false) }
    val upcomingMonthItems = remember(state.upcomingAlerts) {
        ReminderScheduler.summarizeUpcomingMonth(state.upcomingAlerts)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "التنبيهات والإعدادات",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "اضبط مواعيد التذكير قبل الاستحقاق وإعدادات التطبيق",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Notification Permission Card
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = if (hasNotificationPermission) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                } else {
                    MaterialTheme.colorScheme.secondaryContainer
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsActive,
                        contentDescription = null,
                        tint = if (hasNotificationPermission) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        },
                        modifier = Modifier.size(28.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (hasNotificationPermission) "إذن الإشعارات مفعّل" else "إذن الإشعارات مطلوب",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (hasNotificationPermission) {
                                "سيصلك تنبيه تلقائي قبل مواعيد الدفع حتى عند إغلاق التطبيق"
                            } else {
                                "امنح الإذن حتى نتمكن من إرسال تذكيرات الفواتير والأقساط"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (!hasNotificationPermission) {
                        Button(
                            onClick = onRequestPermission,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.height(42.dp)
                        ) {
                            Text("سماح")
                        }
                    }
                }
            }
        }

        // Financial Month Start Day Interactive Key
        item {
            val currentCyclePreview = remember(settings.monthStartDay) {
                DateUtils.cycleRange(
                    DateUtils.currentCycleKey(settings.monthStartDay),
                    settings.monthStartDay,
                    MonthCalcMode.CALENDAR
                ).labelArabic(settings.monthStartDay)
            }
            SettingsKeyCard(
                icon = Icons.Rounded.CalendarMonth,
                title = "بداية الشهر المالي",
                subtitle = "الدورة الحالية: $currentCyclePreview",
                badgeText = "يوم ${settings.monthStartDay}",
                onClick = { showFinancialMonthSheet = true },
                testTag = "settings_financial_month_key"
            )
        }

        // Automatic Notifications Interactive Key
        item {
            val timeText = DateUtils.formatTimeArabic(settings.reminderHour, settings.reminderMinute)
            val statusSubtitle = if (settings.notificationsEnabled) {
                val leadCount = settings.reminderLeadDays.size
                "مفعّلة • $leadCount ${if (leadCount == 1) "توقيت" else "توقيتات"} • $timeText"
            } else {
                "التنبيهات التلقائية متوقفة"
            }
            SettingsKeyCard(
                icon = Icons.Rounded.NotificationsActive,
                title = "التنبيهات التلقائية",
                subtitle = statusSubtitle,
                trailingContent = {
                    Switch(
                        checked = settings.notificationsEnabled,
                        onCheckedChange = onToggleNotifications
                    )
                },
                onClick = { showNotificationSettingsSheet = true },
                testTag = "settings_notifications_key"
            )
        }

        // Upcoming Scheduled Alerts Interactive Key
        item {
            val count = upcomingMonthItems.size
            val alertsSubtitle = if (count == 0) {
                "لا توجد استحقاقات مجدولة خلال الشهر القادم"
            } else {
                val nextItem = upcomingMonthItems.first()
                "التالي: ${nextItem.title} • يستحق ${DateUtils.formatArabicDateShort(nextItem.dueDateMillis)}"
            }
            SettingsKeyCard(
                icon = Icons.Rounded.Upcoming,
                title = "التنبيهات القادمة المجدولة",
                subtitle = alertsSubtitle,
                badgeText = if (count > 0) "$count" else null,
                onClick = { showUpcomingAlertsSheet = true },
                testTag = "settings_upcoming_alerts_key"
            )
        }

        // Currency & Budget Interactive Key
        item {
            val incomeSummary = if (settings.monthlyIncome > 0.0) {
                "الدخل: ${DateUtils.formatCurrency(settings.monthlyIncome, settings.currencySymbol)}"
            } else {
                "الدخل غير محدد"
            }
            SettingsKeyCard(
                icon = Icons.Rounded.AccountBalanceWallet,
                title = "العملة والميزانية",
                subtitle = "العملة: ${settings.currencySymbol} • $incomeSummary",
                badgeText = settings.currencySymbol,
                onClick = { showCurrencyBudgetSheet = true },
                testTag = "settings_currency_budget_key"
            )
        }

        // Compact Appearance Card
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Palette,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "المظهر",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DarkModePref.entries.forEach { pref ->
                            FilterChip(
                                selected = settings.darkModePref == pref.name,
                                onClick = { onSelectDarkMode(pref.name) },
                                label = { Text(pref.titleAr) }
                            )
                        }
                    }
                }
            }
        }

        // App Lock (Biometric / Device Lock) Interactive Key
        item {
            SettingsKeyCard(
                icon = Icons.Rounded.Lock,
                title = "قفل التطبيق بالبصمة",
                subtitle = if (settings.appLockEnabled) {
                    "مفعّل • يطلب التحقق عند فتح التطبيق"
                } else {
                    "احمِ بياناتك المالية ببصمة الإصبع أو قفل الجهاز"
                },
                trailingContent = {
                    Switch(
                        checked = settings.appLockEnabled,
                        onCheckedChange = onToggleAppLock
                    )
                },
                onClick = { onToggleAppLock(!settings.appLockEnabled) },
                testTag = "settings_app_lock_key"
            )
        }

        // Backup & Restore Interactive Key
        item {
            val thirtyDaysMs = 30L * 24L * 60L * 60L * 1000L
            val backupOverdue = settings.backupReminderEnabled && (
                settings.lastBackupTimestampMillis == 0L ||
                    (System.currentTimeMillis() - settings.lastBackupTimestampMillis) > thirtyDaysMs
                )
            val backupSubtitle = when {
                settings.lastBackupTimestampMillis > 0L ->
                    "آخر نسخة: ${DateUtils.formatArabicDate(settings.lastBackupTimestampMillis)}"
                else -> "تصدير / استعادة ملف إكسل (CSV)"
            }
            SettingsKeyCard(
                icon = Icons.Rounded.Backup,
                title = "النسخ الاحتياطي ونقل البيانات",
                subtitle = backupSubtitle,
                badgeText = if (backupOverdue) "تذكير" else null,
                onClick = { showBackupSheet = true },
                testTag = "settings_backup_key"
            )
        }

        // App Version Footer
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("app_version_footer")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = "معلومات الإصدار",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "التزاماتي — الإصدار ${BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "رقم البناء: ${BuildConfig.VERSION_CODE} • جميع بياناتك محفوظة محلياً على جهازك",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    if (showTimePicker) {
        val pickerState = rememberTimePickerState(
            initialHour = settings.reminderHour,
            initialMinute = settings.reminderMinute,
            is24Hour = false
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        onSelectReminderTime(pickerState.hour, pickerState.minute)
                        showTimePicker = false
                    }
                ) {
                    Text("حفظ الوقت")
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) {
                    Text("إلغاء")
                }
            },
            title = { Text("اختيار وقت التنبيه اليومي") },
            text = { TimePicker(state = pickerState) }
        )
    }

    if (showFinancialMonthSheet) {
        FinancialMonthSheet(
            currentStartDay = settings.monthStartDay,
            onSelectStartDay = onSelectMonthStartDay,
            onDismiss = { showFinancialMonthSheet = false }
        )
    }

    if (showNotificationSettingsSheet) {
        NotificationSettingsSheet(
            notificationsEnabled = settings.notificationsEnabled,
            reminderLeadDays = settings.reminderLeadDays,
            reminderHour = settings.reminderHour,
            reminderMinute = settings.reminderMinute,
            hasNotificationPermission = hasNotificationPermission,
            onToggleNotifications = onToggleNotifications,
            onToggleLeadDay = onToggleLeadDay,
            onOpenTimePicker = { showTimePicker = true },
            onSendTestNotification = onSendTestNotification,
            onRequestPermission = onRequestPermission,
            onDismiss = { showNotificationSettingsSheet = false }
        )
    }

    if (showUpcomingAlertsSheet) {
        UpcomingAlertsSheet(
            items = upcomingMonthItems,
            currencySymbol = settings.currencySymbol,
            onDismiss = { showUpcomingAlertsSheet = false }
        )
    }

    if (showCurrencyBudgetSheet) {
        CurrencyBudgetSheet(
            currentCurrency = settings.currencySymbol,
            currentMonthlyIncome = settings.monthlyIncome,
            onSave = { currency, monthlyIncome ->
                if (currency != settings.currencySymbol) {
                    onSelectCurrency(currency)
                }
                if (monthlyIncome != settings.monthlyIncome) {
                    onSaveMonthlyIncome(monthlyIncome)
                }
                showCurrencyBudgetSheet = false
            },
            onDismiss = { showCurrencyBudgetSheet = false }
        )
    }

    if (showBackupSheet) {
        BackupManagementSheet(
            lastBackupTimestampMillis = settings.lastBackupTimestampMillis,
            backupReminderEnabled = settings.backupReminderEnabled,
            onToggleReminder = onToggleBackupReminder,
            onExportSaveToDevice = {
                showBackupSheet = false
                onExportSaveToDevice()
            },
            onExportShare = {
                showBackupSheet = false
                onExportShare()
            },
            onImportBackup = {
                showBackupSheet = false
                onImportBackup()
            },
            onDismiss = { showBackupSheet = false }
        )
    }
}

@Composable
private fun SettingsKeyCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String,
    badgeText: String? = null,
    trailingContent: (@Composable () -> Unit)? = null
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (trailingContent != null) {
                trailingContent()
            } else if (badgeText != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        maxLines = 1
                    )
                }
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = "فتح $title",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}
