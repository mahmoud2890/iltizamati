package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.ObligationEntity
import com.example.data.local.ObligationGroupEntity
import com.example.data.model.GroupIconOption
import com.example.data.model.MonthCalcMode
import com.example.data.model.ObligationCategory
import com.example.util.DateUtils
import com.example.util.YearMonthKey
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ObligationEditorSheet(
    groups: List<ObligationGroupEntity>,
    initialGroupId: Long?,
    editingObligation: ObligationEntity?,
    selectedMonth: YearMonthKey,
    currency: String,
    isCurrentCycle: Boolean = true,
    cycleStartMillis: Long = DateUtils.dateToNoonMillis(selectedMonth.year, selectedMonth.month, 1),
    onDismiss: () -> Unit,
    onSave: (ObligationEntity) -> Unit,
    onDelete: ((Long) -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val defaultGroup = remember(groups, initialGroupId, editingObligation) {
        groups.firstOrNull { it.id == (editingObligation?.groupId ?: initialGroupId) }
            ?: groups.firstOrNull()
    }

    var groupId by remember(editingObligation, defaultGroup) {
        mutableLongStateOf(editingObligation?.groupId ?: defaultGroup?.id ?: 1L)
    }
    var category by remember(editingObligation, defaultGroup) {
        mutableStateOf(
            ObligationCategory.fromKey(
                editingObligation?.category ?: defaultGroup?.defaultType
            )
        )
    }
    var title by remember(editingObligation) { mutableStateOf(editingObligation?.title ?: "") }
    var amountText by remember(editingObligation) {
        mutableStateOf(
            editingObligation?.let {
                if (it.amount == it.amount.toLong().toDouble()) it.amount.toLong().toString()
                else it.amount.toString()
            } ?: ""
        )
    }
    var selectedDueDateMillis by remember(editingObligation, selectedMonth, isCurrentCycle, cycleStartMillis) {
        mutableLongStateOf(
            editingObligation?.let {
                DateUtils.dateToNoonMillis(it.startYear, it.startMonth, it.dueDayOfMonth)
            } ?: if (isCurrentCycle) {
                DateUtils.todayNoonMillis()
            } else {
                cycleStartMillis
            }
        )
    }
    var showDatePicker by remember { mutableStateOf(false) }
    var recurrenceMode by remember(editingObligation) {
        mutableStateOf(editingObligation?.calcMode ?: MonthCalcMode.CALENDAR)
    }
    var totalMonthsText by remember(editingObligation) {
        mutableStateOf(editingObligation?.totalMonths?.toString() ?: "")
    }
    var payoutMonthText by remember(editingObligation) {
        mutableStateOf(editingObligation?.payoutMonthIndex?.toString() ?: "")
    }
    var payoutAmountText by remember(editingObligation) {
        mutableStateOf(
            editingObligation?.payoutAmount?.let {
                if (it == it.toLong().toDouble()) it.toLong().toString() else it.toString()
            } ?: ""
        )
    }
    var reminderEnabled by remember(editingObligation) {
        mutableStateOf(editingObligation?.reminderEnabled ?: true)
    }
    var customLeadDays by remember(editingObligation) {
        mutableStateOf(editingObligation?.customLeadDays)
    }
    var notes by remember(editingObligation) { mutableStateOf(editingObligation?.notes ?: "") }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (editingObligation == null) "إضافة بند جديد" else "تعديل البند",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (editingObligation != null && onDelete != null) {
                    IconButton(
                        onClick = { showDeleteConfirm = true },
                        modifier = Modifier.testTag("delete_obligation_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "حذف البند",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            // Key / Group Picker
            if (groups.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "المفتاح (التصنيف)",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(groups, key = { it.id }) { g ->
                            val selected = g.id == groupId
                            val gColor = Color(g.colorValue)
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) gColor else gColor.copy(alpha = 0.12f),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        groupId = g.id
                                        if (editingObligation == null) {
                                            category = ObligationCategory.fromKey(g.defaultType)
                                        }
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = GroupIconOption.fromKey(g.iconKey),
                                        contentDescription = g.name,
                                        tint = if (selected) Color.White else gColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = g.name,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) Color.White else gColor
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Item Type Picker
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "طبيعة البند",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ObligationCategory.entries.forEach { cat ->
                        val selected = category == cat
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceVariant
                                )
                                .clickable { category = cat }
                                .padding(vertical = 11.dp, horizontal = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = cat.shortTitleAr,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = {
                    title = it
                    errorMsg = null
                },
                label = { Text("اسم البند (مثال: كهرباء، قسط سيارة، جمعية العمل)") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("obligation_title_input")
            )

            OutlinedTextField(
                value = amountText,
                onValueChange = {
                    amountText = it.replace(',', '.')
                    errorMsg = null
                },
                label = { Text("المبلغ الشهري ($currency)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("obligation_amount_input")
            )

            // Due date picker matching QuickExpenseSheet calendar style + per-bill recurrence choice
            val pickedDay = remember(selectedDueDateMillis) {
                Calendar.getInstance().apply { timeInMillis = selectedDueDateMillis }.get(Calendar.DAY_OF_MONTH)
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("obligation_due_date_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarMonth,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.size(8.dp))
                    Text("تاريخ الاستحقاق: ${DateUtils.formatArabicDate(selectedDueDateMillis)}")
                }

                Text(
                    text = "نظام تكرار هذا البند",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MonthCalcMode.entries.forEach { mode ->
                        val selected = recurrenceMode == mode
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceVariant
                                )
                                .clickable { recurrenceMode = mode }
                                .testTag("obligation_recurrence_${mode.name.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = mode.titleAr,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }
                Text(
                    text = when (recurrenceMode) {
                        MonthCalcMode.CALENDAR -> "يتكرر يوم $pickedDay من كل شهر ميلادي"
                        MonthCalcMode.FIXED_30 -> "يتكرر كل 30 يوماً فعلياً بدءاً من هذا التاريخ (مناسب لفواتير الموبايل والباقات)"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }

            // Extra fields for installments & savings circles
            if (category == ObligationCategory.INSTALLMENT || category == ObligationCategory.SAVINGS_CIRCLE) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = totalMonthsText,
                        onValueChange = { totalMonthsText = it.filter(Char::isDigit) },
                        label = {
                            Text(
                                if (category == ObligationCategory.SAVINGS_CIRCLE) "عدد شهور الجمعية"
                                else "عدد الأقساط"
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.weight(1f)
                    )
                    if (category == ObligationCategory.SAVINGS_CIRCLE) {
                        OutlinedTextField(
                            value = payoutMonthText,
                            onValueChange = { payoutMonthText = it.filter(Char::isDigit) },
                            label = { Text("ترتيب القبض") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                if (category == ObligationCategory.SAVINGS_CIRCLE) {
                    OutlinedTextField(
                        value = payoutAmountText,
                        onValueChange = { payoutAmountText = it.replace(',', '.') },
                        label = { Text("إجمالي مبلغ القبض ($currency) - اختياري") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Reminder section
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsActive,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "تذكير قبل موعد الاستحقاق",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Switch(
                            checked = reminderEnabled,
                            onCheckedChange = { reminderEnabled = it }
                        )
                    }
                    if (reminderEnabled) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                FilterChip(
                                    selected = customLeadDays == null,
                                    onClick = { customLeadDays = null },
                                    label = { Text("الافتراضي") }
                                )
                            }
                            items(listOf(0, 1, 2, 3, 5, 7, 14)) { days ->
                                FilterChip(
                                    selected = customLeadDays == days,
                                    onClick = { customLeadDays = days },
                                    label = { Text(DateUtils.leadDaysLabel(days)) }
                                )
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("ملاحظات (اختياري)") },
                maxLines = 2,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )

            if (errorMsg != null) {
                Text(
                    text = errorMsg!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Button(
                onClick = {
                    val trimmedTitle = title.trim()
                    val amountVal = amountText.toDoubleOrNull()
                    when {
                        trimmedTitle.isEmpty() -> errorMsg = "يرجى كتابة اسم البند"
                        amountVal == null || amountVal <= 0.0 -> errorMsg = "يرجى إدخال مبلغ صحيح أكبر من صفر"
                        else -> {
                            val cal = Calendar.getInstance().apply { timeInMillis = selectedDueDateMillis }
                            val pickedYear = cal.get(Calendar.YEAR)
                            val pickedMonth = cal.get(Calendar.MONTH) + 1
                            val pickedDayVal = cal.get(Calendar.DAY_OF_MONTH)
                            val totalM = totalMonthsText.toIntOrNull()?.takeIf { it > 0 }
                            val payoutIdx = payoutMonthText.toIntOrNull()?.takeIf { it > 0 }
                            val payoutAmt = payoutAmountText.toDoubleOrNull()?.takeIf { it > 0.0 }
                            val saved = ObligationEntity(
                                id = editingObligation?.id ?: 0L,
                                groupId = groupId,
                                title = trimmedTitle,
                                amount = amountVal,
                                category = category.name,
                                dueDayOfMonth = pickedDayVal,
                                startYear = pickedYear,
                                startMonth = pickedMonth,
                                totalMonths = if (
                                    category == ObligationCategory.INSTALLMENT ||
                                    category == ObligationCategory.SAVINGS_CIRCLE
                                ) totalM else null,
                                payoutMonthIndex = if (category == ObligationCategory.SAVINGS_CIRCLE) payoutIdx else null,
                                payoutAmount = if (category == ObligationCategory.SAVINGS_CIRCLE) payoutAmt else null,
                                reminderEnabled = reminderEnabled,
                                customLeadDays = customLeadDays,
                                recurrenceMode = recurrenceMode.name,
                                notes = notes.trim(),
                                isActive = true,
                                createdAtMillis = editingObligation?.createdAtMillis ?: System.currentTimeMillis()
                            )
                            onSave(saved)
                        }
                    }
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("save_obligation_button")
            ) {
                Text(
                    text = if (editingObligation == null) "حفظ البند" else "حفظ التعديلات",
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = selectedDueDateMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let {
                            selectedDueDateMillis = DateUtils.normalizeToNoon(it)
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("اختيار")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("إلغاء")
                }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

    if (showDeleteConfirm && editingObligation != null && onDelete != null) {
        SimpleDeleteConfirmDialog(
            title = "حذف البند \"${editingObligation.title}\"؟",
            message = "سيتم حذف هذا البند وإيقاف تنبيهاته، مع بقاء أي مدفوعات سابقة مسجلة له محفوظة في سجل المدفوعات.",
            confirmLabel = "تأكيد الحذف",
            onDismiss = { showDeleteConfirm = false },
            onConfirm = {
                showDeleteConfirm = false
                onDelete(editingObligation.id)
            }
        )
    }
}
