package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppSettings
import com.example.data.local.ObligationEntity
import com.example.data.local.ObligationGroupEntity
import com.example.data.local.PaymentEntryType
import com.example.data.local.PaymentRecordEntity
import com.example.data.model.DueStatus
import com.example.data.model.MonthCalcMode
import com.example.data.model.ObligationCategory
import com.example.data.repository.GroupDeletionPreview
import com.example.data.repository.ObligationsRepository
import com.example.data.repository.UndoDeleteSnapshot
import com.example.notifications.ReminderScheduler
import com.example.notifications.ScheduledAlertPreview
import com.example.util.ArabicTextUtils
import com.example.util.BackupPayload
import com.example.util.CycleRange
import com.example.util.DateUtils
import com.example.util.YearMonthKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.roundToInt

enum class AnalyticsPeriod(val titleAr: String, val monthsCount: Int?) {
    MONTHS_3("3 شهور", 3),
    MONTHS_6("6 شهور", 6),
    MONTHS_12("سنة", 12),
    ALL("الكل", null),
    CUSTOM("فترة مخصصة", null)
}

enum class HistoryPeriodFilter(val titleAr: String) {
    THIS_MONTH("هذا الشهر"),
    LAST_3("آخر 3 شهور"),
    LAST_6("آخر 6 شهور"),
    ALL("الكل"),
    CUSTOM("فترة مخصصة")
}

enum class HistoryTypeFilter(val titleAr: String) {
    ALL("الكل"),
    SCHEDULED("مستحقات بموعد"),
    FLEXIBLE("مصاريف متكررة")
}

enum class HeroBreakdownType {
    FLEXIBLE,
    DUE_SOON,
    OVERDUE
}

data class CustomDateRange(
    val startMillis: Long,
    val endMillis: Long
) {
    fun contains(millis: Long): Boolean {
        val n = DateUtils.normalizeToNoon(millis)
        val lo = minOf(startMillis, endMillis)
        val hi = maxOf(startMillis, endMillis)
        return n in lo..hi
    }

    fun labelArabic(): String {
        val lo = minOf(startMillis, endMillis)
        val hi = maxOf(startMillis, endMillis)
        return if (DateUtils.daysDiff(lo, hi) == 0) {
            DateUtils.formatArabicDate(lo)
        } else {
            "${DateUtils.formatArabicDateShort(lo)} – ${DateUtils.formatArabicDateShort(hi)}"
        }
    }
}

data class MonthlyObligationUi(
    val entity: ObligationEntity,
    val group: ObligationGroupEntity?,
    val category: ObligationCategory,
    val dueDateMillis: Long,
    val daysUntilDue: Int,
    val payment: PaymentRecordEntity?,
    val status: DueStatus,
    val planMonthNumber: Int?,
    val isPayoutMonth: Boolean,
    val effectiveLeadDays: Int,
    val duePeriodYear: Int,
    val duePeriodMonth: Int
)

data class GroupCardUi(
    val group: ObligationGroupEntity,
    val totalItemsCount: Int,
    val activeMonthItemsCount: Int,
    val totalDueMonth: Double,        // Scheduled obligations due this month
    val totalPaidMonth: Double,       // Scheduled obligations paid this month
    val remainingMonth: Double,       // Unpaid scheduled obligations ONLY
    val paidCount: Int,
    val overdueCount: Int,
    val dueSoonCount: Int,
    val items: List<MonthlyObligationUi>,
    val flexibleExpenses: List<PaymentRecordEntity>,
    val totalFlexibleMonth: Double    // Flexible everyday expenses in selected month
) {
    val totalCombinedMonth: Double get() = totalDueMonth + totalFlexibleMonth
    val totalSpentOrPaidMonth: Double get() = totalPaidMonth + totalFlexibleMonth
    val progressFraction: Float
        get() = when {
            totalDueMonth > 0.0 -> (totalPaidMonth / totalDueMonth).toFloat().coerceIn(0f, 1f)
            totalFlexibleMonth > 0.0 -> 1f
            else -> 0f
        }
}

data class HistoryGroupCardUi(
    val key: String,
    val groupId: Long?,
    val name: String,
    val iconKey: String,
    val colorValue: Long,
    val payments: List<PaymentRecordEntity>,
    val totalPaid: Double,
    val scheduledCount: Int,
    val flexibleCount: Int,
    val onTimeRatePercent: Int?
)

data class MonthlyBarPoint(
    val yearMonth: YearMonthKey,
    val label: String,
    val totalPaid: Double,
    val paymentCount: Int
)

data class CategorySlice(
    val category: ObligationCategory,
    val amount: Double,
    val percentage: Float,
    val count: Int
)

data class TopObligationStat(
    val title: String,
    val category: ObligationCategory,
    val totalPaid: Double,
    val paymentsCount: Int,
    val fractionOfMax: Float
)

data class InstallmentSummaryItem(
    val entity: ObligationEntity,
    val paidMonths: Int,
    val totalMonths: Int,
    val remainingMonths: Int,
    val remainingAmount: Double,
    val payoutYearMonth: YearMonthKey?
)

