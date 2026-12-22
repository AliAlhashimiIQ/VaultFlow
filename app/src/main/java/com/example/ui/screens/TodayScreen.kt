package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.entity.TransactionEntity
import com.example.domain.Money
import com.example.domain.toLocalDate
import com.example.ui.components.ActionButton
import com.example.ui.components.AmountText
import com.example.ui.components.EmptyNote
import com.example.ui.components.EntryRow
import com.example.ui.components.IconTile
import com.example.ui.components.MonthWall
import com.example.ui.components.SectionTitle
import com.example.ui.components.appLocale
import com.example.ui.components.dayName
import com.example.ui.components.money
import com.example.ui.components.show
import com.example.ui.theme.LocalReduceMotion
import com.example.ui.theme.Vault
import com.example.ui.viewmodel.VaultState
import java.time.LocalDate
import kotlin.math.abs

@Composable
fun TodayScreen(
    state: VaultState, padding: PaddingValues,
    onSettings: () -> Unit, onSetBudget: () -> Unit, onOpenEntry: (TransactionEntity) -> Unit,
    onHistory: () -> Unit, onBills: () -> Unit, onDebts: () -> Unit, onPro: () -> Unit
) {
    val c = Vault.colors
    val todays = state.transactions.filter { it.timestamp.toLocalDate() == state.today }
    val soon = state.recurring.filter { it.isActive && it.nextDueDay <= state.today.plusDays(7).toEpochDay() }.take(3)
    val openDebts = state.debts.filter { it.settledAt == null }

    LazyColumn(Modifier.fillMaxSize().background(c.ground), contentPadding = PaddingValues(bottom = padding.calculateBottomPadding() + 24.dp)) {
        item(key = "field") { Field(state, onSettings, onSetBudget, onHistory) }

        if (!state.pro.owned && state.pro.trialDaysLeft in 1..3) item(key = "trial") {
            Row(Modifier.fillMaxWidth().clickable(onClick = onPro).heightIn(min = 52.dp).padding(horizontal = 20.dp, vertical = 12.dp)) {
                Text(
                    pluralStringResource(R.plurals.trial_ending, state.pro.trialDaysLeft, state.pro.trialDaysLeft),
                    style = MaterialTheme.typography.bodyMedium, color = c.accent
                )
            }
        }

        if (soon.isNotEmpty()) {
            item(key = "soon") { SectionTitle(stringResource(R.string.today_coming_up), Modifier.padding(start = 20.dp, end = 8.dp, top = 14.dp), stringResource(R.string.see_all), onBills) }
            items(soon, key = { "bill${it.id}" }) { bill ->
                val category = state.categories.firstOrNull { it.id == bill.categoryId }
                Row(Modifier.fillMaxWidth().clickable(onClick = onBills).padding(horizontal = 20.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconTile(category?.iconName ?: "receipt_long", category?.colorHex ?: "#5D687F")
                    Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                        Text(bill.title, style = MaterialTheme.typography.titleMedium, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(dayName(LocalDate.ofEpochDay(bill.nextDueDay), state.today), style = MaterialTheme.typography.bodySmall, color = c.muted)
                    }
                    Text(
                        money(if (bill.isIncome) bill.amount else -bill.amount, state.code, signed = true),
                        style = MaterialTheme.typography.titleMedium, color = if (bill.isIncome) c.moneyIn else c.ink
                    )
                }
            }
        }

        if (openDebts.isNotEmpty()) item(key = "debts") {
            val mine = openDebts.filter { it.owedToMe }.sumOf { it.remaining }
            val theirs = openDebts.filterNot { it.owedToMe }.sumOf { it.remaining }
            Column(Modifier.fillMaxWidth().padding(top = 14.dp).clickable(onClick = onDebts)) {
                SectionTitle(stringResource(R.string.plan_debts), Modifier.padding(horizontal = 20.dp))
                if (mine > 0) DebtLine(stringResource(R.string.debt_owed_to_you), money(mine, state.code))
                if (theirs > 0) DebtLine(stringResource(R.string.debt_you_owe), money(theirs, state.code))
                Spacer(Modifier.height(8.dp))
            }
        }

        item(key = "entries") { SectionTitle(stringResource(R.string.day_today), Modifier.padding(start = 20.dp, end = 8.dp, top = 14.dp), stringResource(R.string.nav_history), onHistory) }
        if (todays.isEmpty()) item(key = "empty") {
            Text(stringResource(R.string.today_nothing), style = MaterialTheme.typography.bodyLarge, color = c.muted, modifier = Modifier.padding(horizontal = 20.dp))
        }
        items(todays, key = { it.id }) { tx -> EntryRow(tx, state.code, { onOpenEntry(tx) }) }
    }
}

@Composable
private fun DebtLine(label: String, amount: String) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 5.dp)) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = Vault.colors.muted, modifier = Modifier.weight(1f))
        Text(amount, style = MaterialTheme.typography.titleMedium, color = Vault.colors.ink)
    }
}

