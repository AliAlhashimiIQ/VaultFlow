package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.entity.TransactionEntity
import com.example.domain.Money
import com.example.ui.theme.Vault
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun appLocale(): Locale = LocalConfiguration.current.locales[0]

@Composable
fun isArabic(): Boolean = appLocale().language == "ar"

@Composable
fun money(amount: Double, code: String, signed: Boolean = false): String = Money.format(amount, code, isArabic(), signed)

fun LocalDate.show(pattern: String, locale: Locale): String = format(DateTimeFormatter.ofPattern(pattern, locale))

@Composable
fun dayName(date: LocalDate, today: LocalDate): String = when (date) {
    today -> stringResource(R.string.day_today)
    today.minusDays(1) -> stringResource(R.string.day_yesterday)
    today.plusDays(1) -> stringResource(R.string.day_tomorrow)
    else -> date.show(if (date.year == today.year) "EEEE d MMMM" else "d MMMM yyyy", appLocale())
}

/**
 * The number at full size with its currency set smaller, so the figure reads first. Two texts on one baseline:
 * a single text with two sizes is measured too narrow on Android and loses its last letter.
 */
@Composable
fun AmountText(amount: Double, code: String, style: TextStyle, color: Color, modifier: Modifier = Modifier, symbolColor: Color = color) {
    val currency = Money.currency(code)
    val symbol = Money.symbol(code, isArabic())
    val figure = (if (amount < 0) "\u2212" else "") + (if (currency.prefix) symbol else "") + Money.number(amount, code)
    Row(modifier.semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("\u2066$figure\u2069", style = style, color = color, maxLines = 1, softWrap = false, modifier = Modifier.alignByBaseline())
        if (!currency.prefix) Text(
            symbol, color = symbolColor, maxLines = 1, softWrap = false, modifier = Modifier.alignByBaseline(),
            style = style.copy(fontSize = style.fontSize * 0.45f, lineHeight = style.lineHeight * 0.45f, fontWeight = FontWeight.Medium, letterSpacing = 0.sp)
        )
    }
}

@Composable
fun IconTile(iconName: String, colorHex: String, modifier: Modifier = Modifier, size: Dp = 40.dp) {
    Box(modifier.size(size).clip(MaterialTheme.shapes.small).background(CategoryIcons.color(colorHex)), contentAlignment = Alignment.Center) {
        Icon(CategoryIcons.icon(iconName), contentDescription = null, tint = Color.White, modifier = Modifier.size(size * 0.52f))
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, action: String? = null, onAction: () -> Unit = {}) {
    Row(modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.titleLarge, color = Vault.colors.ink, modifier = Modifier.weight(1f).semantics { heading() })
        if (action != null) TextButton(onClick = onAction) { Text(action) }
    }
}

/** One entry. The amount carries a sign as well as a colour. */
@Composable
fun EntryRow(tx: TransactionEntity, code: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = Vault.colors
    val saving = tx.type == "SAVINGS_DEPOSIT"
    val title = tx.note.ifBlank { if (saving) tx.savingsGoalTitle ?: tx.categoryName else tx.categoryName }
    val original = tx.originalCurrency?.let { oc -> tx.originalAmount?.let { money(it, oc) } }
    val detail = when {
        saving -> stringResource(if (tx.amount >= 0) R.string.entry_into_goal else R.string.entry_from_goal, tx.savingsGoalTitle ?: tx.categoryName)
        tx.note.isNotBlank() -> tx.categoryName
        else -> null
    }
    Row(
        modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 9.dp).heightIn(min = 46.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconTile(tx.categoryIcon, tx.categoryColor)
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (detail != null) Text(detail, style = MaterialTheme.typography.bodySmall, color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Column(horizontalAlignment = Alignment.End) {
            val signed = when (tx.type) { "INCOME" -> tx.amount; "EXPENSE" -> -tx.amount; else -> -tx.amount }
            Text(
                money(signed, code, signed = true), style = MaterialTheme.typography.titleMedium,
                color = if (signed > 0) c.moneyIn else c.ink, maxLines = 1
            )
            if (original != null) Text(original, style = MaterialTheme.typography.bodySmall, color = c.muted)
        }
    }
}

// Buttons. Ochre is reserved for the one thing the screen is for.

@Composable
fun ActionButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val c = Vault.colors
    Button(
        onClick = onClick, enabled = enabled, shape = MaterialTheme.shapes.medium,
        colors = ButtonDefaults.buttonColors(containerColor = c.action, contentColor = c.onAction, disabledContainerColor = c.raised, disabledContentColor = c.muted),
        modifier = modifier.heightIn(min = 54.dp)
    ) { Text(text, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis) }
}

