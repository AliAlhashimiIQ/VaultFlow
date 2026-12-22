package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.SouthWest
import androidx.compose.material.icons.rounded.NorthEast
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.entity.DebtEntity
import com.example.data.local.entity.RecurringEntity
import com.example.data.local.entity.SavingsGoalEntity
import com.example.data.repository.frequencyOrMonthly
import com.example.domain.Frequency
import com.example.domain.Keypad
import com.example.domain.Money
import com.example.domain.ProFeature
import com.example.domain.Recurrence
import com.example.domain.toLocalDate
import com.example.ui.components.ActionButton
import com.example.ui.components.AmountField
import com.example.ui.components.AmountText
import com.example.ui.components.CategoryIcons
import com.example.ui.components.Chip
import com.example.ui.components.ColorPicker
import com.example.ui.components.ConfirmDialog
import com.example.ui.components.DateField
import com.example.ui.components.EmptyNote
import com.example.ui.components.FormSheet
import com.example.ui.components.GoalWall
import com.example.ui.components.IconPicker
import com.example.ui.components.IconTile
import com.example.ui.components.QuietButton
import com.example.ui.components.SectionTitle
import com.example.ui.components.Segments
import com.example.ui.components.VaultField
import com.example.ui.components.amountOf
import com.example.ui.components.appLocale
import com.example.ui.components.dayName
import com.example.ui.components.money
import com.example.ui.components.show
import com.example.ui.theme.Vault
import com.example.ui.viewmodel.VaultState
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.ceil

const val PLAN_GOALS = 0
const val PLAN_BILLS = 1
const val PLAN_DEBTS = 2

interface PlanActions {
    fun saveGoal(goal: SavingsGoalEntity, firstDeposit: Double)
    fun deleteGoal(goal: SavingsGoalEntity)
    fun moveIntoGoal(goal: SavingsGoalEntity, amount: Double)
    fun saveBill(item: RecurringEntity)
    fun deleteBill(item: RecurringEntity)
    fun saveDebt(item: DebtEntity)
    fun deleteDebt(item: DebtEntity)
    fun needPro(feature: ProFeature)
}

private sealed interface Sheet {
    data class EditGoal(val goal: SavingsGoalEntity?) : Sheet
    data class MoveMoney(val goal: SavingsGoalEntity) : Sheet
    data class EditBill(val bill: RecurringEntity?) : Sheet
    data class EditDebt(val debt: DebtEntity?, val owedToMe: Boolean) : Sheet
    data class Pay(val debt: DebtEntity) : Sheet
}

@Composable
fun PlanScreen(state: VaultState, padding: PaddingValues, section: Int, onSection: (Int) -> Unit, actions: PlanActions) {
    val c = Vault.colors
    var sheet by remember { mutableStateOf<Sheet?>(null) }
    val close = { sheet = null }

    Column(Modifier.fillMaxSize().background(c.ground).statusBarsPadding()) {
        Text(
            stringResource(R.string.nav_plan), style = MaterialTheme.typography.headlineLarge, color = c.ink,
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 10.dp).semantics { heading() }
        )
        Segments(
            listOf(PLAN_GOALS to stringResource(R.string.plan_goals), PLAN_BILLS to stringResource(R.string.plan_bills), PLAN_DEBTS to stringResource(R.string.plan_debts)),
            section, onSection, Modifier.padding(horizontal = 20.dp)
        )
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 8.dp, bottom = padding.calculateBottomPadding() + 24.dp)) {
            when (section) {
                PLAN_GOALS -> goals(state, { sheet = Sheet.EditGoal(it) }, { sheet = Sheet.MoveMoney(it) }) {
                    if (state.pro.canAdd(ProFeature.GOALS, state.goals.count { !it.isCompleted })) sheet = Sheet.EditGoal(null) else actions.needPro(ProFeature.GOALS)
                }
                PLAN_BILLS -> bills(state, { sheet = Sheet.EditBill(it) }) {
                    if (state.pro.canAdd(ProFeature.BILLS, state.recurring.size)) sheet = Sheet.EditBill(null) else actions.needPro(ProFeature.BILLS)
                }
                else -> debts(state, { sheet = Sheet.Pay(it) }) { owedToMe ->
                    if (state.pro.canAdd(ProFeature.DEBTS, state.debts.count { it.settledAt == null })) sheet = Sheet.EditDebt(null, owedToMe) else actions.needPro(ProFeature.DEBTS)
                }
            }
        }
    }

    when (val s = sheet) {
        null -> Unit
        is Sheet.EditGoal -> GoalForm(state, s.goal, close, actions)
        is Sheet.MoveMoney -> MoveMoneySheet(state, s.goal, close, { sheet = Sheet.EditGoal(s.goal) }, actions)
        is Sheet.EditBill -> BillForm(state, s.bill, close, actions)
        is Sheet.EditDebt -> DebtForm(state, s.debt, s.owedToMe, close, actions)
        is Sheet.Pay -> PaySheet(state, s.debt, close, { sheet = Sheet.EditDebt(s.debt, s.debt.owedToMe) }, actions)
    }
}

