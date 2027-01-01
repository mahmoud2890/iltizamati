package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MergeType
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.PaymentRecordEntity
import com.example.data.model.ObligationCategory
import com.example.data.model.PaymentMethod
import com.example.util.ArabicTextUtils
import com.example.util.DateUtils

private enum class ItemLookupPeriod(val titleAr: String, val monthsBack: Int?) {
    ALL("الكل", null),
    THIS_MONTH("هذا الشهر", 1),
    MONTHS_3("3 شهور", 3),
    MONTHS_6("6 شهور", 6),
    YEAR("سنة", 12)
}

private data class ItemTitleGroup(
    val normalizedKey: String,
    val displayTitle: String,
    val rawTitles: List<String>,
    val categoryKey: String,
    val payments: List<PaymentRecordEntity>,
    val totalPaid: Double,
    val latestMillis: Long
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ItemLookupSheet(
    allPayments: List<PaymentRecordEntity>,
    monthStartDay: Int,
    currencySymbol: String,
    onEditPayment: (PaymentRecordEntity) -> Unit,
    onMergeTitles: (sourceTitles: List<String>, targetTitle: String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var period by remember { mutableStateOf(ItemLookupPeriod.ALL) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedNormalizedKey by remember { mutableStateOf<String?>(null) }
    var isMergeMode by remember { mutableStateOf(false) }
    var selectedKeysForMerge by remember { mutableStateOf(setOf<String>()) }
    var showMergeDialog by remember { mutableStateOf(false) }

    val currentCycle = remember(monthStartDay) { DateUtils.currentCycleKey(monthStartDay) }

    val scopedPayments = remember(allPayments, period, currentCycle, monthStartDay) {
        val monthsBack = period.monthsBack
        if (monthsBack == null) {
            allPayments
        } else {
            val minCycle = currentCycle.plusMonths(-(monthsBack - 1))
            allPayments.filter { record ->
                val dateMillis = if (record.isFlexible) record.paidDateMillis else record.dueDateMillis
                DateUtils.cycleKeyForDate(dateMillis, monthStartDay) >= minCycle
            }
        }
    }

    val groupedItems = remember(scopedPayments) {
        scopedPayments
            .filter { it.obligationTitle.isNotBlank() }
            .groupBy { ArabicTextUtils.normalize(it.obligationTitle) }
            .mapNotNull { (normKey, list) ->
                if (normKey.isEmpty()) return@mapNotNull null
                val sorted = list.sortedByDescending { it.paidDateMillis }
                ItemTitleGroup(
                    normalizedKey = normKey,
                    displayTitle = ArabicTextUtils.canonicalDisplayTitle(list),
                    rawTitles = list.map { it.obligationTitle }.distinct(),
                    categoryKey = sorted.first().category,
                    payments = sorted,
                    totalPaid = list.sumOf { it.amountPaid },
                    latestMillis = sorted.first().paidDateMillis
                )
            }
            .sortedByDescending { it.totalPaid }
    }

    val visibleItems = remember(groupedItems, searchQuery) {
        if (searchQuery.isBlank()) groupedItems
        else groupedItems.filter { item ->
            ArabicTextUtils.matches(item.displayTitle, searchQuery) ||
                item.rawTitles.any { ArabicTextUtils.matches(it, searchQuery) }
        }
    }

    val activeDetail = remember(groupedItems, selectedNormalizedKey) {
        selectedNormalizedKey?.let { key -> groupedItems.firstOrNull { it.normalizedKey == key } }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (activeDetail != null) {
                // Header for selected item detail
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(onClick = { selectedNormalizedKey = null }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "العودة لقائمة البنود"
                        )
                    }
                    CategoryIconBadge(
                        category = ObligationCategory.fromKey(activeDetail.categoryKey),
                        size = 40.dp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = activeDetail.displayTitle,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${activeDetail.payments.size} عملية خلال الفترة المحددة",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Period chips inside detail too
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ItemLookupPeriod.entries) { p ->
                        FilterChip(
                            selected = period == p,
                            onClick = { period = p },
                            label = { Text(p.titleAr) }
                        )
                    }
                }

                val distinctMonths = remember(activeDetail.payments, monthStartDay) {
                    activeDetail.payments.map { rec ->
                        val ms = if (rec.isFlexible) rec.paidDateMillis else rec.dueDateMillis
                        DateUtils.cycleKeyForDate(ms, monthStartDay)
                    }.distinct().size.coerceAtLeast(1)
                }
                val avgMonthly = activeDetail.totalPaid / distinctMonths

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "إجمالي المدفوع",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = DateUtils.formatCurrency(activeDetail.totalPaid, currencySymbol),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Column(
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "المتوسط الشهري",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = DateUtils.formatCurrency(avgMonthly, currencySymbol),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(activeDetail.payments, key = { it.id }) { payment ->
                        Surface(
                            onClick = { onEditPayment(payment) },
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = DateUtils.formatArabicDate(payment.paidDateMillis),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    val methodLabel = PaymentMethod.fromKey(payment.paymentMethod).titleAr
                                    val meta = buildString {
                                        append(methodLabel)
                                        if (payment.notes.isNotBlank()) {
                                            append(" • ")
                                            append(payment.notes)
                                        }
                                    }
                                    Text(
                                        text = meta,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = DateUtils.formatCurrency(payment.amountPaid, currencySymbol),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            } else {
                // List header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isMergeMode) "توحيد ودمج المسميات" else "سجل وبحث البنود",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (isMergeMode) {
                                "اختر بندين أو أكثر لتوحيدهم تحت اسم واحد"
                            } else {
                                "اضغط على أي بند لعرض جميع مدفوعاته عبر الفترة المختارة"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (groupedItems.size >= 2) {
                        OutlinedButton(
                            onClick = {
                                isMergeMode = !isMergeMode
                                if (!isMergeMode) selectedKeysForMerge = emptySet()
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("toggle_merge_mode_button")
                        ) {
                            Icon(
                                imageVector = if (isMergeMode) Icons.Rounded.Close else Icons.Rounded.MergeType,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.size(4.dp))
                            Text(if (isMergeMode) "إلغاء" else "دمج")
                        }
                    }
                }

                // Period selector
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ItemLookupPeriod.entries) { p ->
                        FilterChip(
                            selected = period == p,
                            onClick = { period = p },
                            label = { Text(p.titleAr) }
                        )
                    }
                }

                // Arabic smart search
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("ابحث عن بند (مطابقة عربية ذكية)...") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "بحث"
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("item_lookup_search_input")
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                if (visibleItems.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "لا توجد بنود مطابقة حالياً",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "جرّب تغيير الفترة الزمنية أو كلمة البحث.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(visibleItems, key = { it.normalizedKey }) { item ->
                            val isSelected = item.normalizedKey in selectedKeysForMerge
                            Surface(
                                onClick = {
                                    if (isMergeMode) {
                                        selectedKeysForMerge = if (isSelected) {
                                            selectedKeysForMerge - item.normalizedKey
                                        } else {
                                            selectedKeysForMerge + item.normalizedKey
                                        }
                                    } else {
                                        selectedNormalizedKey = item.normalizedKey
                                    }
                                },
                                shape = RoundedCornerShape(16.dp),
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    if (isMergeMode) {
                                        Checkbox(
                                            checked = isSelected,
                                            onCheckedChange = { checked ->
                                                selectedKeysForMerge = if (checked) {
                                                    selectedKeysForMerge + item.normalizedKey
                                                } else {
                                                    selectedKeysForMerge - item.normalizedKey
                                                }
                                            }
                                        )
                                    } else {
                                        CategoryIconBadge(
                                            category = ObligationCategory.fromKey(item.categoryKey),
                                            size = 38.dp
                                        )
                                    }
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = item.displayTitle,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${item.payments.size} دفعة • آخرها ${DateUtils.formatArabicDateShort(item.latestMillis)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = DateUtils.formatCurrency(item.totalPaid, currencySymbol),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    if (!isMergeMode) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                            contentDescription = "عرض تفاصيل ${item.displayTitle}",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (isMergeMode) {
                    Button(
                        onClick = { showMergeDialog = true },
                        enabled = selectedKeysForMerge.size >= 2,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("confirm_merge_selection_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MergeType,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text("توحيد المسميات المختارة (${selectedKeysForMerge.size})")
                    }
                } else {
                    Button(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                    ) {
                        Text("إغلاق")
                    }
                }
            }
        }
    }

    if (showMergeDialog) {
        val selectedGroups = groupedItems.filter { it.normalizedKey in selectedKeysForMerge }
        val allRawTitles = selectedGroups.flatMap { it.rawTitles }.distinct()
        var targetName by remember(selectedGroups) {
            mutableStateOf(selectedGroups.firstOrNull()?.displayTitle ?: "")
        }

        AlertDialog(
            onDismissRequest = { showMergeDialog = false },
            title = { Text("توحيد اسم البند") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "سيتم توحيد كل المدفوعات المسجّلة تحت الأسماء المختارة (${selectedGroups.size}) لتظهر باسم واحد موحّد:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(selectedGroups, key = { it.normalizedKey }) { grp ->
                            FilterChip(
                                selected = targetName == grp.displayTitle,
                                onClick = { targetName = grp.displayTitle },
                                label = { Text(grp.displayTitle) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = targetName,
                        onValueChange = { targetName = it },
                        label = { Text("الاسم الموحّد النهائي") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val finalName = targetName.trim()
                        if (finalName.isNotEmpty()) {
                            onMergeTitles(allRawTitles, finalName)
                            showMergeDialog = false
                            isMergeMode = false
                            selectedKeysForMerge = emptySet()
                            onDismiss()
                        }
                    },
                    enabled = targetName.trim().isNotEmpty()
                ) {
                    Text("دمج الآن")
                }
            },
            dismissButton = {
                TextButton(onClick = { showMergeDialog = false }) {
                    Text("إلغاء")
                }
            }
        )
    }
}
