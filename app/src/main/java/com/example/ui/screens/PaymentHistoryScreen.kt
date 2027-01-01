package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.ManageSearch
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.PaymentRecordEntity
import com.example.data.model.GroupIconOption
import com.example.data.model.ObligationCategory
import com.example.data.model.PaymentMethod
import com.example.ui.components.CategoryIconBadge
import com.example.ui.components.CustomDateRangeDialog
import com.example.ui.components.FilteredPaymentsSheet
import com.example.ui.components.HistoryFilterSheet
import com.example.ui.components.InfoStatTile
import com.example.ui.components.ItemLookupSheet
import com.example.ui.components.PunctualityPill
import com.example.ui.components.SectionHeader
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.StatusPaid
import com.example.ui.viewmodel.AppUiState
import com.example.ui.viewmodel.HistoryGroupCardUi
import com.example.ui.viewmodel.HistoryPeriodFilter
import com.example.ui.viewmodel.HistoryTypeFilter
import com.example.util.DateUtils

@Composable
fun PaymentHistoryScreen(
    state: AppUiState,
    onSearchChange: (String) -> Unit,
    onCategoryFilterChange: (ObligationCategory?) -> Unit,
    onPeriodFilterChange: (HistoryPeriodFilter) -> Unit,
    onCustomRangeSelected: (startMillis: Long, endMillis: Long) -> Unit,
    onTypeFilterChange: (HistoryTypeFilter) -> Unit,
    onOpenGroup: (String) -> Unit,
    onEditPayment: (PaymentRecordEntity) -> Unit,
    onMergeTitles: (sourceTitles: List<String>, targetTitle: String) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val currency = state.settings.currencySymbol
    var showRangePicker by remember { mutableStateOf(false) }
    var showItemLookupSheet by remember { mutableStateOf(false) }
    var showFilterSheet by remember { mutableStateOf(false) }
    var showTotalBreakdownSheet by remember { mutableStateOf(false) }
    // Keep TextField state synchronous on the UI thread to prevent IME/cursor reversal from async flowOn(Dispatchers.Default)
    var localSearchQuery by remember { mutableStateOf(state.historySearchQuery) }

    val activePeriodLabel = remember(state.historyPeriodFilter, state.historyCustomRange) {
        if (state.historyPeriodFilter == HistoryPeriodFilter.CUSTOM && state.historyCustomRange != null) {
            state.historyCustomRange.labelArabic()
        } else {
            state.historyPeriodFilter.titleAr
        }
    }
    val activeFilterCount = remember(
        state.historyTypeFilter,
        state.historyPeriodFilter,
        state.historyCategoryFilter
    ) {
        var c = 0
        if (state.historyTypeFilter != HistoryTypeFilter.ALL) c++
        if (state.historyPeriodFilter != HistoryPeriodFilter.THIS_MONTH) c++
        if (state.historyCategoryFilter != null) c++
        c
    }
    val filterSummarySubtitle = remember(
        state.historyTypeFilter,
        activePeriodLabel,
        state.historyCategoryFilter
    ) {
        val parts = mutableListOf<String>()
        if (state.historyTypeFilter != HistoryTypeFilter.ALL) {
            parts.add(state.historyTypeFilter.titleAr)
        } else {
            parts.add("الكل")
        }
        parts.add(activePeriodLabel)
        state.historyCategoryFilter?.let { parts.add(it.shortTitleAr) }
        parts.joinToString(" • ")
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "سجل المدفوعات",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "جميع المبالغ المدفوعة مرتبطة بتواريخ استحقاقها للمراجعة",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Summary KPI strip
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                InfoStatTile(
                    title = "إجمالي المدفوع",
                    value = DateUtils.formatCurrency(state.historyTotalPaid, currency),
                    accent = EmeraldPrimary,
                    subtitle = "${state.filteredPayments.size} عملية • $activePeriodLabel",
                    onClick = if (state.filteredPayments.isNotEmpty()) {
                        { showTotalBreakdownSheet = true }
                    } else null,
                    modifier = Modifier
                        .weight(1.3f)
                        .testTag("history_total_paid_key")
                )
                InfoStatTile(
                    title = "الالتزام بالموعد",
                    value = if (state.historyScheduledCount == 0) "—" else "${state.historyOnTimeRate}%",
                    accent = StatusPaid,
                    subtitle = "للمستحقات بموعد فقط",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Search input with quick clear button
        item(key = "history_search_field") {
            OutlinedTextField(
                value = localSearchQuery,
                onValueChange = { updated ->
                    localSearchQuery = updated
                    onSearchChange(updated)
                },
                placeholder = { Text("ابحث باسم البند أو ملاحظة...") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "بحث"
                    )
                },
                trailingIcon = if (localSearchQuery.isNotEmpty()) {
                    {
                        IconButton(
                            onClick = {
                                localSearchQuery = ""
                                onSearchChange("")
                            },
                            modifier = Modifier.testTag("history_clear_search_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "مسح البحث"
                            )
                        }
                    }
                } else null,
                supportingText = if (localSearchQuery.isNotBlank()) {
                    { Text("${state.filteredPayments.size} نتيجة مطابقة") }
                } else null,
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Compact 2-column action keys: Item Lookup/Merge & Filter Sheet
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    onClick = { showItemLookupSheet = true },
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    tonalElevation = 1.dp,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("history_item_lookup_key")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.8f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ManageSearch,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(1.dp)
                        ) {
                            Text(
                                text = "سجل بند / دمج",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "كل دفعات البند",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Surface(
                    onClick = { showFilterSheet = true },
                    shape = RoundedCornerShape(18.dp),
                    color = if (activeFilterCount > 0) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
                    border = BorderStroke(
                        1.dp,
                        if (activeFilterCount > 0) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                        else MaterialTheme.colorScheme.outlineVariant
                    ),
                    tonalElevation = 1.dp,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("history_filter_key")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.8f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FilterList,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(1.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "تصفية العرض",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (activeFilterCount > 0) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.primary
                                    ) {
                                        Text(
                                            text = "$activeFilterCount",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = filterSummarySubtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Section header for main payment keys
        item {
            SectionHeader(
                title = "مفاتيح المدفوعات",
                subtitle = "اضغط على أي مفتاح لعرض البنود المدفوعة بداخله"
            )
        }

        // 2-column grid of category key cards mirroring HomeScreen
        val gridRows = state.historyGroupCards.chunked(2)
        items(gridRows) { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                rowItems.forEach { card ->
                    HistoryGroupKeyTile(
                        card = card,
                        totalFilteredPaid = state.historyTotalPaid,
                        currency = currency,
                        onClick = { onOpenGroup(card.key) },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (rowItems.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }

        if (state.filteredPayments.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                            modifier = Modifier.size(44.dp)
                        )
                        Text(
                            text = "لا توجد مدفوعات مطابقة للفترة الحالية",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = if (localSearchQuery.isNotBlank() && state.historyPeriodFilter != HistoryPeriodFilter.ALL) {
                                "لا توجد نتائج لـ \"$localSearchQuery\" خلال $activePeriodLabel."
                            } else {
                                "عند تسجيل دفع أي بند، سيظهر داخل مفتاحه بتفاصيل المبلغ وتاريخ الاستحقاق والدفع الفعلي."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        if (localSearchQuery.isNotBlank() && state.historyPeriodFilter != HistoryPeriodFilter.ALL) {
                            OutlinedButton(
                                onClick = { onPeriodFilterChange(HistoryPeriodFilter.ALL) },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.testTag("history_search_all_periods_button")
                            ) {
                                Text("بحث في كل الفترات")
                            }
                        }
                    }
                }
            }
        } else if (state.historySearchQuery.isNotBlank()) {
            item {
                Spacer(Modifier.height(2.dp))
                SectionHeader(
                    title = "نتائج البحث (${state.filteredPayments.size})",
                    subtitle = "بنود مدفوعة مطابقة لكلمة البحث"
                )
            }
            items(state.filteredPayments, key = { "search_${it.id}" }) { record ->
                PaymentRecordCard(
                    record = record,
                    currency = currency,
                    monthStartDay = state.settings.monthStartDay,
                    onClick = { onEditPayment(record) }
                )
            }
        }
    }

    if (showRangePicker) {
        CustomDateRangeDialog(
            initialRange = state.historyCustomRange,
            onDismiss = { showRangePicker = false },
            onConfirm = { startMillis, endMillis ->
                onCustomRangeSelected(startMillis, endMillis)
                showRangePicker = false
            }
        )
    }

    if (showItemLookupSheet) {
        ItemLookupSheet(
            allPayments = state.allPayments,
            monthStartDay = state.settings.monthStartDay,
            currencySymbol = currency,
            onEditPayment = { record ->
                showItemLookupSheet = false
                onEditPayment(record)
            },
            onMergeTitles = onMergeTitles,
            onDismiss = { showItemLookupSheet = false }
        )
    }

    if (showFilterSheet) {
        HistoryFilterSheet(
            typeFilter = state.historyTypeFilter,
            periodFilter = state.historyPeriodFilter,
            customRange = state.historyCustomRange,
            categoryFilter = state.historyCategoryFilter,
            showCategoryFilter = true,
            onTypeFilterChange = onTypeFilterChange,
            onPeriodFilterChange = onPeriodFilterChange,
            onOpenCustomRange = { showRangePicker = true },
            onCategoryFilterChange = onCategoryFilterChange,
            onResetAll = {
                onTypeFilterChange(HistoryTypeFilter.ALL)
                onPeriodFilterChange(HistoryPeriodFilter.THIS_MONTH)
                onCategoryFilterChange(null)
            },
            onDismiss = { showFilterSheet = false }
        )
    }

    if (showTotalBreakdownSheet) {
        val trimmedQuery = localSearchQuery.trim()
        FilteredPaymentsSheet(
            title = if (trimmedQuery.isNotEmpty()) "تفاصيل: $trimmedQuery" else "تفاصيل إجمالي المدفوع",
            subtitle = if (trimmedQuery.isNotEmpty()) {
                "نتائج البحث المطابقة • $filterSummarySubtitle"
            } else {
                filterSummarySubtitle
            },
            payments = state.filteredPayments,
            currencySymbol = currency,
            onEditPayment = { record ->
                showTotalBreakdownSheet = false
                onEditPayment(record)
            },
            onDismiss = { showTotalBreakdownSheet = false }
        )
    }
}

@Composable
private fun HistoryGroupKeyTile(
    card: HistoryGroupCardUi,
    totalFilteredPaid: Double,
    currency: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = Color(card.colorValue)
    val shareFraction = if (totalFilteredPaid <= 0.0 || card.totalPaid <= 0.0) 0f else {
        (card.totalPaid / totalFilteredPaid).toFloat().coerceIn(0f, 1f)
    }

    Surface(
        onClick = onClick,
        modifier = modifier
            .height(148.dp)
            .testTag("history_key_card_${card.key}"),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = GroupIconOption.fromKey(card.iconKey),
                        contentDescription = card.name,
                        tint = accent,
                        modifier = Modifier.size(24.dp)
                    )
                }

                if (card.payments.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = accent.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = "${card.payments.size}",
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = card.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val countText = when (card.payments.size) {
                    0 -> "لا توجد مدفوعات"
                    1 -> "عملية دفع واحدة"
                    2 -> "عمليتا دفع"
                    in 3..10 -> "${card.payments.size} عمليات دفع"
                    else -> "${card.payments.size} عملية دفع"
                }
                Text(
                    text = countText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (card.totalPaid > 0.0) {
                            DateUtils.formatCurrency(card.totalPaid, currency)
                        } else {
                            "—"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (card.totalPaid > 0.0) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                    if (card.totalPaid > 0.0 && totalFilteredPaid > 0.0) {
                        Text(
                            text = "${(shareFraction * 100).toInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                LinearProgressIndicator(
                    progress = { shareFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(50)),
                    color = accent,
                    trackColor = accent.copy(alpha = 0.14f)
                )
            }
        }
    }
}

@Composable
internal fun PaymentRecordCard(
    record: PaymentRecordEntity,
    currency: String,
    monthStartDay: Int = 1,
    onClick: () -> Unit
) {
    val category = ObligationCategory.fromKey(record.category)
    val method = PaymentMethod.fromKey(record.paymentMethod)
    val (punctLabel, punctDiff) = DateUtils.punctualityLabel(record.dueDateMillis, record.paidDateMillis)
    val paidCycle = DateUtils.cycleKeyForDate(record.paidDateMillis, monthStartDay)
    val dueCycle = DateUtils.cycleKeyForDate(record.dueDateMillis, monthStartDay)
    val crossCycleNote = if (!record.isFlexible && paidCycle != dueCycle) {
        if (paidCycle < dueCycle) {
            "دُفع مبكراً لاستحقاق ${dueCycle.labelArabic()}"
        } else {
            "تسوية لاستحقاق ${dueCycle.labelArabic()}"
        }
    } else null

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable { onClick() }
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CategoryIconBadge(category = category, size = 44.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = record.obligationTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (!record.receiptPath.isNullOrBlank()) {
                            Icon(
                                imageVector = Icons.Rounded.AttachFile,
                                contentDescription = "يوجد إيصال مرفق",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Text(
                        text = "${category.shortTitleAr} • ${method.titleAr}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = DateUtils.formatCurrency(record.amountPaid, currency),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (record.isFlexible) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = "مصروف متكرر",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                            )
                        }
                    } else {
                        PunctualityPill(diffDays = punctDiff, label = punctLabel)
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            if (record.isFlexible) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "تاريخ المصروف",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = DateUtils.formatArabicDate(record.paidDateMillis),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "تاريخ الاستحقاق",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = DateUtils.formatArabicDate(record.dueDateMillis),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "تاريخ الدفع الفعلي",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = DateUtils.formatArabicDate(record.paidDateMillis),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                if (crossCycleNote != null) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
                    ) {
                        Text(
                            text = crossCycleNote,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            if (record.notes.isNotBlank()) {
                Spacer(Modifier.height(1.dp))
                Text(
                    text = record.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
