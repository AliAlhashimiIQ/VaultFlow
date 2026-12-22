package com.example.ui.screens

import android.Manifest
import android.app.KeyguardManager
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.BuildConfig
import com.example.R
import com.example.data.BackupData
import com.example.data.local.entity.UserSettingsEntity
import com.example.domain.Keypad
import com.example.domain.Money
import com.example.domain.ProFeature
import com.example.ui.components.ActionButton
import com.example.ui.components.AmountField
import com.example.ui.components.ConfirmDialog
import com.example.ui.components.FormSheet
import com.example.ui.components.PageHeader
import com.example.ui.components.QuietButton
import com.example.ui.components.Segments
import com.example.ui.components.amountOf
import com.example.ui.components.isArabic
import com.example.ui.components.money
import com.example.ui.theme.Glaze
import com.example.ui.theme.Vault
import com.example.ui.viewmodel.VaultState
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Everything Settings can do, so the screen can be drawn in tests without the database. */
interface SettingsActions {
    val lockEnabled: Boolean
    val reminderEnabled: Boolean
    val reminderHour: Int
    fun edit(change: (UserSettingsEntity) -> UserSettingsEntity)
    fun setLanguage(language: String)
    fun setLock(enabled: Boolean)
    fun setReminder(enabled: Boolean, hour: Int)
    fun export(csv: Boolean)
    fun import()
    fun erase()
    fun needPro(feature: ProFeature?)
    fun openCategories()
}

private enum class Ask { LANGUAGE, CURRENCY, SECOND, BUDGET, PAYDAY, LOOK, HOUR, ERASE, NO_LOCK }

