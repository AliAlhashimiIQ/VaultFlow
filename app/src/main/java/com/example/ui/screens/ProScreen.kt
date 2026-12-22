package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.EventNote
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.DayState
import com.example.domain.ProFeature
import com.example.domain.ProStatus
import com.example.pro.Period
import com.example.pro.ProOffer
import com.example.ui.components.ActionButton
import com.example.ui.components.MonthWall
import com.example.ui.components.QuietButton
import com.example.ui.components.VaultField
import com.example.ui.theme.Vault

/** One screen that says what Pro adds, what stays free, what it costs and how to leave. */
@Composable
fun ProScreen(
    status: ProStatus, reason: ProFeature?, offers: List<ProOffer>, usesCodes: Boolean, appId: String,
    onBuy: (ProOffer) -> Unit, onRedeem: (String) -> Boolean, onClose: () -> Unit
) {
    val c = Vault.colors
    Column(Modifier.fillMaxSize().background(c.ground).navigationBarsPadding().imePadding().verticalScroll(rememberScrollState())) {
        Column(Modifier.fillMaxWidth().background(c.field).statusBarsPadding().padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 24.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Text(
                    stringResource(
                        when {
                            status.owned -> R.string.pro_title_owned
                            reason == ProFeature.GOALS -> R.string.pro_title_goals
                            reason == ProFeature.BILLS -> R.string.pro_title_bills
                            reason == ProFeature.DEBTS -> R.string.pro_title_debts
                            reason == ProFeature.CATEGORY_LIMITS -> R.string.pro_title_limits
                            reason == ProFeature.SECOND_CURRENCY -> R.string.pro_title_second
                            else -> R.string.pro_title
                        }
                    ),
                    style = MaterialTheme.typography.headlineLarge, color = c.onField, modifier = Modifier.weight(1f).padding(top = 10.dp).semantics { heading() }
                )
                IconButton(onClick = onClose) { Icon(Icons.Rounded.Close, stringResource(R.string.close), tint = c.onField) }
            }
            if (!status.owned) {
                Text(
                    if (status.trialDaysLeft > 0) pluralStringResource(R.plurals.pro_trial_left, status.trialDaysLeft, status.trialDaysLeft) else stringResource(R.string.pro_free_now),
                    style = MaterialTheme.typography.bodyLarge, color = c.onFieldMuted, modifier = Modifier.padding(top = 4.dp, end = 12.dp)
                )
                if (status.trialDaysLeft > 0) {
                    Spacer(Modifier.height(16.dp))
                    val used = ProStatus.TRIAL_DAYS - status.trialDaysLeft
                    MonthWall(
                        List(ProStatus.TRIAL_DAYS) { if (it < used) DayState.INSIDE else if (it == used) DayState.TODAY else DayState.AHEAD },
                        pluralStringResource(R.plurals.pro_trial_left, status.trialDaysLeft, status.trialDaysLeft), Modifier.padding(end = 12.dp)
                    )
                }
            }
        }
        Column(Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
            Row(Modifier.fillMaxWidth()) {
                Spacer(Modifier.weight(1f))
                Text(stringResource(R.string.pro_col_free), style = MaterialTheme.typography.titleSmall, color = c.muted, textAlign = TextAlign.Center, modifier = Modifier.widthIn(min = 64.dp))
                Text(stringResource(R.string.pro_col_pro), style = MaterialTheme.typography.titleSmall, color = c.accent, textAlign = TextAlign.End, modifier = Modifier.widthIn(min = 72.dp))
            }
            Compare(Icons.Rounded.Savings, stringResource(R.string.plan_goals), ProFeature.GOALS)
            Compare(Icons.AutoMirrored.Rounded.EventNote, stringResource(R.string.plan_bills), ProFeature.BILLS)
            Compare(Icons.Rounded.Groups, stringResource(R.string.plan_debts), ProFeature.DEBTS)
            Compare(Icons.Rounded.Speed, stringResource(R.string.pro_limits), ProFeature.CATEGORY_LIMITS)
            Compare(Icons.Rounded.CurrencyExchange, stringResource(R.string.set_second), ProFeature.SECOND_CURRENCY)
            Compare(Icons.Rounded.Timeline, stringResource(R.string.pro_trends), ProFeature.TRENDS)
            Compare(Icons.Rounded.Palette, stringResource(R.string.pro_glazes), ProFeature.GLAZES)
            Spacer(Modifier.height(10.dp))
            Text(stringResource(R.string.pro_always_free), style = MaterialTheme.typography.bodyMedium, color = c.muted)
        }
        if (!status.owned) Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (offers.isEmpty()) Text(stringResource(R.string.pro_no_store), style = MaterialTheme.typography.bodyLarge, color = c.muted)
            offers.sortedBy { it.period }.forEachIndexed { index, offer ->
                val label = stringResource(if (offer.period == Period.ONCE) R.string.pro_price_once else R.string.pro_price_year, offer.price)
                if (index == 0) ActionButton(label, { onBuy(offer) }, Modifier.fillMaxWidth()) else QuietButton(label, { onBuy(offer) }, Modifier.fillMaxWidth())
            }
            if (usesCodes) Codes(appId, onRedeem) else Text(stringResource(R.string.pro_play_terms), style = MaterialTheme.typography.bodySmall, color = c.muted)
        }
    }
}

@Composable
private fun Compare(icon: ImageVector, label: String, feature: ProFeature) {
    val c = Vault.colors
    val free = ProStatus.freeLimit(feature)
    Row(Modifier.fillMaxWidth().heightIn(min = 46.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = c.accent, modifier = Modifier.size(22.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge, color = c.ink, modifier = Modifier.weight(1f).padding(horizontal = 14.dp))
        Text(if (free == 0) "\u2013" else free.toString(), style = MaterialTheme.typography.titleMedium, color = c.muted, textAlign = TextAlign.Center, modifier = Modifier.widthIn(min = 64.dp))
        Text(stringResource(if (free == 0) R.string.pro_yes else R.string.pro_unlimited), style = MaterialTheme.typography.titleMedium, color = c.ink, textAlign = TextAlign.End, modifier = Modifier.widthIn(min = 72.dp))
    }
}

@Composable
private fun Codes(appId: String, onRedeem: (String) -> Boolean) {
    val c = Vault.colors
    val context = LocalContext.current
    var code by remember { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }
    Text(stringResource(R.string.pro_how), style = MaterialTheme.typography.bodyMedium, color = c.muted)
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(c.surface)
            .clickable { context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("VaultFlow", appId)) }
            .heightIn(min = 54.dp).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(stringResource(R.string.pro_app_id), style = MaterialTheme.typography.bodyLarge, color = c.muted, modifier = Modifier.weight(1f))
        Text("\u2066$appId\u2069", style = MaterialTheme.typography.titleMedium, color = c.ink)
        Icon(Icons.Rounded.ContentCopy, stringResource(R.string.copy), tint = c.accent, modifier = Modifier.padding(start = 12.dp).size(20.dp))
    }
    VaultField(code, { code = it; wrong = false }, stringResource(R.string.pro_code), error = if (wrong) stringResource(R.string.pro_code_wrong) else null, singleLine = false, capitals = KeyboardCapitalization.None)
    if (code.isNotBlank()) QuietButton(stringResource(R.string.pro_code_use), { wrong = !onRedeem(code.trim()) }, Modifier.fillMaxWidth())
}
