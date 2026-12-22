package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entity.RecurringEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface RecurringDao {
    @Query("SELECT * FROM recurring ORDER BY nextDueDay ASC, id ASC")
    fun observeAll(): Flow<List<RecurringEntity>>

    @Query("SELECT * FROM recurring ORDER BY nextDueDay ASC, id ASC")
    suspend fun getAll(): List<RecurringEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(item: RecurringEntity): Long

    @Update
    suspend fun update(item: RecurringEntity)

    @Delete
    suspend fun delete(item: RecurringEntity)

    @Query("DELETE FROM recurring")
    suspend fun deleteAll()
}
