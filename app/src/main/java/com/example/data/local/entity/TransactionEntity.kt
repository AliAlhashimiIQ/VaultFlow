package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class TransactionType {
    EXPENSE,
    INCOME,
    /** Money moved into a goal. A negative amount is money taken back out. */
    SAVINGS_DEPOSIT
}

@Entity(tableName = "transactions")
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val amount: Double,
    val type: String, // EXPENSE, INCOME, SAVINGS_DEPOSIT
    val categoryId: Long,
    val categoryName: String,
    val categoryIcon: String,
    val categoryColor: String,
    val note: String = "",
    val savingsGoalId: Long? = null,
    val savingsGoalTitle: String? = null,
    val timestamp: Long = System.currentTimeMillis(),
    /** Set when a bill schedule logged this entry. */
    val recurringId: Long? = null,
    /** What was typed, when it was typed in the second currency. [amount] is always the main currency. */
    val originalAmount: Double? = null,
    val originalCurrency: String? = null
)
