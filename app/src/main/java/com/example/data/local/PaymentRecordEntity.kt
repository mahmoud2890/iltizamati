package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "payment_records")
data class PaymentRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val obligationId: Long?,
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
    val createdAtMillis: Long = System.currentTimeMillis()
)
