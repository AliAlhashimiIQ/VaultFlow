package com.example.data

import com.example.data.local.entity.RecurringEntity
import com.example.data.local.entity.TransactionEntity
import com.example.data.local.entity.UserSettingsEntity
import com.example.data.repository.frequencyOrMonthly
import com.example.domain.BudgetEngine
import com.example.domain.Cycle
import com.example.domain.DailyPlan
import com.example.domain.Recurrence
import com.example.domain.Spend
import com.example.domain.toLocalDate
import java.time.LocalDate

/** The one calculation behind the home screen, the widget and the evening reminder. */
fun dailyPlan(
    settings: UserSettingsEntity,
    transactions: List<TransactionEntity>,
    recurring: List<RecurringEntity>,
    today: LocalDate
): DailyPlan {
    val cycle = Cycle.containing(today, settings.cycleStartDay)
    val spends = transactions.filter { it.type == "EXPENSE" }.map { Spend(it.timestamp.toLocalDate(), it.amount, it.recurringId != null) }
    val upcoming = recurring.filter { it.isActive && !it.isIncome }.sumOf { item ->
        item.amount * Recurrence.dueDates(LocalDate.ofEpochDay(item.nextDueDay), item.frequencyOrMonthly(), item.anchorDay, cycle.end).size
    }
    val setUp = settings.trialStartDay.takeIf { it > 0 }?.let { LocalDate.ofEpochDay(it) } ?: cycle.start
    val firstEntry = spends.minOfOrNull { it.date } ?: setUp
    return BudgetEngine.plan(settings.monthlyBudget, spends, upcoming, cycle, today, from = maxOf(cycle.start, minOf(setUp, firstEntry)))
}
