package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.CategoryTotal
import com.example.domain.Cycle
import com.example.domain.Money
import com.example.domain.MonthReport
import com.example.ui.components.AmountText
import com.example.ui.components.IconTile
import com.example.ui.components.SectionTitle
import com.example.ui.components.appLocale
import com.example.ui.components.money
import com.example.ui.components.show
import com.example.ui.theme.Vault
import com.example.ui.viewmodel.VaultState
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun cycleName(cycle: Cycle): String {
    val locale = appLocale()
    return if (cycle.start.dayOfMonth == 1) cycle.start.show("MMMM yyyy", locale)
    else "${cycle.start.show("d MMM", locale)} \u2013 ${cycle.end.show("d MMM", locale)}"
}

@Composable
fun ReportsScreen(
    state: VaultState, report: MonthReport?, offset: Int, padding: PaddingValues,
    onOffset: (Int) -> Unit, onCategory: (Long) -> Unit, onLimits: () -> Unit, onPro: () -> Unit
) {
    val c = Vault.colors
    LazyColumn(
        Modifier.fillMaxSize().background(c.ground).statusBarsPadding(),
        contentPadding = PaddingValues(bottom = padding.calculateBottomPadding() + 24.dp)
    ) {
        if (report == null) return@LazyColumn
        item(key = "month") {
            Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp).heightIn(min = 60.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { onOffset(offset + 1) }) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, stringResource(R.string.previous_month), tint = c.ink) }
                Text(cycleName(report.cycle), style = MaterialTheme.typography.titleLarge, color = c.ink, textAlign = TextAlign.Center, modifier = Modifier.weight(1f).semantics { heading() })
                IconButton(onClick = { onOffset(offset - 1) }, enabled = offset > 0) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, stringResource(R.string.next_month), tint = if (offset > 0) c.ink else c.line)
                }
            }
        }
        item(key = "headline") {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                Text(stringResource(R.string.type_spent), style = MaterialTheme.typography.titleMedium, color = c.muted)
                AmountText(report.spent, state.code, MaterialTheme.typography.displayMedium, c.ink, symbolColor = c.muted)
                val gap = report.difference
                val sentence = when {
                    report.spent == 0.0 -> stringResource(R.string.report_nothing)
                    gap == null -> stringResource(R.string.report_no_compare)
                    abs(gap) < 0.01 * report.spent -> stringResource(R.string.report_same)
                    report.isCurrent -> stringResource(if (gap < 0) R.string.report_less_so_far else R.string.report_more_so_far, money(abs(gap), state.code))
                    else -> stringResource(if (gap < 0) R.string.report_less else R.string.report_more, money(abs(gap), state.code))
                }
                Text(sentence, style = MaterialTheme.typography.bodyLarge, color = c.ink)
            }
        }
        if (report.spent > 0) item(key = "chart") { RunningChart(report, state) }

        item(key = "balance") {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Line(stringResource(R.string.type_received), money(report.income, state.code))
                Line(stringResource(R.string.report_into_goals), money(report.saved, state.code))
                Line(stringResource(R.string.report_kept), money(report.balance, state.code, signed = true), strong = true)
            }
        }

        if (report.categories.isNotEmpty()) {
            item(key = "where") { SectionTitle(stringResource(R.string.report_where), Modifier.padding(start = 20.dp, end = 8.dp, top = 8.dp), stringResource(R.string.set_limits), onLimits) }
            val top = report.categories.maxOf { maxOf(it.amount, it.limit) }
            items(report.categories, key = { it.categoryId }) { CategoryBar(it, top, state.code) { onCategory(it.categoryId) } }
        }

        item(key = "months") {
            SectionTitle(stringResource(R.string.report_months), Modifier.padding(start = 20.dp, end = 8.dp, top = 14.dp))
            if (state.pro.active) MonthBars(report, state.code)
            else Row(Modifier.fillMaxWidth().clickable(onClick = onPro).padding(horizontal = 20.dp, vertical = 10.dp)) {
                Text(stringResource(R.string.report_months_pro), style = MaterialTheme.typography.bodyLarge, color = c.accent)
            }
        }
    }
}

