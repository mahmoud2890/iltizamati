package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.DueStatus
import com.example.data.model.GroupIconOption
import com.example.ui.components.SectionHeader
import com.example.ui.components.UrgentHighlightsSheet
import com.example.ui.theme.GoldLight
import com.example.ui.theme.StatusOverdue
import com.example.ui.theme.StatusUpcoming
import com.example.ui.viewmodel.AppUiState
import com.example.ui.viewmodel.GroupCardUi
import com.example.ui.viewmodel.HeroBreakdownType
import com.example.ui.viewmodel.MonthlyObligationUi
import com.example.util.DateUtils

@Composable
fun HomeScreen(
    state: AppUiState,
    hasNotificationPermission: Boolean,
    onRequestPermission: () -> Unit,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onResetMonth: () -> Unit,
    onOpenGroup: (Long) -> Unit,
    onAddGroup: () -> Unit,
    onAddQuickExpense: () -> Unit,
    onAddScheduledObligation: () -> Unit,
    onPayObligation: (MonthlyObligationUi) -> Unit,
    onEditObligation: (MonthlyObligationUi) -> Unit,
    onEditFlexibleExpense: (com.example.data.local.PaymentRecordEntity) -> Unit,
    onHeroPillClick: (HeroBreakdownType) -> Unit,
    onAddTemplates: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currency = state.settings.currencySymbol
    val progress = if (state.totalCombinedMonth <= 0.0) 0f else {
        (state.totalSpentOrPaidMonth / state.totalCombinedMonth).toFloat().coerceIn(0f, 1f)
    }
    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = tween(durationMillis = 550),
        label = "home_progress"
    )
    val isCurrentMonth = state.isCurrentCycle
    var showUrgentSheet by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Brand Header + Month Switcher
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                ) {
                    Text(
                        text = "التزاماتي",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1
                    )
                    Text(
                        text = "رتّب التزاماتك داخل مفاتيح واضحة",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    tonalElevation = 1.dp
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp)
                    ) {
                        IconButton(onClick = onPrevMonth) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = "الشهر السابق",
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Text(
                            text = state.selectedCycleLabel,
                            style = if (state.settings.monthStartDay > 1) {
                                MaterialTheme.typography.labelMedium
                            } else {
                                MaterialTheme.typography.labelLarge
                            },
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable { if (!isCurrentMonth) onResetMonth() }
                                .padding(horizontal = 4.dp, vertical = 8.dp)
                        )
                        IconButton(onClick = onNextMonth) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                contentDescription = "الشهر التالي",
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }

        // Notification permission quick nudge (if missing)
        if (!hasNotificationPermission && state.settings.notificationsEnabled) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsActive,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "فعّل إشعارات التذكير",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = "ليصلك تنبيه قبل مواعيد الفواتير والأقساط والجمعيات",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                            )
                        }
                        Button(
                            onClick = onRequestPermission,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.secondary,
                                contentColor = Color.White
                            ),
                            modifier = Modifier.height(40.dp)
                        ) {
                            Text("تفعيل", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }

        // Hero Monthly Summary Card with generated Emerald Artwork & Progress Ring
        item {
            val paidPercent = (progress * 100f).toInt().coerceIn(0, 100)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(26.dp))
                    .border(
                        width = 1.dp,
                        color = Color.White.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(26.dp)
                    )
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_summary_banner_1797756881810),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize()
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color(0xFF0A4333).copy(alpha = 0.66f),
                                    Color(0xFF06261D).copy(alpha = 0.90f)
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "إجمالي التزامات ومصاريف الشهر",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.82f)
                            )
                            Text(
                                text = DateUtils.formatCurrency(state.totalCombinedMonth, currency),
                                style = MaterialTheme.typography.displayMedium,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "صُرف / دُفع: ${DateUtils.formatCurrency(state.totalSpentOrPaidMonth, currency)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFA8F0D2),
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "متبقي بموعد: ${DateUtils.formatCurrency(state.totalRemainingMonth, currency)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.84f)
                            )
                            if (state.settings.monthlyIncome > 0.0 && state.totalCombinedMonth > 0.0) {
                                val pct = ((state.totalCombinedMonth / state.settings.monthlyIncome) * 100).toInt()
                                Spacer(Modifier.height(4.dp))
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = GoldLight.copy(alpha = 0.22f),
                                    border = BorderStroke(1.dp, GoldLight.copy(alpha = 0.35f))
                                ) {
                                    Text(
                                        text = "$pct% من الدخل الشهري",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = GoldLight,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        // Circular Paid Progress Ring
                        HeroProgressRing(
                            progress = animatedProgress,
                            percentText = "$paidPercent%"
                        )
                    }

                    // Quick count pills (Overdue/Due Soon apply ONLY to scheduled obligations!)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        HeroMiniPill(
                            label = "مصاريف",
                            count = state.flexibleCountMonth,
                            dotColor = Color(0xFF7BC8E2),
                            onClick = { onHeroPillClick(HeroBreakdownType.FLEXIBLE) },
                            testTag = "hero_pill_flexible",
                            modifier = Modifier.weight(1f)
                        )
                        HeroMiniPill(
                            label = "قريباً",
                            count = state.dueSoonCountMonth,
                            dotColor = GoldLight,
                            onClick = { onHeroPillClick(HeroBreakdownType.DUE_SOON) },
                            testTag = "hero_pill_due_soon",
                            modifier = Modifier.weight(1f)
                        )
                        HeroMiniPill(
                            label = "متأخر",
                            count = state.overdueCountMonth,
                            dotColor = Color(0xFFFF8A8A),
                            onClick = { onHeroPillClick(HeroBreakdownType.OVERDUE) },
                            testTag = "hero_pill_overdue",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Fast dual actions row: Log Flexible Expense vs Add Scheduled Due Obligation
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onAddQuickExpense,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("home_add_quick_expense")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("مصروف متكرر", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                }
                OutlinedButton(
                    onClick = onAddScheduledObligation,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("home_add_scheduled_obligation")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("مستحق بموعد", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                }
            }
        }

        // Keys / Categories Grid Section
        item {
            SectionHeader(
                title = "مفاتيح التزاماتك",
                subtitle = "اضغط على أي مفتاح لإدارة البنود بداخله أو إضافة بنود جديدة",
                trailing = {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onAddGroup() }
                            .testTag("add_group_chip")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "مفتاح جديد",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            )
        }

        // 2-column grid of Category Key Cards + "+ مفتاح جديد" tile
        val gridRows = state.groupCards.chunked(2)
        items(gridRows) { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                rowItems.forEach { card ->
                    CategoryKeyTile(
                        card = card,
                        currency = currency,
                        onClick = { onOpenGroup(card.group.id) },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (rowItems.size == 1) {
                    AddKeyPlaceholderTile(
                        onClick = onAddGroup,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // If even number of keys, show a compact add-key button row underneath
        if (state.groupCards.size % 2 == 0) {
            item {
                OutlinedButton(
                    onClick = onAddGroup,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("إضافة مفتاح جديد (مثال: السيارة، السفر، المصروف الشخصي)")
                }
            }
        }

        // Empty-start guidance when no obligations have been added yet
        if (state.allObligationsCount == 0) {
            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_empty_obligations_1797756883013),
                            contentDescription = "ابدأ بإضافة التزاماتك",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .size(136.dp)
                                .clip(RoundedCornerShape(20.dp))
                        )
                        Text(
                            text = "ابدأ بتنظيم التزاماتك الشهرية",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "افتح أي مفتاح بالأعلى وأضف بنودك الخاصة، أو أضف قوالب جاهزة قابلة للتعديل بنقرة واحدة.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(4.dp))
                        Button(
                            onClick = onAddTemplates,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("add_templates_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("إضافة بنود جاهزة للتعديل")
                        }
                    }
                }
            }
        }

        // Compact interactive summary keys (matching Settings / Alerts consolidation style)
        if (state.urgentHighlights.isNotEmpty() || state.flexibleCountMonth > 0) {
            item {
                Spacer(Modifier.height(4.dp))
                SectionHeader(
                    title = "ملخص سريع للشهر",
                    subtitle = "اضغط على أي مفتاح لعرض التفاصيل والتعديل أو السداد"
                )
            }
        }

        if (state.urgentHighlights.isNotEmpty()) {
            item {
                val urgentTotal = remember(state.urgentHighlights) {
                    state.urgentHighlights.sumOf { it.entity.amount }
                }
                val hasOverdue = state.urgentHighlights.any { it.status == DueStatus.OVERDUE }
                val hasDueSoon = state.urgentHighlights.any { it.status == DueStatus.DUE_SOON }
                val urgentAccent = when {
                    hasOverdue -> StatusOverdue
                    hasDueSoon -> StatusUpcoming
                    else -> MaterialTheme.colorScheme.primary
                }
                val nextTitle = state.urgentHighlights.first().entity.title
                HomeSummaryKeyCard(
                    icon = Icons.Rounded.Schedule,
                    accent = urgentAccent,
                    title = "أقرب المستحقات بموعد سداد",
                    subtitle = "الإجمالي: ${DateUtils.formatCurrency(urgentTotal, currency)} • التالي: $nextTitle",
                    badgeText = "${state.urgentHighlights.size}",
                    onClick = { showUrgentSheet = true },
                    testTag = "home_urgent_highlights_key"
                )
            }
        }

        if (state.flexibleCountMonth > 0) {
            item {
                HomeSummaryKeyCard(
                    icon = Icons.Rounded.ReceiptLong,
                    accent = MaterialTheme.colorScheme.tertiary,
                    title = "مصاريف متكررة هذا الشهر",
                    subtitle = "الإجمالي: ${DateUtils.formatCurrency(state.totalFlexibleMonth, currency)} • اضغط لعرض التفاصيل",
                    badgeText = "${state.flexibleCountMonth}",
                    onClick = { onHeroPillClick(HeroBreakdownType.FLEXIBLE) },
                    testTag = "home_flexible_month_key"
                )
            }
        }
    }

    if (showUrgentSheet) {
        UrgentHighlightsSheet(
            items = state.urgentHighlights,
            currencySymbol = currency,
            onPayObligation = onPayObligation,
            onEditObligation = onEditObligation,
            onDismiss = { showUrgentSheet = false }
        )
    }
}