@Composable
fun SettingsScreen(state: VaultState, actions: SettingsActions, startWithBudget: Boolean, onBack: () -> Unit) {
    val c = Vault.colors
    val s = state.settings
    val context = LocalContext.current
    var ask by remember { mutableStateOf(if (startWithBudget) Ask.BUDGET else null) }
    var lock by remember { mutableStateOf(actions.lockEnabled) }
    var reminder by remember { mutableStateOf(actions.reminderEnabled) }
    var hour by remember { mutableStateOf(actions.reminderHour) }
    fun turnOnReminder(on: Boolean) { reminder = on; actions.setReminder(on, hour) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> turnOnReminder(granted) }

    Column(Modifier.fillMaxSize().background(c.ground).statusBarsPadding().navigationBarsPadding()) {
        PageHeader(stringResource(R.string.settings), onBack)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 32.dp)) {
            ProRow(state) { actions.needPro(null) }

            Group(stringResource(R.string.set_money))
            SettingRow(Icons.Rounded.AccountBalanceWallet, stringResource(R.string.set_budget_row), if (s.monthlyBudget > 0) money(s.monthlyBudget, state.code) else stringResource(R.string.set_none)) { ask = Ask.BUDGET }
            SettingRow(Icons.Rounded.CalendarMonth, stringResource(R.string.set_payday), stringResource(R.string.set_payday_value, s.cycleStartDay)) { ask = Ask.PAYDAY }
            SettingRow(Icons.Rounded.Payments, stringResource(R.string.set_currency), currencyName(s.currencyCode)) { ask = Ask.CURRENCY }
            val rate = if (s.secondCurrency.isNotEmpty() && s.secondRate > 0) "${money(1.0, s.secondCurrency)} = ${money(s.secondRate, state.code)}" else stringResource(R.string.set_none)
            SettingRow(Icons.Rounded.CurrencyExchange, stringResource(R.string.set_second), rate) { if (state.pro.active || s.secondCurrency.isNotEmpty()) ask = Ask.SECOND else actions.needPro(ProFeature.SECOND_CURRENCY) }
            SettingRow(Icons.Rounded.Category, stringResource(R.string.set_categories), null) { actions.openCategories() }

            Group(stringResource(R.string.set_look))
            SettingRow(Icons.Rounded.Language, stringResource(R.string.set_language), stringResource(R.string.language_name)) { ask = Ask.LANGUAGE }
            SettingRow(Icons.Rounded.Palette, stringResource(R.string.set_theme), stringResource(Glaze.of(s.accentTheme).label)) { ask = Ask.LOOK }

            Group(stringResource(R.string.set_daily))
            SwitchRow(Icons.Rounded.NotificationsNone, stringResource(R.string.set_reminder), stringResource(R.string.set_reminder_body), reminder) { on ->
                val needsAsk = on && Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                if (needsAsk) permission.launch(Manifest.permission.POST_NOTIFICATIONS) else turnOnReminder(on)
            }
            if (reminder) SettingRow(Icons.Rounded.Schedule, stringResource(R.string.set_hour), hourName(hour)) { ask = Ask.HOUR }
            SwitchRow(Icons.Rounded.Lock, stringResource(R.string.set_lock), stringResource(R.string.set_lock_body), lock) { on ->
                if (on && !context.getSystemService(KeyguardManager::class.java).isDeviceSecure) ask = Ask.NO_LOCK
                else { lock = on; actions.setLock(on) }
            }

            Group(stringResource(R.string.set_data))
            Text(stringResource(R.string.set_data_body), style = MaterialTheme.typography.bodyMedium, color = c.muted, modifier = Modifier.padding(horizontal = 20.dp).padding(bottom = 6.dp))
            SettingRow(Icons.Rounded.FileUpload, stringResource(R.string.set_backup), null) { actions.export(false) }
            SettingRow(Icons.Rounded.FileDownload, stringResource(R.string.set_restore), null) { actions.import() }
            SettingRow(Icons.Rounded.TableChart, stringResource(R.string.set_csv), null) { actions.export(true) }
            SettingRow(Icons.Rounded.DeleteForever, stringResource(R.string.set_erase), null, danger = true) { ask = Ask.ERASE }

            Text("${stringResource(R.string.app_name)} ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodySmall, color = c.muted, modifier = Modifier.padding(horizontal = 20.dp, vertical = 20.dp))
        }
    }

    val close = { ask = null }
    when (ask) {
        null -> Unit
        Ask.LANGUAGE -> Choices(stringResource(R.string.set_language), listOf("en" to "English", "ar" to "العربية"), if (isArabic()) "ar" else "en", close) { actions.setLanguage(it) }
        Ask.CURRENCY -> CurrencySheet(s.currencyCode, close) { code ->
            actions.edit { it.copy(currencyCode = code, currencySymbol = code, secondCurrency = if (it.secondCurrency == code) "" else it.secondCurrency) }
        }
        Ask.SECOND -> SecondCurrencySheet(state, close, actions)
        Ask.BUDGET -> BudgetSheet(state, close) { value -> actions.edit { it.copy(monthlyBudget = value) } }
        Ask.PAYDAY -> FormSheet(stringResource(R.string.set_payday), close) {
            Text(stringResource(R.string.setup_payday_body), style = MaterialTheme.typography.bodyLarge, color = c.muted)
            DayGrid(s.cycleStartDay) { day -> actions.edit { it.copy(cycleStartDay = day) }; close() }
        }
        Ask.LOOK -> LookSheet(state, close, actions)
        Ask.HOUR -> Choices(stringResource(R.string.set_hour), (7..23).map { it to hourName(it) }, hour, close) { hour = it; actions.setReminder(true, it) }
        Ask.ERASE -> ConfirmDialog(stringResource(R.string.erase_title), stringResource(R.string.erase_body), stringResource(R.string.erase_confirm), { actions.erase() }, close)
        Ask.NO_LOCK -> FormSheet(stringResource(R.string.no_lock_title), close) {
            Text(stringResource(R.string.no_lock_body), style = MaterialTheme.typography.bodyLarge, color = c.muted)
            ActionButton(stringResource(R.string.done), close, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun ProRow(state: VaultState, onClick: () -> Unit) {
    val c = Vault.colors
    Row(
        Modifier.padding(horizontal = 20.dp, vertical = 8.dp).fillMaxWidth().clip(MaterialTheme.shapes.medium).background(c.field).clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.pro_name), style = MaterialTheme.typography.titleMedium, color = c.onField)
            Text(
                when {
                    state.pro.owned -> stringResource(R.string.pro_owned)
                    state.pro.trialDaysLeft > 0 -> pluralStringResource(R.plurals.pro_trial_left, state.pro.trialDaysLeft, state.pro.trialDaysLeft)
                    else -> stringResource(R.string.pro_free_now)
                },
                style = MaterialTheme.typography.bodyMedium, color = c.onFieldMuted
            )
        }
        Icon(Icons.Rounded.GridOn, null, tint = c.brickToday)
    }
}

