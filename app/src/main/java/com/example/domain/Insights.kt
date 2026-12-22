package com.example.domain

import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.TransactionEntity
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

fun Long.toLocalDate(zone: ZoneId = ZoneId.systemDefault()): LocalDate = Instant.ofEpochMilli(this).atZone(zone).toLocalDate()

/** Today keeps the real time. Other days land at noon, which no daylight-saving change can push off the date. */
fun LocalDate.toTimestamp(today: LocalDate = LocalDate.now(), zone: ZoneId = ZoneId.systemDefault()): Long =
    atTime(if (this == today) LocalTime.now(zone) else LocalTime.NOON).atZone(zone).toInstant().toEpochMilli()

data class CategoryTotal(
    val categoryId: Long,
    val name: String,
    val iconName: String,
    val colorHex: String,
    val amount: Double,
    val count: Int,
    val limit: Double
)

data class MonthTotal(val cycle: Cycle, val spent: Double, val income: Double)

data class MonthReport(
    val cycle: Cycle,
    val isCurrent: Boolean,
    val spent: Double,
    val income: Double,
    val saved: Double,
    val categories: List<CategoryTotal>,
    /** Running total per day. Stops at today for the current month. */
    val running: List<Double>,
    val previousRunning: List<Double>,
    /** This month minus last month at the same day. Null when last month has nothing to compare. */
    val difference: Double?,
    val history: List<MonthTotal>
) {
    val balance: Double get() = income - spent - saved
}

object Insights {
    fun report(
        transactions: List<TransactionEntity>,
        categories: List<CategoryEntity>,
        cycle: Cycle,
        startDay: Int,
        today: LocalDate,
        months: Int = 6
    ): MonthReport {
        val dated = transactions.map { it.timestamp.toLocalDate() to it }
        val byId = categories.associateBy { it.id }
        val byName = categories.associateBy { it.name.lowercase() to it.isIncome }
        val inCycle = dated.filter { it.first in cycle }
        val expenses = inCycle.filter { it.second.type == "EXPENSE" }
        val previous = cycle.previous(startDay)
        val isCurrent = today in cycle
        val lastDay = if (isCurrent) cycle.dayIndex(today) else cycle.days - 1

        val totals = expenses.map { it.second }
            .groupBy { tx -> (byId[tx.categoryId] ?: byName[tx.categoryName.lowercase() to false])?.id ?: (-1L - tx.categoryName.lowercase().hashCode().toLong().and(0xFFFFFFFFL)) }
            .map { (id, list) ->
                val category = byId[id]
                CategoryTotal(
                    categoryId = id,
                    name = category?.name ?: list.first().categoryName,
                    iconName = category?.iconName ?: list.first().categoryIcon,
                    colorHex = category?.colorHex ?: list.first().categoryColor,
                    amount = list.sumOf { it.amount },
                    count = list.size,
                    limit = category?.monthlyLimit ?: 0.0
                )
            }
            .sortedByDescending { it.amount }

        val running = running(dated, cycle, lastDay)
        val previousRunning = running(dated, previous, previous.days - 1)
        val sameDay = previousRunning.getOrNull(lastDay.coerceAtMost(previousRunning.lastIndex)) ?: 0.0
        val history = generateSequence(cycle) { it.previous(startDay) }.take(months).map { c ->
            val list = dated.filter { it.first in c }.map { it.second }
            MonthTotal(c, list.filter { it.type == "EXPENSE" }.sumOf { it.amount }, list.filter { it.type == "INCOME" }.sumOf { it.amount })
        }.toList().reversed()

        return MonthReport(
            cycle = cycle,
            isCurrent = isCurrent,
            spent = expenses.sumOf { it.second.amount },
            income = inCycle.filter { it.second.type == "INCOME" }.sumOf { it.second.amount },
            saved = inCycle.filter { it.second.type == "SAVINGS_DEPOSIT" }.sumOf { it.second.amount },
            categories = totals,
            running = running,
            previousRunning = previousRunning,
            difference = if ((previousRunning.lastOrNull() ?: 0.0) > 0.0) (running.lastOrNull() ?: 0.0) - sameDay else null,
            history = history
        )
    }

    private fun running(dated: List<Pair<LocalDate, TransactionEntity>>, cycle: Cycle, lastDay: Int): List<Double> {
        val perDay = DoubleArray(cycle.days)
        dated.forEach { (date, tx) -> if (tx.type == "EXPENSE" && date in cycle) perDay[cycle.dayIndex(date)] += tx.amount }
        var sum = 0.0
        return (0..lastDay).map { sum += perDay[it]; sum }
    }
}
