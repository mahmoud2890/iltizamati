package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.PaymentRecordEntity
import com.example.data.model.ObligationCategory
import com.example.data.model.PaymentMethod
import com.example.ui.components.CategoryIconBadge
import com.example.ui.components.InfoStatTile
import com.example.ui.components.PunctualityPill
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.StatusPaid
import com.example.ui.viewmodel.AppUiState
import com.example.ui.viewmodel.HistoryPeriodFilter
import com.example.ui.viewmodel.HistoryTypeFilter
import com.example.util.DateUtils

@Composable
fun PaymentHistoryScreen(
    state: AppUiState,
    onSearchChange: (String) -> Unit,
    onCategoryFilterChange: (ObligationCategory?) -> Unit,
    onPeriodFilterChange: (HistoryPeriodFilter) -> Unit,
    onTypeFilterChange: (HistoryTypeFilter) -> Unit,
    onEditPayment: (PaymentRecordEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val currency = state.settings.currencySymbol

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
                    subtitle = "${state.filteredPayments.size} عملية",
                    modifier = Modifier.weight(1.3f)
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

        // Search input
        item {
            OutlinedTextField(
                value = state.historySearchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("ابحث باسم البند أو ملاحظة...") },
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

        // Entry Type filter chips (Scheduled vs Flexible)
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

        // Period chips
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(HistoryPeriodFilter.entries) { period ->
                    FilterChip(
                        selected = state.historyPeriodFilter == period,
                        onClick = { onPeriodFilterChange(period) },
                        label = { Text(period.titleAr) }
                    )
                }
            }
        }

        // Category filter chips
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = state.historyCategoryFilter == null,
                        onClick = { onCategoryFilterChange(null) },
                        label = { Text("الكل") }
                    )
                }
                items(ObligationCategory.entries) { cat ->
                    FilterChip(
                        selected = state.historyCategoryFilter == cat,
                        onClick = { onCategoryFilterChange(cat) },
                        label = { Text(cat.shortTitleAr) }
                    )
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
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                            modifier = Modifier.size(48.dp)
                        )
                        Text(
                            text = "لا توجد مدفوعات مسجلة بعد",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "عند تسجيل دفع أي بند من التزاماتك، سيظهر هنا بتفاصيل المبلغ وتاريخ الاستحقاق وتاريخ الدفع الفعلي.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            items(state.filteredPayments, key = { it.id }) { record ->
                PaymentRecordCard(
                    record = record,
                    currency = currency,
                    onClick = { onEditPayment(record) }
                )
            }
        }
    }
}

@Composable
private fun PaymentRecordCard(
    record: PaymentRecordEntity,
    currency: String,
    onClick: () -> Unit
) {
    val category = ObligationCategory.fromKey(record.category)
    val method = PaymentMethod.fromKey(record.paymentMethod)
    val (punctLabel, punctDiff) = DateUtils.punctualityLabel(record.dueDateMillis, record.paidDateMillis)

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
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
                    Text(
                        text = record.obligationTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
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
