package com.example.ui

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.MainActivity
import com.example.R
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.DebtEntity
import com.example.data.local.entity.RecurringEntity
import com.example.data.local.entity.SavingsGoalEntity
import com.example.data.local.entity.UserSettingsEntity
import com.example.domain.Money
import com.example.domain.ProFeature
import com.example.ui.components.CategoryIcons
import com.example.ui.components.isArabic
import com.example.ui.screens.AddScreen
import com.example.ui.screens.CategoriesScreen
import com.example.ui.screens.CategoryForm
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.ImportSheet
import com.example.ui.screens.LockScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.PLAN_BILLS
import com.example.ui.screens.PLAN_DEBTS
import com.example.ui.screens.PLAN_GOALS
import com.example.ui.screens.PlanActions
import com.example.ui.screens.PlanScreen
import com.example.ui.screens.ProScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SettingsActions
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TodayScreen
import com.example.ui.theme.Glaze
import com.example.ui.theme.LocalReduceMotion
import com.example.ui.theme.SystemBars
import com.example.ui.theme.Vault
import com.example.ui.theme.VaultTheme
import com.example.ui.viewmodel.Event
import com.example.ui.viewmodel.VaultState
import com.example.ui.viewmodel.VaultViewModel
import kotlinx.coroutines.launch
import java.time.LocalDate

enum class Tab(val label: Int, val icon: ImageVector) {
    TODAY(R.string.nav_today, Icons.Rounded.Today),
    HISTORY(R.string.nav_history, Icons.AutoMirrored.Rounded.ReceiptLong),
    REPORTS(R.string.nav_reports, Icons.Rounded.BarChart),
    PLAN(R.string.nav_plan, Icons.Rounded.GridView)
}

/** Pages above the tabs, kept as plain strings so the back stack survives the process being killed. */
private object Page {
    const val ADD = "add"
    const val EDIT = "edit:"
    const val SETTINGS = "settings"
    const val BUDGET = "budget"
    const val CATEGORIES = "categories"
    const val PRO = "pro:"
}

/** The activity's in-app language decides direction, whatever the phone itself is set to. */
@Composable
fun InAppDirection(content: @Composable () -> Unit) {
    val rtl = LocalConfiguration.current.locales[0].language in setOf("ar", "fa", "he", "ur", "ckb")
    CompositionLocalProvider(LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr, content = content)
}

@Composable
fun App(vm: VaultViewModel, locked: Boolean, openAdd: Boolean, onAddOpened: () -> Unit, onUnlock: () -> Unit, onLanguage: (String) -> Unit) {
    val current by vm.state.collectAsStateWithLifecycle()
    val state = current ?: return
    InAppDirection {
        VaultTheme(state.settings.themeMode, if (state.pro.active) Glaze.of(state.settings.accentTheme) else Glaze.LAPIS) {
            if (locked || !state.settings.isSetupCompleted) SystemBars(onField = true)
            when {
                locked -> LockScreen(onUnlock)
                !state.settings.isSetupCompleted -> OnboardingScreen(state.today, onLanguage = onLanguage, onFinish = vm::finishSetup)
                else -> Main(vm, state, openAdd, onAddOpened, onLanguage)
            }
        }
    }
}

