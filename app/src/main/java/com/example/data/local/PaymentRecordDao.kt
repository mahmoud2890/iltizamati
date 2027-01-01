package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface PaymentRecordDao {
    @Query("SELECT * FROM payment_records ORDER BY paidDateMillis DESC, id DESC")
    fun observeAllPayments(): Flow<List<PaymentRecordEntity>>

    @Query("SELECT * FROM payment_records ORDER BY paidDateMillis DESC, id DESC")
    suspend fun getAllPaymentsOnce(): List<PaymentRecordEntity>

    @Query("SELECT * FROM payment_records WHERE periodYear = :year AND periodMonth = :month")
    suspend fun getPaymentsForPeriod(year: Int, month: Int): List<PaymentRecordEntity>

    @Query(
        "SELECT * FROM payment_records WHERE obligationId = :obligationId " +
            "AND periodYear = :year AND periodMonth = :month LIMIT 1"
    )
    suspend fun findPayment(obligationId: Long, year: Int, month: Int): PaymentRecordEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(record: PaymentRecordEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(records: List<PaymentRecordEntity>)

    @Update
    suspend fun update(record: PaymentRecordEntity)

    @Query("DELETE FROM payment_records WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM payment_records")
    suspend fun deleteAll()

    @Query(
        "DELETE FROM payment_records WHERE obligationId = :obligationId " +
            "AND periodYear = :year AND periodMonth = :month"
    )
    suspend fun deleteForObligationPeriod(obligationId: Long, year: Int, month: Int)

    @Query("SELECT * FROM payment_records WHERE obligationTitle IN (:titles)")
    suspend fun getByTitles(titles: List<String>): List<PaymentRecordEntity>

    @Query("UPDATE payment_records SET obligationTitle = :targetTitle WHERE obligationTitle IN (:sourceTitles)")
    suspend fun renameTitles(sourceTitles: List<String>, targetTitle: String): Int

    @Query("UPDATE payment_records SET obligationTitle = :originalTitle WHERE id = :id")
    suspend fun updateTitleById(id: Long, originalTitle: String)
}
