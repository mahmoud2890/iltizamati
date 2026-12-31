package com.example.util

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.BuildConfig
import com.example.data.local.AppSettings
import com.example.data.local.ObligationEntity
import com.example.data.local.ObligationGroupEntity
import com.example.data.local.PaymentEntryType
import com.example.data.local.PaymentRecordEntity
import com.example.data.model.MonthCalcMode
import java.io.File
import java.util.Calendar
import java.util.Locale

data class BackupPayload(
    val groups: List<ObligationGroupEntity>,
    val obligations: List<ObligationEntity>,
    val payments: List<PaymentRecordEntity>,
    val settings: AppSettings?,
    val exportedAtIso: String? = null,
    val appVersion: String? = null
) {
    val totalPaidAmount: Double get() = payments.sumOf { it.amountPaid }
    val isEmpty: Boolean get() = groups.isEmpty() && obligations.isEmpty() && payments.isEmpty()
}

object BackupManager {

    private const val UTF8_BOM = "\uFEFF"
    private const val ROW_GROUP = "GROUP"
    private const val ROW_OBLIGATION = "OBLIGATION"
    private const val ROW_PAYMENT = "PAYMENT"
    private const val ROW_SETTING = "SETTING"

    fun defaultFileName(): String {
        val cal = Calendar.getInstance()
        val y = cal.get(Calendar.YEAR)
        val m = cal.get(Calendar.MONTH) + 1
        val d = cal.get(Calendar.DAY_OF_MONTH)
        val datePart = String.format(Locale.US, "%04d-%02d-%02d", y, m, d)
        return "iltizamati_backup_$datePart.csv"
    }

