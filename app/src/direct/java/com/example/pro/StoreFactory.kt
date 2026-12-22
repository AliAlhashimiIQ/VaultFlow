package com.example.pro

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.BuildConfig
import com.example.R
import kotlinx.coroutines.flow.MutableStateFlow

fun createProStore(context: Context): ProStore = DirectStore()

/** The buyer messages the seller with their app ID, pays, and gets a code back. */
private class DirectStore : ProStore {
    override val offers = MutableStateFlow(listOf(ProOffer("lifetime", Period.ONCE, BuildConfig.DIRECT_PRICE)))
    override val owned = MutableStateFlow(false)
    override val usesCodes = true
    override fun connect() = Unit

    override fun buy(activity: Activity, offer: ProOffer, appId: String) {
        val message = activity.getString(R.string.pro_buy_message, appId)
        val url = BuildConfig.SALES_URL
        if (url.isNotBlank()) {
            try {
                activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url.replace("{text}", Uri.encode(message)))))
                return
            } catch (_: ActivityNotFoundException) {
                // No app can open the link. Fall through to the share sheet.
            }
        }
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, message)
        activity.startActivity(Intent.createChooser(send, null))
    }
}
