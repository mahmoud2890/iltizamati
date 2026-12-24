package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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

        // Search input
        item {
            OutlinedTextField(
                value = state.historySearchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("ابحث داخل ${card.name}...") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "بحث"
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Type filter chips
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(HistoryTypeFilter.entries) { typeFilter ->
                    FilterChip(
                        selected = state.historyTypeFilter == typeFilter,
                        onClick = { onTypeFilterChange(typeFilter) },
                        label = { Text(typeFilter.titleAr) }
                    )
                }
            }
        }

        // Period filter chips (including custom calendar range)
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(HistoryPeriodFilter.entries) { period ->
                    val isCustom = period == HistoryPeriodFilter.CUSTOM
                    val selected = state.historyPeriodFilter == period
                    val chipLabel = if (isCustom && selected && state.historyCustomRange != null) {
                        state.historyCustomRange.labelArabic()
                    } else {
                        period.titleAr
                    }
                    FilterChip(
                        selected = selected,
                        onClick = {
                            if (isCustom) {
                                showRangePicker = true
                            } else {
                                onPeriodFilterChange(period)
                            }
                        },
                        label = { Text(chipLabel, maxLines = 1) },
                        leadingIcon = if (isCustom) {
                            {
                                Icon(
                                    imageVector = Icons.Rounded.CalendarMonth,
                                    contentDescription = "اختيار فترة مخصصة",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        } else null
                    )
                }
            }
        }

        if (state.historyPeriodFilter == HistoryPeriodFilter.CUSTOM && state.historyCustomRange != null) {
            item {
                Surface(
                    onClick = { showRangePicker = true },
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarMonth,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "الفترة المختارة: ${state.historyCustomRange.labelArabic()}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "تعديل الفترة",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                    }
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
                            text = "غيّر الفترة الزمنية أو أضف مدفوعات جديدة داخل هذا المفتاح من صفحة التزاماتي.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            items(card.payments, key = { it.id }) { record ->
                PaymentRecordCard(
                    record = record,
                    currency = currency,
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
