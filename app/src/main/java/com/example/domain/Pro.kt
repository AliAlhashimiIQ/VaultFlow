package com.example.domain

import java.time.LocalDate
import java.time.temporal.ChronoUnit

enum class ProFeature { GOALS, BILLS, DEBTS, CATEGORY_LIMITS, SECOND_CURRENCY, TRENDS, GLAZES }

data class ProStatus(val owned: Boolean, val trialDaysLeft: Int) {
    val active: Boolean get() = owned || trialDaysLeft > 0

    /** Free keeps everything already created. Only adding past the limit asks for Pro. */
    fun canAdd(feature: ProFeature, existing: Int): Boolean = active || existing < freeLimit(feature)

    companion object {
        const val TRIAL_DAYS = 14

        fun freeLimit(feature: ProFeature): Int = when (feature) {
            ProFeature.GOALS -> 2
            ProFeature.BILLS -> 3
            ProFeature.DEBTS -> 3
            ProFeature.CATEGORY_LIMITS -> 2
            ProFeature.SECOND_CURRENCY, ProFeature.TRENDS, ProFeature.GLAZES -> 0
        }

        fun of(owned: Boolean, trialStartDay: Long, today: LocalDate): ProStatus {
            if (trialStartDay <= 0L) return ProStatus(owned, 0)
            val used = ChronoUnit.DAYS.between(LocalDate.ofEpochDay(trialStartDay), today)
            // A clock moved back before the trial began does not extend it.
            val left = if (used < 0) 0 else (TRIAL_DAYS - used).coerceAtLeast(0).toInt()
            return ProStatus(owned, left)
        }
    }
}