@Composable
private fun Line(label: String, value: String, strong: Boolean = false) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, style = if (strong) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge, color = if (strong) Vault.colors.ink else Vault.colors.muted, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.titleMedium, color = Vault.colors.ink)
    }
}

@OptIn(ExperimentalLayoutApi::class)
/** Money spent so far against the same days last month. Drag or tap to read any day. */
@Composable
private fun RunningChart(report: MonthReport, state: VaultState) {
    val c = Vault.colors
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val now = report.running
    val before = report.previousRunning.takeIf { it.lastOrNull() ?: 0.0 > 0.0 }
    val days = maxOf(report.cycle.days, before?.size ?: 0)
    val top = maxOf(now.lastOrNull() ?: 0.0, before?.lastOrNull() ?: 0.0) * 1.08
    var picked by remember(report.cycle) { mutableIntStateOf(-1) }
    val day = if (picked in now.indices) picked else now.lastIndex
    val date = report.cycle.start.plusDays(day.toLong())
    val nowText = money(now.getOrElse(day) { 0.0 }, state.code)
    val beforeText = before?.let { money(it.getOrElse(day) { _ -> it.last() }, state.code) }
    val description = stringResource(R.string.chart_description, date.show("d MMMM", appLocale()), nowText)

    Column(Modifier.padding(horizontal = 20.dp, vertical = 10.dp)) {
        Text(date.show("d MMMM", appLocale()), style = MaterialTheme.typography.titleSmall, color = c.ink)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(20.dp), modifier = Modifier.padding(top = 4.dp, bottom = 10.dp)) {
            Legend(stringResource(R.string.this_month), nowText, dashed = false)
            if (beforeText != null) Legend(stringResource(R.string.month_before), beforeText, dashed = true)
        }
        Canvas(
            Modifier.fillMaxWidth().height(150.dp)
                .pointerInput(days, rtl) {
                    fun pick(x: Float) { picked = ((if (rtl) size.width - x else x) / size.width * (days - 1)).roundToInt().coerceIn(0, now.lastIndex) }
                    detectTapGestures { pick(it.x) }
                }
                .pointerInput(days, rtl) {
                    detectHorizontalDragGestures { change, _ -> picked = ((if (rtl) size.width - change.position.x else change.position.x) / size.width * (days - 1)).roundToInt().coerceIn(0, now.lastIndex) }
                }
                .clearAndSetSemantics { contentDescription = description }
        ) {
            fun point(i: Int, v: Double): Offset {
                val x = i / (days - 1f) * size.width
                return Offset(if (rtl) size.width - x else x, size.height - (v / top).toFloat() * size.height)
            }
            fun line(values: List<Double>) = Path().apply { values.forEachIndexed { i, v -> point(i, v).let { if (i == 0) moveTo(it.x, it.y) else lineTo(it.x, it.y) } } }
            drawLine(c.line, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
            before?.let { drawPath(line(it), c.muted, style = Stroke(1.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 5.dp.toPx())))) }
            drawPath(line(now), c.accent, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            val at = point(day, now.getOrElse(day) { 0.0 })
            if (picked >= 0) drawLine(c.line, Offset(at.x, 0f), Offset(at.x, size.height), 1.dp.toPx())
            drawCircle(c.ground, 7.dp.toPx(), at)
            drawCircle(c.accent, 5.dp.toPx(), at)
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
            Text(report.cycle.start.show("d MMM", appLocale()), style = MaterialTheme.typography.labelSmall, color = c.muted, modifier = Modifier.weight(1f))
            Text(report.cycle.end.show("d MMM", appLocale()), style = MaterialTheme.typography.labelSmall, color = c.muted)
        }
    }
}

