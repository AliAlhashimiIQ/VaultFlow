package com.example

import com.example.domain.BudgetEngine
import com.example.domain.Cycle
import com.example.domain.DayState
import com.example.domain.Frequency
import com.example.domain.Keypad
import com.example.domain.Money
import com.example.domain.ProFeature
import com.example.domain.ProStatus
import com.example.domain.Recurrence
import com.example.domain.Spend
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class MoneyTest {
    private fun day(text: String) = LocalDate.parse(text)
    private val june = Cycle(day("2026-06-01"), day("2026-06-30"))
    private fun plain(text: String) = text.filterNot { it in "\u2066\u2067\u2068\u2069" }.replace('\u00A0', ' ')

    // Cycles

    @Test fun cycleStartsOnPayday() {
        assertEquals(Cycle(day("2026-05-25"), day("2026-06-24")), Cycle.containing(day("2026-06-10"), 25))
        assertEquals(Cycle(day("2026-06-25"), day("2026-07-24")), Cycle.containing(day("2026-06-25"), 25))
        assertEquals(june, Cycle.containing(day("2026-06-30"), 1))
    }

    @Test fun cyclesTileTheYearWhateverTheStartDay() {
        for (start in 1..31) {
            var cycle = Cycle.containing(day("2026-01-01"), start)
            repeat(26) {
                val next = cycle.next(start)
                assertEquals("start $start", cycle.end.plusDays(1), next.start)
                assertEquals(cycle, next.previous(start))
                assertTrue(cycle.days in 28..31)
                cycle = next
            }
        }
    }

    // Daily limit

    @Test fun splitsTheBudgetEvenlyOnTheFirstDay() {
        val plan = BudgetEngine.plan(900_000.0, emptyList(), 0.0, june, june.start)
        assertEquals(30_000.0, plan.leftToday, 0.01)
        assertEquals(0, plan.finishedDays)
    }

    @Test fun overspendingLowersTheComingDaysNotOnlyTomorrow() {
        val plan = BudgetEngine.plan(900_000.0, listOf(Spend(day("2026-06-01"), 320_000.0, false)), 0.0, june, day("2026-06-02"))
        assertEquals(20_000.0, plan.allowance, 0.01)
        assertEquals(DayState.OVER, plan.days[0])
        assertEquals(DayState.TODAY, plan.days[1])
    }

    @Test fun rentDoesNotMakeItsDayLookOverspent() {
        val plan = BudgetEngine.plan(900_000.0, listOf(Spend(day("2026-06-01"), 300_000.0, true)), 0.0, june, day("2026-06-02"))
        assertEquals(DayState.INSIDE, plan.days[0])
        assertEquals(600_000.0 / 29, plan.allowance, 0.01)
    }

    @Test fun billsStillDueAreSetAsideFromTheStart() {
        val before = BudgetEngine.plan(900_000.0, emptyList(), 300_000.0, june, june.start)
        val after = BudgetEngine.plan(900_000.0, listOf(Spend(june.start, 300_000.0, true)), 0.0, june, june.start)
        assertEquals(20_000.0, before.leftToday, 0.01)
        assertEquals("paying a planned bill changes nothing today", before.leftToday, after.leftToday, 0.01)
    }

    @Test fun startingLateGivesOnlyTheShareOfTheDaysLeft() {
        val plan = BudgetEngine.plan(900_000.0, emptyList(), 0.0, june, day("2026-06-21"), from = day("2026-06-21"))
        assertEquals(30_000.0, plan.leftToday, 0.01)
        assertEquals(20, plan.days.count { it == DayState.BEFORE })
        assertEquals(0, plan.finishedDays)
    }

    @Test fun neverHandsOutNegativeMoney() {
        val plan = BudgetEngine.plan(100.0, listOf(Spend(day("2026-06-01"), 500.0, false)), 0.0, june, day("2026-06-10"))
        assertEquals(0.0, plan.allowance, 0.0)
        assertEquals(0.0, plan.tomorrow, 0.0)
    }

    @Test fun lastDayHasNoTomorrow() {
        val plan = BudgetEngine.plan(900.0, emptyList(), 0.0, june, june.end)
        assertEquals(900.0, plan.leftToday, 0.01)
        assertEquals(0.0, plan.tomorrow, 0.0)
    }

    // Keypad

    private fun type(keys: String, decimals: Int) = keys.split(' ').fold("") { pad, key -> Keypad.press(pad, key, decimals) }

    @Test fun keypadTypesThousandsAndSums() {
        assertEquals("25000", type("2 5 000", 0))
        assertEquals(37_500.0, Keypad.evaluate(type("2 5 000 + 1 2 5 00", 0)), 0.0)
        assertEquals("25,000 + 12,500", Keypad.display(type("2 5 000 + 1 2 5 00", 0)))
    }

    @Test fun keypadRefusesNonsense() {
        assertEquals("", type("000", 0))
        assertEquals("", type("+", 0))
        assertEquals("5", type("5 .", 0))
        assertEquals("1.25", type("1 . 2 5 9", 2))
        assertEquals("0.5", type(". 5", 2))
        assertEquals(0.3, Keypad.evaluate("0.1+0.2"), 0.0)
        assertEquals(5.0, Keypad.evaluate("5+"), 0.0)
    }

    // Formatting

    @Test fun formatsPerCurrency() {
        assertEquals("23,500 IQD", plain(Money.format(23_500.4, "IQD")))
        assertEquals("23,500 د.ع", plain(Money.format(23_500.0, "IQD", arabic = true)))
        assertEquals("$12.50", plain(Money.format(12.5, "USD")))
        assertEquals("\u2212$20", plain(Money.format(-20.0, "USD")))
        assertEquals("+1,250 IQD", plain(Money.format(1_250.0, "IQD", signed = true)))
        assertEquals("0 IQD", plain(Money.format(-0.2, "IQD")))
    }

    // Bills

    @Test fun endOfMonthBillDoesNotDrift() {
        val dates = Recurrence.dueDates(day("2026-01-31"), Frequency.MONTHLY, 31, day("2026-05-31"))
        assertEquals(listOf("2026-01-31", "2026-02-28", "2026-03-31", "2026-04-30", "2026-05-31").map(::day), dates)
    }

    @Test fun leapDayBillComesBack() {
        var date = day("2028-02-29")
        repeat(4) { date = Recurrence.next(date, Frequency.YEARLY, 29) }
        assertEquals(day("2032-02-29"), date)
    }

    // Pro

    @Test fun trialLastsFourteenDaysAndDoesNotRestart() {
        val start = day("2026-06-01")
        assertEquals(14, ProStatus.of(false, start.toEpochDay(), start).trialDaysLeft)
        assertEquals(1, ProStatus.of(false, start.toEpochDay(), start.plusDays(13)).trialDaysLeft)
        assertFalse(ProStatus.of(false, start.toEpochDay(), start.plusDays(14)).active)
        assertFalse("clock moved back", ProStatus.of(false, start.toEpochDay(), start.minusDays(5)).active)
    }

    @Test fun freeLimitsOnlyStopNewItems() {
        val free = ProStatus(false, 0)
        assertTrue(free.canAdd(ProFeature.GOALS, 1))
        assertFalse(free.canAdd(ProFeature.GOALS, 2))
        assertFalse(free.canAdd(ProFeature.SECOND_CURRENCY, 0))
        assertTrue(ProStatus(true, 0).canAdd(ProFeature.GOALS, 50))
    }
}