@Composable
fun QuietButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, danger: Boolean = false, enabled: Boolean = true) {
    val c = Vault.colors
    OutlinedButton(
        onClick = onClick, enabled = enabled, shape = MaterialTheme.shapes.medium,
        colors = ButtonDefaults.outlinedButtonColors(contentColor = if (danger) c.over else c.ink),
        modifier = modifier.heightIn(min = 54.dp)
    ) { Text(text, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis) }
}

// Fields

@Composable
fun VaultField(
    value: String, onValueChange: (String) -> Unit, label: String, modifier: Modifier = Modifier,
    keyboard: KeyboardType = KeyboardType.Text, error: String? = null, singleLine: Boolean = true, capitals: KeyboardCapitalization = KeyboardCapitalization.Sentences
) {
    val c = Vault.colors
    OutlinedTextField(
        value = value, onValueChange = onValueChange, label = { Text(label) }, singleLine = singleLine, maxLines = if (singleLine) 1 else 4, isError = error != null,
        supportingText = error?.let { { Text(it) } },
        keyboardOptions = KeyboardOptions(capitalization = capitals, keyboardType = keyboard),
        shape = MaterialTheme.shapes.medium, textStyle = MaterialTheme.typography.bodyLarge,
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = c.surface, unfocusedContainerColor = c.surface, errorContainerColor = c.surface,
            focusedBorderColor = c.accent, unfocusedBorderColor = c.line, cursorColor = c.accent, focusedLabelColor = c.accent,
            unfocusedLabelColor = c.muted, focusedTextColor = c.ink, unfocusedTextColor = c.ink
        ),
        modifier = modifier.fillMaxWidth()
    )
}

/** Turns what people type, Arabic digits and thousands separators included, into something parseable. */
fun cleanAmount(raw: String): String = buildString {
    raw.forEach { ch ->
        when {
            ch.isDigit() -> append(Character.getNumericValue(ch))
            (ch == '.' || ch == '\u066B') && '.' !in this -> append('.')
        }
    }
}.take(13)

fun amountOf(text: String): Double = text.toDoubleOrNull() ?: 0.0

