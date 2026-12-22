package com.example.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.entity.TransactionEntity
import com.example.domain.toLocalDate
import com.example.ui.components.Chip
import com.example.ui.components.EntryRow
import com.example.ui.components.dayName
import com.example.ui.components.money
import com.example.ui.theme.Vault
import com.example.ui.viewmodel.VaultState

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HistoryScreen(
    state: VaultState, padding: PaddingValues, categoryId: Long?, onClearCategory: () -> Unit,
    onOpenEntry: (TransactionEntity) -> Unit, onAdd: () -> Unit
) {
    val c = Vault.colors
    var query by rememberSaveable { mutableStateOf("") }
    var type by rememberSaveable { mutableStateOf("") }
    val category = state.categories.firstOrNull { it.id == categoryId }
    val shown = remember(state.transactions, query, type, categoryId) {
        val words = query.trim().lowercase()
        val digits = words.filter { it.isDigit() }
        state.transactions.filter { tx ->
            (type.isEmpty() || tx.type == type) && (categoryId == null || (tx.categoryId == categoryId && tx.type != "SAVINGS_DEPOSIT")) &&
                (words.isEmpty() || tx.note.lowercase().contains(words) || tx.categoryName.lowercase().contains(words) ||
                    (digits.isNotEmpty() && digits.length == words.count { it != ',' } && tx.amount.toLong().toString().contains(digits)))
        }
    }
    val days = remember(shown) { shown.groupBy { it.timestamp.toLocalDate() }.toList() }

    Column(Modifier.fillMaxSize().background(c.ground).statusBarsPadding()) {
        OutlinedTextField(
            value = query, onValueChange = { query = it }, singleLine = true, shape = MaterialTheme.shapes.medium,
            placeholder = { Text(stringResource(R.string.history_search), color = c.muted) },
            leadingIcon = { Icon(Icons.Rounded.Search, null, tint = c.muted) },
            trailingIcon = if (query.isEmpty()) null else ({ IconButton(onClick = { query = "" }) { Icon(Icons.Rounded.Close, stringResource(R.string.clear), tint = c.muted) } }),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = c.surface, unfocusedContainerColor = c.surface, focusedBorderColor = c.accent, unfocusedBorderColor = c.surface,
                cursorColor = c.accent, focusedTextColor = c.ink, unfocusedTextColor = c.ink
            ),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp)
        )
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (category != null) Chip(category.name, true, onClearCategory, leading = Icons.Rounded.Close)
            else listOf("" to R.string.all, "EXPENSE" to R.string.type_spent, "INCOME" to R.string.type_received, "SAVINGS_DEPOSIT" to R.string.type_saved).forEach { (value, label) ->
                Chip(stringResource(label), type == value, { type = value })
            }
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 6.dp, bottom = padding.calculateBottomPadding() + 24.dp)) {
            if (state.transactions.isEmpty()) item { NoEntries(onAdd) }
            else if (shown.isEmpty()) item {
                Column(Modifier.padding(20.dp)) {
                    Text(stringResource(R.string.history_no_match), style = MaterialTheme.typography.titleLarge, color = c.ink)
                    Text(stringResource(R.string.history_no_match_body), style = MaterialTheme.typography.bodyLarge, color = c.muted)
                }
            }
            val filtering = query.isNotBlank() || type.isNotEmpty() || category != null
            if (filtering && shown.isNotEmpty()) item(key = "total") {
                val total = shown.sumOf { if (it.type == "INCOME") it.amount else -it.amount }
                Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp)) {
                    Text(pluralStringResource(R.plurals.entries, shown.size, shown.size), style = MaterialTheme.typography.bodyLarge, color = c.muted, modifier = Modifier.weight(1f))
                    Text(money(total, state.code, signed = true), style = MaterialTheme.typography.titleMedium, color = c.ink)
                }
            }
            days.forEach { (date, list) ->
                stickyHeader(key = date.toEpochDay()) {
                    Row(Modifier.fillMaxWidth().background(c.ground).padding(horizontal = 20.dp).heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(dayName(date, state.today), style = MaterialTheme.typography.titleSmall, color = c.muted, modifier = Modifier.weight(1f).semantics { heading() })
                        val spent = list.filter { it.type == "EXPENSE" }.sumOf { it.amount }
                        if (spent > 0) Text(money(-spent, state.code), style = MaterialTheme.typography.titleSmall, color = c.muted)
                    }
                }
                items(list, key = { "tx${it.id}" }) { tx -> EntryRow(tx, state.code, { onOpenEntry(tx) }) }
            }
        }
    }
}
