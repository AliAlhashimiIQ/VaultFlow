package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entity.DebtEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface DebtDao {
    @Query("SELECT * FROM debts ORDER BY settledAt IS NOT NULL, dueDay IS NULL, dueDay ASC, createdAt DESC")
    fun observeAll(): Flow<List<DebtEntity>>

    @Query("SELECT * FROM debts")
    suspend fun getAll(): List<DebtEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(item: DebtEntity): Long

    @Update
    suspend fun update(item: DebtEntity)

    @Delete
    suspend fun delete(item: DebtEntity)

    @Query("DELETE FROM debts")
    suspend fun deleteAll()
}