data class AnalyticsSnapshot(
    val period: AnalyticsPeriod = AnalyticsPeriod.MONTHS_6,
    val customRangeLabel: String? = null,
    val totalPaid: Double = 0.0,
    val scheduledTotal: Double = 0.0,
    val flexibleTotal: Double = 0.0,
    val monthlyAverage: Double = 0.0,
    val activeMonthsCount: Int = 0,
    val paymentCount: Int = 0,
    val scheduledPaymentCount: Int = 0,
    val onTimeOrEarlyCount: Int = 0,
    val lateCount: Int = 0,
    val onTimeRatePercent: Int = 0,
    val avgDelayDays: Double = 0.0,
    val topCategory: ObligationCategory? = null,
    val topCategoryPayments: List<PaymentRecordEntity> = emptyList(),
    val scopedPayments: List<PaymentRecordEntity> = emptyList(),
    val currentCycleTotalPaid: Double = 0.0,
    val previousCycleTotalPaid: Double = 0.0,
    val currentCycleLabel: String = "",
    val previousCycleLabel: String = "",
    val monthOverMonthDeltaPercent: Int? = null,
    val monthlySeries: List<MonthlyBarPoint> = emptyList(),
    val categorySlices: List<CategorySlice> = emptyList(),
    val topObligations: List<TopObligationStat> = emptyList(),
    val installments: List<InstallmentSummaryItem> = emptyList(),
    val savingsCircles: List<InstallmentSummaryItem> = emptyList(),
    val totalRemainingInstallments: Double = 0.0
)

data class AppUiState(
    val selectedMonth: YearMonthKey = DateUtils.currentCycleKey(1),
    val selectedCycleRange: CycleRange = DateUtils.cycleRange(DateUtils.currentCycleKey(1), 1, MonthCalcMode.CALENDAR),
    val selectedCycleLabel: String = DateUtils.currentCycleKey(1).labelArabic(),
    val isCurrentCycle: Boolean = true,
    val groups: List<ObligationGroupEntity> = emptyList(),
    val groupCards: List<GroupCardUi> = emptyList(),
    val selectedGroupId: Long? = null,
    val allObligationsCount: Int = 0,
    val monthlyItems: List<MonthlyObligationUi> = emptyList(),
    val totalDueMonth: Double = 0.0,         // Scheduled obligations due
    val totalPaidMonth: Double = 0.0,        // Scheduled obligations paid
    val totalFlexibleMonth: Double = 0.0,    // Flexible everyday expenses logged this month
    val totalCombinedMonth: Double = 0.0,    // Scheduled due + flexible expenses (grand monthly tally)
    val totalSpentOrPaidMonth: Double = 0.0, // Scheduled paid + flexible expenses
    val totalRemainingMonth: Double = 0.0,   // ONLY unpaid scheduled obligations
    val paidCountMonth: Int = 0,
    val dueSoonCountMonth: Int = 0,
    val overdueCountMonth: Int = 0,
    val flexibleCountMonth: Int = 0,
    val urgentHighlights: List<MonthlyObligationUi> = emptyList(),
    val recentFlexibleMonth: List<PaymentRecordEntity> = emptyList(),
    val allFlexibleMonth: List<PaymentRecordEntity> = emptyList(),
    val allPayments: List<PaymentRecordEntity> = emptyList(),
    val filteredPayments: List<PaymentRecordEntity> = emptyList(),
    val historySearchQuery: String = "",
    val historyCategoryFilter: ObligationCategory? = null,
    val historyPeriodFilter: HistoryPeriodFilter = HistoryPeriodFilter.THIS_MONTH,
    val historyCustomRange: CustomDateRange? = null,
    val historyTypeFilter: HistoryTypeFilter = HistoryTypeFilter.ALL,
    val historyTotalPaid: Double = 0.0,
    val historyOnTimeRate: Int = 0,
    val historyScheduledCount: Int = 0,
    val historyGroupCards: List<HistoryGroupCardUi> = emptyList(),
    val selectedHistoryGroupKey: String? = null,
    val analytics: AnalyticsSnapshot = AnalyticsSnapshot(),
    val analyticsCustomRange: CustomDateRange? = null,
    val settings: AppSettings = AppSettings(),
    val upcomingAlerts: List<ScheduledAlertPreview> = emptyList()
) {
    val selectedGroupCard: GroupCardUi?
        get() = selectedGroupId?.let { id -> groupCards.firstOrNull { it.group.id == id } }

    val selectedHistoryGroupCard: HistoryGroupCardUi?
        get() = selectedHistoryGroupKey?.let { key -> historyGroupCards.firstOrNull { it.key == key } }
}

private data class FilterState(
    val selectedMonthOverride: YearMonthKey? = null,
    val selectedGroupId: Long? = null,
    val selectedHistoryGroupKey: String? = null,
    val historySearch: String = "",
    val historyCategory: ObligationCategory? = null,
    val historyPeriod: HistoryPeriodFilter = HistoryPeriodFilter.THIS_MONTH,
    val historyCustomRange: CustomDateRange? = null,
    val historyType: HistoryTypeFilter = HistoryTypeFilter.ALL,
    val analyticsPeriod: AnalyticsPeriod = AnalyticsPeriod.MONTHS_6,
    val analyticsCustomRange: CustomDateRange? = null
)

