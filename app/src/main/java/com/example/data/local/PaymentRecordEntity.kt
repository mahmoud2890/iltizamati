package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

object PaymentEntryType {
    const val SCHEDULED = "SCHEDULED" // Paid bill / installment / ROSCA tied to a due date
    const val FLEXIBLE = "FLEXIBLE"   // Repeated everyday expense (food, drinks, groceries, etc.)
}

@Entity(tableName = "payment_records")
data class PaymentRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val obligationId: Long?,
    val groupId: Long? = null,
    val entryType: String = PaymentEntryType.SCHEDULED,
    val obligationTitle: String,
    val category: String,
    val amountPaid: Double,
    val expectedAmount: Double,
    val periodYear: Int,
    val periodMonth: Int,
    val dueDateMillis: Long,
    val paidDateMillis: Long,
    val paymentMethod: String,
    val notes: String = "",
    val receiptPath: String? = null,
    val createdAtMillis: Long = System.currentTimeMillis()
) {
    val isFlexible: Boolean
        get() = entryType == PaymentEntryType.FLEXIBLE
}
