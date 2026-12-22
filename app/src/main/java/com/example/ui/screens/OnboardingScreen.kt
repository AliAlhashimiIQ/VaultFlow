package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.activity.compose.BackHandler
import com.example.R
import com.example.domain.BudgetEngine
import com.example.domain.Cycle
import com.example.ui.components.ActionButton
import com.example.ui.components.AmountField
import com.example.ui.components.AmountText
import com.example.ui.components.MonthWall
import com.example.ui.components.QuietButton
import com.example.ui.components.Segments
import com.example.ui.components.amountOf
import com.example.ui.components.appLocale
import com.example.ui.components.isArabic
import com.example.ui.components.money
import com.example.ui.components.show
import com.example.ui.theme.Vault
import java.time.LocalDate

/** Three questions. The field above them already shows the answer the app will give every morning. */
@Composable
fun OnboardingScreen(today: LocalDate, startStep: Int = 0, startBudget: String = "", onLanguage: (String) -> Unit, onFinish: (currency: String, budget: Double, startDay: Int) -> Unit) {
    val c = Vault.colors
    var step by rememberSaveable { mutableIntStateOf(startStep) }
    var currency by rememberSaveable { mutableStateOf("IQD") }
    var budget by rememberSaveable { mutableStateOf(startBudget) }
    var payday by rememberSaveable { mutableIntStateOf(1) }
    var picking by rememberSaveable { mutableStateOf(false) }
    BackHandler(step > 0) { step-- }

    val amount = amountOf(budget)
    val cycle = Cycle.containing(today, payday)
    val plan = BudgetEngine.plan(amount, emptyList(), 0.0, cycle, today, from = today)

    Column(Modifier.fillMaxSize().background(c.ground).imePadding()) {
        Column(Modifier.fillMaxWidth().background(c.field).statusBarsPadding().padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 24.dp)) {
            if (step == 0 || amount <= 0) {
                Text(stringResource(R.string.setup_title), style = MaterialTheme.typography.headlineLarge, color = c.onField, modifier = Modifier.semantics { heading() })
                Spacer(Modifier.height(6.dp))
                Text(stringResource(R.string.setup_body), style = MaterialTheme.typography.bodyLarge, color = c.onFieldMuted)
            } else {
                Text(stringResource(R.string.today_left), style = MaterialTheme.typography.titleLarge, color = c.onField)
                AmountText(plan.allowance, currency, MaterialTheme.typography.displayMedium, c.onField, symbolColor = c.onFieldMuted)
                Text(stringResource(R.string.setup_until, plan.cycle.end.show("d MMMM", appLocale())), style = MaterialTheme.typography.bodyLarge, color = c.onFieldMuted)
            }
            Spacer(Modifier.height(20.dp))
            MonthWall(plan.days, stringResource(R.string.wall_first_day))
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            when (step) {
                0 -> {
                    Question(stringResource(R.string.setup_language), null)
                    Segments(listOf("ar" to "العربية", "en" to "English"), if (isArabic()) "ar" else "en", onLanguage)
                    Question(stringResource(R.string.set_currency), null)
                    QuietButton(currencyName(currency), { picking = true }, Modifier.fillMaxWidth())
                }
                1 -> {
                    Question(stringResource(R.string.setup_budget), stringResource(R.string.setup_budget_body))
                    AmountField(budget, { budget = it }, stringResource(R.string.set_budget_row), currency)
                }
                else -> {
                    Question(stringResource(R.string.setup_payday), stringResource(R.string.setup_payday_body))
                    DayGrid(payday) { payday = it }
                }
            }
        }
        Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp).heightIn(min = 54.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (step == 1) TextButton(onClick = { budget = ""; onFinish(currency, 0.0, payday) }) { Text(stringResource(R.string.setup_skip)) }
            ActionButton(
                stringResource(if (step == 2) R.string.setup_finish else R.string.setup_next),
                { if (step == 2) onFinish(currency, amount, payday) else step++ }, Modifier.weight(1f), enabled = step != 1 || amount > 0
            )
        }
    }
    if (picking) CurrencySheet(currency, { picking = false }) { currency = it }
}

@Composable
private fun Question(title: String, body: String?) {
    Column {
        Text(title, style = MaterialTheme.typography.titleLarge, color = Vault.colors.ink, modifier = Modifier.semantics { heading() })
        if (body != null) Text(body, style = MaterialTheme.typography.bodyLarge, color = Vault.colors.muted, modifier = Modifier.padding(top = 4.dp))
    }
}
