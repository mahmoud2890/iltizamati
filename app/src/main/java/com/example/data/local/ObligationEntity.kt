package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.model.MonthCalcMode

@Entity(tableName = "obligations")
data class ObligationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val groupId: Long = 1L,
    val title: String,
    val amount: Double,
    val category: String,
    val dueDayOfMonth: Int,
    val startYear: Int,
    val startMonth: Int,
    val totalMonths: Int? = null,
    val payoutMonthIndex: Int? = null,
    val payoutAmount: Double? = null,
    val reminderEnabled: Boolean = true,
    val customLeadDays: Int? = null,
    val recurrenceMode: String = MonthCalcMode.CALENDAR.name,
    val notes: String = "",
    val isActive: Boolean = true,
    val createdAtMillis: Long = System.currentTimeMillis()
) {
    val calcMode: MonthCalcMode
        get() = MonthCalcMode.fromKey(recurrenceMode)
}