    /**
     * Serializes all app data into a single Excel-compatible UTF-8 BOM CSV sheet
     * with readable Arabic headers and lossless structured rows for re-import.
     */
    fun exportToCsv(
        groups: List<ObligationGroupEntity>,
        obligations: List<ObligationEntity>,
        payments: List<PaymentRecordEntity>,
        settings: AppSettings
    ): String {
        val sb = StringBuilder()
        sb.append(UTF8_BOM)
        val todayIso = millisToIsoDate(System.currentTimeMillis())
        sb.appendLine(
            csvRow(
                "META",
                "نسخة احتياطية لتطبيق التزاماتي",
                BuildConfig.VERSION_NAME,
                todayIso
            )
        )
        sb.appendLine()

        // 1. Groups section
        sb.appendLine(
            csvRow(
                "نوع السجل",
                "المعرف",
                "اسم المفتاح",
                "الأيقونة",
                "اللون",
                "التصنيف الافتراضي",
                "الترتيب",
                "افتراضي",
                "الميزانية الشهرية"
            )
        )
        groups.forEach { g ->
            sb.appendLine(
                csvRow(
                    ROW_GROUP,
                    g.id.toString(),
                    g.name,
                    g.iconKey,
                    g.colorValue.toString(),
                    g.defaultType,
                    g.sortOrder.toString(),
                    g.isSystem.toString(),
                    g.monthlyBudget.toString()
                )
            )
        }
        sb.appendLine()

        // 2. Obligations section
        sb.appendLine(
            csvRow(
                "نوع السجل",
                "المعرف",
                "معرف المفتاح",
                "اسم البند",
                "المبلغ",
                "التصنيف",
                "يوم الاستحقاق",
                "سنة البداية",
                "شهر البداية",
                "عدد الشهور",
                "ترتيب القبض",
                "مبلغ القبض",
                "تذكير مفعّل",
                "أيام التنبيه",
                "نظام التكرار",
                "نشط",
                "تاريخ الإنشاء",
                "ملاحظات"
            )
        )
        obligations.forEach { o ->
            sb.appendLine(
                csvRow(
                    ROW_OBLIGATION,
                    o.id.toString(),
                    o.groupId.toString(),
                    o.title,
                    o.amount.toString(),
                    o.category,
                    o.dueDayOfMonth.toString(),
                    o.startYear.toString(),
                    o.startMonth.toString(),
                    o.totalMonths?.toString() ?: "",
                    o.payoutMonthIndex?.toString() ?: "",
                    o.payoutAmount?.toString() ?: "",
                    o.reminderEnabled.toString(),
                    o.customLeadDays?.toString() ?: "",
                    o.recurrenceMode,
                    o.isActive.toString(),
                    o.createdAtMillis.toString(),
                    o.notes
                )
            )
        }
        sb.appendLine()

        // 3. Payments & Flexible Expenses section
        sb.appendLine(
            csvRow(
                "نوع السجل",
                "المعرف",
                "معرف البند",
                "معرف المفتاح",
                "نوع العملية",
                "اسم البند",
                "التصنيف",
                "المبلغ المدفوع",
                "المبلغ المتوقع",
                "سنة الدورة",
                "شهر الدورة",
                "تاريخ الاستحقاق",
                "تاريخ الدفع الفعلي",
                "طريقة الدفع",
                "تاريخ الإنشاء",
                "ملاحظات"
            )
        )
        payments.forEach { p ->
            sb.appendLine(
                csvRow(
                    ROW_PAYMENT,
                    p.id.toString(),
                    p.obligationId?.toString() ?: "",
                    p.groupId?.toString() ?: "",
                    p.entryType,
                    p.obligationTitle,
                    p.category,
                    p.amountPaid.toString(),
                    p.expectedAmount.toString(),
                    p.periodYear.toString(),
                    p.periodMonth.toString(),
                    millisToIsoDate(p.dueDateMillis),
                    millisToIsoDate(p.paidDateMillis),
                    p.paymentMethod,
                    p.createdAtMillis.toString(),
                    p.notes
                )
            )
        }
        sb.appendLine()

        // 4. Settings section
        sb.appendLine(csvRow("نوع السجل", "الإعداد", "القيمة"))
        sb.appendLine(csvRow(ROW_SETTING, "notificationsEnabled", settings.notificationsEnabled.toString()))
        sb.appendLine(
            csvRow(
                ROW_SETTING,
                "reminderLeadDays",
                settings.reminderLeadDays.sorted().joinToString(";")
            )
        )
        sb.appendLine(csvRow(ROW_SETTING, "reminderHour", settings.reminderHour.toString()))
        sb.appendLine(csvRow(ROW_SETTING, "reminderMinute", settings.reminderMinute.toString()))
        sb.appendLine(csvRow(ROW_SETTING, "currencySymbol", settings.currencySymbol))
        sb.appendLine(csvRow(ROW_SETTING, "monthlyIncome", settings.monthlyIncome.toString()))
        sb.appendLine(csvRow(ROW_SETTING, "darkModePref", settings.darkModePref))
        sb.appendLine(csvRow(ROW_SETTING, "monthStartDay", settings.monthStartDay.toString()))

        return sb.toString()
    }

