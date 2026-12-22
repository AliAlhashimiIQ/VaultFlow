package com.example.pro

import android.app.Activity
import kotlinx.coroutines.flow.StateFlow

enum class Period { ONCE, YEARLY }

/** [price] is shown exactly as the seller gives it. Google Play localises it per country. */
data class ProOffer(val id: String, val period: Period, val price: String)

/**
 * How this edition of the app sells Pro.
 *
 * `play` uses Google Play Billing. `direct` is for APKs sold by the developer and uses signed unlock
 * codes. They are separate builds because Google Play does not allow outside payment for in-app features.
 */
interface ProStore {
    val offers: StateFlow<List<ProOffer>>
    /** True when the store itself says Pro is owned. Always false in the direct edition. */
    val owned: StateFlow<Boolean>
    val usesCodes: Boolean
    fun connect()
    fun buy(activity: Activity, offer: ProOffer, appId: String)
}
