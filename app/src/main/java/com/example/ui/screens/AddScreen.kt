package com.example.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.entity.TransactionEntity
import com.example.domain.Keypad
import com.example.domain.Money
import com.example.domain.toLocalDate
import com.example.domain.toTimestamp
import com.example.ui.components.ActionButton
import com.example.ui.components.CategoryIcons
import com.example.ui.components.Chip
import com.example.ui.components.DateDialog
import com.example.ui.components.FormSheet
import com.example.ui.components.PageHeader
import com.example.ui.components.Segments
import com.example.ui.components.VaultField
import com.example.ui.components.dayName
import com.example.ui.components.isArabic
import com.example.ui.components.money
import com.example.ui.theme.Vault
import com.example.ui.viewmodel.VaultState
import java.time.LocalDate

/** Amount, category, save. Also used to edit, with [editing] filled in. */
@Composable
fun AddScreen(
    state: VaultState, editing: TransactionEntity?,
    onClose: () -> Unit, onSave: (TransactionEntity) -> Unit, onDelete: (TransactionEntity) -> Unit,
    onNewCategory: (income: Boolean) -> Unit, onNewGoal: () -> Unit
) {
    val c = Vault.colors
    val haptic = LocalHapticFeedback.current
    val main = state.settings.currencyCode
    val second = state.settings.secondCurrency.takeIf { it.isNotEmpty() && state.settings.secondRate > 0 && state.pro.active }

    var type by rememberSaveable { mutableStateOf(editing?.type ?: "EXPENSE") }
    var inSecond by rememberSaveable { mutableStateOf(second != null && editing?.originalCurrency == second) }
    var pad by rememberSaveable {
        mutableStateOf(editing?.let { Keypad.fromAmount(if (inSecond) it.originalAmount ?: it.amount else kotlin.math.abs(it.amount)) } ?: "")
    }
    var categoryId by rememberSaveable { mutableLongStateOf(editing?.takeIf { it.type != "SAVINGS_DEPOSIT" }?.categoryId ?: -1L) }
    var goalId by rememberSaveable { mutableLongStateOf(editing?.savingsGoalId ?: state.goals.firstOrNull { !it.isCompleted }?.id ?: -1L) }
    var note by rememberSaveable { mutableStateOf(editing?.note ?: "") }
    var day by rememberSaveable { mutableLongStateOf((editing?.timestamp?.toLocalDate() ?: state.today).toEpochDay()) }
    var noteOpen by remember { mutableStateOf(false) }
    var dateOpen by remember { mutableStateOf(false) }
    var allCategories by rememberSaveable { mutableStateOf(false) }

    val typedCode = if (inSecond && second != null) second else main
    val typed = Money.round(Keypad.evaluate(pad), typedCode)
    val amount = if (typedCode == main) typed else Money.round(typed * state.settings.secondRate, main)
    val income = type == "INCOME"
    val saving = type == "SAVINGS_DEPOSIT"
    val categories = state.categoriesByUse.filter { it.isIncome == income }
    val category = categories.firstOrNull { it.id == categoryId }
    val goal = state.goals.firstOrNull { it.id == goalId }
    val ready = amount > 0 && if (saving) goal != null else category != null

    fun save() {
        val date = LocalDate.ofEpochDay(day)
        val keepTime = editing != null && editing.timestamp.toLocalDate() == date
        val base = editing ?: TransactionEntity(amount = 0.0, type = type, categoryId = 0, categoryName = "", categoryIcon = "", categoryColor = "")
        val entry = base.copy(
            type = type, note = note.trim(),
            timestamp = if (keepTime) editing!!.timestamp else date.toTimestamp(state.today),
            originalAmount = typed.takeIf { typedCode != main }, originalCurrency = typedCode.takeIf { it != main }
        )
        if (saving) {
            val g = goal ?: return
            // Editing money taken out of a goal keeps its direction.
            val signed = if (editing != null && editing.type == "SAVINGS_DEPOSIT" && editing.amount < 0) -amount else amount
            onSave(entry.copy(amount = signed, categoryId = 0, categoryName = g.title, categoryIcon = g.iconName, categoryColor = g.colorHex, savingsGoalId = g.id, savingsGoalTitle = g.title))
        } else {
            val cat = category ?: return
            onSave(entry.copy(amount = amount, categoryId = cat.id, categoryName = cat.name, categoryIcon = cat.iconName, categoryColor = cat.colorHex, savingsGoalId = null, savingsGoalTitle = null))
        }
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    Column(Modifier.fillMaxSize().background(c.ground).statusBarsPadding().navigationBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        PageHeader(stringResource(if (editing != null) R.string.edit_entry else R.string.new_entry), onClose, close = true) {
            if (editing != null) IconButton(onClick = { onDelete(editing) }) { Icon(Icons.Rounded.DeleteOutline, stringResource(R.string.delete), tint = c.over) }
        }
        Column(Modifier.widthIn(max = 560.dp).weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            Segments(
                listOf("EXPENSE" to stringResource(R.string.type_spent), "INCOME" to stringResource(R.string.type_received), "SAVINGS_DEPOSIT" to stringResource(R.string.type_saved)),
                type, { type = it; allCategories = false }
            )
            Spacer(Modifier.height(14.dp))
            Row(Modifier.heightIn(min = 72.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    val display = Keypad.display(pad)
                    // The expression reads left to right in both languages, like on any calculator.
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Text(
                            display, maxLines = 1, softWrap = false, overflow = TextOverflow.Clip,
                            style = when { display.length <= 9 -> MaterialTheme.typography.displayLarge; display.length <= 13 -> MaterialTheme.typography.displayMedium; display.length <= 19 -> MaterialTheme.typography.headlineLarge; else -> MaterialTheme.typography.titleMedium },
                            color = if (pad.isEmpty()) c.muted else if (income) c.moneyIn else c.ink,
                            textAlign = if (isArabic()) TextAlign.Right else TextAlign.Left,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    val isSum = pad.drop(1).any { it == '+' || it == '-' }
                    if (isSum || typedCode != main) Text(
                        if (isSum && typedCode == main) "= ${money(amount, main)}" else if (typedCode != main) "${money(typed, typedCode)} = ${money(amount, main)}" else "",
                        style = MaterialTheme.typography.bodyLarge, color = c.muted, maxLines = 1
                    )
                }
                Spacer(Modifier.size(12.dp))
                if (second != null) Chip(Money.symbol(typedCode, isArabic()), false, { inSecond = !inSecond; pad = "" }, leading = Icons.Rounded.SwapVert)
                else Text(Money.symbol(main, isArabic()), style = MaterialTheme.typography.titleLarge, color = c.muted)
            }
            Spacer(Modifier.height(12.dp))

            if (amount > 0 && !ready) {
                Text(stringResource(if (saving) R.string.pick_goal else R.string.pick_category), style = MaterialTheme.typography.titleSmall, color = c.accent, modifier = Modifier.padding(bottom = 8.dp))
            }
            if (saving) GoalChoices(state, goalId, { goalId = it }, onNewGoal)
            else CategoryGrid(categories, categoryId, allCategories, { categoryId = it }, { allCategories = true }, { onNewCategory(income) })

            Spacer(Modifier.height(12.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip(dayName(LocalDate.ofEpochDay(day), state.today), false, { dateOpen = true }, leading = Icons.Rounded.CalendarToday)
                Chip(note.ifBlank { stringResource(R.string.add_note) }, false, { noteOpen = true }, Modifier.widthIn(max = 260.dp), leading = Icons.AutoMirrored.Rounded.Notes)
            }
            Spacer(Modifier.height(12.dp))
        }
        Pad(
            decimals = Money.currency(typedCode).decimals,
            onKey = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); pad = Keypad.press(pad, it, Money.currency(typedCode).decimals) },
            onBackspace = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); pad = Keypad.backspace(pad) },
            onClear = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); pad = "" },
            ready = ready, onSave = ::save
        )
    }

    if (noteOpen) FormSheet(stringResource(R.string.add_note), { noteOpen = false }) {
        VaultField(note, { note = it.take(140) }, stringResource(R.string.note))
        val recent = state.transactions.asSequence().filter { it.note.isNotBlank() && it.recurringId == null && (categoryId < 0 || it.categoryId == categoryId) }.map { it.note }.distinct().take(6).toList()
        if (recent.isNotEmpty()) RecentNotes(recent) { note = it; noteOpen = false }
        ActionButton(stringResource(R.string.done), { noteOpen = false }, Modifier.fillMaxWidth())
    }
    if (dateOpen) DateDialog(LocalDate.ofEpochDay(day), { dateOpen = false }) { day = it.toEpochDay(); dateOpen = false }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecentNotes(notes: List<String>, onPick: (String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { notes.forEach { Chip(it, false, { onPick(it) }) } }
}

@Composable
private fun GoalChoices(state: VaultState, selected: Long, onSelect: (Long) -> Unit, onNewGoal: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (state.goals.isEmpty()) Text(stringResource(R.string.goals_empty_body), style = MaterialTheme.typography.bodyLarge, color = Vault.colors.muted)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            state.goals.forEach { goal -> Chip(goal.title, goal.id == selected, { onSelect(goal.id) }, leading = CategoryIcons.icon(goal.iconName)) }
            Chip(stringResource(R.string.new_goal), false, onNewGoal)
        }
    }
}

