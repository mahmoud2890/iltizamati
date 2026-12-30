package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ObligationDao {
    @Query("SELECT * FROM obligations WHERE isActive = 1 ORDER BY dueDayOfMonth ASC, id ASC")
    fun observeActiveObligations(): Flow<List<ObligationEntity>>

    @Query("SELECT * FROM obligations WHERE isActive = 1 ORDER BY dueDayOfMonth ASC, id ASC")
    suspend fun getActiveObligationsOnce(): List<ObligationEntity>

    @Query("SELECT * FROM obligations ORDER BY id ASC")
    suspend fun getAllObligationsOnce(): List<ObligationEntity>

    @Query("SELECT * FROM obligations WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ObligationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(obligation: ObligationEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(obligations: List<ObligationEntity>)

    @Update
    suspend fun update(obligation: ObligationEntity)

    @Query("DELETE FROM obligations WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM obligations")
    suspend fun deleteAll()
}
