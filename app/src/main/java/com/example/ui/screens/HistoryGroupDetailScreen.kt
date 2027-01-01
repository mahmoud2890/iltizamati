package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.PaymentRecordEntity
import com.example.data.model.GroupIconOption
import com.example.ui.components.CustomDateRangeDialog
import com.example.ui.components.HistoryFilterSheet
import com.example.ui.components.SectionHeader
import com.example.ui.viewmodel.AppUiState
import com.example.ui.viewmodel.HistoryGroupCardUi
import com.example.ui.viewmodel.HistoryPeriodFilter
import com.example.ui.viewmodel.HistoryTypeFilter
import com.example.util.DateUtils

@Composable
fun HistoryGroupDetailScreen(
    state: AppUiState,
    card: HistoryGroupCardUi,
    onBack: () -> Unit,
    onSearchChange: (String) -> Unit,
    onPeriodFilterChange: (HistoryPeriodFilter) -> Unit,
    onCustomRangeSelected: (startMillis: Long, endMillis: Long) -> Unit,
    onTypeFilterChange: (HistoryTypeFilter) -> Unit,
    onEditPayment: (PaymentRecordEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val currency = state.settings.currencySymbol
    val accent = Color(card.colorValue)
    var showRangePicker by remember { mutableStateOf(false) }
    var showFilterSheet by remember { mutableStateOf(false) }
    // Keep TextField state synchronous on the UI thread to prevent IME/cursor reversal from async flowOn(Dispatchers.Default)
    var localSearchQuery by remember { mutableStateOf(state.historySearchQuery) }

    val activePeriodLabel = remember(state.historyPeriodFilter, state.historyCustomRange) {
        if (state.historyPeriodFilter == HistoryPeriodFilter.CUSTOM && state.historyCustomRange != null) {
            state.historyCustomRange.labelArabic()
        } else {
            state.historyPeriodFilter.titleAr
        }
    }
    val activeFilterCount = remember(state.historyTypeFilter, state.historyPeriodFilter) {
        var c = 0
        if (state.historyTypeFilter != HistoryTypeFilter.ALL) c++
        if (state.historyPeriodFilter != HistoryPeriodFilter.THIS_MONTH) c++
        c
    }
    val filterSummarySubtitle = remember(state.historyTypeFilter, activePeriodLabel) {
        val parts = mutableListOf<String>()
        if (state.historyTypeFilter != HistoryTypeFilter.ALL) {
            parts.add(state.historyTypeFilter.titleAr)
        } else {
            parts.add("الكل")
        }
        parts.add(activePeriodLabel)
        parts.joinToString(" • ")
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Top navigation row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("back_to_history_keys_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = "رجوع لمفاتيح المدفوعات",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = card.name,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "البنود المدفوعة داخل هذا المفتاح",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Colored key summary header card (mirrors GroupDetailScreen)
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(accent, accent.copy(alpha = 0.78f))
                        )
                    )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.White.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = GroupIconOption.fromKey(card.iconKey),
                                contentDescription = card.name,
                                tint = Color.White,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            val scopeLabel = if (state.historyPeriodFilter == HistoryPeriodFilter.CUSTOM && state.historyCustomRange != null) {
                                state.historyCustomRange.labelArabic()
                            } else {
                                state.historyPeriodFilter.titleAr
                            }
                            Text(
                                text = "إجمالي المدفوع ($scopeLabel)",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.85f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = DateUtils.formatCurrency(card.totalPaid, currency),
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        HistoryHeaderStatPill(
                            label = "العمليات",
                            value = "${card.payments.size}",
                            modifier = Modifier.weight(1f)
                        )
                        HistoryHeaderStatPill(
                            label = "بموعد",
                            value = "${card.scheduledCount}",
                            modifier = Modifier.weight(1f)
                        )
                        HistoryHeaderStatPill(
                            label = "الالتزام",
                            value = card.onTimeRatePercent?.let { "$it%" } ?: "—",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Search input with quick clear button
        item(key = "history_group_search_field") {
            OutlinedTextField(
                value = localSearchQuery,
                onValueChange = { updated ->
                    localSearchQuery = updated
                    onSearchChange(updated)
                },
                placeholder = { Text("ابحث داخل ${card.name}...") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "بحث"
                    )
                },
                trailingIcon = if (localSearchQuery.isNotEmpty()) {
                    {
                        IconButton(onClick = {
                            localSearchQuery = ""
                            onSearchChange("")
                        }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "مسح البحث"
                            )
                        }
                    }
                } else null,
                supportingText = if (localSearchQuery.isNotBlank()) {
                    { Text("${card.payments.size} نتيجة مطابقة") }
                } else null,
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Single interactive Filter key replacing stacked chip rows
        item {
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
                    .fillMaxWidth()
                    .testTag("history_group_filter_key")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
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
                        Text(
                            text = "تصفية العرض",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = filterSummarySubtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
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
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = "فتح التصفية",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        item {
            SectionHeader(
                title = "المدفوعات المسجلة",
                subtitle = "اضغط على أي بند لعرض التفاصيل أو التعديل"
            )
        }

        if (card.payments.isEmpty()) {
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
                            tint = accent.copy(alpha = 0.55f),
                            modifier = Modifier.size(44.dp)
                        )
                        Text(
                            text = "لا توجد مدفوعات تحت هذا المفتاح",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (localSearchQuery.isNotBlank() && state.historyPeriodFilter != HistoryPeriodFilter.ALL) {
                                "لا توجد نتائج لـ \"$localSearchQuery\" خلال $activePeriodLabel."
                            } else {
                                "غيّر الفترة الزمنية أو أضف مدفوعات جديدة داخل هذا المفتاح من صفحة التزاماتي."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        if (localSearchQuery.isNotBlank() && state.historyPeriodFilter != HistoryPeriodFilter.ALL) {
                            OutlinedButton(
                                onClick = { onPeriodFilterChange(HistoryPeriodFilter.ALL) },
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text("بحث في كل الفترات")
                            }
                        }
                    }
                }
            }
        } else {
            items(card.payments, key = { it.id }) { record ->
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

    if (showFilterSheet) {
        HistoryFilterSheet(
            typeFilter = state.historyTypeFilter,
            periodFilter = state.historyPeriodFilter,
            customRange = state.historyCustomRange,
            showCategoryFilter = false,
            onTypeFilterChange = onTypeFilterChange,
            onPeriodFilterChange = onPeriodFilterChange,
            onOpenCustomRange = { showRangePicker = true },
            onResetAll = {
                onTypeFilterChange(HistoryTypeFilter.ALL)
                onPeriodFilterChange(HistoryPeriodFilter.THIS_MONTH)
            },
            onDismiss = { showFilterSheet = false }
        )
    }
}

@Composable
private fun HistoryHeaderStatPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.White.copy(alpha = 0.16f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.85f),
                maxLines = 1
            )
        }
    }
}