    /**
     * Parses a CSV backup generated by [exportToCsv].
     */
    fun parseCsv(rawText: String): Result<BackupPayload> {
        return runCatching {
            val cleaned = rawText.removePrefix(UTF8_BOM)
            val rows = parseCsvRows(cleaned)
            val groups = mutableListOf<ObligationGroupEntity>()
            val obligations = mutableListOf<ObligationEntity>()
            val payments = mutableListOf<PaymentRecordEntity>()
            val settingsMap = mutableMapOf<String, String>()
            var appVersion: String? = null
            var exportedAt: String? = null

            for (row in rows) {
                val tag = row.firstOrNull()?.trim().orEmpty()
                when (tag) {
                    "META" -> {
                        appVersion = row.getOrNull(2)?.takeIf { it.isNotBlank() }
                        exportedAt = row.getOrNull(3)?.takeIf { it.isNotBlank() }
                    }

                    ROW_GROUP -> {
                        if (row.size < 6) continue
                        val name = row[2].trim()
                        if (name.isEmpty()) continue
                        groups.add(
                            ObligationGroupEntity(
                                id = row[1].toLongOrNull() ?: 0L,
                                name = name,
                                iconKey = row.getOrNull(3)?.ifBlank { "wallet" } ?: "wallet",
                                colorValue = row.getOrNull(4)?.toLongOrNull() ?: 0xFF1E6F8C,
                                defaultType = row.getOrNull(5)?.ifBlank { "EXPENSE" } ?: "EXPENSE",
                                sortOrder = row.getOrNull(6)?.toIntOrNull() ?: groups.size,
                                isSystem = row.getOrNull(7)?.toBooleanStrictOrNull() ?: false,
                                monthlyBudget = row.getOrNull(8)?.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                            )
                        )
                    }

                    ROW_OBLIGATION -> {
                        if (row.size < 9) continue
                        val title = row[3].trim()
                        val amount = row[4].toDoubleOrNull() ?: continue
                        if (title.isEmpty()) continue
                        obligations.add(
                            ObligationEntity(
                                id = row[1].toLongOrNull() ?: 0L,
                                groupId = row[2].toLongOrNull() ?: 0L,
                                title = title,
                                amount = amount,
                                category = row[5].ifBlank { "EXPENSE" },
                                dueDayOfMonth = (row[6].toIntOrNull() ?: 1).coerceIn(1, 31),
                                startYear = row[7].toIntOrNull() ?: DateUtils.currentYearMonth().year,
                                startMonth = (row[8].toIntOrNull() ?: 1).coerceIn(1, 12),
                                totalMonths = row.getOrNull(9)?.toIntOrNull(),
                                payoutMonthIndex = row.getOrNull(10)?.toIntOrNull(),
                                payoutAmount = row.getOrNull(11)?.toDoubleOrNull(),
                                reminderEnabled = row.getOrNull(12)?.toBooleanStrictOrNull() ?: true,
                                customLeadDays = row.getOrNull(13)?.toIntOrNull(),
                                recurrenceMode = row.getOrNull(14)
                                    ?.takeIf { it == MonthCalcMode.CALENDAR.name || it == MonthCalcMode.FIXED_30.name }
                                    ?: MonthCalcMode.CALENDAR.name,
                                isActive = row.getOrNull(15)?.toBooleanStrictOrNull() ?: true,
                                createdAtMillis = row.getOrNull(16)?.toLongOrNull() ?: System.currentTimeMillis(),
                                notes = row.getOrNull(17).orEmpty()
                            )
                        )
                    }

                    ROW_PAYMENT -> {
                        if (row.size < 14) continue
                        val title = row[5].trim()
                        val amountPaid = row[7].toDoubleOrNull() ?: continue
                        if (title.isEmpty()) continue
                        val paidDateMillis = isoOrEpochToNoonMillis(row[12]) ?: System.currentTimeMillis()
                        val dueDateMillis = isoOrEpochToNoonMillis(row[11]) ?: paidDateMillis
                        val paidCal = Calendar.getInstance().apply { timeInMillis = paidDateMillis }
                        payments.add(
                            PaymentRecordEntity(
                                id = row[1].toLongOrNull() ?: 0L,
                                obligationId = row[2].toLongOrNull(),
                                groupId = row[3].toLongOrNull(),
                                entryType = row[4].ifBlank { PaymentEntryType.SCHEDULED },
                                obligationTitle = title,
                                category = row[6].ifBlank { "EXPENSE" },
                                amountPaid = amountPaid,
                                expectedAmount = row[8].toDoubleOrNull() ?: amountPaid,
                                periodYear = row[9].toIntOrNull() ?: paidCal.get(Calendar.YEAR),
                                periodMonth = (row[10].toIntOrNull() ?: (paidCal.get(Calendar.MONTH) + 1)).coerceIn(1, 12),
                                dueDateMillis = dueDateMillis,
                                paidDateMillis = paidDateMillis,
                                paymentMethod = row[13].ifBlank { "CASH" },
                                createdAtMillis = row.getOrNull(14)?.toLongOrNull() ?: System.currentTimeMillis(),
                                notes = row.getOrNull(15).orEmpty()
                            )
                        )
                    }

                    ROW_SETTING -> {
                        val k = row.getOrNull(1)?.trim().orEmpty()
                        val v = row.getOrNull(2).orEmpty()
                        if (k.isNotEmpty()) settingsMap[k] = v
                    }
                }
            }

            val parsedSettings = if (settingsMap.isEmpty()) null else {
                val leadDays = settingsMap["reminderLeadDays"]
                    ?.split(";")
                    ?.mapNotNull { it.trim().toIntOrNull() }
                    ?.toSet()
                    ?.ifEmpty { setOf(3, 1, 0) }
                    ?: setOf(3, 1, 0)
                AppSettings(
                    notificationsEnabled = settingsMap["notificationsEnabled"]?.toBooleanStrictOrNull() ?: true,
                    reminderLeadDays = leadDays,
                    reminderHour = (settingsMap["reminderHour"]?.toIntOrNull() ?: 9).coerceIn(0, 23),
                    reminderMinute = (settingsMap["reminderMinute"]?.toIntOrNull() ?: 0).coerceIn(0, 59),
                    currencySymbol = settingsMap["currencySymbol"]?.ifBlank { "ج.م" } ?: "ج.م",
                    monthlyIncome = (settingsMap["monthlyIncome"]?.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0),
                    darkModePref = settingsMap["darkModePref"]?.ifBlank { "SYSTEM" } ?: "SYSTEM",
                    monthStartDay = (settingsMap["monthStartDay"]?.toIntOrNull() ?: 1).coerceIn(1, 31)
                )
            }

            val payload = BackupPayload(
                groups = groups,
                obligations = obligations,
                payments = payments,
                settings = parsedSettings,
                exportedAtIso = exportedAt,
                appVersion = appVersion
            )
            require(!payload.isEmpty) { "الملف لا يحتوي على بيانات صالحة للاستيراد" }
            payload
        }
    }

