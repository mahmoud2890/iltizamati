package com.example.data.repository

import android.content.Context
import androidx.room.withTransaction
import com.example.data.local.AppDatabase
import com.example.data.local.AppSettings
import com.example.data.local.ObligationEntity
import com.example.data.local.ObligationGroupEntity
import com.example.data.local.PaymentRecordEntity
import com.example.data.local.SettingsStore
import com.example.data.model.GroupIconOption
import com.example.data.model.ObligationCategory
import com.example.notifications.ReminderScheduler
import com.example.util.BackupManager
import com.example.util.BackupPayload
import com.example.util.DateUtils
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

data class GroupDeletionPreview(
    val group: ObligationGroupEntity,
    val obligationsCount: Int,
    val scheduledPaymentsCount: Int,
    val flexibleExpensesCount: Int,
    val totalPaidAmount: Double
) {
    val totalPaymentsCount: Int get() = scheduledPaymentsCount + flexibleExpensesCount
    val hasAnyContent: Boolean get() = obligationsCount > 0 || totalPaymentsCount > 0
}

sealed class UndoDeleteSnapshot {
    abstract val messageAr: String

    data class GroupSnapshot(
        val group: ObligationGroupEntity,
        val obligations: List<ObligationEntity>,
        val detachedPaymentsOriginal: List<PaymentRecordEntity>,
        val deletedPayments: List<PaymentRecordEntity>,
        val keptPayments: Boolean
    ) : UndoDeleteSnapshot() {
        override val messageAr: String
            get() = when {
                keptPayments && detachedPaymentsOriginal.isNotEmpty() ->
                    "تم حذف \"${group.name}\" مع حفظ مدفوعاته"
                !keptPayments && deletedPayments.isNotEmpty() ->
                    "تم حذف \"${group.name}\" ومدفوعاته"
                else -> "تم حذف المفتاح \"${group.name}\""
            }
    }

    data class ObligationSnapshot(
        val entity: ObligationEntity
    ) : UndoDeleteSnapshot() {
        override val messageAr: String
            get() = "تم حذف البند \"${entity.title}\""
    }

    data class PaymentSnapshot(
        val record: PaymentRecordEntity
    ) : UndoDeleteSnapshot() {
        override val messageAr: String
            get() = if (record.isFlexible) {
                "تم حذف المصروف \"${record.obligationTitle}\""
            } else {
                "تم حذف سجل دفع \"${record.obligationTitle}\""
            }
    }