// Goals

private fun LazyListScope.goals(state: VaultState, onEdit: (SavingsGoalEntity) -> Unit, onMove: (SavingsGoalEntity) -> Unit, onNew: () -> Unit) {
    if (state.goals.isEmpty()) {
        item { EmptyNote(stringResource(R.string.goals_empty_title), stringResource(R.string.goals_empty_body), action = stringResource(R.string.new_goal), onAction = onNew) }
        return
    }
    items(state.goals.sortedBy { it.isCompleted }, key = { it.id }) { goal -> GoalItem(goal, state, { onEdit(goal) }, { onMove(goal) }) }
    item { QuietButton(stringResource(R.string.new_goal), onNew, Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)) }
}

/** What to put aside each month to arrive on time. Null when there is no date or nothing is left. */
fun perMonth(goal: SavingsGoalEntity, today: LocalDate): Double? {
    val target = goal.targetDate?.toLocalDate() ?: return null
    val left = goal.targetAmount - goal.currentAmount
    if (left <= 0 || !target.isAfter(today)) return null
    return left / ceil(ChronoUnit.DAYS.between(today, target) / 30.4).coerceAtLeast(1.0)
}

@Composable
private fun GoalItem(goal: SavingsGoalEntity, state: VaultState, onEdit: () -> Unit, onMove: () -> Unit) {
    val c = Vault.colors
    val progress = if (goal.targetAmount > 0) (goal.currentAmount / goal.targetAmount).toFloat() else 0f
    val percent = (progress.coerceIn(0f, 1f) * 100).toInt()
    val done = goal.currentAmount >= goal.targetAmount
    Column(Modifier.fillMaxWidth().clickable(onClick = onMove).padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(goal.iconName, goal.colorHex)
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Text(goal.title, style = MaterialTheme.typography.titleLarge, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(stringResource(R.string.goal_of, money(goal.currentAmount, state.code), money(goal.targetAmount, state.code)), style = MaterialTheme.typography.bodyMedium, color = c.muted)
            }
            IconButton(onClick = onEdit, modifier = Modifier.offset(x = 12.dp)) { Icon(Icons.Rounded.Edit, stringResource(R.string.edit_goal), tint = c.muted) }
        }
        Spacer(Modifier.height(12.dp))
        val color = CategoryIcons.color(goal.colorHex)
        GoalWall(progress, if (c.isDark) lerp(color, Color.White, 0.42f) else color, stringResource(R.string.goal_progress, percent))
        Spacer(Modifier.height(8.dp))
        val monthly = perMonth(goal, state.today)
        Text(
            when {
                done -> stringResource(R.string.goal_done)
                monthly != null -> stringResource(R.string.goal_monthly, money(monthly, state.code), goal.targetDate!!.toLocalDate().show("MMMM yyyy", appLocale()))
                goal.currentAmount <= 0 -> stringResource(R.string.goal_start)
                else -> stringResource(R.string.goal_left, money(goal.targetAmount - goal.currentAmount, state.code))
            },
            style = MaterialTheme.typography.bodyMedium, color = if (done) c.moneyIn else c.muted
        )
    }
}