class MainViewModel(
    private val repository: ObligationsRepository
) : ViewModel() {

    private val filters = MutableStateFlow(FilterState())

    val uiState: StateFlow<AppUiState> = combine(
        repository.groupsFlow,
        repository.obligationsFlow,
        repository.paymentsFlow,
        repository.settingsFlow,
        filters
    ) { groups, obligations, payments, settings, filter ->
        buildState(groups, obligations, payments, settings, filter)
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = AppUiState()
        )

    init {
        viewModelScope.launch(Dispatchers.IO) {
            repository.ensureDefaultGroups()
            repository.syncAlarms()
        }
    }

    fun selectPreviousMonth() {
        val base = filters.value.selectedMonthOverride ?: uiState.value.selectedMonth
        filters.value = filters.value.copy(selectedMonthOverride = base.plusMonths(-1))
    }

    fun selectNextMonth() {
        val base = filters.value.selectedMonthOverride ?: uiState.value.selectedMonth
        filters.value = filters.value.copy(selectedMonthOverride = base.plusMonths(1))
    }

    fun selectCurrentMonth() {
        filters.value = filters.value.copy(selectedMonthOverride = null)
    }

    fun openGroup(groupId: Long) {
        filters.value = filters.value.copy(selectedGroupId = groupId)
    }

    fun closeGroup() {
        filters.value = filters.value.copy(selectedGroupId = null)
    }

    fun openHistoryGroup(groupKey: String) {
        filters.value = filters.value.copy(selectedHistoryGroupKey = groupKey)
    }

    fun closeHistoryGroup() {
        filters.value = filters.value.copy(selectedHistoryGroupKey = null)
    }

    fun setHistorySearch(query: String) {
        filters.value = filters.value.copy(historySearch = query)
    }

    fun setHistoryCategoryFilter(category: ObligationCategory?) {
        filters.value = filters.value.copy(historyCategory = category)
    }

    fun setHistoryPeriodFilter(period: HistoryPeriodFilter) {
        filters.value = filters.value.copy(historyPeriod = period)
    }

    fun setHistoryCustomRange(startMillis: Long, endMillis: Long) {
        val lo = DateUtils.normalizeToNoon(minOf(startMillis, endMillis))
        val hi = DateUtils.normalizeToNoon(maxOf(startMillis, endMillis))
        filters.value = filters.value.copy(
            historyPeriod = HistoryPeriodFilter.CUSTOM,
            historyCustomRange = CustomDateRange(lo, hi)
        )
    }

    fun setHistoryTypeFilter(type: HistoryTypeFilter) {
        filters.value = filters.value.copy(historyType = type)
    }

    fun setAnalyticsPeriod(period: AnalyticsPeriod) {
        filters.value = filters.value.copy(analyticsPeriod = period)
    }

    fun setAnalyticsCustomRange(startMillis: Long, endMillis: Long) {
        val lo = DateUtils.normalizeToNoon(minOf(startMillis, endMillis))
        val hi = DateUtils.normalizeToNoon(maxOf(startMillis, endMillis))
        filters.value = filters.value.copy(
            analyticsPeriod = AnalyticsPeriod.CUSTOM,
            analyticsCustomRange = CustomDateRange(lo, hi)
        )
    }

    fun saveGroup(group: ObligationGroupEntity) {
        viewModelScope.launch {
            repository.saveGroup(group)
        }
    }

    fun getGroupDeletionPreview(groupId: Long, onLoaded: (GroupDeletionPreview?) -> Unit) {
        viewModelScope.launch {
            val preview = repository.getGroupDeletionPreview(groupId)
            onLoaded(preview)
        }
    }

    fun deleteGroup(
        groupId: Long,
        keepPayments: Boolean = true,
        onDeleted: ((UndoDeleteSnapshot.GroupSnapshot) -> Unit)? = null
    ) {
        viewModelScope.launch {
            val current = filters.value
            val nextSelectedGroup = if (current.selectedGroupId == groupId) null else current.selectedGroupId
            val nextHistoryKey = if (current.selectedHistoryGroupKey == "group_$groupId") null else current.selectedHistoryGroupKey
            if (nextSelectedGroup != current.selectedGroupId || nextHistoryKey != current.selectedHistoryGroupKey) {
                filters.value = current.copy(
                    selectedGroupId = nextSelectedGroup,
                    selectedHistoryGroupKey = nextHistoryKey
                )
            }
            val snapshot = repository.deleteGroupWithSnapshot(groupId, keepPayments = keepPayments)
            if (snapshot != null) {
                onDeleted?.invoke(snapshot)
            }
        }
    }

    fun saveObligation(entity: ObligationEntity) {
        viewModelScope.launch {
            repository.saveObligation(entity)
        }
    }

    fun deleteObligation(
        id: Long,
        onDeleted: ((UndoDeleteSnapshot.ObligationSnapshot) -> Unit)? = null
    ) {
        viewModelScope.launch {
            val snapshot = repository.deleteObligationWithSnapshot(id)
            if (snapshot != null) {
                onDeleted?.invoke(snapshot)
            }
        }
    }

    fun recordPayment(record: PaymentRecordEntity) {
        viewModelScope.launch {
            repository.recordPayment(record)
        }
    }

    fun deletePayment(
        id: Long,
        onDeleted: ((UndoDeleteSnapshot.PaymentSnapshot) -> Unit)? = null
    ) {
        viewModelScope.launch {
            val snapshot = repository.deletePaymentWithSnapshot(id)
            if (snapshot != null) {
                onDeleted?.invoke(snapshot)
            }
        }
    }

    fun undoDelete(snapshot: UndoDeleteSnapshot, onRestored: (() -> Unit)? = null) {
        viewModelScope.launch {
            repository.restoreDeletedSnapshot(snapshot)
            onRestored?.invoke()
        }
    }

    fun exportBackupCsv(onReady: (String) -> Unit) {
        viewModelScope.launch {
            val csv = repository.exportBackupCsv()
            onReady(csv)
        }
    }

    fun restoreBackup(
        payload: BackupPayload,
        replaceExisting: Boolean,
        onComplete: () -> Unit
    ) {
        viewModelScope.launch {
            if (replaceExisting) {
                filters.value = filters.value.copy(
                    selectedGroupId = null,
                    selectedHistoryGroupKey = null
                )
            }
            repository.restoreBackup(payload, replaceExisting = replaceExisting)
            onComplete()
        }
    }

    fun unmarkPayment(obligationId: Long, periodYear: Int, periodMonth: Int) {
        viewModelScope.launch {
            repository.unmarkPaymentForPeriod(obligationId, periodYear, periodMonth)
        }
    }

    fun addCommonTemplates() {
        viewModelScope.launch {
            repository.addCommonTemplates()
        }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setNotificationsEnabled(enabled)
        }
    }

    fun toggleLeadDay(day: Int) {
        viewModelScope.launch {
            repository.toggleLeadDay(day)
        }
    }

    fun setReminderTime(hour: Int, minute: Int) {
        viewModelScope.launch {
            repository.setReminderTime(hour, minute)
        }
    }

    fun setCurrencySymbol(symbol: String) {
        viewModelScope.launch {
            repository.setCurrencySymbol(symbol)
        }
    }

    fun setMonthlyIncome(income: Double) {
        viewModelScope.launch {
            repository.setMonthlyIncome(income)
        }
    }

    fun setDarkModePref(pref: String) {
        viewModelScope.launch {
            repository.setDarkModePref(pref)
        }
    }

    fun setMonthStartDay(day: Int) {
        filters.value = filters.value.copy(selectedMonthOverride = null)
        viewModelScope.launch {
            repository.setMonthStartDay(day)
        }
    }

    fun setAppLockEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setAppLockEnabled(enabled)
        }
    }

    fun setBackupReminderEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setBackupReminderEnabled(enabled)
        }
    }

    fun recordBackupCompleted() {
        viewModelScope.launch {
            repository.recordBackupCompleted()
        }
    }

    fun mergeItemTitles(
        sourceTitles: List<String>,
        targetTitle: String,
        onDone: (Int) -> Unit = {}
    ) {
        viewModelScope.launch {
            val updated = repository.mergePaymentTitles(sourceTitles, targetTitle)
            onDone(updated)
        }
    }

    fun mergeItemTitlesWithSnapshot(
        sourceTitles: List<String>,
        targetTitle: String,
        onMerged: (UndoDeleteSnapshot.MergeTitlesSnapshot?) -> Unit
    ) {
        viewModelScope.launch {
            val snapshot = repository.mergePaymentTitlesWithSnapshot(sourceTitles, targetTitle)
            onMerged(snapshot)
        }
    }

    private fun buildState(
        groups: List<ObligationGroupEntity>,
        obligations: List<ObligationEntity>,
        payments: List<PaymentRecordEntity>,
        settings: AppSettings,
        filter: FilterState
    ): AppUiState {
        val todayNoon = DateUtils.todayNoonMillis()
        val monthStartDay = settings.monthStartDay
        val currentCycle = DateUtils.currentCycleKey(monthStartDay)
        val selectedYm = filter.selectedMonthOverride ?: currentCycle
        val cycleRange = DateUtils.cycleRange(selectedYm, monthStartDay, MonthCalcMode.CALENDAR)
        val groupMap = groups.associateBy { it.id }

        val scheduledPaymentsByOblId = payments
            .filter { !it.isFlexible && it.obligationId != null }
            .groupBy { it.obligationId!! }

        val flexiblePaymentsForSelectedMonth = payments
            .filter {
                it.isFlexible && cycleRange.contains(it.paidDateMillis)
            }
            .sortedByDescending { it.paidDateMillis }

        val monthlyItems = obligations.mapNotNull { obligation ->
            val calcMode = obligation.calcMode
            val occ = DateUtils.dueOccurrenceInRange(
                startYear = obligation.startYear,
                startMonth = obligation.startMonth,
                dueDayOfMonth = obligation.dueDayOfMonth,
                totalMonths = obligation.totalMonths,
                range = cycleRange,
                mode = calcMode
            ) ?: return@mapNotNull null

            val planMonthNumber = obligation.totalMonths?.let { occ.index + 1 }
            val dueMillis = occ.dueDateMillis
            val daysUntil = DateUtils.daysDiff(todayNoon, dueMillis)
            val payment = scheduledPaymentsByOblId[obligation.id].orEmpty().firstOrNull { p ->
                val sameDate = kotlin.math.abs(DateUtils.daysDiff(p.dueDateMillis, dueMillis)) <= 1
                if (calcMode == MonthCalcMode.FIXED_30) {
                    sameDate
                } else {
                    sameDate || (p.periodYear == occ.periodYear && p.periodMonth == occ.periodMonth)
                }
            }
            val maxLead = obligation.customLeadDays ?: settings.reminderLeadDays.maxOrNull() ?: 3

            val status = when {
                payment != null -> DueStatus.PAID
                daysUntil < 0 -> DueStatus.OVERDUE
                daysUntil <= max(maxLead, 3) -> DueStatus.DUE_SOON
                else -> DueStatus.UPCOMING
            }

            val isPayout = obligation.category == ObligationCategory.SAVINGS_CIRCLE.name &&
                obligation.payoutMonthIndex != null &&
                planMonthNumber == obligation.payoutMonthIndex

            MonthlyObligationUi(
                entity = obligation,
                group = groupMap[obligation.groupId],
                category = ObligationCategory.fromKey(obligation.category),
                dueDateMillis = dueMillis,
                daysUntilDue = daysUntil,
                payment = payment,
                status = status,
                planMonthNumber = planMonthNumber,
                isPayoutMonth = isPayout,
                effectiveLeadDays = maxLead,
                duePeriodYear = occ.periodYear,
                duePeriodMonth = occ.periodMonth
            )
        }.sortedWith(
            compareBy<MonthlyObligationUi> {
                when (it.status) {
                    DueStatus.OVERDUE -> 0
                    DueStatus.DUE_SOON -> 1
                    DueStatus.UPCOMING -> 2
                    DueStatus.PAID -> 3
                }
            }.thenBy { it.dueDateMillis }
        )

        val monthlyByGroup = monthlyItems.groupBy { it.entity.groupId }
        val totalByGroup = obligations.groupBy { it.groupId }
        val flexibleByGroup = flexiblePaymentsForSelectedMonth.groupBy { it.groupId ?: groups.firstOrNull()?.id }

        val groupCards = groups.map { group ->
            val items = monthlyByGroup[group.id].orEmpty()
            val flexItems = flexibleByGroup[group.id].orEmpty()
            val totalDue = items.sumOf { it.entity.amount }
            val totalPaid = items.sumOf { it.payment?.amountPaid ?: 0.0 }
            val remaining = items.filter { it.payment == null }.sumOf { it.entity.amount }
            val totalFlex = flexItems.sumOf { it.amountPaid }
            GroupCardUi(
                group = group,
                totalItemsCount = totalByGroup[group.id].orEmpty().size,
                activeMonthItemsCount = items.size,
                totalDueMonth = totalDue,
                totalPaidMonth = totalPaid,
                remainingMonth = remaining,
                paidCount = items.count { it.status == DueStatus.PAID },
                overdueCount = items.count { it.status == DueStatus.OVERDUE },
                dueSoonCount = items.count { it.status == DueStatus.DUE_SOON },
                items = items,
                flexibleExpenses = flexItems,
                totalFlexibleMonth = totalFlex
            )
        }

        val totalDueMonth = monthlyItems.sumOf { it.entity.amount }
        val totalPaidMonth = monthlyItems.sumOf { it.payment?.amountPaid ?: 0.0 }
        val totalFlexibleMonth = flexiblePaymentsForSelectedMonth.sumOf { it.amountPaid }
        val totalRemainingMonth = monthlyItems
            .filter { it.payment == null }
            .sumOf { it.entity.amount }
        val paidCountMonth = monthlyItems.count { it.status == DueStatus.PAID }
        val dueSoonCountMonth = monthlyItems.count { it.status == DueStatus.DUE_SOON }
        val overdueCountMonth = monthlyItems.count { it.status == DueStatus.OVERDUE }
        val urgentHighlights = monthlyItems
            .filter { it.status != DueStatus.PAID }
            .take(4)

        val query = filter.historySearch.trim().lowercase()
        val filteredPayments = payments.filter { record ->
            val typeOk = when (filter.historyType) {
                HistoryTypeFilter.ALL -> true
                HistoryTypeFilter.SCHEDULED -> !record.isFlexible
                HistoryTypeFilter.FLEXIBLE -> record.isFlexible
            }
            val catOk = filter.historyCategory == null ||
                ObligationCategory.fromKey(record.category) == filter.historyCategory
            // Cash-basis: attribute actual outgoing cash to the cycle of paidDateMillis
            val recordCycle = DateUtils.cycleKeyForDate(record.paidDateMillis, monthStartDay)
            val periodOk = when (filter.historyPeriod) {
                HistoryPeriodFilter.ALL -> true
                HistoryPeriodFilter.THIS_MONTH -> recordCycle == currentCycle
                HistoryPeriodFilter.LAST_3 -> recordCycle >= currentCycle.plusMonths(-2)
                HistoryPeriodFilter.LAST_6 -> recordCycle >= currentCycle.plusMonths(-5)
                HistoryPeriodFilter.CUSTOM ->
                    filter.historyCustomRange?.contains(record.paidDateMillis) ?: true
            }
            val searchOk = query.isEmpty() ||
                ArabicTextUtils.matches(record.obligationTitle, query) ||
                ArabicTextUtils.matches(record.notes, query)
            typeOk && catOk && periodOk && searchOk
        }
        val historyTotalPaid = filteredPayments.sumOf { it.amountPaid }
        val scheduledFiltered = filteredPayments.filter { !it.isFlexible }
        val historyOnTimeCount = scheduledFiltered.count {
            DateUtils.daysDiff(it.dueDateMillis, it.paidDateMillis) <= 0
        }
        val historyOnTimeRate = if (scheduledFiltered.isEmpty()) 0 else {
            ((historyOnTimeCount * 100.0) / scheduledFiltered.size).toInt()
        }

        val obligationsById = obligations.associateBy { it.id }
        val existingGroupIds = groups.map { it.id }.toSet()
        val paymentsByGroupId = mutableMapOf<Long?, MutableList<PaymentRecordEntity>>()
        filteredPayments.forEach { record ->
            val resolvedId = record.groupId ?: record.obligationId?.let { obligationsById[it]?.groupId }
            val bucketKey = if (resolvedId != null && resolvedId in existingGroupIds) resolvedId else null
            paymentsByGroupId.getOrPut(bucketKey) { mutableListOf() }.add(record)
        }

        fun buildHistoryCard(
            key: String,
            groupId: Long?,
            name: String,
            iconKey: String,
            colorValue: Long,
            items: List<PaymentRecordEntity>
        ): HistoryGroupCardUi {
            val sorted = items.sortedByDescending { it.paidDateMillis }
            val scheduled = sorted.filter { !it.isFlexible }
            val onTimePct = if (scheduled.isEmpty()) null else {
                val onTime = scheduled.count { DateUtils.daysDiff(it.dueDateMillis, it.paidDateMillis) <= 0 }
                ((onTime * 100.0) / scheduled.size).toInt()
            }
            return HistoryGroupCardUi(
                key = key,
                groupId = groupId,
                name = name,
                iconKey = iconKey,
                colorValue = colorValue,
                payments = sorted,
                totalPaid = sorted.sumOf { it.amountPaid },
                scheduledCount = scheduled.size,
                flexibleCount = sorted.size - scheduled.size,
                onTimeRatePercent = onTimePct
            )
        }

        val historyGroupCards = buildList {
            groups.forEach { group ->
                add(
                    buildHistoryCard(
                        key = "group_${group.id}",
                        groupId = group.id,
                        name = group.name,
                        iconKey = group.iconKey,
                        colorValue = group.colorValue,
                        items = paymentsByGroupId[group.id].orEmpty()
                    )
                )
            }
            val unassigned = paymentsByGroupId[null].orEmpty()
            if (unassigned.isNotEmpty()) {
                add(
                    buildHistoryCard(
                        key = "unassigned",
                        groupId = null,
                        name = "بنود أخرى",
                        iconKey = "wallet",
                        colorValue = 0xFF607D8B,
                        items = unassigned
                    )
                )
            }
        }

        val analytics = buildAnalytics(
            obligations = obligations,
            allPayments = payments,
            period = filter.analyticsPeriod,
            customRange = filter.analyticsCustomRange,
            currentCycle = currentCycle,
            monthStartDay = monthStartDay
        )
        val upcomingAlerts = ReminderScheduler.computeUpcomingAlerts(obligations, payments, settings)

        return AppUiState(
            selectedMonth = selectedYm,
            selectedCycleRange = cycleRange,
            selectedCycleLabel = cycleRange.labelArabic(monthStartDay),
            isCurrentCycle = selectedYm == currentCycle,
            groups = groups,
            groupCards = groupCards,
            selectedGroupId = filter.selectedGroupId,
            allObligationsCount = obligations.size + payments.count { it.isFlexible },
            monthlyItems = monthlyItems,
            totalDueMonth = totalDueMonth,
            totalPaidMonth = totalPaidMonth,
            totalFlexibleMonth = totalFlexibleMonth,
            totalCombinedMonth = totalDueMonth + totalFlexibleMonth,
            totalSpentOrPaidMonth = totalPaidMonth + totalFlexibleMonth,
            totalRemainingMonth = totalRemainingMonth,
            paidCountMonth = paidCountMonth,
            dueSoonCountMonth = dueSoonCountMonth,
            overdueCountMonth = overdueCountMonth,
            flexibleCountMonth = flexiblePaymentsForSelectedMonth.size,
            urgentHighlights = urgentHighlights,
            recentFlexibleMonth = flexiblePaymentsForSelectedMonth.take(4),
            allFlexibleMonth = flexiblePaymentsForSelectedMonth,
            allPayments = payments,
            filteredPayments = filteredPayments,
            historySearchQuery = filter.historySearch,
            historyCategoryFilter = filter.historyCategory,
            historyPeriodFilter = filter.historyPeriod,
            historyCustomRange = filter.historyCustomRange,
            historyTypeFilter = filter.historyType,
            historyTotalPaid = historyTotalPaid,
            historyOnTimeRate = historyOnTimeRate,
            historyScheduledCount = scheduledFiltered.size,
            historyGroupCards = historyGroupCards,
            selectedHistoryGroupKey = filter.selectedHistoryGroupKey,
            analytics = analytics,
            analyticsCustomRange = filter.analyticsCustomRange,
            settings = settings,
            upcomingAlerts = upcomingAlerts
        )
    }

    private fun buildAnalytics(
        obligations: List<ObligationEntity>,
        allPayments: List<PaymentRecordEntity>,
        period: AnalyticsPeriod,
        customRange: CustomDateRange?,
        currentCycle: YearMonthKey,
        monthStartDay: Int
    ): AnalyticsSnapshot {
        // Cash-basis: attribute actual outgoing cash to the cycle of paidDateMillis so Analytics matches Payments
        fun cycleOf(record: PaymentRecordEntity): YearMonthKey =
            DateUtils.cycleKeyForDate(record.paidDateMillis, monthStartDay)

        val scopedPayments = when (period) {
            AnalyticsPeriod.MONTHS_3 -> allPayments.filter {
                cycleOf(it) >= currentCycle.plusMonths(-2)
            }
            AnalyticsPeriod.MONTHS_6 -> allPayments.filter {
                cycleOf(it) >= currentCycle.plusMonths(-5)
            }
            AnalyticsPeriod.MONTHS_12 -> allPayments.filter {
                cycleOf(it) >= currentCycle.plusMonths(-11)
            }
            AnalyticsPeriod.ALL -> allPayments
            AnalyticsPeriod.CUSTOM ->
                if (customRange != null) allPayments.filter { customRange.contains(it.paidDateMillis) }
                else allPayments
        }

        val totalPaid = scopedPayments.sumOf { it.amountPaid }
        val scheduledPayments = scopedPayments.filter { !it.isFlexible }
        val flexiblePayments = scopedPayments.filter { it.isFlexible }
        val scheduledTotal = scheduledPayments.sumOf { it.amountPaid }
        val flexibleTotal = flexiblePayments.sumOf { it.amountPaid }

        val distinctMonths = scopedPayments
            .map {
                if (period == AnalyticsPeriod.CUSTOM) DateUtils.cycleKeyForDate(it.paidDateMillis, monthStartDay)
                else cycleOf(it)
            }
            .distinct()
        val monthlyAverage = if (distinctMonths.isEmpty()) 0.0 else totalPaid / distinctMonths.size

        // Punctuality is computed STRICTLY on scheduled due obligations (not everyday purchases)
        val diffs = scheduledPayments.map { DateUtils.daysDiff(it.dueDateMillis, it.paidDateMillis) }
        val onTimeOrEarly = diffs.count { it <= 0 }
        val late = diffs.count { it > 0 }
        val onTimeRate = if (diffs.isEmpty()) 0 else ((onTimeOrEarly * 100.0) / diffs.size).roundToInt()
        val avgDelay = if (diffs.isEmpty()) 0.0 else diffs.average()

        val monthKeys: List<YearMonthKey> = when (period) {
            AnalyticsPeriod.MONTHS_3 -> (2 downTo 0).map { currentCycle.plusMonths(-it) }
            AnalyticsPeriod.MONTHS_6 -> (5 downTo 0).map { currentCycle.plusMonths(-it) }
            AnalyticsPeriod.MONTHS_12 -> (11 downTo 0).map { currentCycle.plusMonths(-it) }
            AnalyticsPeriod.ALL -> {
                val minYm = scopedPayments
                    .minOfOrNull { cycleOf(it) }
                    ?: currentCycle
                val span = minYm.monthsBetween(currentCycle).coerceIn(0, 11)
                (span downTo 0).map { currentCycle.plusMonths(-it) }
            }
            AnalyticsPeriod.CUSTOM -> {
                if (customRange != null) {
                    val startCycle = DateUtils.cycleKeyForDate(customRange.startMillis, monthStartDay)
                    val endCycle = DateUtils.cycleKeyForDate(customRange.endMillis, monthStartDay)
                    val span = startCycle.monthsBetween(endCycle).coerceIn(0, 11)
                    (span downTo 0).map { endCycle.plusMonths(-it) }
                } else {
                    (5 downTo 0).map { currentCycle.plusMonths(-it) }
                }
            }
        }
        val paymentsByMonth = scopedPayments.groupBy {
            if (period == AnalyticsPeriod.CUSTOM) DateUtils.cycleKeyForDate(it.paidDateMillis, monthStartDay)
            else cycleOf(it)
        }
        val monthlySeries = monthKeys.map { ym ->
            val list = paymentsByMonth[ym].orEmpty()
            val label = DateUtils.cycleRange(ym, monthStartDay, MonthCalcMode.CALENDAR).shortLabelArabic(monthStartDay)
            MonthlyBarPoint(
                yearMonth = ym,
                label = label,
                totalPaid = list.sumOf { it.amountPaid },
                paymentCount = list.size
            )
        }

        val categorySlices = if (totalPaid <= 0.0) emptyList() else {
            scopedPayments
                .groupBy { ObligationCategory.fromKey(it.category) }
                .map { (cat, list) ->
                    val sum = list.sumOf { it.amountPaid }
                    CategorySlice(
                        category = cat,
                        amount = sum,
                        percentage = (sum / totalPaid).toFloat(),
                        count = list.size
                    )
                }
                .sortedByDescending { it.amount }
        }

        val groupedByTitle = scopedPayments.groupBy { it.obligationTitle }
        val rawTop = groupedByTitle.map { (title, list) ->
            Triple(
                title,
                ObligationCategory.fromKey(list.first().category),
                list.sumOf { it.amountPaid } to list.size
            )
        }.sortedByDescending { it.third.first }.take(5)
        val maxObl = rawTop.firstOrNull()?.third?.first ?: 1.0
        val topObligations = rawTop.map { (title, cat, pair) ->
            TopObligationStat(
                title = title,
                category = cat,
                totalPaid = pair.first,
                paymentsCount = pair.second,
                fractionOfMax = (pair.first / maxObl).toFloat().coerceIn(0f, 1f)
            )
        }

        val paymentsByOblId = allPayments
            .filter { !it.isFlexible && it.obligationId != null }
            .groupBy { it.obligationId!! }
        val installments = obligations
            .filter { it.category == ObligationCategory.INSTALLMENT.name && it.totalMonths != null }
            .map { entity ->
                val paidCount = paymentsByOblId[entity.id].orEmpty().size
                val total = entity.totalMonths ?: 0
                val remaining = (total - paidCount).coerceAtLeast(0)
                InstallmentSummaryItem(
                    entity = entity,
                    paidMonths = paidCount.coerceAtMost(total),
                    totalMonths = total,
                    remainingMonths = remaining,
                    remainingAmount = remaining * entity.amount,
                    payoutYearMonth = null
                )
            }
        val savingsCircles = obligations
            .filter { it.category == ObligationCategory.SAVINGS_CIRCLE.name && it.totalMonths != null }
            .map { entity ->
                val paidCount = paymentsByOblId[entity.id].orEmpty().size
                val total = entity.totalMonths ?: 0
                val remaining = (total - paidCount).coerceAtLeast(0)
                val payoutYm = entity.payoutMonthIndex?.let { idx ->
                    YearMonthKey(entity.startYear, entity.startMonth).plusMonths(idx - 1)
                }
                InstallmentSummaryItem(
                    entity = entity,
                    paidMonths = paidCount.coerceAtMost(total),
                    totalMonths = total,
                    remainingMonths = remaining,
                    remainingAmount = remaining * entity.amount,
                    payoutYearMonth = payoutYm
                )
            }

        val topCat = categorySlices.firstOrNull()?.category
        val topCategoryPayments = if (topCat == null) emptyList() else {
            scopedPayments
                .filter { ObligationCategory.fromKey(it.category) == topCat }
                .sortedByDescending { it.paidDateMillis }
        }

        val currentCycleTotalPaid = allPayments
            .filter { cycleOf(it) == currentCycle }
            .sumOf { it.amountPaid }
        val prevCycle = currentCycle.plusMonths(-1)
        val previousCycleTotalPaid = allPayments
            .filter { cycleOf(it) == prevCycle }
            .sumOf { it.amountPaid }
        val deltaPct = if (previousCycleTotalPaid > 0.0 && currentCycleTotalPaid > 0.0) {
            (((currentCycleTotalPaid - previousCycleTotalPaid) / previousCycleTotalPaid) * 100.0).roundToInt()
        } else null

        return AnalyticsSnapshot(
            period = period,
            customRangeLabel = if (period == AnalyticsPeriod.CUSTOM) customRange?.labelArabic() else null,
            totalPaid = totalPaid,
            scheduledTotal = scheduledTotal,
            flexibleTotal = flexibleTotal,
            monthlyAverage = monthlyAverage,
            activeMonthsCount = distinctMonths.size,
            paymentCount = scopedPayments.size,
            scheduledPaymentCount = scheduledPayments.size,
            onTimeOrEarlyCount = onTimeOrEarly,
            lateCount = late,
            onTimeRatePercent = onTimeRate,
            avgDelayDays = avgDelay,
            topCategory = topCat,
            topCategoryPayments = topCategoryPayments,
            scopedPayments = scopedPayments,
            currentCycleTotalPaid = currentCycleTotalPaid,
            previousCycleTotalPaid = previousCycleTotalPaid,
            currentCycleLabel = currentCycle.labelArabic(),
            previousCycleLabel = prevCycle.labelArabic(),
            monthOverMonthDeltaPercent = deltaPct,
            monthlySeries = monthlySeries,
            categorySlices = categorySlices,
            topObligations = topObligations,
            installments = installments,
            savingsCircles = savingsCircles,
            totalRemainingInstallments = installments.sumOf { it.remainingAmount }
        )
    }
}
