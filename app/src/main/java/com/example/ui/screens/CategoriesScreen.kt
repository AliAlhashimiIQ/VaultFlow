package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.entity.CategoryEntity
import com.example.domain.Keypad
import com.example.domain.ProFeature
import com.example.ui.components.ActionButton
import com.example.ui.components.AmountField
import com.example.ui.components.CategoryIcons
import com.example.ui.components.Chip
import com.example.ui.components.ColorPicker
import com.example.ui.components.FormSheet
import com.example.ui.components.IconPicker
import com.example.ui.components.IconTile
import com.example.ui.components.PageHeader
import com.example.ui.components.QuietButton
import com.example.ui.components.Segments
import com.example.ui.components.VaultField
import com.example.ui.components.amountOf
import com.example.ui.components.money
import com.example.ui.theme.Vault
import com.example.ui.viewmodel.VaultState

@Composable
fun CategoriesScreen(
    state: VaultState, onBack: () -> Unit, onSave: (CategoryEntity) -> Unit,
    onDelete: (CategoryEntity, CategoryEntity) -> Unit, onPro: (ProFeature) -> Unit
) {
    val c = Vault.colors
    var income by rememberSaveable { mutableStateOf(false) }
    var editing by remember { mutableStateOf<CategoryEntity?>(null) }
    Column(Modifier.fillMaxSize().background(c.ground).statusBarsPadding().navigationBarsPadding()) {
        PageHeader(stringResource(R.string.set_categories), onBack)
        Segments(listOf(false to stringResource(R.string.type_spent), true to stringResource(R.string.type_received)), income, { income = it }, Modifier.padding(horizontal = 20.dp))
        LazyColumn(contentPadding = PaddingValues(vertical = 10.dp)) {
            items(state.categories.filter { it.isIncome == income }, key = { it.id }) { category ->
                Row(Modifier.fillMaxWidth().clickable { editing = category }.padding(horizontal = 20.dp, vertical = 9.dp).heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconTile(category.iconName, category.colorHex)
                    Text(category.name, style = MaterialTheme.typography.titleMedium, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(horizontal = 14.dp))
                    if (category.monthlyLimit > 0) Text(stringResource(R.string.limit_value, money(category.monthlyLimit, state.code)), style = MaterialTheme.typography.bodyMedium, color = c.muted)
                }
            }
            item {
                QuietButton(stringResource(R.string.new_category), { editing = CategoryEntity(name = "", iconName = "category", colorHex = CategoryIcons.colors[state.categories.size % CategoryIcons.colors.size], isIncome = income) }, Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp))
            }
        }
    }
    editing?.let { category -> CategoryForm(state, category, { editing = null }, onSave, onDelete, onPro) }
}

@Composable
fun CategoryForm(
    state: VaultState, category: CategoryEntity, onClose: () -> Unit, onSave: (CategoryEntity) -> Unit,
    onDelete: (CategoryEntity, CategoryEntity) -> Unit, onPro: (ProFeature) -> Unit
) {
    var name by remember { mutableStateOf(category.name) }
    var icon by remember { mutableStateOf(category.iconName) }
    var color by remember { mutableStateOf(category.colorHex) }
    var limit by remember { mutableStateOf(if (category.monthlyLimit > 0) Keypad.fromAmount(category.monthlyLimit) else "") }
    var deleting by remember { mutableStateOf(false) }
    val siblings = state.categories.filter { it.isIncome == category.isIncome && it.id != category.id }
    val taken = siblings.any { it.name.equals(name.trim(), ignoreCase = true) }

    if (deleting) {
        var target by remember { mutableStateOf(siblings.lastOrNull()) }
        FormSheet(stringResource(R.string.delete_category_title, category.name), { deleting = false }) {
            Text(stringResource(R.string.delete_category_body), style = MaterialTheme.typography.bodyLarge, color = Vault.colors.muted)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                siblings.forEach { Chip(it.name, it.id == target?.id, { target = it }, leading = CategoryIcons.icon(it.iconName)) }
            }
            QuietButton(stringResource(R.string.delete), { target?.let { onDelete(category, it) }; onClose() }, Modifier.fillMaxWidth(), danger = true, enabled = target != null)
        }
        return
    }
    FormSheet(stringResource(if (category.id == 0L) R.string.new_category else R.string.edit_category), onClose) {
        VaultField(name, { name = it.take(24) }, stringResource(R.string.category_name), error = if (taken) stringResource(R.string.category_taken) else null)
        if (!category.isIncome) {
            val others = state.categories.count { it.monthlyLimit > 0 && it.id != category.id }
            if (category.monthlyLimit > 0 || state.pro.canAdd(ProFeature.CATEGORY_LIMITS, others)) {
                AmountField(limit, { limit = it }, stringResource(R.string.limit_field), state.code)
            } else QuietButton(stringResource(R.string.limit_field), { onClose(); onPro(ProFeature.CATEGORY_LIMITS) }, Modifier.fillMaxWidth())
        }
        IconPicker(icon) { icon = it }
        ColorPicker(color) { color = it }
        ActionButton(stringResource(R.string.save), {
            onSave(category.copy(name = name.trim(), iconName = icon, colorHex = color, monthlyLimit = amountOf(limit), sortOrder = if (category.id == 0L) 50 else category.sortOrder)); onClose()
        }, Modifier.fillMaxWidth(), enabled = name.isNotBlank() && !taken)
        if (category.id != 0L && siblings.isNotEmpty()) QuietButton(stringResource(R.string.delete_category), { deleting = true }, Modifier.fillMaxWidth(), danger = true)
    }
}
