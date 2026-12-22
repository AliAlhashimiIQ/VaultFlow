package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.BackupData
import com.example.data.local.AppDatabase
import com.example.data.local.DefaultCategories
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.DebtEntity
import com.example.data.local.entity.RecurringEntity
import com.example.data.local.entity.SavingsGoalEntity
import com.example.data.local.entity.TransactionEntity
import com.example.data.local.entity.UserSettingsEntity
import com.example.domain.Frequency
import com.example.domain.Recurrence
import com.example.domain.toTimestamp
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

class FinanceRepository(private val database: AppDatabase) {
    private val transactionDao = database.transactionDao()
    private val categoryDao = database.categoryDao()
    private val goalDao = database.savingsGoalDao()
    private val settingsDao = database.settingsDao()
    private val recurringDao = database.recurringDao()
    private val debtDao = database.debtDao()

    val transactions: Flow<List<TransactionEntity>> = transactionDao.getAllTransactions()
    val categories: Flow<List<CategoryEntity>> = categoryDao.getAllCategories()
    val goals: Flow<List<SavingsGoalEntity>> = goalDao.getAllSavingsGoals()
    val recurring: Flow<List<RecurringEntity>> = recurringDao.observeAll()
    val debts: Flow<List<DebtEntity>> = debtDao.observeAll()
    val settings: Flow<UserSettingsEntity?> = settingsDao.getUserSettings()

    /** First launch. Runs in one transaction, so a killed process can never leave half a setup behind. */
    suspend fun ensureSeeded(arabic: Boolean) = database.withTransaction {
        if (settingsDao.getUserSettingsDirect() == null) settingsDao.saveUserSettings(UserSettingsEntity())
        if (categoryDao.getAll().isEmpty()) categoryDao.insertAllCategories(DefaultCategories.list(arabic))
    }

    /** Swaps the untouched default categories to the chosen language during setup, before anything uses them. */
    suspend fun relabelDefaults(arabic: Boolean) = database.withTransaction {
        if (transactionDao.getAll().isEmpty() && recurringDao.getAll().isEmpty()) {
            categoryDao.deleteAllCategories()
            categoryDao.insertAllCategories(DefaultCategories.list(arabic))
        }
    }

    // Transactions. A goal's balance is the sum of its deposits, so every write here keeps the two in step.

    suspend fun addTransaction(tx: TransactionEntity): Long = database.withTransaction {
        val id = transactionDao.insertTransaction(tx)
        applyToGoal(tx, 1)
        id
    }

    suspend fun updateTransaction(tx: TransactionEntity) = database.withTransaction {
        transactionDao.getTransactionById(tx.id)?.let { old ->
            applyToGoal(old, -1)
            transactionDao.updateTransaction(tx)
            applyToGoal(tx, 1)
        }
        Unit
    }

    suspend fun deleteTransaction(tx: TransactionEntity) = database.withTransaction {
        transactionDao.getTransactionById(tx.id)?.let { stored ->
            transactionDao.deleteTransactionById(stored.id)
            applyToGoal(stored, -1)
        }
        Unit
    }

    private suspend fun applyToGoal(tx: TransactionEntity, direction: Int) {
        if (tx.type == "SAVINGS_DEPOSIT" && tx.savingsGoalId != null) goalDao.changeBalance(tx.savingsGoalId, tx.amount * direction)
    }

    // Categories

    suspend fun addCategory(category: CategoryEntity): Long = categoryDao.insertCategory(category)

    suspend fun updateCategory(category: CategoryEntity) = database.withTransaction {
        categoryDao.updateCategory(category)
        transactionDao.updateCategoryInfo(category.id, category.name, category.iconName, category.colorHex)
    }

    /** Entries and bills move to [replacement], so nothing drops out of the reports. */
    suspend fun deleteCategory(category: CategoryEntity, replacement: CategoryEntity) = database.withTransaction {
        transactionDao.moveCategory(category.id, replacement.id, replacement.name, replacement.iconName, replacement.colorHex)
        recurringDao.getAll().filter { it.categoryId == category.id }.forEach { recurringDao.update(it.copy(categoryId = replacement.id)) }
        categoryDao.deleteCategory(category)
    }

    // Goals