@Composable
private fun Main(vm: VaultViewModel, state: VaultState, openAdd: Boolean, onAddOpened: () -> Unit, onLanguage: (String) -> Unit) {
    var tab by rememberSaveable { mutableStateOf(Tab.TODAY) }
    var stack by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    var planSection by rememberSaveable { mutableIntStateOf(PLAN_GOALS) }
    var historyCategory by rememberSaveable { mutableStateOf<Long?>(null) }
    val snackbar = remember { SnackbarHostState() }
    val report by vm.report.collectAsStateWithLifecycle()
    val offset by vm.reportOffset.collectAsStateWithLifecycle()
    val offers by vm.offers.collectAsStateWithLifecycle()
    val pendingImport by vm.pendingImport.collectAsStateWithLifecycle()
    val context = LocalContext.current

    /** A message about the last page must not cover the buttons of the next one. */
    fun push(page: String) { snackbar.currentSnackbarData?.dismiss(); stack = ArrayList(stack + page) }
    fun pop() { stack = ArrayList(stack.dropLast(1)) }
    fun pro(feature: ProFeature?) = push(Page.PRO + (feature?.name ?: ""))

    SystemBars(onField = if (stack.isEmpty()) tab == Tab.TODAY else stack.last().startsWith(Page.PRO))
    LaunchedEffect(openAdd) {
        if (openAdd) {
            if (stack.lastOrNull() != Page.ADD) push(Page.ADD)
            onAddOpened()
        }
    }
    Snackbars(vm, state, snackbar)
    BackHandler(stack.isEmpty() && tab != Tab.TODAY) { if (historyCategory != null) { historyCategory = null; tab = Tab.REPORTS } else tab = Tab.TODAY }
    BackHandler(stack.isNotEmpty()) { pop() }

    val saveBackup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri -> uri?.let { vm.export(it, csv = false) } }
    val saveCsv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri -> uri?.let { vm.export(it, csv = true) } }
    val openFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let(vm::readImport) }

    val plan = object : PlanActions {
        override fun saveGoal(goal: SavingsGoalEntity, firstDeposit: Double) = vm.saveGoal(goal, firstDeposit)
        override fun deleteGoal(goal: SavingsGoalEntity) = vm.deleteGoal(goal)
        override fun moveIntoGoal(goal: SavingsGoalEntity, amount: Double) = vm.moveIntoGoal(goal, amount)
        override fun saveBill(item: RecurringEntity) = vm.saveBill(item)
        override fun deleteBill(item: RecurringEntity) = vm.deleteBill(item)
        override fun saveDebt(item: DebtEntity) = vm.saveDebt(item)
        override fun deleteDebt(item: DebtEntity) = vm.deleteDebt(item)
        override fun needPro(feature: ProFeature) = pro(feature)
    }
    val settings = object : SettingsActions {
        override val lockEnabled get() = vm.prefs.lockEnabled
        override val reminderEnabled get() = vm.prefs.reminderEnabled
        override val reminderHour get() = vm.prefs.reminderHour
        override fun edit(change: (UserSettingsEntity) -> UserSettingsEntity) = vm.editSettings(change)
        override fun setLanguage(language: String) = onLanguage(language)
        override fun setLock(enabled: Boolean) { vm.setLock(enabled); (context as? MainActivity)?.applySecureFlag() }
        override fun setReminder(enabled: Boolean, hour: Int) = vm.setReminder(enabled, hour)
        override fun export(csv: Boolean) = "vaultflow-${LocalDate.now()}".let { if (csv) saveCsv.launch("$it.csv") else saveBackup.launch("$it.json") }
        override fun import() = openFile.launch(arrayOf("application/json", "text/*", "application/octet-stream"))
        override fun erase() { vm.eraseEverything(); stack = arrayListOf(); tab = Tab.TODAY }
        override fun needPro(feature: ProFeature?) = pro(feature)
        override fun openCategories() = push(Page.CATEGORIES)
    }

    val still = LocalReduceMotion.current
    AnimatedContent(
        targetState = stack.lastOrNull(), label = "page",
        transitionSpec = {
            if (still) EnterTransition.None togetherWith ExitTransition.None
            else if (targetState != null) (slideInVertically(tween(220)) { it / 12 } + fadeIn(tween(160))) togetherWith fadeOut(tween(120))
            else fadeIn(tween(160)) togetherWith (slideOutVertically(tween(180)) { it / 12 } + fadeOut(tween(140)))
        },
        modifier = Modifier.fillMaxSize().background(Vault.colors.ground)
    ) { page ->
        when {
            page == null -> Tabs(tab, { tab = it; historyCategory = null }, { push(Page.ADD) }, snackbar) { padding ->
                when (tab) {
                    Tab.TODAY -> TodayScreen(
                        state, padding, onSettings = { push(Page.SETTINGS) }, onSetBudget = { push(Page.BUDGET) }, onOpenEntry = { push(Page.EDIT + it.id) },
                        onHistory = { tab = Tab.HISTORY }, onBills = { planSection = PLAN_BILLS; tab = Tab.PLAN }, onDebts = { planSection = PLAN_DEBTS; tab = Tab.PLAN }, onPro = { pro(null) }
                    )
                    Tab.HISTORY -> HistoryScreen(state, padding, historyCategory, { historyCategory = null }, { push(Page.EDIT + it.id) }) { push(Page.ADD) }
                    Tab.REPORTS -> ReportsScreen(
                        state, report, offset, padding, { vm.reportOffset.value = it },
                        onCategory = { historyCategory = it; tab = Tab.HISTORY }, onLimits = { push(Page.CATEGORIES) }, onPro = { pro(ProFeature.TRENDS) }
                    )
                    Tab.PLAN -> PlanScreen(state, padding, planSection, { planSection = it }, plan)
                }
            }
            page == Page.ADD || page.startsWith(Page.EDIT) -> {
                val editing = remember(page) { state.transactions.firstOrNull { page == Page.EDIT + it.id } }
                var newCategory by remember { mutableStateOf<CategoryEntity?>(null) }
                AddScreen(
                    state, editing, onClose = ::pop,
                    onSave = { if (editing == null) vm.log(it) else vm.update(it); pop() },
                    onDelete = { vm.delete(it); pop() },
                    onNewCategory = { income -> newCategory = CategoryEntity(name = "", iconName = "category", colorHex = CategoryIcons.colors[state.categories.size % CategoryIcons.colors.size], isIncome = income) },
                    onNewGoal = { planSection = PLAN_GOALS; tab = Tab.PLAN; pop() }
                )
                newCategory?.let { CategoryForm(state, it, { newCategory = null }, vm::saveCategory, vm::deleteCategory) { feature -> pro(feature) } }
            }
            page == Page.CATEGORIES -> CategoriesScreen(state, ::pop, vm::saveCategory, vm::deleteCategory) { pro(it) }
            page.startsWith(Page.PRO) -> ProScreen(
                state.pro, ProFeature.entries.firstOrNull { it.name == page.removePrefix(Page.PRO) }, offers, vm.usesCodes, vm.appId,
                onBuy = { offer -> (context as? Activity)?.let { vm.buy(it, offer) } }, onRedeem = vm::redeem, onClose = ::pop
            )
            else -> SettingsScreen(state, settings, page == Page.BUDGET, ::pop)
        }
    }
    // Pages have no bottom bar, so their messages sit just above the system bar.
    if (stack.isNotEmpty()) Box(Modifier.fillMaxSize().navigationBarsPadding(), contentAlignment = Alignment.BottomCenter) { Messages(snackbar) }
    pendingImport?.let { ImportSheet(it, { vm.confirmImport(true) }, { vm.confirmImport(false) }) { vm.pendingImport.value = null } }
}

