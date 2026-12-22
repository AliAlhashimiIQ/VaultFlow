package com.example.ui.viewmodel

import android.annotation.SuppressLint
import android.app.Activity
import android.app.Application
import android.net.Uri
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.data.Backup
import com.example.data.BackupData
import com.example.data.dailyPlan
import com.example.data.local.AppDatabase
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.DebtEntity
import com.example.data.local.entity.RecurringEntity
import com.example.data.local.entity.SavingsGoalEntity
import com.example.data.local.entity.TransactionEntity
import com.example.data.local.entity.UserSettingsEntity
import com.example.data.repository.FinanceRepository
import com.example.domain.Cycle
import com.example.domain.DailyPlan
import com.example.domain.Insights
import com.example.domain.License
import com.example.domain.MonthReport
import com.example.domain.ProStatus
import com.example.prefs.AppPrefs
import com.example.prefs.isArabic
import com.example.pro.ProOffer
import com.example.pro.createProStore
import com.example.widget.TodayWidget
import com.example.work.DailyWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

data class VaultState(
    val settings: UserSettingsEntity,
    val transactions: List<TransactionEntity>,
    val categories: List<CategoryEntity>,
    val goals: List<SavingsGoalEntity>,
    val recurring: List<RecurringEntity>,
    val debts: List<DebtEntity>,
    val today: LocalDate,
    val plan: DailyPlan,
    val pro: ProStatus
) {
    val code: String get() = settings.currencyCode

    /** Most used first, so the keypad shows the right eight without any setup. */
    val categoriesByUse: List<CategoryEntity> by lazy {
        val since = System.currentTimeMillis() - 90L * 24 * 60 * 60 * 1000
        val uses = transactions.asSequence().filter { it.timestamp > since && it.recurringId == null }.groupingBy { it.categoryId }.eachCount()
        categories.sortedWith(compareByDescending<CategoryEntity> { uses[it.id] ?: 0 }.thenBy { it.sortOrder })
    }
}

/** One-off results the screen shows in a snackbar. */
sealed interface Event {
    data class Logged(val tx: TransactionEntity) : Event
    data class Deleted(val tx: TransactionEntity) : Event
    data class Imported(val added: Int, val skipped: Int) : Event
    data object ImportFailed : Event
    data object BackupSaved : Event
    data object BackupFailed : Event
    data object CodeAccepted : Event
}

@OptIn(FlowPreview::class)
class VaultViewModel(private val app: Application) : AndroidViewModel(app) {
    private val repository = FinanceRepository(AppDatabase.getInstance(app))
    val prefs = AppPrefs(app)
    private val store = createProStore(app)

    private val today = MutableStateFlow(LocalDate.now())
    private val events = Channel<Event>(Channel.BUFFERED)
    val eventFlow = events.receiveAsFlow()

    val offers = store.offers
    val usesCodes: Boolean = store.usesCodes

    @get:SuppressLint("HardwareIds") // Only ever hashed, shown to the user, and never sent anywhere by the app.
    val appId: String by lazy { License.appId(Settings.Secure.getString(app.contentResolver, Settings.Secure.ANDROID_ID) ?: "none") }

    private data class Money5(
        val transactions: List<TransactionEntity>, val categories: List<CategoryEntity>, val goals: List<SavingsGoalEntity>,
        val recurring: List<RecurringEntity>, val debts: List<DebtEntity>
    )