    /** The balance starts at zero and the first deposit is an ordinary entry, so it is counted once. */
    suspend fun addGoal(goal: SavingsGoalEntity, firstDeposit: Double) = database.withTransaction {
        val id = goalDao.insertSavingsGoal(goal.copy(currentAmount = 0.0, isCompleted = false))
        if (firstDeposit > 0) addTransaction(depositEntry(goal.copy(id = id), firstDeposit))
        id
    }

    suspend fun updateGoal(goal: SavingsGoalEntity) =
        goalDao.updateSavingsGoal(goal.copy(isCompleted = goal.currentAmount >= goal.targetAmount))

    suspend fun deleteGoal(goal: SavingsGoalEntity) = goalDao.deleteSavingsGoal(goal)

    suspend fun moveIntoGoal(goal: SavingsGoalEntity, amount: Double): Long = addTransaction(depositEntry(goal, amount))

    private fun depositEntry(goal: SavingsGoalEntity, amount: Double) = TransactionEntity(
        amount = amount, type = "SAVINGS_DEPOSIT", categoryId = 0, categoryName = goal.title,
        categoryIcon = goal.iconName, categoryColor = goal.colorHex, savingsGoalId = goal.id, savingsGoalTitle = goal.title
    )

    // Bills

    suspend fun saveRecurring(item: RecurringEntity) {
        if (item.id == 0L) recurringDao.insert(item) else recurringDao.update(item)
    }

    suspend fun deleteRecurring(item: RecurringEntity) = recurringDao.delete(item)

    /** Logs everything that has come due and moves each schedule forward. Safe to call as often as you like. */
    suspend fun postDue(today: LocalDate): List<TransactionEntity> = database.withTransaction {
        val byId = categoryDao.getAll().associateBy { it.id }
        val posted = ArrayList<TransactionEntity>()
        recurringDao.getAll().filter { it.isActive && it.nextDueDay <= today.toEpochDay() }.forEach { item ->
            val frequency = item.frequencyOrMonthly()
            val category = byId[item.categoryId] ?: byId.values.firstOrNull { it.isIncome == item.isIncome }
            val dates = Recurrence.dueDates(LocalDate.ofEpochDay(item.nextDueDay), frequency, item.anchorDay, today)
            dates.forEach { due ->
                val tx = TransactionEntity(
                    amount = item.amount, type = if (item.isIncome) "INCOME" else "EXPENSE",
                    categoryId = category?.id ?: 0, categoryName = category?.name ?: item.title,
                    categoryIcon = category?.iconName ?: "receipt_long", categoryColor = category?.colorHex ?: "#5D687F",
                    note = item.title, timestamp = due.toTimestamp(today), recurringId = item.id
                )
                transactionDao.insertTransaction(tx)
                posted += tx
            }
            dates.lastOrNull()?.let { last ->
                recurringDao.update(item.copy(nextDueDay = Recurrence.next(last, frequency, item.anchorDay).toEpochDay()))
            }
        }
        posted
    }

    // Debts

    suspend fun saveDebt(item: DebtEntity) {
        if (item.id == 0L) debtDao.insert(item) else debtDao.update(item)
    }

    suspend fun deleteDebt(item: DebtEntity) = debtDao.delete(item)

    // Settings

    suspend fun currentSettings(): UserSettingsEntity = settingsDao.getUserSettingsDirect() ?: UserSettingsEntity()

    suspend fun editSettings(change: (UserSettingsEntity) -> UserSettingsEntity) = database.withTransaction {
        settingsDao.saveUserSettings(change(currentSettings()))
    }

    // Backup

    suspend fun snapshot(): BackupData = database.withTransaction {
        BackupData(transactionDao.getAll(), categoryDao.getAll(), goalDao.getAll(), recurringDao.getAll(), debtDao.getAll(), currentSettings())
    }

    suspend fun recurringNow(): List<RecurringEntity> = recurringDao.getAll()

    /** Replaces everything. Pro status and the trial belong to this phone, so they are kept. */
    suspend fun restore(data: BackupData, arabic: Boolean) = database.withTransaction {
        transactionDao.deleteAllTransactions()
        goalDao.deleteAllSavingsGoals()
        recurringDao.deleteAll()
        debtDao.deleteAll()
        if (data.categories.isNotEmpty()) categoryDao.deleteAllCategories()
        data.settings?.let { s ->
            val mine = currentSettings()
            settingsDao.saveUserSettings(s.copy(id = 1, trialStartDay = mine.trialStartDay, licenseCode = mine.licenseCode, isSetupCompleted = true))
        }
        merge(data)
        if (categoryDao.getAll().isEmpty()) categoryDao.insertAllCategories(DefaultCategories.list(arabic))
    }