@Composable
private fun Group(title: String) = Text(
    title, style = MaterialTheme.typography.titleLarge, color = Vault.colors.ink,
    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 4.dp).semantics { heading() }
)

@Composable
private fun SettingRow(icon: ImageVector, title: String, value: String?, danger: Boolean = false, onClick: () -> Unit) {
    val c = Vault.colors
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 54.dp).padding(horizontal = 20.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = if (danger) c.over else c.accent, modifier = Modifier.size(22.dp))
        Text(title, style = MaterialTheme.typography.bodyLarge, color = if (danger) c.over else c.ink, modifier = Modifier.weight(1f).padding(horizontal = 16.dp))
        if (value != null) Text(value, style = MaterialTheme.typography.titleSmall, color = c.muted, textAlign = TextAlign.End, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun SwitchRow(icon: ImageVector, title: String, body: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val c = Vault.colors
    Row(Modifier.fillMaxWidth().clickable(role = Role.Switch) { onChange(!checked) }.padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = c.accent, modifier = Modifier.size(22.dp))
        Column(Modifier.weight(1f).padding(horizontal = 16.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = c.ink)
            Text(body, style = MaterialTheme.typography.bodySmall, color = c.muted)
        }
        Switch(checked, onChange)
    }
}

@Composable
fun currencyName(code: String): String = Money.currency(code).let { if (isArabic()) java.util.Currency.getInstance(code).getDisplayName(Locale.forLanguageTag("ar")) else it.name }

@Composable
private fun hourName(hour: Int): String = LocalTime.of(hour, 0).format(DateTimeFormatter.ofPattern("h:mm a", com.example.ui.components.appLocale()))

@Composable
private fun <T> Choices(title: String, options: List<Pair<T, String>>, selected: T, onClose: () -> Unit, onPick: (T) -> Unit) {
    FormSheet(title, onClose) {
        Column { options.forEach { (value, label) -> ChoiceRow(label, null, value == selected) { onPick(value); onClose() } } }
    }
}

@Composable
private fun ChoiceRow(label: String, detail: String?, isSelected: Boolean, onClick: () -> Unit) {
    val c = Vault.colors
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable(role = Role.RadioButton, onClick = onClick).semantics { selected = isSelected }.heightIn(min = 52.dp).padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = if (isSelected) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge, color = c.ink, modifier = Modifier.weight(1f))
        if (detail != null) Text(detail, style = MaterialTheme.typography.bodyMedium, color = c.muted)
        if (isSelected) Icon(Icons.Rounded.Check, null, tint = c.accent, modifier = Modifier.padding(start = 12.dp))
    }
}

@Composable
fun CurrencySheet(selected: String, onClose: () -> Unit, exclude: String = "", onPick: (String) -> Unit) {
    FormSheet(stringResource(R.string.set_currency), onClose) {
        Column {
            Money.currencies.filter { it.code != exclude }.forEach { ChoiceRow(currencyName(it.code), it.code, it.code == selected) { onPick(it.code); onClose() } }
        }
    }
}

@Composable
private fun SecondCurrencySheet(state: VaultState, onClose: () -> Unit, actions: SettingsActions) {
    val main = state.code
    var code by remember { mutableStateOf(state.settings.secondCurrency.ifEmpty { if (main == "USD") "IQD" else "USD" }) }
    var rate by remember { mutableStateOf(if (state.settings.secondRate > 0) Keypad.fromAmount(state.settings.secondRate) else "") }
    var picking by remember { mutableStateOf(false) }
    FormSheet(stringResource(R.string.set_second), onClose) {
        Text(stringResource(R.string.second_body), style = MaterialTheme.typography.bodyLarge, color = Vault.colors.muted)
        QuietButton(currencyName(code), { picking = true }, Modifier.fillMaxWidth())
        AmountField(rate, { rate = it }, stringResource(R.string.second_rate, money(1.0, code)), main)
        ActionButton(stringResource(R.string.save), {
            actions.edit { it.copy(secondCurrency = code, secondRate = amountOf(rate)) }; onClose()
        }, Modifier.fillMaxWidth(), enabled = amountOf(rate) > 0)
        if (state.settings.secondCurrency.isNotEmpty()) QuietButton(stringResource(R.string.second_off), { actions.edit { it.copy(secondCurrency = "", secondRate = 0.0) }; onClose() }, Modifier.fillMaxWidth())
    }
    if (picking) CurrencySheet(code, { picking = false }, exclude = main) { if (it != code) rate = ""; code = it }
}