    /** Null only until the database has answered for the first time. */
    val state: StateFlow<VaultState?> = combine(
        combine(repository.transactions, repository.categories, repository.goals, repository.recurring, repository.debts, ::Money5),
        repository.settings, today, store.owned
    ) { money, settings, today, owned ->
        settings?.let {
            val licensed = usesCodes && it.licenseCode.isNotEmpty() && License.isValid(it.licenseCode, appId, BuildConfig.LICENSE_PUBLIC_KEY)
            VaultState(
                settings = it, transactions = money.transactions, categories = money.categories, goals = money.goals,
                recurring = money.recurring, debts = money.debts, today = today,
                plan = dailyPlan(it, money.transactions, money.recurring, today),
                pro = ProStatus.of(owned || licensed, it.trialStartDay, today)
            )
        }
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Months back from the current one. Zero is this month. */
    val reportOffset = MutableStateFlow(0)
    val report: StateFlow<MonthReport?> = combine(state, reportOffset) { state, offset ->
        state?.let {
            var cycle = Cycle.containing(it.today, it.settings.cycleStartDay)
            repeat(offset) { _ -> cycle = cycle.previous(it.settings.cycleStartDay) }
            Insights.report(it.transactions, it.categories, cycle, it.settings.cycleStartDay, it.today)
        }
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    init {
        viewModelScope.launch {
            repository.ensureSeeded(AppPrefs.localized(app).isArabic)
            repository.postDue(LocalDate.now())
            if (repository.currentSettings().isSetupCompleted) {
                // People who already used the app before Pro existed get the full trial too.
                repository.editSettings { if (it.trialStartDay == 0L) it.copy(trialStartDay = LocalDate.now().toEpochDay()) else it }
                DailyWorker.schedule(app)
            }
            state.debounce(400).collect { if (it != null) withContext(Dispatchers.IO) { TodayWidget.refresh(app) } }
        }
    }

    /** Called whenever the app comes to the front: the date may have changed while it was away. */
    fun onResume() {
        store.connect()
        if (today.value != LocalDate.now()) {
            today.value = LocalDate.now()
            viewModelScope.launch { repository.postDue(LocalDate.now()) }
        }
    }

    private fun run(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }

    // Setup

    fun relabelDefaults(arabic: Boolean) = run { repository.relabelDefaults(arabic) }

    fun finishSetup(currency: String, budget: Double, startDay: Int) = run {
        repository.editSettings {
            it.copy(
                currencyCode = currency, currencySymbol = currency, monthlyBudget = budget, cycleStartDay = startDay,
                isSetupCompleted = true, trialStartDay = if (it.trialStartDay == 0L) LocalDate.now().toEpochDay() else it.trialStartDay
            )
        }
        DailyWorker.schedule(app)
    }

    // Entries

    fun log(tx: TransactionEntity) = run { events.send(Event.Logged(tx.copy(id = repository.addTransaction(tx)))) }
    fun update(tx: TransactionEntity) = run { repository.updateTransaction(tx) }
    fun delete(tx: TransactionEntity) = run {
        repository.deleteTransaction(tx)
        events.send(Event.Deleted(tx))
    }
    fun undoLog(tx: TransactionEntity) = run { repository.deleteTransaction(tx) }
    fun undoDelete(tx: TransactionEntity) = run { repository.addTransaction(tx) }

    // Goals, bills, debts, categories

    fun saveGoal(goal: SavingsGoalEntity, firstDeposit: Double = 0.0) = run {
        if (goal.id == 0L) repository.addGoal(goal, firstDeposit) else repository.updateGoal(goal)
    }
    fun deleteGoal(goal: SavingsGoalEntity) = run { repository.deleteGoal(goal) }
    fun moveIntoGoal(goal: SavingsGoalEntity, amount: Double) = run { repository.moveIntoGoal(goal, amount) }

    fun saveBill(item: RecurringEntity) = run {
        repository.saveRecurring(item)
        repository.postDue(LocalDate.now())
    }
    fun deleteBill(item: RecurringEntity) = run { repository.deleteRecurring(item) }

    fun saveDebt(item: DebtEntity) = run {
        val settled = item.paid >= item.amount
        repository.saveDebt(item.copy(settledAt = if (settled) item.settledAt ?: System.currentTimeMillis() else null))
    }
    fun deleteDebt(item: DebtEntity) = run { repository.deleteDebt(item) }

    fun saveCategory(category: CategoryEntity) = run {
        if (category.id == 0L) repository.addCategory(category) else repository.updateCategory(category)
    }
    fun deleteCategory(category: CategoryEntity, replacement: CategoryEntity) = run { repository.deleteCategory(category, replacement) }

    // Settings

    fun editSettings(change: (UserSettingsEntity) -> UserSettingsEntity) = run { repository.editSettings(change) }

    fun setReminder(enabled: Boolean, hour: Int = prefs.reminderHour) {
        prefs.reminderEnabled = enabled
        prefs.reminderHour = hour
        DailyWorker.schedule(app, replace = true)
    }

    fun setLock(enabled: Boolean) {
        prefs.lockEnabled = enabled
        run { withContext(Dispatchers.IO) { TodayWidget.refresh(app) } }
    }

    fun eraseEverything() = run { repository.eraseEverything(AppPrefs.localized(app).isArabic) }

    // Backup

    val pendingImport = MutableStateFlow<BackupData?>(null)

    fun readImport(uri: Uri) = run {
        val data = withContext(Dispatchers.IO) {
            runCatching {
                app.contentResolver.openInputStream(uri)!!.use { Backup.parse(it.reader().readText()) }
            }.getOrNull()
        }
        if (data == null || data.isEmpty) events.send(Event.ImportFailed) else pendingImport.value = data
    }

    fun confirmImport(replace: Boolean) = run {
        val data = pendingImport.value ?: return@run
        pendingImport.value = null
        val result = runCatching {
            if (replace) {
                repository.restore(data, AppPrefs.localized(app).isArabic)
                data.transactions.size
            } else repository.merge(data)
        }
        result.fold({ events.send(Event.Imported(it, data.skippedRows)) }, { events.send(Event.ImportFailed) })
    }

    fun export(uri: Uri, csv: Boolean) = run {
        val saved = withContext(Dispatchers.IO) {
            runCatching {
                val data = repository.snapshot()
                val text = if (csv) Backup.toCsv(data.transactions) else Backup.toJson(data)
                app.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(text.toByteArray()) }
            }.isSuccess
        }
        events.send(if (saved) Event.BackupSaved else Event.BackupFailed)
    }

    // Pro

    fun buy(activity: Activity, offer: ProOffer) = store.buy(activity, offer, appId)

    /** Returns false when the code does not belong to this phone. */
    fun redeem(code: String): Boolean {
        if (!License.isValid(code, appId, BuildConfig.LICENSE_PUBLIC_KEY)) return false
        run {
            repository.editSettings { it.copy(licenseCode = code.trim()) }
            events.send(Event.CodeAccepted)
        }
        return true
    }
}