@Composable
private fun GoalForm(state: VaultState, goal: SavingsGoalEntity?, onClose: () -> Unit, actions: PlanActions) {
    var title by remember { mutableStateOf(goal?.title ?: "") }
    var target by remember { mutableStateOf(goal?.let { Keypad.fromAmount(it.targetAmount) } ?: "") }
    var first by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(goal?.targetDate?.toLocalDate()) }
    var icon by remember { mutableStateOf(goal?.iconName ?: "savings") }
    var color by remember { mutableStateOf(goal?.colorHex ?: CategoryIcons.colors[state.goals.size % CategoryIcons.colors.size]) }
    var asking by remember { mutableStateOf(false) }
    FormSheet(stringResource(if (goal == null) R.string.new_goal else R.string.edit_goal), onClose) {
        VaultField(title, { title = it.take(40) }, stringResource(R.string.goal_name))
        AmountField(target, { target = it }, stringResource(R.string.goal_target), state.code)
        if (goal == null) AmountField(first, { first = it }, stringResource(R.string.goal_first), state.code)
        DateField(date, { date = it }, stringResource(R.string.goal_date))
        Label(stringResource(R.string.icon)); IconPicker(icon) { icon = it }
        Label(stringResource(R.string.color)); ColorPicker(color) { color = it }
        ActionButton(stringResource(R.string.save), {
            val stamp = date?.atTime(12, 0)?.atZone(ZoneId.systemDefault())?.toInstant()?.toEpochMilli()
            val base = goal ?: SavingsGoalEntity(title = "", targetAmount = 0.0)
            actions.saveGoal(base.copy(title = title.trim(), targetAmount = amountOf(target), iconName = icon, colorHex = color, targetDate = stamp), amountOf(first))
            onClose()
        }, Modifier.fillMaxWidth(), enabled = title.isNotBlank() && amountOf(target) > 0)
        if (goal != null) QuietButton(stringResource(R.string.delete_goal), { asking = true }, Modifier.fillMaxWidth(), danger = true)
    }
    if (asking && goal != null) ConfirmDialog(
        stringResource(R.string.delete_goal_title, goal.title), stringResource(R.string.delete_goal_body), stringResource(R.string.delete),
        { actions.deleteGoal(goal); onClose() }, { asking = false }
    )
}

@Composable
private fun MoveMoneySheet(state: VaultState, goal: SavingsGoalEntity, onClose: () -> Unit, onEdit: () -> Unit, actions: PlanActions) {
    var amount by remember { mutableStateOf("") }
    val value = amountOf(amount)
    FormSheet(goal.title, onClose) {
        Text(stringResource(R.string.goal_of, money(goal.currentAmount, state.code), money(goal.targetAmount, state.code)), style = MaterialTheme.typography.bodyLarge, color = Vault.colors.muted)
        AmountField(amount, { amount = it }, stringResource(R.string.amount), state.code)
        val left = goal.targetAmount - goal.currentAmount
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            perMonth(goal, state.today)?.let { m -> Money.round(m, state.code).let { Chip(money(it, state.code), false, { amount = Keypad.fromAmount(it) }) } }
            if (left > 0) Chip(stringResource(R.string.goal_the_rest, money(left, state.code)), false, { amount = Keypad.fromAmount(Money.round(left, state.code)) })
        }
        ActionButton(stringResource(R.string.goal_put_in), { actions.moveIntoGoal(goal, value); onClose() }, Modifier.fillMaxWidth(), enabled = value > 0)
        QuietButton(stringResource(R.string.goal_take_out), { actions.moveIntoGoal(goal, -value); onClose() }, Modifier.fillMaxWidth(), enabled = value > 0 && value <= goal.currentAmount + 0.001)
        QuietButton(stringResource(R.string.edit_goal), onEdit, Modifier.fillMaxWidth())
    }
}

@Composable
private fun ColumnScope.Label(text: String) = Text(text, style = MaterialTheme.typography.titleSmall, color = Vault.colors.muted)

// Bills

