package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entity.TransactionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {
    @Query("SELECT * FROM transactions ORDER BY timestamp DESC, id DESC")
    fun getAllTransactions(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions ORDER BY timestamp DESC, id DESC")
    suspend fun getAll(): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE id = :id LIMIT 1")
    suspend fun getTransactionById(id: Long): TransactionEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertTransaction(transaction: TransactionEntity): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAllTransactions(transactions: List<TransactionEntity>)

    @Update
    suspend fun updateTransaction(transaction: TransactionEntity)

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteTransactionById(id: Long)

    @Query("UPDATE transactions SET categoryName = :name, categoryIcon = :icon, categoryColor = :color WHERE categoryId = :categoryId AND type != 'SAVINGS_DEPOSIT'")
    suspend fun updateCategoryInfo(categoryId: Long, name: String, icon: String, color: String)

    @Query("UPDATE transactions SET categoryId = :newId, categoryName = :name, categoryIcon = :icon, categoryColor = :color WHERE categoryId = :oldId AND type != 'SAVINGS_DEPOSIT'")
    suspend fun moveCategory(oldId: Long, newId: Long, name: String, icon: String, color: String)

    @Query("DELETE FROM transactions")
    suspend fun deleteAllTransactions()
}
