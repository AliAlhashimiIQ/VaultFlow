package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.local.dao.CategoryDao
import com.example.data.local.dao.DebtDao
import com.example.data.local.dao.RecurringDao
import com.example.data.local.dao.SavingsGoalDao
import com.example.data.local.dao.SettingsDao
import com.example.data.local.dao.TransactionDao
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.DebtEntity
import com.example.data.local.entity.RecurringEntity
import com.example.data.local.entity.SavingsGoalEntity
import com.example.data.local.entity.TransactionEntity
import com.example.data.local.entity.UserSettingsEntity

@Database(
    entities = [
        TransactionEntity::class,
        CategoryEntity::class,
        SavingsGoalEntity::class,
        UserSettingsEntity::class,
        RecurringEntity::class,
        DebtEntity::class
    ],
    version = 3,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun transactionDao(): TransactionDao
    abstract fun categoryDao(): CategoryDao
    abstract fun savingsGoalDao(): SavingsGoalDao
    abstract fun settingsDao(): SettingsDao
    abstract fun recurringDao(): RecurringDao
    abstract fun debtDao(): DebtDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "finance_tracker_db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                INSTANCE = instance
                instance
            }
        }

        // Migration from schema v1 to v2:
        // - Adds savingsGoalId and savingsGoalTitle columns to transactions table
        // - Creates savings_goals table
        // - Creates user_settings table
        // IMPORTANT: For any future schema changes, add a new Migration object here.
        // NEVER use fallbackToDestructiveMigration() — it wipes all user financial data.
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Add savings-related columns to transactions
                db.execSQL("ALTER TABLE transactions ADD COLUMN savingsGoalId INTEGER DEFAULT NULL")
                db.execSQL("ALTER TABLE transactions ADD COLUMN savingsGoalTitle TEXT DEFAULT NULL")

                // Create savings_goals table
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS savings_goals (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        title TEXT NOT NULL,
                        targetAmount REAL NOT NULL,
                        currentAmount REAL NOT NULL DEFAULT 0.0,
                        iconName TEXT NOT NULL DEFAULT 'savings',
                        colorHex TEXT NOT NULL DEFAULT '#34D399',
                        targetDate INTEGER,
                        isCompleted INTEGER NOT NULL DEFAULT 0,
                        createdAt INTEGER NOT NULL DEFAULT 0
                    )
                """.trimIndent())

                // Create user_settings table
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS user_settings (
                        id INTEGER PRIMARY KEY NOT NULL,
                        currencyCode TEXT NOT NULL DEFAULT 'IQD',
                        currencySymbol TEXT NOT NULL DEFAULT 'IQD',
                        monthlyBudget REAL NOT NULL DEFAULT 0.0,
                        isSetupCompleted INTEGER NOT NULL DEFAULT 1,
                        themeMode TEXT NOT NULL DEFAULT 'SYSTEM',
                        accentTheme TEXT NOT NULL DEFAULT 'INDIGO'
                    )
                """.trimIndent())
            }
        }

        // v2 to v3: bills, debts, category limits, second currency, payday and Pro.
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE transactions ADD COLUMN recurringId INTEGER DEFAULT NULL")
                db.execSQL("ALTER TABLE transactions ADD COLUMN originalAmount REAL DEFAULT NULL")
                db.execSQL("ALTER TABLE transactions ADD COLUMN originalCurrency TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE categories ADD COLUMN monthlyLimit REAL NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE user_settings ADD COLUMN cycleStartDay INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE user_settings ADD COLUMN secondCurrency TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE user_settings ADD COLUMN secondRate REAL NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE user_settings ADD COLUMN trialStartDay INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE user_settings ADD COLUMN licenseCode TEXT NOT NULL DEFAULT ''")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `recurring` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`title` TEXT NOT NULL, `amount` REAL NOT NULL, `isIncome` INTEGER NOT NULL, " +
                        "`categoryId` INTEGER NOT NULL, `frequency` TEXT NOT NULL, `nextDueDay` INTEGER NOT NULL, " +
                        "`anchorDay` INTEGER NOT NULL, `isActive` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `debts` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`person` TEXT NOT NULL, `amount` REAL NOT NULL, `paid` REAL NOT NULL, " +
                        "`owedToMe` INTEGER NOT NULL, `note` TEXT NOT NULL, `dueDay` INTEGER, " +
                        "`createdAt` INTEGER NOT NULL, `settledAt` INTEGER)"
                )
                // The new palette. Only categories still wearing their old default colour are repainted.
                DefaultCategories.recolor.forEach { (old, new) ->
                    db.execSQL("UPDATE categories SET colorHex = ? WHERE isDefault = 1 AND colorHex = ?", arrayOf(new, old))
                }
            }
        }
    }
}
