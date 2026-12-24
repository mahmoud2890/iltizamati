package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ObligationGroupEntity
import com.example.data.local.PaymentRecordEntity
import com.example.data.model.DueStatus
import com.example.data.model.GroupIconOption
import com.example.data.model.PaymentMethod
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.StatusOverdue
import com.example.ui.viewmodel.HeroBreakdownType
import com.example.ui.viewmodel.MonthlyObligationUi
import com.example.util.DateUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HeroBreakdownSheet(
    type: HeroBreakdownType,
    cycleLabel: String,
    monthlyItems: List<MonthlyObligationUi>,
    flexibleExpenses: List<PaymentRecordEntity>,
    groups: List<ObligationGroupEntity>,
    currency: String,
    onDismiss: () -> Unit,
    onPayObligation: (MonthlyObligationUi) -> Unit,
    onEditObligation: (MonthlyObligationUi) -> Unit,
    onEditFlexibleExpense: (PaymentRecordEntity) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val filteredObligations = when (type) {
        HeroBreakdownType.DUE_SOON -> monthlyItems.filter { it.status == DueStatus.DUE_SOON }
        HeroBreakdownType.OVERDUE -> monthlyItems.filter { it.status == DueStatus.OVERDUE }
        HeroBreakdownType.FLEXIBLE -> emptyList()
    }

    val accentColor = when (type) {
        HeroBreakdownType.FLEXIBLE -> Color(0xFF1E6F8C)
        HeroBreakdownType.DUE_SOON -> GoldAccent
        HeroBreakdownType.OVERDUE -> StatusOverdue
    }

    val totalAmount = when (type) {
        HeroBreakdownType.FLEXIBLE -> flexibleExpenses.sumOf { it.amountPaid }
        HeroBreakdownType.DUE_SOON, HeroBreakdownType.OVERDUE ->
            filteredObligations.sumOf { it.entity.amount }
    }

    val itemsCount = when (type) {
        HeroBreakdownType.FLEXIBLE -> flexibleExpenses.size
        HeroBreakdownType.DUE_SOON, HeroBreakdownType.OVERDUE -> filteredObligations.size
    }

    val titleText = when (type) {
        HeroBreakdownType.FLEXIBLE -> "تفاصيل المصاريف المتكررة"
        HeroBreakdownType.DUE_SOON -> "تفاصيل المستحقات القريبة"
        HeroBreakdownType.OVERDUE -> "تفاصيل المستحقات المتأخرة"
    }

    val emptyText = when (type) {
        HeroBreakdownType.FLEXIBLE -> "لا توجد مصاريف متكررة مسجلة خلال هذه الدورة."
        HeroBreakdownType.DUE_SOON -> "لا توجد مستحقات قريبة السداد حالياً."
        HeroBreakdownType.OVERDUE -> "لا توجد مستحقات متأخرة — التزام ممتاز!"
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(accentColor)
                    )
                    Column {
                        Text(
                            text = titleText,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "$cycleLabel • $itemsCount بند",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "إغلاق"
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = accentColor.copy(alpha = 0.12f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "إجمالي هذه الفئة",
                        style = MaterialTheme.typography.titleSmall,
                        color = accentColor
                    )
                    Text(
                        text = DateUtils.formatCurrency(totalAmount, currency),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = accentColor
                    )
                }
            }

            if (itemsCount == 0) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = emptyText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(vertical = 4.dp)
                ) {
                    if (type == HeroBreakdownType.FLEXIBLE) {
                        items(flexibleExpenses, key = { "sheet_flex_${it.id}" }) { exp ->
                            val group = groups.firstOrNull { it.id == exp.groupId }
                            val accent = group?.let { Color(it.colorValue) } ?: accentColor
                            val method = PaymentMethod.fromKey(exp.paymentMethod)
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .clickable {
                                        onDismiss()
                                        onEditFlexibleExpense(exp)
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clip(RoundedCornerShape(13.dp))
                                            .background(accent.copy(alpha = 0.14f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = GroupIconOption.fromKey(group?.iconKey),
                                            contentDescription = exp.obligationTitle,
                                            tint = accent,
                                            modifier = Modifier.size(21.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = exp.obligationTitle,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${group?.name ?: "مصروف"} • ${DateUtils.formatArabicDateShort(exp.paidDateMillis)} • ${method.titleAr}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = DateUtils.formatCurrency(exp.amountPaid, currency),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = accent
                                    )
                                }
                            }
                        }
                    } else {
                        items(filteredObligations, key = { "sheet_obl_${it.entity.id}" }) { item ->
                            ObligationItemCard(
                                item = item,
                                currency = currency,
                                showGroupName = true,
                                onPayClick = {
                                    onDismiss()
                                    onPayObligation(item)
                                },
                                onEditClick = {
                                    onDismiss()
                                    onEditObligation(item)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
