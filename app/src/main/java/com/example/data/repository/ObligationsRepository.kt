package com.example.data.repository

import android.content.Context
import com.example.data.local.AppDatabase
import com.example.data.local.AppSettings
import com.example.data.local.ObligationEntity
import com.example.data.local.ObligationGroupEntity
import com.example.data.local.PaymentRecordEntity
import com.example.data.local.SettingsStore
import com.example.data.model.GroupIconOption
import com.example.data.model.MonthCalcMode
import com.example.data.model.ObligationCategory
import com.example.notifications.ReminderScheduler
import com.example.util.DateUtils
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

class ObligationsRepository(
    private val context: Context,
    private val db: AppDatabase,
    private val settingsStore: SettingsStore
) {
    private val groupDao = db.obligationGroupDao()
    private val obligationDao = db.obligationDao()
    private val paymentDao = db.paymentRecordDao()

    val groupsFlow: Flow<List<ObligationGroupEntity>> = groupDao.observeAllGroups()
    val obligationsFlow: Flow<List<ObligationEntity>> = obligationDao.observeActiveObligations()
    val paymentsFlow: Flow<List<PaymentRecordEntity>> = paymentDao.observeAllPayments()
    val settingsFlow: Flow<AppSettings> = settingsStore.settingsFlow

    suspend fun ensureDefaultGroups() {
        if (groupDao.count() > 0) return
        val defaults = listOf(
            ObligationGroupEntity(
                name = "مصاريف منزلية",
                iconKey = GroupIconOption.HOME.key,
                colorValue = 0xFF1E6F8C,
                defaultType = ObligationCategory.EXPENSE.name,
                sortOrder = 0,
                isSystem = true
            ),
            ObligationGroupEntity(
                name = "أقساط وفواتير",
                iconKey = GroupIconOption.RECEIPT.key,
                colorValue = 0xFF4E56A6,
                defaultType = ObligationCategory.INSTALLMENT.name,
                sortOrder = 1,
                isSystem = true
            ),
            ObligationGroupEntity(
                name = "جمعيات",
                iconKey = GroupIconOption.GROUPS.key,
                colorValue = 0xFFB87D14,
                defaultType = ObligationCategory.SAVINGS_CIRCLE.name,
                sortOrder = 2,
                isSystem = true
            ),
            ObligationGroupEntity(
                name = "مصاريف صيانات",
                iconKey = GroupIconOption.BUILD.key,
                colorValue = 0xFFB85A34,
                defaultType = ObligationCategory.EXPENSE.name,
                sortOrder = 3,
                isSystem = true
            ),
            ObligationGroupEntity(
                name = "تعليم وصحة",
                iconKey = GroupIconOption.HEALTH.key,
                colorValue = 0xFF16805A,
                defaultType = ObligationCategory.EXPENSE.name,
                sortOrder = 4,
                isSystem = true
            ),
            ObligationGroupEntity(
                name = "اشتراكات وأخرى",
                iconKey = GroupIconOption.SUBSCRIPTIONS.key,
                colorValue = 0xFF52606D,
                defaultType = ObligationCategory.OTHER.name,
                sortOrder = 5,
                isSystem = true
            )
        )
        groupDao.insertAll(defaults)
    }

    suspend fun saveGroup(group: ObligationGroupEntity) {
        if (group.id == 0L) {
            val nextOrder = groupDao.count()
            groupDao.insert(group.copy(sortOrder = nextOrder))
        } else {
            groupDao.update(group)
        }
    }

    suspend fun deleteGroup(groupId: Long) {
        val obligations = obligationDao.getActiveObligationsOnce().filter { it.groupId == groupId }
        obligations.forEach { obligationDao.deleteById(it.id) }
        groupDao.deleteById(groupId)
        syncAlarms()
    }

    suspend fun saveObligation(obligation: ObligationEntity) {
        if (obligation.id == 0L) {
            obligationDao.insert(obligation)
        } else {
            obligationDao.update(obligation)
        }
        syncAlarms()
    }

    suspend fun deleteObligation(id: Long) {
        obligationDao.deleteById(id)
        syncAlarms()
    }

    suspend fun recordPayment(record: PaymentRecordEntity) {
        if (record.id == 0L) {
            val existing = if (!record.isFlexible && record.obligationId != null) {
                paymentDao.findPayment(record.obligationId, record.periodYear, record.periodMonth)?.takeIf {
                    kotlin.math.abs(DateUtils.daysDiff(it.dueDateMillis, record.dueDateMillis)) <= 1
                }
            } else {
                null
            }
            if (existing != null) {
                paymentDao.update(record.copy(id = existing.id))
            } else {
                paymentDao.insert(record)
            }
        } else {
            paymentDao.update(record)
        }
        syncAlarms()
    }

    suspend fun deletePayment(id: Long) {
        paymentDao.deleteById(id)
        syncAlarms()
    }

    suspend fun unmarkPaymentForPeriod(obligationId: Long, year: Int, month: Int) {
        paymentDao.deleteForObligationPeriod(obligationId, year, month)
        syncAlarms()
    }

    suspend fun addCommonTemplates() {
        ensureDefaultGroups()
        val groups = groupDao.getAllGroupsOnce()
        val homeId = groups.firstOrNull { it.name.contains("منزلية") }?.id ?: groups.first().id
        val billsId = groups.firstOrNull { it.name.contains("أقساط") }?.id ?: groups.first().id
        val circleId = groups.firstOrNull { it.name.contains("جمعيات") }?.id ?: groups.first().id
        val maintId = groups.firstOrNull { it.name.contains("صيانات") }?.id ?: groups.first().id

        val ym = DateUtils.currentYearMonth()
        val templates = listOf(
            ObligationEntity(
                groupId = homeId,
                title = "إيجار الشقة",
                amount = 4500.0,
                category = ObligationCategory.EXPENSE.name,
                dueDayOfMonth = 1,
                startYear = ym.year,
                startMonth = ym.month,
                notes = "بند قابل للتعديل أو الحذف"
            ),
            ObligationEntity(
                groupId = homeId,
                title = "مصاريف كهرباء وغاز ومياه",
                amount = 750.0,
                category = ObligationCategory.EXPENSE.name,
                dueDayOfMonth = 10,
                startYear = ym.year,
                startMonth = ym.month
            ),
            ObligationEntity(
                groupId = billsId,
                title = "فاتورة الإنترنت المنزلي",
                amount = 350.0,
                category = ObligationCategory.EXPENSE.name,
                dueDayOfMonth = 15,
                startYear = ym.year,
                startMonth = ym.month
            ),
            ObligationEntity(
                groupId = billsId,
                title = "قسط شهري",
                amount = 2000.0,
                category = ObligationCategory.INSTALLMENT.name,
                dueDayOfMonth = 20,
                startYear = ym.year,
                startMonth = ym.month,
                totalMonths = 12
            ),
            ObligationEntity(
                groupId = circleId,
                title = "جمعية شهرية",
                amount = 1500.0,
                category = ObligationCategory.SAVINGS_CIRCLE.name,
                dueDayOfMonth = 25,
                startYear = ym.year,
                startMonth = ym.month,
                totalMonths = 10,
                payoutMonthIndex = 5,
                payoutAmount = 15000.0,
                notes = "دور القبض في الشهر الخامس"
            ),
            ObligationEntity(
                groupId = maintId,
                title = "صيانة دورية للسيارة أو المنزل",
                amount = 500.0,
                category = ObligationCategory.EXPENSE.name,
                dueDayOfMonth = 28,
                startYear = ym.year,
                startMonth = ym.month
            )
        )
        obligationDao.insertAll(templates)
        syncAlarms()
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        settingsStore.setNotificationsEnabled(enabled)
        syncAlarms()
    }

    suspend fun toggleLeadDay(day: Int) {
        settingsStore.toggleLeadDay(day)
        syncAlarms()
    }

    suspend fun setReminderTime(hour: Int, minute: Int) {
        settingsStore.setReminderTime(hour, minute)
        syncAlarms()
    }

    suspend fun setCurrencySymbol(symbol: String) {
        settingsStore.setCurrencySymbol(symbol)
        syncAlarms()
    }

    suspend fun setMonthlyIncome(income: Double) {
        settingsStore.setMonthlyIncome(income)
    }

    suspend fun setDarkModePref(pref: String) {
        settingsStore.setDarkModePref(pref)
    }

    suspend fun setMonthStartDay(day: Int) {
        settingsStore.setMonthStartDay(day)
        syncAlarms()
    }

    suspend fun setMonthCalcMode(mode: MonthCalcMode) {
        settingsStore.setMonthCalcMode(mode)
        syncAlarms()
    }

    suspend fun syncAlarms() {
        val obligations = obligationDao.getActiveObligationsOnce()
        val payments = paymentsFlow.first()
        val settings = settingsStore.getSettingsOnce()
        ReminderScheduler.rescheduleAll(context, obligations, payments, settings)
    }
}
