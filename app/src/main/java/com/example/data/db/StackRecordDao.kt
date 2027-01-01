package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface StackRecordDao {
    @Query("SELECT * FROM stack_records ORDER BY createdAtMs DESC")
    fun observeAll(): Flow<List<StackRecordEntity>>

    @Query("SELECT * FROM stack_records WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): StackRecordEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(record: StackRecordEntity): Long

    @Query("DELETE FROM stack_records WHERE id = :id")
    suspend fun deleteById(id: Long)
}
