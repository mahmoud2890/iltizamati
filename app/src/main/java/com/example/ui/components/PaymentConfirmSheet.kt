package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.local.PaymentRecordEntity
import com.example.data.model.PaymentMethod
import com.example.util.DateUtils
import com.example.util.ReceiptImageHelper
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaymentConfirmSheet(
    title: String,
    obligationId: Long?,
    categoryKey: String,
    expectedAmount: Double,
    periodYear: Int,
    periodMonth: Int,
    dueDateMillis: Long,
    existingPayment: PaymentRecordEntity?,
    currency: String,
    onDismiss: () -> Unit,
    onSave: (PaymentRecordEntity) -> Unit,
    onDelete: ((Long) -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var amountText by remember(existingPayment, expectedAmount) {
        val initial = existingPayment?.amountPaid ?: expectedAmount
        mutableStateOf(
            if (initial == initial.toLong().toDouble()) initial.toLong().toString()
            else initial.toString()
        )
    }
    var editableDueDateMillis by remember(existingPayment, dueDateMillis) {
        mutableLongStateOf(existingPayment?.dueDateMillis ?: dueDateMillis)
    }
    var paidDateMillis by remember(existingPayment) {
        mutableLongStateOf(existingPayment?.paidDateMillis ?: DateUtils.todayNoonMillis())
    }
    var method by remember(existingPayment) {
        mutableStateOf(PaymentMethod.fromKey(existingPayment?.paymentMethod))
    }
    val context = LocalContext.current
    var notes by remember(existingPayment) {
        mutableStateOf(existingPayment?.notes ?: "")
    }
    var receiptPath by remember(existingPayment) {
        mutableStateOf(existingPayment?.receiptPath)
    }
    var showReceiptPreview by remember { mutableStateOf(false) }
    val receiptBitmap = remember(receiptPath) {
        ReceiptImageHelper.loadScaledBitmap(receiptPath, maxDimensionPx = 900)
    }
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val savedPath = ReceiptImageHelper.copyUriToInternalStorage(context, uri)
            if (savedPath != null) {
                receiptPath = savedPath
            }
        }
    }
    var showDueDatePicker by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val (punctLabel, punctDiff) = remember(editableDueDateMillis, paidDateMillis) {
        DateUtils.punctualityLabel(editableDueDateMillis, paidDateMillis)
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
                        text = if (existingPayment == null) "تسجيل عملية دفع" else "تعديل سجل الدفع",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (existingPayment != null && onDelete != null) {
                    IconButton(onClick = { showDeleteConfirm = true }) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "حذف سجل الدفع",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            // Due Date vs Paid Date comparison card with editable due date button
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
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "تاريخ الاستحقاق",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = DateUtils.formatArabicDate(editableDueDateMillis),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        PunctualityPill(diffDays = punctDiff, label = punctLabel)
                    }
                    OutlinedButton(
                        onClick = { showDueDatePicker = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("edit_payment_due_date_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "تعديل تاريخ الاستحقاق",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.size(8.dp))
                        Text("تعديل تاريخ الاستحقاق (شهر قديم أو حالي)")
                    }
                }
            }

            OutlinedTextField(
                value = amountText,
                onValueChange = {
                    amountText = it.replace(',', '.')
                    errorMsg = null
                },
                label = { Text("المبلغ المدفوع فعلياً ($currency)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("payment_amount_input")
            )

            OutlinedButton(
                onClick = { showDatePicker = true },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CalendarMonth,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.size(8.dp))
                Text("تاريخ الدفع الفعلي: ${DateUtils.formatArabicDate(paidDateMillis)}")
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "طريقة الدفع",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(PaymentMethod.entries) { item ->
                        FilterChip(
                            selected = method == item,
                            onClick = { method = item },
                            label = { Text(item.titleAr) }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("ملاحظات (مثال: رقم الإيصال أو المرجع)") },
                maxLines = 2,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )

            // Zero-permission receipt photo attachment
            if (receiptBitmap != null) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Image(
                            bitmap = receiptBitmap.asImageBitmap(),
                            contentDescription = "صورة الإيصال المرفقة",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(60.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { showReceiptPreview = true }
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "تم إرفاق صورة الإيصال",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "اضغط على الصورة للتكبير",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = {
                                if (receiptPath != existingPayment?.receiptPath) {
                                    ReceiptImageHelper.deleteReceiptFile(receiptPath)
                                }
                                receiptPath = null
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "إزالة صورة الإيصال",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            } else {
                OutlinedButton(
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("attach_receipt_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AttachFile,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("إرفاق صورة الإيصال أو الفاتورة (اختياري)")
                }
            }

            if (errorMsg != null) {
                Text(
                    text = errorMsg!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Button(
                onClick = {
                    val paidVal = amountText.toDoubleOrNull()
                    if (paidVal == null || paidVal <= 0.0) {
                        errorMsg = "يرجى إدخال مبلغ صحيح"
                    } else {
                        val dueCal = Calendar.getInstance().apply { timeInMillis = editableDueDateMillis }
                        val record = PaymentRecordEntity(
                            id = existingPayment?.id ?: 0L,
                            obligationId = existingPayment?.obligationId ?: obligationId,
                            groupId = existingPayment?.groupId,
                            entryType = existingPayment?.entryType ?: com.example.data.local.PaymentEntryType.SCHEDULED,
                            obligationTitle = title,
                            category = categoryKey,
                            amountPaid = paidVal,
                            expectedAmount = expectedAmount,
                            periodYear = dueCal.get(Calendar.YEAR),
                            periodMonth = dueCal.get(Calendar.MONTH) + 1,
                            dueDateMillis = editableDueDateMillis,
                            paidDateMillis = paidDateMillis,
                            paymentMethod = method.name,
                            notes = notes.trim(),
                            receiptPath = receiptPath,
                            createdAtMillis = existingPayment?.createdAtMillis ?: System.currentTimeMillis()
                        )
                        onSave(record)
                    }
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("confirm_payment_button")
            ) {
                Text(
                    text = if (existingPayment == null) "تأكيد وتسجيل الدفع" else "حفظ التعديلات",
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }

    if (showDueDatePicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = editableDueDateMillis)
        DatePickerDialog(
            onDismissRequest = { showDueDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let {
                            editableDueDateMillis = DateUtils.normalizeToNoon(it)
                        }
                        showDueDatePicker = false
                    }
                ) {
                    Text("اختيار")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDueDatePicker = false }) {
                    Text("إلغاء")
                }
            }
        ) {
            DatePicker(state = pickerState)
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

    if (showDeleteConfirm && existingPayment != null && onDelete != null) {
        SimpleDeleteConfirmDialog(
            title = "حذف سجل الدفع؟",
            message = "هل أنت متأكد من حذف دفعة \"$title\" بقيمة ${DateUtils.formatCurrency(existingPayment.amountPaid, currency)}؟",
            confirmLabel = "تأكيد الحذف",
            onDismiss = { showDeleteConfirm = false },
            onConfirm = {
                showDeleteConfirm = false
                onDelete(existingPayment.id)
            }
        )
    }

    if (showReceiptPreview && receiptBitmap != null) {
        Dialog(onDismissRequest = { showReceiptPreview = false }) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Image(
                        bitmap = receiptBitmap.asImageBitmap(),
                        contentDescription = "معاينة الإيصال",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 520.dp)
                            .padding(8.dp)
                    )
                    IconButton(
                        onClick = { showReceiptPreview = false },
                        modifier = Modifier.align(Alignment.TopEnd)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "إغلاق المعاينة",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}