private fun LazyListScope.bills(state: VaultState, onEdit: (RecurringEntity) -> Unit, onNew: () -> Unit) {
    if (state.recurring.isEmpty()) {
        item { EmptyNote(stringResource(R.string.bills_empty_title), stringResource(R.string.bills_empty_body), action = stringResource(R.string.new_bill), onAction = onNew) }
        return
    }
    val monthly = state.recurring.filter { it.isActive && !it.isIncome }.sumOf {
        when (it.frequencyOrMonthly()) { Frequency.WEEKLY -> it.amount * 52 / 12; Frequency.MONTHLY -> it.amount; Frequency.YEARLY -> it.amount / 12 }
    }
    item(key = "total") {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
            Text(stringResource(R.string.bills_monthly), style = MaterialTheme.typography.titleMedium, color = Vault.colors.muted)
            AmountText(monthly, state.code, MaterialTheme.typography.displaySmall, Vault.colors.ink, symbolColor = Vault.colors.muted)
            if (state.plan.reserved > 0) Text(stringResource(R.string.bills_reserved, money(state.plan.reserved, state.code)), style = MaterialTheme.typography.bodyMedium, color = Vault.colors.muted)
        }
    }
    items(state.recurring.sortedWith(compareByDescending<RecurringEntity> { it.isActive }.thenBy { it.nextDueDay }), key = { it.id }) { bill ->
        val c = Vault.colors
        val category = state.categories.firstOrNull { it.id == bill.categoryId }
        Row(Modifier.fillMaxWidth().clickable { onEdit(bill) }.padding(horizontal = 20.dp, vertical = 9.dp).heightIn(min = 46.dp), verticalAlignment = Alignment.CenterVertically) {
            IconTile(category?.iconName ?: "receipt_long", if (bill.isActive) category?.colorHex ?: "#5D687F" else "#5D687F")
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Text(bill.title, style = MaterialTheme.typography.titleMedium, color = if (bill.isActive) c.ink else c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    if (!bill.isActive) stringResource(R.string.bill_paused)
                    else stringResource(R.string.bill_next, frequencyName(bill.frequencyOrMonthly()).lowercase(), dayName(LocalDate.ofEpochDay(bill.nextDueDay), state.today)),
                    style = MaterialTheme.typography.bodySmall, color = c.muted
                )
            }
            Text(money(if (bill.isIncome) bill.amount else -bill.amount, state.code, signed = true), style = MaterialTheme.typography.titleMedium, color = if (!bill.isActive) c.muted else if (bill.isIncome) c.moneyIn else c.ink)
        }
    }
    item(key = "new") { QuietButton(stringResource(R.string.new_bill), onNew, Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)) }
}

@Composable
private fun frequencyName(f: Frequency) = stringResource(
    when (f) { Frequency.WEEKLY -> R.string.every_week; Frequency.MONTHLY -> R.string.every_month; Frequency.YEARLY -> R.string.every_year }
)

@Composable
private fun BillForm(state: VaultState, bill: RecurringEntity?, onClose: () -> Unit, actions: PlanActions) {
    var income by remember { mutableStateOf(bill?.isIncome ?: false) }
    var title by remember { mutableStateOf(bill?.title ?: "") }
    var amount by remember { mutableStateOf(bill?.let { Keypad.fromAmount(it.amount) } ?: "") }
    var frequency by remember { mutableStateOf(bill?.frequencyOrMonthly() ?: Frequency.MONTHLY) }
    var due by remember { mutableStateOf(bill?.let { LocalDate.ofEpochDay(it.nextDueDay) } ?: state.today) }
    var dateTouched by remember { mutableStateOf(false) }
    var categoryId by remember { mutableStateOf(bill?.categoryId ?: state.categories.firstOrNull { it.iconName == "receipt_long" }?.id) }
    var active by remember { mutableStateOf(bill?.isActive ?: true) }
    var asking by remember { mutableStateOf(false) }
    val categories = state.categoriesByUse.filter { it.isIncome == income }
    val category = categories.firstOrNull { it.id == categoryId } ?: categories.firstOrNull()
    FormSheet(stringResource(if (bill == null) R.string.new_bill else R.string.edit_bill), onClose) {
        Segments(listOf(false to stringResource(R.string.bill_out), true to stringResource(R.string.bill_in)), income, { income = it; categoryId = null })
        VaultField(title, { title = it.take(40) }, stringResource(if (income) R.string.bill_name_in else R.string.bill_name))
        AmountField(amount, { amount = it }, stringResource(R.string.amount), state.code)
        Segments(Frequency.entries.map { it to frequencyName(it) }, frequency, { frequency = it })
        DateField(due, { due = it; dateTouched = true }, stringResource(R.string.bill_date))
        if (due.isBefore(state.today) || (bill == null && due == state.today)) {
            Text(stringResource(R.string.bill_logs_now), style = MaterialTheme.typography.bodyMedium, color = Vault.colors.muted)
        }
        Label(stringResource(R.string.category))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            categories.forEach { Chip(it.name, it.id == category?.id, { categoryId = it.id }, leading = CategoryIcons.icon(it.iconName)) }
        }
        if (bill != null) SwitchLine(stringResource(R.string.bill_active), active) { active = it }
        ActionButton(stringResource(R.string.save), {
            val base = bill ?: RecurringEntity(title = "", amount = 0.0, categoryId = 0, nextDueDay = 0, anchorDay = 1)
            // Resuming a paused bill starts from its next date instead of logging every one it missed.
            var next = due
            if (bill != null && !bill.isActive && active && !dateTouched) while (next.isBefore(state.today)) next = Recurrence.next(next, frequency, base.anchorDay)
            actions.saveBill(
                base.copy(
                    title = title.trim(), amount = amountOf(amount), isIncome = income, categoryId = category?.id ?: 0, frequency = frequency.name,
                    nextDueDay = next.toEpochDay(), anchorDay = if (bill == null || dateTouched) next.dayOfMonth else bill.anchorDay, isActive = active
                )
            )
            onClose()
        }, Modifier.fillMaxWidth(), enabled = title.isNotBlank() && amountOf(amount) > 0)
        if (bill != null) QuietButton(stringResource(R.string.delete_bill), { asking = true }, Modifier.fillMaxWidth(), danger = true)
    }
    if (asking && bill != null) ConfirmDialog(
        stringResource(R.string.delete_bill_title, bill.title), stringResource(R.string.delete_bill_body), stringResource(R.string.delete),
        { actions.deleteBill(bill); onClose() }, { asking = false }
    )
}

