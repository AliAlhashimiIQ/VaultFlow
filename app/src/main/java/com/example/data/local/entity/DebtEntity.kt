package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/** Money between the user and one person. Kept apart from spending: lending is not an expense. */
@Entity(tableName = "debts")
data class DebtEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val person: String,
    val amount: Double,
    val paid: Double = 0.0,
    /** True: they owe the user. False: the user owes them. */
    val owedToMe: Boolean,
    val note: String = "",
    /** Epoch day, null when no date was agreed. */
    val dueDay: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val settledAt: Long? = null
) {
    val remaining: Double get() = (amount - paid).coerceAtLeast(0.0)
}