@Composable
private fun Snackbars(vm: VaultViewModel, state: VaultState, host: SnackbarHostState) {
    val context = LocalContext.current
    val arabic = isArabic()
    val scope = rememberCoroutineScope()
    LaunchedEffect(vm, context) {
        fun say(text: String, undo: (() -> Unit)? = null) {
            host.currentSnackbarData?.dismiss()
            scope.launch {
                val result = host.showSnackbar(text, undo?.let { context.getString(R.string.undo) }, duration = if (undo == null) SnackbarDuration.Short else SnackbarDuration.Long)
                if (result == SnackbarResult.ActionPerformed) undo?.invoke()
            }
        }
        vm.eventFlow.collect { event ->
            when (event) {
                is Event.Logged -> say(context.getString(R.string.said_logged, Money.format(event.tx.amount, vm.state.value?.code ?: state.code, arabic), event.tx.categoryName)) { vm.undoLog(event.tx) }
                is Event.Deleted -> say(context.getString(R.string.said_deleted)) { vm.undoDelete(event.tx) }
                is Event.Imported -> say(
                    context.resources.getQuantityString(R.plurals.said_imported, event.added, event.added) +
                        if (event.skipped > 0) " " + context.resources.getQuantityString(R.plurals.said_skipped, event.skipped, event.skipped) else ""
                )
                Event.ImportFailed -> say(context.getString(R.string.said_import_failed))
                Event.BackupSaved -> say(context.getString(R.string.said_backup))
                Event.BackupFailed -> say(context.getString(R.string.said_backup_failed))
                Event.CodeAccepted -> say(context.getString(R.string.pro_title_owned))
            }
        }
    }
}

@Composable
private fun Messages(host: SnackbarHostState) = SnackbarHost(host) {
    val c = Vault.colors
    Snackbar(it, containerColor = if (c.isDark) c.raised else c.ink, contentColor = Color.White, actionColor = c.action, shape = MaterialTheme.shapes.medium)
}

@Composable
fun Tabs(tab: Tab, onTab: (Tab) -> Unit, onAdd: () -> Unit, snackbar: SnackbarHostState, content: @Composable (PaddingValues) -> Unit) {
    Scaffold(
        containerColor = Vault.colors.ground, contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = { BottomBar(tab, onTab, onAdd) }, snackbarHost = { Messages(snackbar) }, content = content
    )
}

/** Four places, and in the middle the one thing people open the app to do. */
@Composable
private fun BottomBar(tab: Tab, onTab: (Tab) -> Unit, onAdd: () -> Unit) {
    val c = Vault.colors
    Row(
        Modifier.fillMaxWidth().background(c.surface).navigationBarsPadding().padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        BarItem(Tab.TODAY, tab, onTab)
        BarItem(Tab.HISTORY, tab, onTab)
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            Box(
                Modifier.size(64.dp, 52.dp).clip(MaterialTheme.shapes.medium).background(c.action).clickable(role = Role.Button, onClick = onAdd),
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Rounded.Add, stringResource(R.string.add_expense), tint = c.onAction, modifier = Modifier.size(30.dp)) }
        }
        BarItem(Tab.REPORTS, tab, onTab)
        BarItem(Tab.PLAN, tab, onTab)
    }
}

@Composable
private fun RowScope.BarItem(item: Tab, current: Tab, onTab: (Tab) -> Unit) {
    val c = Vault.colors
    val on = item == current
    Column(
        Modifier.weight(1f).clip(MaterialTheme.shapes.medium).selectable(on, role = Role.Tab) { onTab(item) }.heightIn(min = 54.dp).padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically)
    ) {
        Box(Modifier.size(46.dp, 26.dp).clip(MaterialTheme.shapes.small).background(if (on) c.field else Color.Transparent), contentAlignment = Alignment.Center) {
            Icon(item.icon, null, tint = if (on) c.onField else c.muted, modifier = Modifier.size(20.dp))
        }
        Text(stringResource(item.label), style = MaterialTheme.typography.labelSmall, color = if (on) c.ink else c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