@Composable
private fun Legend(label: String, value: String, dashed: Boolean) {
    val c = Vault.colors
    Row {
        Canvas(Modifier.padding(top = 9.dp, end = 8.dp).size(18.dp, 3.dp)) {
            drawLine(
                if (dashed) c.muted else c.accent, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), if (dashed) 1.5.dp.toPx() else 3.dp.toPx(),
                pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())) else null
            )
        }
        Column {
            Text(label, style = MaterialTheme.typography.labelMedium, color = c.muted)
            Text(value, style = MaterialTheme.typography.titleSmall, color = c.ink)
        }
    }
}

/** Bars share one scale from zero. A limit is the end of a pale track on the same scale. */
@Composable
private fun CategoryBar(item: CategoryTotal, top: Double, code: String, onClick: () -> Unit) {
    val c = Vault.colors
    val over = item.limit > 0 && item.amount > item.limit
    Row(Modifier.fillMaxWidth().clickable(enabled = item.categoryId > 0, onClick = onClick).padding(horizontal = 20.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
        IconTile(item.iconName, item.colorHex)
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Row {
                Text(item.name, style = MaterialTheme.typography.titleMedium, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Text(money(item.amount, code), style = MaterialTheme.typography.titleMedium, color = c.ink)
            }
            Canvas(Modifier.fillMaxWidth().padding(top = 6.dp).height(10.dp)) {
                val rtl = layoutDirection == LayoutDirection.Rtl
                fun x(v: Double) = (v / top).toFloat() * size.width
                val bar = x(item.amount).coerceAtLeast(3.dp.toPx())
                val room = x(item.limit)
                if (room > bar) drawRoundRect(c.raised, Offset(if (rtl) size.width - room else 0f, 1.dp.toPx()), Size(room, 8.dp.toPx()), CornerRadius(3.dp.toPx()))
                drawRoundRect(if (over) c.over else c.accent, Offset(if (rtl) size.width - bar else 0f, 1.dp.toPx()), Size(bar, 8.dp.toPx()), CornerRadius(3.dp.toPx()))
                if (over) {
                    val at = x(item.limit).coerceAtMost(size.width - 2.dp.toPx())
                    val mark = if (rtl) size.width - at else at
                    drawLine(c.ground, Offset(mark, 0f), Offset(mark, size.height), 6.dp.toPx())
                    drawLine(c.ink, Offset(mark, 0f), Offset(mark, size.height), 2.dp.toPx())
                }
            }
            if (item.limit > 0) Text(
                stringResource(if (over) R.string.limit_over else R.string.limit_left, money(abs(item.limit - item.amount), code), money(item.limit, code)),
                style = MaterialTheme.typography.bodySmall, color = if (over) c.over else c.muted, modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}

@Composable
private fun MonthBars(report: MonthReport, code: String) {
    val c = Vault.colors
    val top = report.history.maxOf { it.spent }.coerceAtLeast(1.0)
    Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        report.history.filter { it.spent > 0 || it.income > 0 }.forEach { month ->
            val current = month.cycle == report.cycle
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.semantics(mergeDescendants = true) {}) {
                Text(month.cycle.start.show("MMM", appLocale()), style = MaterialTheme.typography.labelMedium, color = if (current) c.ink else c.muted, modifier = Modifier.weight(0.22f), maxLines = 1)
                Box(Modifier.weight(0.46f)) {
                    Box(Modifier.fillMaxWidth((month.spent / top).toFloat().coerceIn(0.01f, 1f)).height(18.dp).clip(MaterialTheme.shapes.extraSmall).background(if (current) c.accent else c.line))
                }
                Text(money(month.spent, code), style = MaterialTheme.typography.labelMedium, color = c.ink, textAlign = TextAlign.End, modifier = Modifier.weight(0.32f), maxLines = 1)
            }
        }
        Spacer(Modifier.height(4.dp))
    }
}