/** The coloured field: one number, what it is based on, and the month so far. */
@Composable
private fun Field(state: VaultState, onSettings: () -> Unit, onSetBudget: () -> Unit, onHistory: () -> Unit) {
    val c = Vault.colors
    val plan = state.plan
    val hasBudget = state.settings.monthlyBudget > 0
    val over = hasBudget && plan.leftToday < -0.005
    val number = when {
        !hasBudget -> plan.spentInCycle
        else -> abs(plan.leftToday)
    }
    val shown by animateFloatAsState(number.toFloat(), if (LocalReduceMotion.current) snap() else tween(420), label = "left")
    // A float cannot hold large dinar sums exactly, so the final frame always shows the real number.
    val display = if (abs(shown - number) < maxOf(1.0, number * 0.0005)) number else shown.toDouble()

    Column(
        Modifier.fillMaxWidth().background(c.field).statusBarsPadding().padding(start = 20.dp, end = 20.dp, bottom = 24.dp)
    ) {
        Row(Modifier.fillMaxWidth().heightIn(min = 60.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(state.today.show("EEEE d MMMM", appLocale()), style = MaterialTheme.typography.titleMedium, color = c.onFieldMuted, modifier = Modifier.weight(1f))
            IconButton(onClick = onSettings, modifier = Modifier.offset(x = 12.dp)) { Icon(Icons.Rounded.Settings, stringResource(R.string.settings), tint = c.onField) }
        }
        Spacer(Modifier.height(10.dp))
        Column(Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) {
            Text(
                stringResource(if (!hasBudget) R.string.today_spent_month else if (over) R.string.today_over else R.string.today_left),
                style = MaterialTheme.typography.titleLarge, color = c.onField
            )
            val digits = Money.number(number, state.code).length
            AmountText(
                display, state.code,
                style = when { digits <= 7 -> MaterialTheme.typography.displayLarge; digits <= 10 -> MaterialTheme.typography.displayMedium; else -> MaterialTheme.typography.displaySmall },
                color = if (over) c.brickOver else c.onField, symbolColor = c.onFieldMuted
            )
            Text(
                when {
                    !hasBudget -> stringResource(R.string.today_no_budget)
                    over && plan.tomorrow > 0 -> stringResource(R.string.today_over_detail, money(plan.tomorrow, state.code))
                    over -> stringResource(R.string.today_over_last_day)
                    else -> stringResource(
                        R.string.today_left_detail, money(plan.allowance, state.code),
                        plan.cycle.end.show("d MMMM", appLocale())
                    )
                },
                style = MaterialTheme.typography.bodyLarge, color = c.onFieldMuted
            )
        }
        Spacer(Modifier.height(22.dp))
        if (!hasBudget) {
            ActionButton(stringResource(R.string.set_budget), onSetBudget)
        } else {
            val summary = if (plan.finishedDays == 0) stringResource(R.string.wall_first_day)
            else pluralStringResource(R.plurals.wall_summary, plan.finishedDays, plan.daysInside, plan.finishedDays)
            MonthWall(plan.days, summary, Modifier.clickable(onClickLabel = stringResource(R.string.nav_history), onClick = onHistory))
            Spacer(Modifier.height(12.dp))
            Text(summary, style = MaterialTheme.typography.bodyMedium, color = c.onFieldMuted)
        }
    }
}

@Composable
fun NoEntries(onAdd: () -> Unit) = EmptyNote(stringResource(R.string.history_empty_title), stringResource(R.string.history_empty_body), action = stringResource(R.string.add_expense), onAction = onAdd)