@Composable
private fun BudgetSheet(state: VaultState, onClose: () -> Unit, onSave: (Double) -> Unit) {
    var text by remember { mutableStateOf(if (state.settings.monthlyBudget > 0) Keypad.fromAmount(state.settings.monthlyBudget) else "") }
    FormSheet(stringResource(R.string.set_budget_row), onClose) {
        Text(stringResource(R.string.budget_body), style = MaterialTheme.typography.bodyLarge, color = Vault.colors.muted)
        AmountField(text, { text = it }, stringResource(R.string.set_budget_row), state.code)
        ActionButton(stringResource(R.string.save), { onSave(amountOf(text)); onClose() }, Modifier.fillMaxWidth(), enabled = amountOf(text) > 0)
        if (state.settings.monthlyBudget > 0) QuietButton(stringResource(R.string.budget_off), { onSave(0.0); onClose() }, Modifier.fillMaxWidth())
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DayGrid(selectedDay: Int, onPick: (Int) -> Unit) {
    val c = Vault.colors
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        (1..31).chunked(7).forEach { week ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                week.forEach { day ->
                    val on = day == selectedDay
                    Box(
                        Modifier.weight(1f).height(48.dp).clip(MaterialTheme.shapes.small).background(if (on) c.field else c.surface).clickable { onPick(day) }.semantics { selected = on },
                        contentAlignment = Alignment.Center
                    ) { Text(day.toString(), style = MaterialTheme.typography.titleMedium, color = if (on) c.onField else c.ink) }
                }
                repeat(7 - week.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LookSheet(state: VaultState, onClose: () -> Unit, actions: SettingsActions) {
    val c = Vault.colors
    val current = Glaze.of(state.settings.accentTheme)
    FormSheet(stringResource(R.string.set_theme), onClose) {
        Segments(
            listOf("SYSTEM" to stringResource(R.string.theme_system), "LIGHT" to stringResource(R.string.theme_light), "DARK" to stringResource(R.string.theme_dark)),
            state.settings.themeMode, { mode -> actions.edit { it.copy(themeMode = mode) } }
        )
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Glaze.entries.forEach { glaze ->
                val preview = glaze.colors(c.isDark)
                val on = glaze == current
                Row(
                    Modifier.fillMaxWidth().height(60.dp).clip(MaterialTheme.shapes.medium).background(preview.field)
                        .border(3.dp, if (on) c.action else Color.Transparent, MaterialTheme.shapes.medium)
                        .clickable { if (on || glaze == Glaze.LAPIS || state.pro.active) actions.edit { it.copy(accentTheme = glaze.name) } else { onClose(); actions.needPro(ProFeature.GLAZES) } }
                        .semantics { selected = on }.padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(stringResource(glaze.label), style = MaterialTheme.typography.titleMedium, color = preview.onField, modifier = Modifier.weight(1f))
                    listOf(preview.brickInside, preview.brickInside, preview.brickToday, preview.brickAhead).forEach { Box(Modifier.size(26.dp, 14.dp).clip(MaterialTheme.shapes.extraSmall).background(it)) }
                }
            }
        }
        ActionButton(stringResource(R.string.done), onClose, Modifier.fillMaxWidth())
    }
}

/** Shown after a file was read and before anything is changed. */
@Composable
fun ImportSheet(data: BackupData, onReplace: () -> Unit, onMerge: () -> Unit, onClose: () -> Unit) {
    var sure by remember { mutableStateOf(false) }
    FormSheet(stringResource(R.string.set_restore), onClose) {
        Text(pluralStringResource(R.plurals.import_found, data.transactions.size, data.transactions.size), style = MaterialTheme.typography.titleMedium, color = Vault.colors.ink)
        Text(stringResource(R.string.import_body), style = MaterialTheme.typography.bodyLarge, color = Vault.colors.muted)
        ActionButton(stringResource(R.string.import_merge), onMerge, Modifier.fillMaxWidth())
        QuietButton(stringResource(R.string.import_replace), { sure = true }, Modifier.fillMaxWidth(), danger = true)
    }
    if (sure) ConfirmDialog(stringResource(R.string.import_replace_title), stringResource(R.string.import_replace_body), stringResource(R.string.import_replace), onReplace) { sure = false }
}