@Composable
private fun HomeSummaryKeyCard(
    icon: ImageVector,
    accent: Color,
    title: String,
    subtitle: String,
    badgeText: String,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(24.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = accent.copy(alpha = 0.14f)
            ) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    maxLines = 1
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = "فتح $title",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun HeroProgressRing(
    progress: Float,
    percentText: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.size(78.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = 7.dp.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(size.width - strokePx, size.height - strokePx)
            drawArc(
                color = Color.White.copy(alpha = 0.18f),
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            if (progress > 0f) {
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(GoldLight, Color(0xFF7AE5BE), GoldLight)
                    ),
                    startAngle = -90f,
                    sweepAngle = 360f * progress.coerceIn(0f, 1f),
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = percentText,
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "مسدّد",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.72f)
            )
        }
    }
}

@Composable
private fun HeroMiniPill(
    label: String,
    count: Int,
    dotColor: Color,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    Surface(
        onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        },
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag(testTag),
        shape = RoundedCornerShape(14.dp),
        color = Color.White.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = "$count $label",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = "عرض تفاصيل $label",
                tint = Color.White.copy(alpha = 0.75f),
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

@Composable
private fun CategoryKeyTile(
    card: GroupCardUi,
    currency: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = Color(card.group.colorValue)
    val budget = card.group.monthlyBudget
    val hasBudget = budget > 0.0
    val isOverBudget = hasBudget && card.totalCombinedMonth > budget
    val targetFraction = if (hasBudget) {
        (card.totalCombinedMonth / budget).toFloat().coerceIn(0f, 1f)
    } else {
        card.progressFraction.coerceIn(0f, 1f)
    }
    val animatedTileProgress by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = tween(durationMillis = 480),
        label = "key_tile_progress_${card.group.id}"
    )
    val alertColor = when {
        card.overdueCount > 0 || isOverBudget -> StatusOverdue
        card.dueSoonCount > 0 -> StatusUpcoming
        else -> null
    }

    Surface(
        modifier = modifier
            .height(152.dp)
            .clip(RoundedCornerShape(22.dp))
            .clickable { onClick() }
            .testTag("key_card_${card.group.id}"),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (alertColor != null) alertColor.copy(alpha = 0.35f)
            else MaterialTheme.colorScheme.outlineVariant
        ),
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
                        imageVector = GroupIconOption.fromKey(card.group.iconKey),
                        contentDescription = card.group.name,
                        tint = accent,
                        modifier = Modifier.size(24.dp)
                    )
                }

                if (alertColor != null) {
                    val count = if (card.overdueCount > 0) card.overdueCount else card.dueSoonCount
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = alertColor.copy(alpha = 0.15f)
                    ) {
                        Text(
                            text = "$count",
                            style = MaterialTheme.typography.labelSmall,
                            color = alertColor,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                } else if (card.activeMonthItemsCount > 0 && card.paidCount == card.activeMonthItemsCount) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF16805A))
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = card.group.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val flexCount = card.flexibleExpenses.size
                val subText = when {
                    card.totalItemsCount == 0 && flexCount == 0 -> "اضغط لإضافة بنود"
                    card.totalItemsCount > 0 && flexCount > 0 -> "${card.totalItemsCount} مستحق • $flexCount مصروف"
                    card.totalItemsCount > 0 -> when (card.totalItemsCount) {
                        1 -> "مستحق واحد"
                        2 -> "مستحقان"
                        in 3..10 -> "${card.totalItemsCount} مستحقات"
                        else -> "${card.totalItemsCount} مستحقاً"
                    }
                    else -> when (flexCount) {
                        1 -> "مصروف متكرر واحد"
                        2 -> "مصروفان متكرران"
                        else -> "$flexCount مصاريف متكررة"
                    }
                }
                Text(
                    text = subText,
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
                        text = if (card.totalCombinedMonth > 0.0) {
                            DateUtils.formatCurrency(card.totalCombinedMonth, currency)
                        } else {
                            "—"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (card.totalCombinedMonth > 0.0) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                    if (hasBudget) {
                        Text(
                            text = if (isOverBudget) "تجاوز!" else "${((card.totalCombinedMonth / budget) * 100).toInt()}% ميزانية",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isOverBudget) StatusOverdue else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = if (isOverBudget) FontWeight.Bold else FontWeight.Normal,
                            maxLines = 1
                        )
                    } else if (card.totalDueMonth > 0.0) {
                        Text(
                            text = "${(card.progressFraction * 100).toInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else if (card.totalFlexibleMonth > 0.0) {
                        Text(
                            text = "مصروفات",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                LinearProgressIndicator(
                    progress = { animatedTileProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(50)),
                    color = if (isOverBudget) StatusOverdue else accent,
                    trackColor = (if (isOverBudget) StatusOverdue else accent).copy(alpha = 0.14f)
                )
            }
        }
    }
}

@Composable
private fun AddKeyPlaceholderTile(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(148.dp)
            .clip(RoundedCornerShape(22.dp))
            .border(
                width = 1.5.dp,
                color = MaterialTheme.colorScheme.outline,
                shape = RoundedCornerShape(22.dp)
            )
            .clickable { onClick() },
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "إضافة مفتاح جديد",
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = "مفتاح جديد",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "أضف تصنيفاً مخصصاً",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