@Composable
fun AmountField(value: String, onValueChange: (String) -> Unit, label: String, code: String, modifier: Modifier = Modifier) {
    val c = Vault.colors
    OutlinedTextField(
        value = value, onValueChange = { onValueChange(cleanAmount(it)) }, label = { Text(label) }, singleLine = true,
        suffix = { Text(Money.symbol(code, isArabic()), color = c.muted) },
        visualTransformation = ThousandsTransformation,
        keyboardOptions = KeyboardOptions(keyboardType = if (Money.currency(code).decimals == 0) KeyboardType.Number else KeyboardType.Decimal),
        shape = MaterialTheme.shapes.medium, textStyle = MaterialTheme.typography.titleLarge,
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = c.surface, unfocusedContainerColor = c.surface, focusedBorderColor = c.accent, unfocusedBorderColor = c.line,
            cursorColor = c.accent, focusedLabelColor = c.accent, unfocusedLabelColor = c.muted, focusedTextColor = c.ink, unfocusedTextColor = c.ink
        ),
        modifier = modifier.fillMaxWidth()
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateField(date: LocalDate?, onPick: (LocalDate) -> Unit, label: String, modifier: Modifier = Modifier) {
    val c = Vault.colors
    var open by remember { mutableStateOf(false) }
    Row(
        modifier.fillMaxWidth().heightIn(min = 56.dp).clip(MaterialTheme.shapes.medium).background(c.surface).clickable { open = true }.padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = c.muted, modifier = Modifier.weight(1f))
        Text(date?.show("d MMMM yyyy", appLocale()) ?: stringResource(R.string.date_none), style = MaterialTheme.typography.titleMedium, color = c.ink)
        Spacer(Modifier.size(12.dp))
        Icon(Icons.Rounded.CalendarToday, null, tint = c.accent, modifier = Modifier.size(20.dp))
    }
    if (open) DateDialog(date ?: LocalDate.now(), { open = false }) { onPick(it); open = false }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateDialog(initial: LocalDate, onDismiss: () -> Unit, onPick: (LocalDate) -> Unit) {
    val picker = rememberDatePickerState(initialSelectedDateMillis = initial.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = { picker.selectedDateMillis?.let { onPick(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) } }) { Text(stringResource(R.string.choose)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    ) { DatePicker(picker) }
}

/** Two or three choices side by side. Labels get the full width of their part, so they survive large text. */
@Composable
fun <T> Segments(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit, modifier: Modifier = Modifier) {
    val c = Vault.colors
    Row(modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(c.surface).padding(4.dp).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        options.forEach { (value, label) ->
            val on = value == selected
            Box(
                Modifier.weight(1f).heightIn(min = 44.dp).clip(MaterialTheme.shapes.small).background(if (on) c.field else Color.Transparent)
                    .selectable(on, role = Role.RadioButton) { onSelect(value) }.padding(horizontal = 4.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) { Text(label, style = MaterialTheme.typography.labelLarge, color = if (on) c.onField else c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
    }
}

@Composable
fun Chip(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, leading: ImageVector? = null) {
    val c = Vault.colors
    Row(
        modifier.heightIn(min = 48.dp).clip(MaterialTheme.shapes.medium).background(if (selected) c.field else c.surface)
            .clickable(onClick = onClick).semantics { this.selected = selected }.padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (leading != null) Icon(leading, null, tint = if (selected) c.onField else c.muted, modifier = Modifier.size(18.dp))
        Text(text, style = MaterialTheme.typography.labelLarge, color = if (selected) c.onField else c.ink, maxLines = 1)
    }
}

@Composable
private fun <T> PickerGrid(items: List<T>, columns: Int, cell: @Composable (T, Modifier) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        items.chunked(columns).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { cell(it, Modifier.weight(1f).height(48.dp).clip(MaterialTheme.shapes.small)) }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
fun ColorPicker(selected: String, onSelect: (String) -> Unit) {
    PickerGrid(if (selected in CategoryIcons.colors) CategoryIcons.colors else listOf(selected) + CategoryIcons.colors, 6) { hex, modifier ->
        Box(modifier.background(CategoryIcons.color(hex)).clickable { onSelect(hex) }.semantics { this.selected = hex == selected }, contentAlignment = Alignment.Center) {
            if (hex == selected) Icon(Icons.Rounded.Check, stringResource(R.string.selected), tint = Color.White)
        }
    }
}

@Composable
fun IconPicker(selected: String, onSelect: (String) -> Unit) {
    val c = Vault.colors
    PickerGrid(CategoryIcons.all.toList(), 7) { (name, icon), modifier ->
        val on = name == selected
        Box(modifier.background(if (on) c.field else c.raised).clickable { onSelect(name) }.semantics { this.selected = on }, contentAlignment = Alignment.Center) {
            Icon(icon, name.replace('_', ' '), tint = if (on) c.onField else c.ink, modifier = Modifier.size(22.dp))
        }
    }
}

// Containers

/** Bottom sheet for every small form. Scrolls, follows the keyboard and opens fully. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FormSheet(title: String, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val c = Vault.colors
    ModalBottomSheet(
        onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = c.ground, contentWindowInsets = { WindowInsets(0, 0, 0, 0) }
    ) {
        Column(
            Modifier.fillMaxWidth().imePadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(title, style = MaterialTheme.typography.headlineMedium, color = c.ink, modifier = Modifier.semantics { heading() })
            content()
        }
    }
}

@Composable
fun ConfirmDialog(title: String, body: String, confirm: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val c = Vault.colors
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = c.surface, shape = MaterialTheme.shapes.large,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) }, text = { Text(body, style = MaterialTheme.typography.bodyLarge, color = c.muted) },
        confirmButton = { TextButton(onClick = { onConfirm(); onDismiss() }, colors = ButtonDefaults.textButtonColors(contentColor = c.over)) { Text(confirm) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}

@Composable
fun PageHeader(title: String, onBack: () -> Unit, modifier: Modifier = Modifier, close: Boolean = false, trailing: @Composable () -> Unit = {}) {
    Row(modifier.fillMaxWidth().padding(horizontal = 6.dp).heightIn(min = 60.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) {
            Icon(if (close) Icons.Rounded.Close else Icons.AutoMirrored.Rounded.ArrowBack, stringResource(if (close) R.string.close else R.string.back), tint = Vault.colors.ink)
        }
        Text(title, style = MaterialTheme.typography.titleLarge, color = Vault.colors.ink, modifier = Modifier.weight(1f).padding(start = 4.dp).semantics { heading() })
        trailing()
    }
}

@Composable
fun EmptyNote(title: String, body: String, modifier: Modifier = Modifier, action: String? = null, onAction: () -> Unit = {}) {
    Column(modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 24.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.titleLarge, color = Vault.colors.ink)
        Text(body, style = MaterialTheme.typography.bodyLarge, color = Vault.colors.muted)
        if (action != null) {
            Spacer(Modifier.size(8.dp))
            ActionButton(action, onAction)
        }
    }
}
