package com.example.pro

import android.app.Activity
import android.content.Context
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.example.prefs.AppPrefs
import kotlinx.coroutines.flow.MutableStateFlow

fun createProStore(context: Context): ProStore = PlayStore(context.applicationContext)

/**
 * Google Play Billing. Create these two products in Play Console before release:
 * a subscription `pro_yearly` and a one-time product `pro_lifetime`.
 */
private class PlayStore(context: Context) : ProStore {
    private val prefs = AppPrefs(context)
    override val offers = MutableStateFlow<List<ProOffer>>(emptyList())
    override val owned = MutableStateFlow(prefs.ownedInStore)
    override val usesCodes = false

    private val details = HashMap<String, ProductDetails>()
    private val ownedTypes = HashMap<String, Boolean>()

    private val client = BillingClient.newBuilder(context)
        .setListener { result, purchases ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) purchases?.forEach(::accept)
        }
        .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
        .enableAutoServiceReconnection()
        .build()

    override fun connect() {
        if (client.isReady) return refresh()
        client.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                if (result.responseCode == BillingClient.BillingResponseCode.OK) refresh()
            }

            override fun onBillingServiceDisconnected() = Unit
        })
    }

    private fun refresh() {
        load(YEARLY, BillingClient.ProductType.SUBS)
        load(LIFETIME, BillingClient.ProductType.INAPP)
        checkOwned(BillingClient.ProductType.SUBS)
        checkOwned(BillingClient.ProductType.INAPP)
    }

    private fun load(id: String, type: String) {
        val product = QueryProductDetailsParams.Product.newBuilder().setProductId(id).setProductType(type).build()
        val params = QueryProductDetailsParams.newBuilder().setProductList(listOf(product)).build()
        client.queryProductDetailsAsync(params) { result, response ->
            if (result.responseCode != BillingClient.BillingResponseCode.OK) return@queryProductDetailsAsync
            synchronized(details) {
                response.productDetailsList.forEach { details[it.productId] = it }
                offers.value = listOfNotNull(
                    details[YEARLY]?.let { d ->
                        d.subscriptionOfferDetails?.firstOrNull()?.pricingPhases?.pricingPhaseList?.lastOrNull()
                            ?.let { ProOffer(YEARLY, Period.YEARLY, it.formattedPrice) }
                    },
                    details[LIFETIME]?.oneTimePurchaseOfferDetails?.let { ProOffer(LIFETIME, Period.ONCE, it.formattedPrice) }
                )
            }
        }
    }

    private fun checkOwned(type: String) {
        client.queryPurchasesAsync(QueryPurchasesParams.newBuilder().setProductType(type).build()) { result, purchases ->
            // An error is not proof that nothing is owned, so the last known answer stands.
            if (result.responseCode != BillingClient.BillingResponseCode.OK) return@queryPurchasesAsync
            synchronized(ownedTypes) {
                ownedTypes[type] = purchases.any { it.purchaseState == Purchase.PurchaseState.PURCHASED }
                if (ownedTypes.size == 2) setOwned(ownedTypes.values.any { it })
            }
            purchases.forEach(::accept)
        }
    }

    private fun accept(purchase: Purchase) {
        if (purchase.purchaseState != Purchase.PurchaseState.PURCHASED) return
        setOwned(true)
        if (!purchase.isAcknowledged) {
            // Google refunds purchases that are not acknowledged within three days.
            client.acknowledgePurchase(AcknowledgePurchaseParams.newBuilder().setPurchaseToken(purchase.purchaseToken).build()) {}
        }
    }

    private fun setOwned(value: Boolean) {
        owned.value = value
        prefs.ownedInStore = value
    }

    override fun buy(activity: Activity, offer: ProOffer, appId: String) {
        val product = details[offer.id] ?: return
        val params = BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(product)
        product.subscriptionOfferDetails?.firstOrNull()?.let { params.setOfferToken(it.offerToken) }
        client.launchBillingFlow(activity, BillingFlowParams.newBuilder().setProductDetailsParamsList(listOf(params.build())).build())
    }

    private companion object {
        const val YEARLY = "pro_yearly"
        const val LIFETIME = "pro_lifetime"
    }
}