/** Seven most used categories plus "More": two rows, no sideways hunting. */
@Composable
private fun CategoryGrid(
    categories: List<com.example.data.local.entity.CategoryEntity>, selected: Long, all: Boolean,
    onSelect: (Long) -> Unit, onMore: () -> Unit, onNew: () -> Unit
) {
    val short = categories.take(7).let { top -> if (selected > 0 && top.none { it.id == selected }) top.dropLast(1) + categories.filter { it.id == selected } else top }
    val shown = if (all || categories.size <= 7) categories else short
    val isWhole = all || categories.size <= 7
    val last = stringResource(if (isWhole) R.string.new_short else R.string.more)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        // The null after the categories is the "More" or "New" cell.
        (shown + null).chunked(4).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { cat ->
                    if (cat != null) CategoryCell(cat.name, cat.iconName, cat.colorHex, cat.id == selected) { onSelect(cat.id) }
                    else CategoryCell(last, if (isWhole) "add" else "more", null, false, if (isWhole) onNew else onMore)
                }
                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun RowScope.CategoryCell(name: String, icon: String, colorHex: String?, isSelected: Boolean, onClick: () -> Unit) {
    val c = Vault.colors
    val color = colorHex?.let { CategoryIcons.color(it) } ?: c.raised
    Column(
        Modifier.weight(1f).height(66.dp).clip(MaterialTheme.shapes.small).background(if (isSelected) color else c.surface)
            .clickable(onClick = onClick).semantics { selected = isSelected }.padding(horizontal = 1.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
    ) {
        val image = when (icon) { "add" -> Icons.Rounded.Add; "more" -> Icons.Rounded.MoreHoriz; else -> CategoryIcons.icon(icon) }
        Icon(image, null, tint = if (isSelected) c.onField else if (colorHex == null) c.muted else if (c.isDark) c.ink else color, modifier = Modifier.size(24.dp))
        Spacer(Modifier.height(4.dp))
        Text(name, style = MaterialTheme.typography.labelSmall, color = if (isSelected) c.onField else c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun Pad(decimals: Int, onKey: (String) -> Unit, onBackspace: () -> Unit, onClear: () -> Unit, ready: Boolean, onSave: () -> Unit) {
    val c = Vault.colors
    // Digits keep phone order in Arabic too, so the pad itself is never mirrored.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        // Dinars have no useful decimals, so those keys type thousands instead: 25 then 000 is 25,000.
        val last = if (decimals == 0) listOf("00", "0", "000") else listOf(".", "0", "00")
        Row(
            Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 10.dp).height(254.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Column(Modifier.weight(3f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), last).forEach { row ->
                    Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        row.forEach { key -> PadKey(Modifier.weight(1f), { onKey(key) }) { Text(key, style = MaterialTheme.typography.headlineMedium, color = c.ink) } }
                    }
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                PadKey(Modifier.weight(1f), onBackspace, onLongClick = onClear) {
                    Icon(Icons.AutoMirrored.Rounded.Backspace, stringResource(R.string.key_backspace), tint = c.ink)
                }
                val plus = stringResource(R.string.key_plus)
                PadKey(Modifier.weight(1f).semantics { contentDescription = plus }, { onKey("+") }) { Text("+", style = MaterialTheme.typography.headlineMedium, color = c.ink) }
                val save = stringResource(R.string.save)
                // One brick two courses tall: the only ochre thing on the screen.
                PadKey(
                    Modifier.weight(2f).padding(top = 0.dp).semantics { contentDescription = save }, onSave,
                    enabled = ready, background = if (ready) c.action else c.raised
                ) { Icon(Icons.Rounded.Check, null, tint = if (ready) c.onAction else c.muted, modifier = Modifier.size(34.dp)) }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PadKey(
    modifier: Modifier, onClick: () -> Unit, onLongClick: (() -> Unit)? = null, enabled: Boolean = true,
    background: Color = Vault.colors.surface, content: @Composable () -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    Box(
        modifier.fillMaxSize().graphicsLayer { val s = if (pressed) 0.95f else 1f; scaleX = s; scaleY = s }
            .clip(MaterialTheme.shapes.small).background(background)
            .combinedClickable(source, ripple(), enabled = enabled, role = Role.Button, onLongClick = onLongClick, onClick = onClick),
        contentAlignment = Alignment.Center
    ) { content() }
}