    data class MergeTitlesSnapshot(
        val originalTitleById: Map<Long, String>,
        val targetTitle: String
    ) : UndoDeleteSnapshot() {
        override val messageAr: String
            get() = "تم توحيد المسميات إلى \"$targetTitle\" (${originalTitleById.size} دفعة)"
    }
}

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

    suspend fun getGroupDeletionPreview(groupId: Long): GroupDeletionPreview? {
        val group = groupDao.getAllGroupsOnce().firstOrNull { it.id == groupId } ?: return null
        val groupObligations = obligationDao.getAllObligationsOnce().filter { it.groupId == groupId }
        val oblIds = groupObligations.map { it.id }.toSet()
        val affectedPayments = paymentDao.getAllPaymentsOnce().filter {
            it.groupId == groupId || (it.obligationId != null && it.obligationId in oblIds)
        }
        val flexCount = affectedPayments.count { it.isFlexible }
        val schedCount = affectedPayments.size - flexCount
        return GroupDeletionPreview(
            group = group,
            obligationsCount = groupObligations.size,
            scheduledPaymentsCount = schedCount,
            flexibleExpensesCount = flexCount,
            totalPaidAmount = affectedPayments.sumOf { it.amountPaid }
        )
    }

    suspend fun deleteGroupWithSnapshot(
        groupId: Long,
        keepPayments: Boolean
    ): UndoDeleteSnapshot.GroupSnapshot? {
        val snapshot = db.withTransaction {
            val group = groupDao.getAllGroupsOnce().firstOrNull { it.id == groupId }
                ?: return@withTransaction null
            val groupObligations = obligationDao.getAllObligationsOnce().filter { it.groupId == groupId }
            val oblIds = groupObligations.map { it.id }.toSet()
            val affectedPayments = paymentDao.getAllPaymentsOnce().filter {
                it.groupId == groupId || (it.obligationId != null && it.obligationId in oblIds)
            }

            if (keepPayments) {
                affectedPayments.forEach { payment ->
                    if (payment.groupId != null) {
                        paymentDao.update(payment.copy(groupId = null))
                    }
                }
            } else {
                affectedPayments.forEach { payment ->
                    paymentDao.deleteById(payment.id)
                }
            }

            groupObligations.forEach { obligationDao.deleteById(it.id) }
            groupDao.deleteById(groupId)

            UndoDeleteSnapshot.GroupSnapshot(
                group = group,
                obligations = groupObligations,
                detachedPaymentsOriginal = if (keepPayments) affectedPayments else emptyList(),
                deletedPayments = if (!keepPayments) affectedPayments else emptyList(),
                keptPayments = keepPayments
            )
        }
        if (snapshot != null) syncAlarms()
        return snapshot
    }

    suspend fun deleteGroup(groupId: Long) {
        deleteGroupWithSnapshot(groupId, keepPayments = true)
    }

    suspend fun saveObligation(obligation: ObligationEntity) {
        if (obligation.id == 0L) {
            obligationDao.insert(obligation)
        } else {
            obligationDao.update(obligation)
        }
        syncAlarms()
    }

    suspend fun deleteObligationWithSnapshot(id: Long): UndoDeleteSnapshot.ObligationSnapshot? {
        val existing = obligationDao.getById(id) ?: return null
        obligationDao.deleteById(id)
        syncAlarms()
        return UndoDeleteSnapshot.ObligationSnapshot(existing)
    }

    suspend fun deleteObligation(id: Long) {
        deleteObligationWithSnapshot(id)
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

    suspend fun deletePaymentWithSnapshot(id: Long): UndoDeleteSnapshot.PaymentSnapshot? {
        val existing = paymentDao.getAllPaymentsOnce().firstOrNull { it.id == id } ?: return null
        paymentDao.deleteById(id)
        syncAlarms()
        return UndoDeleteSnapshot.PaymentSnapshot(existing)
    }

    suspend fun deletePayment(id: Long) {
        deletePaymentWithSnapshot(id)
    }

    suspend fun mergePaymentTitles(sourceTitles: List<String>, targetTitle: String): Int {
        return mergePaymentTitlesWithSnapshot(sourceTitles, targetTitle)?.originalTitleById?.size ?: 0
    }

    suspend fun mergePaymentTitlesWithSnapshot(
        sourceTitles: List<String>,
        targetTitle: String
    ): UndoDeleteSnapshot.MergeTitlesSnapshot? {
        val cleanedTarget = targetTitle.trim()
        val cleanedSources = sourceTitles
            .map { it.trim() }
            .filter { it.isNotEmpty() && it != cleanedTarget }
            .distinct()
        if (cleanedTarget.isEmpty() || cleanedSources.isEmpty()) return null

        val originalTitleById = db.withTransaction {
            val affected = paymentDao.getByTitles(cleanedSources)
            if (affected.isEmpty()) {
                emptyMap()
            } else {
                val map = affected.associate { it.id to it.obligationTitle }
                paymentDao.renameTitles(cleanedSources, cleanedTarget)
                map
            }
        }
        return if (originalTitleById.isEmpty()) {
            null
        } else {
            UndoDeleteSnapshot.MergeTitlesSnapshot(
                originalTitleById = originalTitleById,
                targetTitle = cleanedTarget
            )
        }
    }

    suspend fun restoreDeletedSnapshot(snapshot: UndoDeleteSnapshot) {
        db.withTransaction {
            when (snapshot) {
                is UndoDeleteSnapshot.GroupSnapshot -> {
                    groupDao.insert(snapshot.group)
                    if (snapshot.obligations.isNotEmpty()) {
                        obligationDao.insertAll(snapshot.obligations)
                    }
                    if (snapshot.keptPayments) {
                        if (snapshot.detachedPaymentsOriginal.isNotEmpty()) {
                            paymentDao.insertAll(snapshot.detachedPaymentsOriginal)
                        }
                    } else {
                        if (snapshot.deletedPayments.isNotEmpty()) {
                            paymentDao.insertAll(snapshot.deletedPayments)
                        }
                    }
                }

                is UndoDeleteSnapshot.ObligationSnapshot -> {
                    obligationDao.insert(snapshot.entity)
                }

                is UndoDeleteSnapshot.PaymentSnapshot -> {
                    paymentDao.insert(snapshot.record)
                }

                is UndoDeleteSnapshot.MergeTitlesSnapshot -> {
                    snapshot.originalTitleById.forEach { (id, originalTitle) ->
                        paymentDao.updateTitleById(id, originalTitle)
                    }
                }
            }
        }
        if (snapshot !is UndoDeleteSnapshot.MergeTitlesSnapshot) {
            syncAlarms()
        }
    }

    suspend fun exportBackupCsv(): String {
        val groups = groupDao.getAllGroupsOnce()
        val obligations = obligationDao.getAllObligationsOnce()
        val payments = paymentDao.getAllPaymentsOnce()
        val settings = settingsStore.getSettingsOnce()
        return BackupManager.exportToCsv(groups, obligations, payments, settings)
    }

    suspend fun restoreBackup(payload: BackupPayload, replaceExisting: Boolean) {
        db.withTransaction {
            if (replaceExisting) {
                paymentDao.deleteAll()
                obligationDao.deleteAll()
                groupDao.deleteAll()

                if (payload.groups.isNotEmpty()) {
                    groupDao.insertAll(payload.groups)
                } else {
                    ensureDefaultGroups()
                }
                if (payload.obligations.isNotEmpty()) {
                    obligationDao.insertAll(payload.obligations)
                }
                if (payload.payments.isNotEmpty()) {
                    paymentDao.insertAll(payload.payments)
                }
            } else {
                // Merge mode: remap IDs cleanly to avoid overwriting existing records
                val existingGroups = groupDao.getAllGroupsOnce()
                val existingGroupsByName = existingGroups.associateBy { it.name.trim() }.toMutableMap()
                val groupIdMap = mutableMapOf<Long, Long>()
                var nextOrder = existingGroups.size

                payload.groups.forEach { g ->
                    val match = existingGroupsByName[g.name.trim()]
                    if (match != null) {
                        groupIdMap[g.id] = match.id
                    } else {
                        val newId = groupDao.insert(g.copy(id = 0L, sortOrder = nextOrder++))
                        groupIdMap[g.id] = newId
                        existingGroupsByName[g.name.trim()] = g.copy(id = newId)
                    }
                }

                val fallbackGroupId = groupDao.getAllGroupsOnce().firstOrNull()?.id
                val obligationIdMap = mutableMapOf<Long, Long>()
                payload.obligations.forEach { o ->
                    val mappedGroupId = groupIdMap[o.groupId] ?: fallbackGroupId ?: o.groupId
                    val newOblId = obligationDao.insert(o.copy(id = 0L, groupId = mappedGroupId))
                    obligationIdMap[o.id] = newOblId
                }

                payload.payments.forEach { p ->
                    val mappedOblId = p.obligationId?.let { obligationIdMap[it] }
                    val mappedGroupId = p.groupId?.let { groupIdMap[it] }
                    paymentDao.insert(
                        p.copy(
                            id = 0L,
                            obligationId = mappedOblId,
                            groupId = mappedGroupId
                        )
                    )
                }
            }
        }
        if (replaceExisting && payload.settings != null) {
            settingsStore.applySettings(payload.settings)
        }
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

    suspend fun setAppLockEnabled(enabled: Boolean) {
        settingsStore.setAppLockEnabled(enabled)
    }

    suspend fun setBackupReminderEnabled(enabled: Boolean) {
        settingsStore.setBackupReminderEnabled(enabled)
    }

    suspend fun recordBackupCompleted(timestampMillis: Long = System.currentTimeMillis()) {
        settingsStore.setLastBackupTimestampMillis(timestampMillis)
    }

    suspend fun syncAlarms() {
        val obligations = obligationDao.getActiveObligationsOnce()
        val payments = paymentsFlow.first()
        val settings = settingsStore.getSettingsOnce()
        ReminderScheduler.rescheduleAll(context, obligations, payments, settings)
    }
}
