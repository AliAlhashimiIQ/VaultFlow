package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val iconName: String,
    val colorHex: String,
    val isIncome: Boolean = false,
    val isDefault: Boolean = false,
    val sortOrder: Int = 0,
    /** Zero means no limit. */
    val monthlyLimit: Double = 0.0
)