@Composable
fun SwitchLine(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable { onChange(!checked) }.heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = Vault.colors.ink, modifier = Modifier.weight(1f))
        Switch(checked, onChange)
    }
}

// Debts

private fun LazyListScope.debts(state: VaultState, onOpen: (DebtEntity) -> Unit, onNew: (owedToMe: Boolean) -> Unit) {
    val open = state.debts.filter { it.settledAt == null }
    val settled = state.debts.filter { it.settledAt != null }
    if (state.debts.isEmpty()) item { EmptyNote(stringResource(R.string.debts_empty_title), stringResource(R.string.debts_empty_body)) }
    listOf(true, false).forEach { mine ->
        val list = open.filter { it.owedToMe == mine }.sortedBy { it.dueDay ?: Long.MAX_VALUE }
        if (list.isNotEmpty()) {
            item(key = "head$mine") {
                Column(Modifier.padding(horizontal = 20.dp).padding(top = 16.dp, bottom = 6.dp)) {
                    Text(stringResource(if (mine) R.string.debt_owed_to_you else R.string.debt_you_owe), style = MaterialTheme.typography.titleMedium, color = Vault.colors.muted)
                    AmountText(list.sumOf { it.remaining }, state.code, MaterialTheme.typography.displaySmall, if (mine) Vault.colors.moneyIn else Vault.colors.ink, symbolColor = Vault.colors.muted)
                }
            }
            items(list, key = { "d${it.id}" }) { DebtRow(it, state) { onOpen(it) } }
        }
    }
    item(key = "new") {
        Row(Modifier.padding(horizontal = 20.dp, vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            QuietButton(stringResource(R.string.debt_new_lent), { onNew(true) }, Modifier.weight(1f))
            QuietButton(stringResource(R.string.debt_new_borrowed), { onNew(false) }, Modifier.weight(1f))
        }
    }
    if (settled.isNotEmpty()) {
        item(key = "settled") { SectionTitle(stringResource(R.string.debt_settled), Modifier.padding(horizontal = 20.dp)) }
        items(settled, key = { "s${it.id}" }) { DebtRow(it, state) { onOpen(it) } }
    }
}

@Composable
private fun DebtRow(debt: DebtEntity, state: VaultState, onClick: () -> Unit) {
    val c = Vault.colors
    val due = debt.dueDay?.let { LocalDate.ofEpochDay(it) }
    val settled = debt.settledAt != null
    val late = !settled && due != null && due.isBefore(state.today)
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 9.dp).heightIn(min = 46.dp), verticalAlignment = Alignment.CenterVertically) {
        // Direction of the money, not a decoration: down-left is coming to you, up-right is leaving.
        androidx.compose.foundation.layout.Box(Modifier.size(40.dp).clip(MaterialTheme.shapes.small).background(c.raised), contentAlignment = Alignment.Center) {
            Icon(if (debt.owedToMe) Icons.Rounded.SouthWest else Icons.Rounded.NorthEast, null, tint = if (debt.owedToMe && !settled) c.moneyIn else c.ink, modifier = Modifier.size(20.dp))
        }
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(debt.person, style = MaterialTheme.typography.titleMedium, color = if (settled) c.muted else c.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
            val detail = when {
                settled -> null
                late -> stringResource(R.string.debt_late, due!!.show("d MMMM", appLocale()))
                debt.paid > 0 -> stringResource(R.string.debt_part_paid, money(debt.paid, state.code), money(debt.amount, state.code))
                due != null -> stringResource(R.string.debt_due, dayName(due, state.today))
                else -> debt.note.ifBlank { null }
            }
            if (detail != null) Text(detail, style = MaterialTheme.typography.bodySmall, color = if (late) c.over else c.muted, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
        Text(money(if (settled) debt.amount else debt.remaining, state.code), style = MaterialTheme.typography.titleMedium, color = if (settled) c.muted else c.ink)
    }
}

@Composable
private fun DebtForm(state: VaultState, debt: DebtEntity?, startOwedToMe: Boolean, onClose: () -> Unit, actions: PlanActions) {
    var mine by remember { mutableStateOf(startOwedToMe) }
    var person by remember { mutableStateOf(debt?.person ?: "") }
    var amount by remember { mutableStateOf(debt?.let { Keypad.fromAmount(it.amount) } ?: "") }
    var note by remember { mutableStateOf(debt?.note ?: "") }
    var due by remember { mutableStateOf(debt?.dueDay?.let { LocalDate.ofEpochDay(it) }) }
    var asking by remember { mutableStateOf(false) }
    FormSheet(stringResource(if (debt != null) R.string.debt_edit else if (mine) R.string.debt_new_lent else R.string.debt_new_borrowed), onClose) {
        Segments(listOf(true to stringResource(R.string.debt_owed_to_you), false to stringResource(R.string.debt_you_owe)), mine, { mine = it })
        VaultField(person, { person = it.take(40) }, stringResource(R.string.debt_person))
        val people = state.debts.map { it.person }.distinct().take(6)
        if (debt == null && person.isBlank() && people.isNotEmpty()) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            people.forEach { Chip(it, false, { person = it }) }
        }
        AmountField(amount, { amount = it }, stringResource(R.string.amount), state.code)
        DateField(due, { due = it }, stringResource(R.string.debt_date))
        VaultField(note, { note = it.take(100) }, stringResource(R.string.note))
        ActionButton(stringResource(R.string.save), {
            val base = debt ?: DebtEntity(person = "", amount = 0.0, owedToMe = mine)
            actions.saveDebt(base.copy(person = person.trim(), amount = amountOf(amount), owedToMe = mine, note = note.trim(), dueDay = due?.toEpochDay()))
            onClose()
        }, Modifier.fillMaxWidth(), enabled = person.isNotBlank() && amountOf(amount) > 0)
        if (debt != null) QuietButton(stringResource(R.string.delete), { asking = true }, Modifier.fillMaxWidth(), danger = true)
    }
    if (asking && debt != null) ConfirmDialog(
        stringResource(R.string.debt_delete_title), stringResource(R.string.debt_delete_body, debt.person), stringResource(R.string.delete),
        { actions.deleteDebt(debt); onClose() }, { asking = false }
    )
}

