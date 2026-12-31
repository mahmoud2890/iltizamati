package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import com.example.data.local.ObligationGroupEntity
import com.example.data.local.PaymentEntryType
import com.example.data.local.PaymentRecordEntity
import com.example.data.model.GroupIconOption
import com.example.data.model.ObligationCategory
import com.example.data.model.PaymentMethod
import com.example.util.ArabicTextUtils
import com.example.util.DateUtils
import com.example.util.YearMonthKey
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickExpenseSheet(
    groups: List<ObligationGroupEntity>,
    initialGroupId: Long?,
    editingExpense: PaymentRecordEntity?,
    selectedMonth: YearMonthKey,
    currency: String,
    isCurrentCycle: Boolean = true,
    cycleStartMillis: Long = DateUtils.dateToNoonMillis(selectedMonth.year, selectedMonth.month, 1),
    recentPayments: List<PaymentRecordEntity> = emptyList(),
    onDismiss: () -> Unit,
    onSave: (PaymentRecordEntity) -> Unit,
    onDelete: ((Long) -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val defaultGroup = remember(groups, initialGroupId, editingExpense) {
        groups.firstOrNull { it.id == (editingExpense?.groupId ?: initialGroupId) }
            ?: groups.firstOrNull()
    }
    var groupId by remember(editingExpense, defaultGroup) {
        mutableLongStateOf(editingExpense?.groupId ?: defaultGroup?.id ?: 1L)
    }
    var title by remember(editingExpense) {
        mutableStateOf(editingExpense?.obligationTitle ?: "")
    }
    var amountText by remember(editingExpense) {
        mutableStateOf(
            editingExpense?.let {
                if (it.amountPaid == it.amountPaid.toLong().toDouble()) it.amountPaid.toLong().toString()
                else it.amountPaid.toString()
            } ?: ""
        )
    }
    var paidDateMillis by remember(editingExpense, selectedMonth, isCurrentCycle, cycleStartMillis) {
        mutableLongStateOf(
            editingExpense?.paidDateMillis ?: if (isCurrentCycle) {
                DateUtils.todayNoonMillis()
            } else {
                cycleStartMillis
            }
        )
    }
    var method by remember(editingExpense) {
        mutableStateOf(PaymentMethod.fromKey(editingExpense?.paymentMethod))
    }
    var notes by remember(editingExpense) { mutableStateOf(editingExpense?.notes ?: "") }
    var showDatePicker by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val quickPresets = remember {
        listOf(
            "أكل ومطاعم",
            "مشروبات وكافيه",
            "سوبرماركت",
            "خضار وفواكه",
            "مواصلات وبنزين",
            "صيانة منزلية"
        )
    }
    val suggestions = remember(recentPayments, groupId, title) {
        ArabicTextUtils.buildSuggestions(
            payments = recentPayments,
            preferredGroupId = groupId,
            query = title,
            fallbackPresets = quickPresets,
            maxCount = 10
        )
    }
    val hasHistorySuggestions = remember(recentPayments, groupId) {
        recentPayments.any { it.obligationTitle.isNotBlank() }
    }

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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (editingExpense == null) "تسجيل مصروف متكرر" else "تعديل المصروف",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "يُضاف لإجمالي مصاريف الشهر بدون موعد استحقاق أو تنبيه تأخير",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (editingExpense != null && onDelete != null) {
                    IconButton(onClick = { showDeleteConfirm = true }) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "حذف المصروف",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            if (groups.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "المفتاح (التصنيف)",
                        style = MaterialTheme.typography.titleSmall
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
                                    .clickable { groupId = g.id }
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

            // Smart suggestion chips from past entries + quick presets
            if (suggestions.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (hasHistorySuggestions && title.isNotBlank()) {
                            "اقتراحات مطابقة لتوحيد المسمى"
                        } else if (hasHistorySuggestions) {
                            "اختيارات سريعة من مدفوعاتك السابقة"
                        } else {
                            "اختيار سريع"
                        },
                        style = MaterialTheme.typography.titleSmall
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(suggestions, key = { it }) { preset ->
                            FilterChip(
                                selected = ArabicTextUtils.normalize(title) == ArabicTextUtils.normalize(preset),
                                onClick = {
                                    title = preset
                                    errorMsg = null
                                },
                                label = { Text(preset) }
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
                label = { Text("بيان المصروف (مثال: أكل، مشروبات، مشتريات)") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("quick_expense_title_input")
            )

            OutlinedTextField(
                value = amountText,
                onValueChange = {
                    amountText = it.replace(',', '.')
                    errorMsg = null
                },
                label = { Text("المبلغ ($currency)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("quick_expense_amount_input")
            )

            OutlinedButton(
                onClick = { showDatePicker = true },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CalendarMonth,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.size(8.dp))
                Text("التاريخ: ${DateUtils.formatArabicDate(paidDateMillis)}")
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(PaymentMethod.entries) { item ->
                    FilterChip(
                        selected = method == item,
                        onClick = { method = item },
                        label = { Text(item.titleAr) }
                    )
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
                        trimmedTitle.isEmpty() -> errorMsg = "يرجى كتابة بيان المصروف"
                        amountVal == null || amountVal <= 0.0 -> errorMsg = "يرجى إدخال مبلغ صحيح أكبر من صفر"
                        else -> {
                            val cal = Calendar.getInstance().apply { timeInMillis = paidDateMillis }
                            val record = PaymentRecordEntity(
                                id = editingExpense?.id ?: 0L,
                                obligationId = null,
                                groupId = groupId,
                                entryType = PaymentEntryType.FLEXIBLE,
                                obligationTitle = trimmedTitle,
                                category = ObligationCategory.EXPENSE.name,
                                amountPaid = amountVal,
                                expectedAmount = amountVal,
                                periodYear = cal.get(Calendar.YEAR),
                                periodMonth = cal.get(Calendar.MONTH) + 1,
                                dueDateMillis = paidDateMillis,
                                paidDateMillis = paidDateMillis,
                                paymentMethod = method.name,
                                notes = notes.trim(),
                                createdAtMillis = editingExpense?.createdAtMillis ?: System.currentTimeMillis()
                            )
                            onSave(record)
                        }
                    }
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("save_quick_expense_button")
            ) {
                Text(
                    text = if (editingExpense == null) "إضافة للمصاريف الشهرية" else "حفظ التعديلات",
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = paidDateMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let {
                            paidDateMillis = DateUtils.normalizeToNoon(it)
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

    if (showDeleteConfirm && editingExpense != null && onDelete != null) {
        SimpleDeleteConfirmDialog(
            title = "حذف المصروف؟",
            message = "هل أنت متأكد من حذف مصروف \"${editingExpense.obligationTitle}\" بقيمة ${DateUtils.formatCurrency(editingExpense.amountPaid, currency)}؟",
            confirmLabel = "تأكيد الحذف",
            onDismiss = { showDeleteConfirm = false },
            onConfirm = {
                showDeleteConfirm = false
                onDelete(editingExpense.id)
            }
        )
    }
}
