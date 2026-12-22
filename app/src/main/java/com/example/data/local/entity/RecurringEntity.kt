package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/** A bill, subscription or salary that logs itself on its due date. */
@Entity(tableName = "recurring")
data class RecurringEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val title: String,
    val amount: Double,
    val isIncome: Boolean = false,
    val categoryId: Long,
    val frequency: String = "MONTHLY", // WEEKLY, MONTHLY, YEARLY
    /** Epoch day of the next entry. */
    val nextDueDay: Long,
    /** Day of month picked by the user, kept so short months do not shift later ones. */
    val anchorDay: Int,
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)