@Composable
private fun PaySheet(state: VaultState, debt: DebtEntity, onClose: () -> Unit, onEdit: () -> Unit, actions: PlanActions) {
    val context = LocalContext.current
    var amount by remember { mutableStateOf(Keypad.fromAmount(Money.round(debt.remaining, state.code))) }
    val value = amountOf(amount)
    FormSheet(debt.person, onClose) {
        if (debt.note.isNotBlank()) Text(debt.note, style = MaterialTheme.typography.bodyLarge, color = Vault.colors.muted)
        if (debt.settledAt == null) {
            AmountField(amount, { amount = it }, stringResource(if (debt.owedToMe) R.string.debt_they_paid else R.string.debt_you_paid), state.code)
            val all = value >= debt.remaining - 0.001
            ActionButton(stringResource(if (all) R.string.debt_settle else R.string.debt_record), {
                actions.saveDebt(debt.copy(paid = (debt.paid + value).coerceAtMost(debt.amount)))
                onClose()
            }, Modifier.fillMaxWidth(), enabled = value > 0)
            if (debt.owedToMe) {
                val text = stringResource(R.string.debt_remind_text, debt.person, money(debt.remaining, state.code))
                QuietButton(stringResource(R.string.debt_remind), {
                    // The message goes wherever the user sends it. Bidi marks would show up as boxes in some apps.
                    val plain = text.filterNot { it in "\u2066\u2068\u2069" }
                    context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, plain), null))
                }, Modifier.fillMaxWidth())
            }
        } else QuietButton(stringResource(R.string.debt_reopen), { actions.saveDebt(debt.copy(paid = 0.0)); onClose() }, Modifier.fillMaxWidth())
        QuietButton(stringResource(R.string.debt_edit), onEdit, Modifier.fillMaxWidth())
    }
}