    /**
     * Writes CSV content to cacheDir/backups/ and returns a shareable FileProvider Uri.
     */
    fun writeTempBackupForSharing(context: Context, csvContent: String, fileName: String = defaultFileName()): Uri {
        val dir = File(context.cacheDir, "backups").apply { mkdirs() }
        val file = File(dir, fileName)
        file.writeText(csvContent, Charsets.UTF_8)
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    private fun csvRow(vararg fields: String): String {
        return fields.joinToString(",") { escapeCsvField(it) }
    }

    private fun escapeCsvField(value: String): String {
        val needsQuotes = value.contains(',') || value.contains('"') || value.contains('\n') || value.contains('\r')
        return if (needsQuotes) {
            "\"${value.replace("\"", "\"\"")}\""
        } else {
            value
        }
    }

    internal fun parseCsvRows(input: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val currentRow = mutableListOf<String>()
        val currentField = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < input.length) {
            val ch = input[i]
            when {
                inQuotes -> {
                    if (ch == '"') {
                        if (i + 1 < input.length && input[i + 1] == '"') {
                            currentField.append('"')
                            i++
                        } else {
                            inQuotes = false
                        }
                    } else {
                        currentField.append(ch)
                    }
                }

                ch == '"' -> inQuotes = true
                ch == ',' -> {
                    currentRow.add(currentField.toString())
                    currentField.clear()
                }

                ch == '\r' -> {
                    // Handle CRLF or bare CR
                    if (i + 1 < input.length && input[i + 1] == '\n') i++
                    currentRow.add(currentField.toString())
                    currentField.clear()
                    if (currentRow.any { it.isNotBlank() }) rows.add(currentRow.toList())
                    currentRow.clear()
                }

                ch == '\n' -> {
                    currentRow.add(currentField.toString())
                    currentField.clear()
                    if (currentRow.any { it.isNotBlank() }) rows.add(currentRow.toList())
                    currentRow.clear()
                }

                else -> currentField.append(ch)
            }
            i++
        }
        if (currentField.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(currentField.toString())
            if (currentRow.any { it.isNotBlank() }) rows.add(currentRow.toList())
        }
        return rows
    }

    private fun millisToIsoDate(millis: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        return String.format(
            Locale.US,
            "%04d-%02d-%02d",
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    private fun isoOrEpochToNoonMillis(value: String): Long? {
        val trimmed = value.trim()
        if (trimmed.isEmpty()) return null
        val isoParts = trimmed.split("-")
        if (isoParts.size == 3) {
            val y = isoParts[0].toIntOrNull()
            val m = isoParts[1].toIntOrNull()
            val d = isoParts[2].toIntOrNull()
            if (y != null && m != null && d != null && m in 1..12 && d in 1..31) {
                return DateUtils.dateToNoonMillis(y, m, d)
            }
        }
        return trimmed.toLongOrNull()?.let { DateUtils.normalizeToNoon(it) }
    }
}
