package com.example.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.ui.viewmodel.CustomDateRange
import com.example.util.DateUtils
import java.util.Calendar
import java.util.TimeZone

private fun utcMidnightToLocalNoon(utcMillis: Long): Long {
    val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        timeInMillis = utcMillis
    }
    return DateUtils.dateToNoonMillis(
        year = utcCal.get(Calendar.YEAR),
        month1To12 = utcCal.get(Calendar.MONTH) + 1,
        day = utcCal.get(Calendar.DAY_OF_MONTH)
    )
}

private fun localNoonToUtcMidnight(localMillis: Long): Long {
    val localCal = Calendar.getInstance().apply {
        timeInMillis = localMillis
    }
    return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        clear()
        set(
            localCal.get(Calendar.YEAR),
            localCal.get(Calendar.MONTH),
            localCal.get(Calendar.DAY_OF_MONTH),
            0, 0, 0
        )
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomDateRangeDialog(
    initialRange: CustomDateRange?,
    onDismiss: () -> Unit,
    onConfirm: (startMillis: Long, endMillis: Long) -> Unit
) {
    val state = rememberDateRangePickerState(
        initialSelectedStartDateMillis = initialRange?.startMillis?.let { localNoonToUtcMidnight(it) },
        initialSelectedEndDateMillis = initialRange?.endMillis?.let { localNoonToUtcMidnight(it) }
    )

    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                enabled = state.selectedStartDateMillis != null,
                onClick = {
                    val startRaw = state.selectedStartDateMillis ?: return@TextButton
                    val endRaw = state.selectedEndDateMillis ?: startRaw
                    val startLocal = utcMidnightToLocalNoon(startRaw)
                    val endLocal = utcMidnightToLocalNoon(endRaw)
                    onConfirm(minOf(startLocal, endLocal), maxOf(startLocal, endLocal))
                }
            ) {
                Text("تطبيق")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء")
            }
        }
    ) {
        DateRangePicker(
            state = state,
            title = {
                Text(
                    text = "اختر الفترة من يوم إلى يوم",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)
                )
            },
            headline = {
                val s = state.selectedStartDateMillis?.let { utcMidnightToLocalNoon(it) }
                val e = state.selectedEndDateMillis?.let { utcMidnightToLocalNoon(it) }
                val text = when {
                    s != null && e != null ->
                        "${DateUtils.formatArabicDateShort(s)} – ${DateUtils.formatArabicDateShort(e)}"
                    s != null ->
                        "من ${DateUtils.formatArabicDateShort(s)}"
                    else -> "حدد تاريخ البداية والنهاية"
                }
                Text(
                    text = text,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                )
            },
            showModeToggle = true,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 500.dp)
        )
    }
}