    /**
     * Adds what is new. IDs in the file mean nothing here, so every link is remapped, and entries that
     * are already present (same moment, amount and category) are skipped. Returns how many were added.
     */
    suspend fun merge(data: BackupData): Int = database.withTransaction {
        val existingCategories = categoryDao.getAll()
        val categoryByName = existingCategories.associateBy { it.name.lowercase() to it.isIncome }.toMutableMap()
        val categoryIds = HashMap<Long, CategoryEntity>()
        suspend fun categoryFor(wanted: CategoryEntity): CategoryEntity =
            categoryByName.getOrPut(wanted.name.lowercase() to wanted.isIncome) {
                wanted.copy(id = 0).let { it.copy(id = categoryDao.insertCategory(it)) }
            }
        data.categories.forEach { categoryIds[it.id] = categoryFor(it) }

        val goalByTitle = goalDao.getAll().associateBy { it.title.lowercase() }
        val goalIds = HashMap<Long, Long>()
        val untouchedGoals = HashSet<Long>()
        data.goals.forEach { goal ->
            val known = goalByTitle[goal.title.lowercase()]
            goalIds[goal.id] = if (known != null) {
                untouchedGoals += known.id
                known.id
            } else goalDao.insertSavingsGoal(goal.copy(id = 0))
        }

        val knownBills = recurringDao.getAll().associateBy { it.title.lowercase() to it.amount }
        val billIds = HashMap<Long, Long>()
        data.recurring.forEach { item ->
            billIds[item.id] = knownBills[item.title.lowercase() to item.amount]?.id
                ?: recurringDao.insert(item.copy(id = 0, categoryId = categoryIds[item.categoryId]?.id ?: item.categoryId))
        }

        val knownDebts = debtDao.getAll().map { Triple(it.person.lowercase(), it.amount, it.createdAt) }.toSet()
        data.debts.filterNot { Triple(it.person.lowercase(), it.amount, it.createdAt) in knownDebts }.forEach { debtDao.insert(it.copy(id = 0)) }

        fun key(tx: TransactionEntity) = listOf(tx.timestamp / 60_000, tx.amount, tx.type, tx.note)
        val seen = transactionDao.getAll().map { key(it) }.toSet()
        val fresh = data.transactions.filterNot { key(it) in seen }
        fresh.forEach { tx ->
            if (tx.type == "SAVINGS_DEPOSIT") {
                val goalId = tx.savingsGoalId?.let { goalIds[it] }
                val row = tx.copy(id = 0, savingsGoalId = goalId, recurringId = null)
                transactionDao.insertTransaction(row)
                // A goal that came with the file already has its balance. One that was here does not.
                if (goalId in untouchedGoals) applyToGoal(row, 1)
            } else {
                val isIncome = tx.type == "INCOME"
                val category = categoryIds[tx.categoryId]?.takeIf { it.isIncome == isIncome } ?: categoryFor(
                    CategoryEntity(name = tx.categoryName, iconName = tx.categoryIcon, colorHex = tx.categoryColor, isIncome = isIncome, sortOrder = 100)
                )
                transactionDao.insertTransaction(
                    tx.copy(
                        id = 0, categoryId = category.id, categoryName = category.name, categoryIcon = category.iconName,
                        categoryColor = category.colorHex, recurringId = tx.recurringId?.let { billIds[it] }
                    )
                )
            }
        }
        fresh.size
    }

    /** Erases entries, goals, bills and debts. Settings, language and Pro stay. */
    suspend fun eraseEverything(arabic: Boolean) = database.withTransaction {
        transactionDao.deleteAllTransactions()
        goalDao.deleteAllSavingsGoals()
        recurringDao.deleteAll()
        debtDao.deleteAll()
        categoryDao.deleteAllCategories()
        categoryDao.insertAllCategories(DefaultCategories.list(arabic))
    }
}

fun RecurringEntity.frequencyOrMonthly(): Frequency = Frequency.entries.firstOrNull { it.name == frequency } ?: Frequency.MONTHLY
