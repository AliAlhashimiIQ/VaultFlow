package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "user_settings")
data class UserSettingsEntity(
    @PrimaryKey
    val id: Int = 1,
    val currencyCode: String = "IQD",
    val currencySymbol: String = "IQD",
    val monthlyBudget: Double = 0.0,
    val isSetupCompleted: Boolean = false,
    val themeMode: String = "SYSTEM", // SYSTEM, LIGHT, DARK
    val accentTheme: String = "LAPIS", // see Glaze
    /** Day of month the budget restarts, usually payday. */
    val cycleStartDay: Int = 1,
    /** Empty when unused. */
    val secondCurrency: String = "",
    /** How much of the main currency one unit of the second currency buys. */
    val secondRate: Double = 0.0,
    /** Epoch day the Pro trial started, zero before setup is finished. */
    val trialStartDay: Long = 0,
    val licenseCode: String = ""
)
