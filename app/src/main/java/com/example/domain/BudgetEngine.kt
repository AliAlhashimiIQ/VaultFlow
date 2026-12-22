package com.example.domain

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** A budget month. Starts on payday, not necessarily on the 1st. [end] is the last day, inclusive. */
data class Cycle(val start: LocalDate, val end: LocalDate) {
    val days: Int get() = (ChronoUnit.DAYS.between(start, end) + 1).toInt()
    fun dayIndex(date: LocalDate): Int = ChronoUnit.DAYS.between(start, date).toInt()
    operator fun contains(date: LocalDate): Boolean = !date.isBefore(start) && !date.isAfter(end)

    companion object {
        fun containing(date: LocalDate, startDay: Int): Cycle {
            val thisMonth = clampDay(date, startDay)
            val start = if (date.isBefore(thisMonth)) clampDay(date.withDayOfMonth(1).minusMonths(1), startDay) else thisMonth
            val nextStart = clampDay(start.withDayOfMonth(1).plusMonths(1), startDay)
            return Cycle(start, nextStart.minusDays(1))
        }

        private fun clampDay(month: LocalDate, day: Int): LocalDate =
            month.withDayOfMonth(day.coerceIn(1, month.lengthOfMonth()))
    }

    fun previous(startDay: Int): Cycle = containing(start.minusDays(1), startDay)
    fun next(startDay: Int): Cycle = containing(end.plusDays(1), startDay)
}

/** One expense, reduced to what the daily limit needs. [fixed] marks a bill logged from a schedule. */
data class Spend(val date: LocalDate, val amount: Double, val fixed: Boolean)

/** [BEFORE] is a day of the first month from before the app was set up. It counts for nothing. */
enum class DayState { BEFORE, INSIDE, OVER, TODAY, AHEAD }

data class DailyPlan(
    val cycle: Cycle,
    val today: LocalDate,
    /** What today started with. */
    val allowance: Double,
    val spentToday: Double,
    /** Negative when today went over. */
    val leftToday: Double,
    /** What each remaining day gets if nothing more is spent today. Zero on the last day. */
    val tomorrow: Double,
    val spentInCycle: Double,
    val leftInCycle: Double,
    /** Bills still to come before the cycle ends. */
    val reserved: Double,
    val days: List<DayState>
) {
    val finishedDays: Int get() = days.count { it == DayState.INSIDE || it == DayState.OVER }
    val daysInside: Int get() = days.count { it == DayState.INSIDE }
}

object BudgetEngine {
    /**
     * Splits the money left in the cycle evenly over the days left.
     *
     * Bills are taken off the top, both the ones already paid and the ones still due, so paying rent
     * on the 1st does not make the 1st look like an overspent day.
     *
     * Someone who starts on the 20th has already lived on two thirds of the month's money. Tracking
     * then begins at [from], and only the matching share of the budget is handed out.
     */
    fun plan(budget: Double, spends: List<Spend>, upcomingBills: Double, cycle: Cycle, today: LocalDate, from: LocalDate = cycle.start): DailyPlan {
        val inCycle = spends.filter { it.date in cycle }
        val fixedPaid = inCycle.filter { it.fixed }.sumOf { it.amount }
        val todayIndex = cycle.dayIndex(today).coerceIn(0, cycle.days - 1)
        val first = cycle.dayIndex(from).coerceIn(0, todayIndex)
        val pool = (budget - fixedPaid - upcomingBills) * (cycle.days - first) / cycle.days
        val perDay = DoubleArray(cycle.days)
        inCycle.filterNot { it.fixed }.forEach { perDay[cycle.dayIndex(it.date)] += it.amount }

        var spentBefore = 0.0
        var allowance = 0.0
        val states = ArrayList<DayState>(cycle.days)
        for (i in 0 until cycle.days) {
            if (i in first..todayIndex) {
                allowance = (pool - spentBefore).coerceAtLeast(0.0) / (cycle.days - i)
            }
            states += when {
                i < first -> DayState.BEFORE
                i > todayIndex -> DayState.AHEAD
                i == todayIndex -> DayState.TODAY
                perDay[i] > allowance + 0.005 -> DayState.OVER
                else -> DayState.INSIDE
            }
            if (i < todayIndex) spentBefore += perDay[i]
        }
        val spentToday = perDay[todayIndex]
        val daysAfter = cycle.days - todayIndex - 1
        val remaining = pool - spentBefore - spentToday
        return DailyPlan(
            cycle = cycle,
            today = today,
            allowance = allowance,
            spentToday = spentToday,
            leftToday = allowance - spentToday,
            tomorrow = if (daysAfter > 0) remaining.coerceAtLeast(0.0) / daysAfter else 0.0,
            spentInCycle = inCycle.sumOf { it.amount },
            leftInCycle = budget - inCycle.sumOf { it.amount },
            reserved = upcomingBills,
            days = states
        )
    }
}
