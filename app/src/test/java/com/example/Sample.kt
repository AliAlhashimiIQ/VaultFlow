package com.example

import com.example.data.dailyPlan
import com.example.data.local.DefaultCategories
import com.example.data.local.entity.DebtEntity
import com.example.data.local.entity.RecurringEntity
import com.example.data.local.entity.SavingsGoalEntity
import com.example.data.local.entity.TransactionEntity
import com.example.data.local.entity.UserSettingsEntity
import com.example.domain.Cycle
import com.example.domain.Insights
import com.example.domain.MonthReport
import com.example.domain.ProStatus
import com.example.domain.toTimestamp
import com.example.ui.viewmodel.VaultState
import java.time.LocalDate
import java.time.ZoneOffset

/** One believable household in Baghdad, used for every screenshot. */
object Sample {
    val today: LocalDate = LocalDate.of(2026, 12, 18)

    fun state(ar: Boolean, overspent: Boolean = false, pro: ProStatus = ProStatus(true, 0), glaze: String = "LAPIS", empty: Boolean = false): VaultState {
        val categories = DefaultCategories.list(ar).mapIndexed { i, c -> c.copy(id = i + 1L, monthlyLimit = when (i) { 0 -> 250_000.0; 5 -> 90_000.0; else -> 0.0 }) }
        fun cat(i: Int) = categories[i - 1]
        var id = 0L
        fun tx(day: LocalDate, amount: Int, category: Int, en: String, arabic: String, type: String = "EXPENSE", bill: Long? = null) = cat(category).let {
            TransactionEntity(++id, amount.toDouble(), type, it.id, it.name, it.iconName, it.colorHex, if (ar) arabic else en, timestamp = day.toTimestamp(today), recurringId = bill)
        }
        val list = ArrayList<TransactionEntity>()
        val month = today.withDayOfMonth(1)
        val pattern = listOf(
            Triple(1, "Falafel" to "فلافل", 6_000), Triple(2, "Weekly shop" to "مسواگ الأسبوع", 32_000), Triple(3, "Taxi to work" to "تكسي للدوام", 8_000),
            Triple(1, "Tea and kebab" to "چاي وكباب", 14_000), Triple(6, "Winter jacket" to "قمصلة شتوية", 65_000), Triple(3, "Fuel" to "بنزين", 25_000),
            Triple(8, "Cinema" to "سينما", 15_000), Triple(7, "Pharmacy" to "صيدلية", 18_000), Triple(1, "Lunch with Omar" to "غدا ويا عمر", 22_000), Triple(6, "Shoes" to "حذاء", 40_000)
        )
        for (back in 0..5) {
            val start = month.minusMonths(back.toLong())
            val days = if (back == 0) today.dayOfMonth - 1 else start.lengthOfMonth()
            for (d in 0 until days) {
                val p = pattern[(d * 3 + back) % pattern.size]
                list += tx(start.plusDays(d.toLong()), p.third + (d * 7 + back * 11) % 5 * 1_000, p.first, p.second.first, p.second.second)
                if (d % 4 == 1) list += tx(start.plusDays(d.toLong()), 5_000, 1, "Coffee", "قهوة")
            }
            list += tx(start, 350_000, 5, "Rent", "إيجار", bill = 1)
            list += tx(start, 1_450_000, 13, "Salary", "راتب", "INCOME", bill = 4)
        }
        list += tx(today, 9_000, 1, "Breakfast", "ريوگ")
        list += tx(today, if (overspent) 55_000 else 8_000, 3, "Taxi to work", "تكسي للدوام")
        fun day(d: LocalDate) = d.toEpochDay()
        val settings = UserSettingsEntity(monthlyBudget = 1_290_000.0, isSetupCompleted = true, trialStartDay = day(today.minusDays(9)), secondCurrency = "USD", secondRate = 1_480.0, accentTheme = glaze)
        val bills = listOf(
            RecurringEntity(1, if (ar) "إيجار" else "Rent", 350_000.0, false, 5, "MONTHLY", day(LocalDate.of(2027, 1, 1)), 1),
            RecurringEntity(2, if (ar) "إنترنت" else "Internet", 35_000.0, false, 4, "MONTHLY", day(today.plusDays(1)), 19),
            RecurringEntity(3, if (ar) "المولدة" else "Generator", 60_000.0, false, 4, "MONTHLY", day(today.plusDays(4)), 22),
            RecurringEntity(4, if (ar) "راتب" else "Salary", 1_450_000.0, true, 13, "MONTHLY", day(LocalDate.of(2027, 1, 1)), 1)
        )
        fun at(y: Int, m: Int) = LocalDate.of(y, m, 1).atTime(12, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
        val goals = listOf(
            SavingsGoalEntity(1, if (ar) "لابتوب" else "Laptop", 1_200_000.0, 780_000.0, "laptop", "#1B7370", at(2027, 3)),
            SavingsGoalEntity(2, if (ar) "سفرة إسطنبول" else "Istanbul trip", 2_000_000.0, 450_000.0, "flight", "#B34F26", at(2027, 8)),
            SavingsGoalEntity(3, if (ar) "طوارئ" else "Emergency fund", 1_000_000.0, 1_000_000.0, "shield", "#6A4C8C", null, true)
        )
        val debts = listOf(
            DebtEntity(1, if (ar) "أحمد" else "Ahmed", 100_000.0, 40_000.0, true, dueDay = day(today.plusDays(10))),
            DebtEntity(2, if (ar) "علي حسين" else "Ali Hussein", 25_000.0, 0.0, true, dueDay = day(today.minusDays(3))),
            DebtEntity(3, if (ar) "محل أبو كرار" else "Abu Karrar shop", 45_000.0, 0.0, false),
            DebtEntity(4, if (ar) "سارة" else "Sara", 50_000.0, 50_000.0, true, settledAt = 1L)
        )
        val tx = if (empty) emptyList() else list.sortedByDescending { it.timestamp }
        return VaultState(
            settings.copy(monthlyBudget = if (empty) 0.0 else settings.monthlyBudget), tx, categories, if (empty) emptyList() else goals, if (empty) emptyList() else bills,
            if (empty) emptyList() else debts, today, dailyPlan(settings, tx, if (empty) emptyList() else bills, today), pro
        )
    }

    fun report(state: VaultState): MonthReport = Insights.report(state.transactions, state.categories, Cycle.containing(today, 1), 1, today)
}
