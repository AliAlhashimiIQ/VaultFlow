package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.Backup
import com.example.data.local.AppDatabase
import com.example.data.local.entity.DebtEntity
import com.example.data.local.entity.RecurringEntity
import com.example.data.local.entity.SavingsGoalEntity
import com.example.data.local.entity.TransactionEntity
import com.example.data.repository.FinanceRepository
import com.example.domain.toLocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
class DataTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private lateinit var db: AppDatabase
    private lateinit var repo: FinanceRepository

    @Before fun open() {
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        repo = FinanceRepository(db)
        runBlocking { repo.ensureSeeded(false) }
    }

    @After fun close() = db.close()

    private fun entry(amount: Double, note: String = "", type: String = "EXPENSE", name: String = "Food", at: Long = 1_780_000_000_000L) =
        TransactionEntity(amount = amount, type = type, categoryId = 1, categoryName = name, categoryIcon = "fastfood", categoryColor = "#B34F26", note = note, timestamp = at)

    private suspend fun goal() = repo.goals.first().single()

    @Test fun goalBalanceAlwaysMatchesItsDeposits() = runBlocking {
        repo.addGoal(SavingsGoalEntity(title = "Laptop", targetAmount = 1000.0), firstDeposit = 200.0)
        assertEquals("first deposit counts once", 200.0, goal().currentAmount, 0.0)
        repo.moveIntoGoal(goal(), 300.0)
        repo.moveIntoGoal(goal(), -50.0)
        assertEquals(450.0, goal().currentAmount, 0.0)

        val deposit = repo.transactions.first().first { it.amount == 300.0 }
        repo.updateTransaction(deposit.copy(amount = 100.0))
        assertEquals(250.0, goal().currentAmount, 0.0)
        repo.deleteTransaction(deposit)
        assertEquals(150.0, goal().currentAmount, 0.0)
        repo.addTransaction(deposit.copy(amount = 100.0))
        assertEquals("undo puts it back", 250.0, goal().currentAmount, 0.0)
    }

    @Test fun dueBillsAreLoggedOncePerDate() = runBlocking {
        val today = LocalDate.of(2026, 6, 15)
        val bills = db.categoryDao().getAll().first { it.name == "Bills" }
        repo.saveRecurring(RecurringEntity(title = "Rent", amount = 500.0, categoryId = bills.id, nextDueDay = LocalDate.of(2026, 4, 15).toEpochDay(), anchorDay = 15))
        assertEquals(3, repo.postDue(today).size)
        assertEquals("running again adds nothing", 0, repo.postDue(today).size)
        assertEquals(LocalDate.of(2026, 7, 15).toEpochDay(), repo.recurringNow().single().nextDueDay)
        assertEquals(listOf(4, 5, 6), repo.transactions.first().map { it.timestamp.toLocalDate().monthValue }.sorted())
    }

    @Test fun deletingACategoryKeepsItsEntries() = runBlocking {
        val all = db.categoryDao().getAll()
        val food = all.first { it.name == "Food" }
        val other = all.first { it.name == "Other" }
        repo.addTransaction(entry(10.0).copy(categoryId = food.id))
        repo.deleteCategory(food, other)
        assertEquals("Other", repo.transactions.first().single().categoryName)
    }

    @Test fun backupComesBackWhole() = runBlocking {
        repo.addGoal(SavingsGoalEntity(title = "Trip", targetAmount = 900.0), 120.0)
        repo.addTransaction(entry(12.5, "شاي, \"كباب\"\nوخبز"))
        repo.saveDebt(DebtEntity(person = "Ahmed", amount = 40.0, paid = 10.0, owedToMe = true))
        repo.saveRecurring(RecurringEntity(title = "Net", amount = 30.0, categoryId = 1, nextDueDay = 30000, anchorDay = 5))
        repo.editSettings { it.copy(monthlyBudget = 777.0, trialStartDay = 9, isSetupCompleted = true) }
        val before = repo.snapshot()
        val text = Backup.toJson(before)

        repo.eraseEverything(false)
        repo.restore(Backup.parse(text), false)
        val after = repo.snapshot()
        assertEquals(before.transactions.map { listOf(it.amount, it.note, it.type, it.timestamp) }, after.transactions.map { listOf(it.amount, it.note, it.type, it.timestamp) })
        assertEquals(120.0, after.goals.single().currentAmount, 0.0)
        assertEquals("deposit still points at its goal", after.goals.single().id, after.transactions.first { it.type == "SAVINGS_DEPOSIT" }.savingsGoalId)
        assertEquals(30.0, after.debts.single().remaining, 0.0)
        assertEquals("Net", after.recurring.single().title)
        assertEquals(777.0, after.settings!!.monthlyBudget, 0.0)
        assertEquals("the trial does not restart", 9L, after.settings!!.trialStartDay)

        assertEquals("importing the same file twice adds nothing", 0, repo.merge(Backup.parse(text)))
        assertEquals(before.transactions.size, repo.snapshot().transactions.size)
        assertEquals(120.0, repo.snapshot().goals.single().currentAmount, 0.0)
    }

    @Test fun mergingDoesNotTouchAGoalThatHappensToShareAnId() = runBlocking {
        repo.addGoal(SavingsGoalEntity(title = "Mine", targetAmount = 100.0), 60.0)
        repo.merge(Backup.parse("""{"savingsGoals":[{"id":${goal().id},"title":"Theirs","targetAmount":5,"currentAmount":1}],"transactions":[]}"""))
        val goals = repo.goals.first().associateBy { it.title }
        assertEquals(60.0, goals.getValue("Mine").currentAmount, 0.0)
        assertEquals(1.0, goals.getValue("Theirs").currentAmount, 0.0)
    }

    @Test fun csvRoundTripAndForeignFiles() {
        val csv = Backup.toCsv(listOf(entry(1500.0, "a, \"b\"\nc"), entry(20.0, "=1+1", "INCOME", "Salary")))
        val back = Backup.parse(csv).transactions
        assertEquals("a, \"b\"\nc", back[0].note)
        assertEquals("'=1+1", back[1].note)
        assertEquals("INCOME", back[1].type)

        val dayFirst = Backup.parse("Date;Amount;Category\n03/04/2026;5;Food\n25/04/2026;6;Food").transactions
        assertEquals(listOf(4, 4), dayFirst.map { it.timestamp.toLocalDate().monthValue })
        val monthFirst = Backup.parse("Date,Amount\n03/04/2026,5\n04/25/2026,6\nrubbish,7").also { assertEquals(1, it.skippedRows) }.transactions
        assertEquals(2, monthFirst.size)
        assertThrows(IllegalArgumentException::class.java) { Backup.parse("just some text") }
    }

    /** Builds a real version 2 file from the committed schema, then lets Room upgrade and validate it. */
    @Test fun versionOneUsersKeepTheirData() = runBlocking {
        val name = "upgrade_test"
        context.deleteDatabase(name)
        val file = context.getDatabasePath(name).apply { parentFile!!.mkdirs() }
        val schema = JSONObject(File("schemas/com.example.data.local.AppDatabase/2.json").readText()).getJSONObject("database")
        SQLiteDatabase.openOrCreateDatabase(file, null).use { old ->
            val entities = schema.getJSONArray("entities")
            for (i in 0 until entities.length()) entities.getJSONObject(i).let { old.execSQL(it.getString("createSql").replace("\${TABLE_NAME}", it.getString("tableName"))) }
            old.execSQL("INSERT INTO categories (id,name,iconName,colorHex,isIncome,isDefault,sortOrder) VALUES (1,'Food','fastfood','#FACC15',0,1,1),(2,'Mine','pets','#FACC15',0,0,2)")
            old.execSQL("INSERT INTO transactions (id,amount,type,categoryId,categoryName,categoryIcon,categoryColor,note,timestamp) VALUES (1,2500,'EXPENSE',1,'Food','fastfood','#FACC15','kebab',1700000000000)")
            old.execSQL("INSERT INTO savings_goals (id,title,targetAmount,currentAmount,iconName,colorHex,isCompleted,createdAt) VALUES (1,'Car',100,40,'savings','#34D399',0,0)")
            old.execSQL("INSERT INTO user_settings (id,currencyCode,currencySymbol,monthlyBudget,isSetupCompleted,themeMode,accentTheme) VALUES (1,'IQD','IQD',150000,1,'DARK','EMERALD')")
            old.version = 2
        }
        val upgraded = Room.databaseBuilder(context, AppDatabase::class.java, name).addMigrations(AppDatabase.MIGRATION_1_2, AppDatabase.MIGRATION_2_3).build()
        val data = FinanceRepository(upgraded).snapshot()
        assertEquals("kebab", data.transactions.single().note)
        assertEquals(40.0, data.goals.single().currentAmount, 0.0)
        assertNotNull(data.settings)
        assertTrue(data.settings!!.isSetupCompleted)
        assertEquals(1, data.settings!!.cycleStartDay)
        assertEquals("only untouched defaults are repainted", listOf("#8F5C0F", "#FACC15"), data.categories.sortedBy { it.id }.map { it.colorHex })
        upgraded.close()
    }
}
