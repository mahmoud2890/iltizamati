package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ObligationGroupDao {
    @Query("SELECT * FROM obligation_groups ORDER BY sortOrder ASC, id ASC")
    fun observeAllGroups(): Flow<List<ObligationGroupEntity>>

    @Query("SELECT * FROM obligation_groups ORDER BY sortOrder ASC, id ASC")
    suspend fun getAllGroupsOnce(): List<ObligationGroupEntity>

    @Query("SELECT COUNT(*) FROM obligation_groups")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(group: ObligationGroupEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(groups: List<ObligationGroupEntity>)

    @Update
    suspend fun update(group: ObligationGroupEntity)

    @Query("DELETE FROM obligation_groups WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM obligation_groups")
    suspend fun deleteAll()
}
