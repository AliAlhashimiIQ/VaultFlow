package com.example.domain

import java.time.LocalDate

enum class Frequency { WEEKLY, MONTHLY, YEARLY }

object Recurrence {
    /**
     * The due date after [date]. [anchorDay] is the day of month the user picked, so a bill due on the
     * 31st goes 31 Jan, 28 Feb, 31 Mar instead of drifting to the 28th for good.
     */
    fun next(date: LocalDate, frequency: Frequency, anchorDay: Int): LocalDate = when (frequency) {
        Frequency.WEEKLY -> date.plusWeeks(1)
        Frequency.MONTHLY -> date.withDayOfMonth(1).plusMonths(1).let { it.withDayOfMonth(anchorDay.coerceIn(1, it.lengthOfMonth())) }
        Frequency.YEARLY -> date.withDayOfMonth(1).plusYears(1).let { it.withDayOfMonth(anchorDay.coerceIn(1, it.lengthOfMonth())) }
    }

    /** Every due date from [nextDue] up to and including [until]. */
    fun dueDates(nextDue: LocalDate, frequency: Frequency, anchorDay: Int, until: LocalDate): List<LocalDate> {
        val dates = ArrayList<LocalDate>()
        var due = nextDue
        while (!due.isAfter(until) && dates.size < 400) {
            dates += due
            due = next(due, frequency, anchorDay)
        }
        return dates
    }
}
