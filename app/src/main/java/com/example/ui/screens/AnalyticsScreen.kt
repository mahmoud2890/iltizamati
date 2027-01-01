package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.TrendingDown
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.components.CategoryDonutChart
import com.example.ui.components.CustomDateRangeDialog
import com.example.ui.components.InfoStatTile
import com.example.ui.components.MonthlySpendingBarChart
import com.example.ui.components.SectionHeader
import com.example.ui.components.TopCategoryBreakdownSheet
import com.example.ui.theme.CatInstallment
import com.example.ui.theme.CatSavingsCircle
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.StatusOverdue
import com.example.ui.theme.StatusPaid
import com.example.ui.viewmodel.AnalyticsPeriod
import com.example.ui.viewmodel.AppUiState
import com.example.util.DateUtils

@Composable
fun AnalyticsScreen(
    state: AppUiState,
    onPeriodChange: (AnalyticsPeriod) -> Unit,
    onCustomRangeSelected: (startMillis: Long, endMillis: Long) -> Unit,
    onExportPdf: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val analytics = state.analytics
    val currency = state.settings.currencySymbol
    var showRangePicker by remember { mutableStateOf(false) }
    var showTopCategorySheet by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "تحليل البيانات",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "ملخص مصروفاتك والتزامك بمواعيد السداد عبر الوقت",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (analytics.paymentCount > 0) {
                    IconButton(
                        onClick = onExportPdf,
                        modifier = Modifier.testTag("analytics_export_pdf_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PictureAsPdf,
                            contentDescription = "تصدير تقرير PDF",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // Period selector chips
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(AnalyticsPeriod.entries) { period ->
                    val isCustom = period == AnalyticsPeriod.CUSTOM
                    val selected = analytics.period == period
                    val chipLabel = if (isCustom && selected && state.analyticsCustomRange != null) {
                        state.analyticsCustomRange.labelArabic()
                    } else {
                        period.titleAr
                    }
                    FilterChip(
                        selected = selected,
                        onClick = {
                            if (isCustom) {
                                showRangePicker = true
                            } else {
                                onPeriodChange(period)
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
                        } else null,
                        modifier = if (isCustom) Modifier.testTag("analytics_custom_range_chip") else Modifier
                    )
                }
            }
        }

        if (analytics.period == AnalyticsPeriod.CUSTOM && state.analyticsCustomRange != null) {
            item {
                Surface(
                    onClick = { showRangePicker = true },
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("analytics_custom_range_banner")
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
                                text = "الفترة المختارة: ${state.analyticsCustomRange.labelArabic()}",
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

        if (analytics.paymentCount == 0 && analytics.installments.isEmpty() && analytics.savingsCircles.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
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
                            imageVector = Icons.Rounded.BarChart,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                            modifier = Modifier.size(52.dp)
                        )
                        Text(
                            text = "لا توجد بيانات كافية للتحليل حالياً",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "بمجرد تسجيل مدفوعاتك ستظهر لك هنا الرسوم البيانية الشهرية ونسب الالتزام بمواعيد الاستحقاق وتوزيع الإنفاق.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            // 2x2 KPI Grid
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        InfoStatTile(
                            title = "إجمالي المدفوع",
                            value = DateUtils.formatCurrency(analytics.totalPaid, currency),
                            accent = EmeraldPrimary,
                            subtitle = "${analytics.paymentCount} عملية دفع",
                            modifier = Modifier.weight(1f)
                        )
                        val avgSubtitle = when (analytics.activeMonthsCount) {
                            0 -> "لا توجد شهور مسجلة"
                            1 -> "متوسط شهر مسجل"
                            2 -> "متوسط شهرين مسجلين"
                            in 3..10 -> "متوسط ${analytics.activeMonthsCount} شهور مسجلة"
                            else -> "متوسط ${analytics.activeMonthsCount} شهراً مسجلاً"
                        }
                        InfoStatTile(
                            title = "المتوسط الشهري",
                            value = DateUtils.formatCurrency(analytics.monthlyAverage, currency),
                            accent = GoldAccent,
                            subtitle = avgSubtitle,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        InfoStatTile(
                            title = "الالتزام بالموعد",
                            value = if (analytics.scheduledPaymentCount == 0) "—" else "${analytics.onTimeRatePercent}%",
                            accent = StatusPaid,
                            subtitle = "للمستحقات بموعد فقط",
                            modifier = Modifier.weight(1f)
                        )
                        val topSlice = analytics.categorySlices.firstOrNull()
                        val canOpenTopCategory = analytics.topCategory != null && analytics.topCategoryPayments.isNotEmpty()
                        InfoStatTile(
                            title = "أعلى فئة إنفاق",
                            value = analytics.topCategory?.shortTitleAr ?: "—",
                            accent = analytics.topCategory?.color ?: MaterialTheme.colorScheme.primary,
                            subtitle = topSlice?.let {
                                "${(it.percentage * 100).toInt()}% من الإجمالي"
                            },
                            onClick = if (canOpenTopCategory) {
                                { showTopCategorySheet = true }
                            } else null,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("analytics_top_category_tile")
                        )
                    }
                }
            }

            // Compact Month-over-Month comparison pill
            val delta = analytics.monthOverMonthDeltaPercent
            if (delta != null) {
                item {
                    val isSaving = delta < 0
                    val isFlat = delta == 0
                    val pillColor = when {
                        isSaving -> StatusPaid
                        isFlat -> MaterialTheme.colorScheme.onSurfaceVariant
                        else -> GoldAccent
                    }
                    val ratio = if (analytics.previousCycleTotalPaid > 0.0) {
                        kotlin.math.round(analytics.currentCycleTotalPaid / analytics.previousCycleTotalPaid).toInt()
                    } else 0
                    val labelText = when {
                        isSaving -> "إنفاقك هذا الشهر أقل بـ ${-delta}% عن الشهر السابق"
                        isFlat -> "إنفاقك هذا الشهر مطابق للشهر السابق"
                        delta > 300 && ratio >= 2 -> {
                            val ratioPhrase = when {
                                ratio == 2 -> "نحو ضعفين"
                                ratio in 3..10 -> "نحو $ratio أضعاف"
                                else -> "نحو $ratio ضعفاً"
                            }
                            "إنفاقك هذا الشهر أعلى بـ $ratioPhrase عن الشهر السابق"
                        }
                        else -> "إنفاقك هذا الشهر أعلى بـ $delta% عن الشهر السابق"
                    }
                    val curLabel = analytics.currentCycleLabel.ifBlank { "هذا الشهر" }
                    val prevLabel = analytics.previousCycleLabel.ifBlank { "الشهر السابق" }
                    val comparisonSubtitle =
                        "$curLabel: ${DateUtils.formatCurrency(analytics.currentCycleTotalPaid, currency)} • " +
                            "$prevLabel: ${DateUtils.formatCurrency(analytics.previousCycleTotalPaid, currency)}"
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = pillColor.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, pillColor.copy(alpha = 0.30f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = if (isSaving) Icons.Rounded.TrendingDown else Icons.Rounded.TrendingUp,
                                contentDescription = null,
                                tint = pillColor,
                                modifier = Modifier.size(18.dp)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = labelText,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = pillColor,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = comparisonSubtitle,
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

            // Scheduled Due Obligations vs Flexible Expenses Split Card
            if (analytics.paymentCount > 0) {
                item {
                    val schedFrac = if (analytics.totalPaid <= 0.0) 0f else {
                        (analytics.scheduledTotal / analytics.totalPaid).toFloat().coerceIn(0f, 1f)
                    }
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SectionHeader(
                                title = "مستحقات بموعد مقابل مصاريف متكررة",
                                subtitle = "فصل الفواتير والأقساط عن المصاريف اليومية كالأكل والشرب"
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(14.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(MaterialTheme.colorScheme.tertiary.copy(alpha = 0.3f))
                            ) {
                                if (schedFrac > 0f) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .fillMaxWidth(schedFrac)
                                            .clip(RoundedCornerShape(50))
                                            .background(EmeraldPrimary)
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "بموعد: ${DateUtils.formatCurrency(analytics.scheduledTotal, currency)} (${(schedFrac * 100).toInt()}%)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = EmeraldPrimary,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "متكررة: ${DateUtils.formatCurrency(analytics.flexibleTotal, currency)} (${100 - (schedFrac * 100).toInt()}%)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.tertiary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }

            // Monthly Bar Chart Card
            if (analytics.paymentCount > 0) {
                item {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            SectionHeader(
                                title = "تطور المدفوعات الشهرية",
                                subtitle = "اضغط على أي عمود لعرض تفاصيل الشهر"
                            )
                            MonthlySpendingBarChart(
                                points = analytics.monthlySeries,
                                currency = currency
                            )
                        }
                    }
                }

                // Category Donut Chart Card
                item {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            SectionHeader(
                                title = "توزيع المدفوعات حسب النوع",
                                subtitle = "فواتير، أقساط، جمعيات واشتراكات"
                            )
                            CategoryDonutChart(
                                slices = analytics.categorySlices,
                                totalAmount = analytics.totalPaid,
                                currency = currency
                            )
                        }
                    }
                }

                // Punctuality Comparison Card (scheduled due obligations ONLY)
                if (analytics.scheduledPaymentCount > 0) {
                item {
                    val onTimeFrac = analytics.onTimeOrEarlyCount.toFloat() / analytics.scheduledPaymentCount.toFloat()
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SectionHeader(
                                title = "الانضباط في مواعيد السداد",
                                subtitle = "مقارنة الفواتير والأقساط والجمعيات بتاريخ استحقاقها فقط"
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(14.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(StatusOverdue.copy(alpha = 0.25f))
                            ) {
                                if (onTimeFrac > 0f) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .fillMaxWidth(onTimeFrac)
                                            .clip(RoundedCornerShape(50))
                                            .background(StatusPaid)
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "في الموعد / مبكر: ${analytics.onTimeOrEarlyCount}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = StatusPaid,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "متأخر: ${analytics.lateCount}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = StatusOverdue,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
                }

                // Top Obligations Ranking Card
                if (analytics.topObligations.isNotEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            tonalElevation = 1.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                SectionHeader(
                                    title = "أعلى البنود تكلفة",
                                    subtitle = "الالتزامات الأكثر إنفاقاً خلال الفترة المحددة"
                                )
                                analytics.topObligations.forEach { stat ->
                                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = stat.title,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Text(
                                                text = DateUtils.formatCurrency(stat.totalPaid, currency),
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = stat.category.color
                                            )
                                        }
                                        LinearProgressIndicator(
                                            progress = { stat.fractionOfMax },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(7.dp)
                                                .clip(RoundedCornerShape(50)),
                                            color = stat.category.color,
                                            trackColor = stat.category.color.copy(alpha = 0.14f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Active Installments Summary
            if (analytics.installments.isNotEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            SectionHeader(
                                title = "ملخص الأقساط المتبقية",
                                subtitle = "إجمالي المتبقي: ${DateUtils.formatCurrency(analytics.totalRemainingInstallments, currency)}"
                            )
                            analytics.installments.forEach { item ->
                                val frac = if (item.totalMonths == 0) 0f else {
                                    item.paidMonths.toFloat() / item.totalMonths.toFloat()
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "${item.entity.title} (${item.paidMonths}/${item.totalMonths})",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "متبقي ${DateUtils.formatCurrency(item.remainingAmount, currency)}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = CatInstallment
                                        )
                                    }
                                    LinearProgressIndicator(
                                        progress = { frac },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(7.dp)
                                            .clip(RoundedCornerShape(50)),
                                        color = CatInstallment,
                                        trackColor = CatInstallment.copy(alpha = 0.16f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Savings Circles / ROSCA payout schedule
            if (analytics.savingsCircles.isNotEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            SectionHeader(
                                title = "جدول الجمعيات ومواعيد القبض",
                                subtitle = "تابع المدفوعات المتبقية وشهر القبض"
                            )
                            analytics.savingsCircles.forEach { item ->
                                val frac = if (item.totalMonths == 0) 0f else {
                                    item.paidMonths.toFloat() / item.totalMonths.toFloat()
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "${item.entity.title} (${item.paidMonths}/${item.totalMonths})",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = item.payoutYearMonth?.let { "القبض: ${it.labelArabic()}" } ?: "متبقي ${item.remainingMonths} شهر",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = CatSavingsCircle,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    LinearProgressIndicator(
                                        progress = { frac },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(7.dp)
                                            .clip(RoundedCornerShape(50)),
                                        color = CatSavingsCircle,
                                        trackColor = CatSavingsCircle.copy(alpha = 0.16f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showRangePicker) {
        CustomDateRangeDialog(
            initialRange = state.analyticsCustomRange,
            onDismiss = { showRangePicker = false },
            onConfirm = { startMillis, endMillis ->
                onCustomRangeSelected(startMillis, endMillis)
                showRangePicker = false
            }
        )
    }

    if (showTopCategorySheet && analytics.topCategory != null) {
        val topPct = analytics.categorySlices.firstOrNull()?.let { (it.percentage * 100).toInt() } ?: 0
        TopCategoryBreakdownSheet(
            category = analytics.topCategory,
            periodLabel = analytics.customRangeLabel ?: analytics.period.titleAr,
            percentageOfTotal = topPct,
            payments = analytics.topCategoryPayments,
            currency = currency,
            onDismiss = { showTopCategorySheet = false }
        )
    }
}
