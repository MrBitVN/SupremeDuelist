package com.stickclasharena.android

import android.app.Activity
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.ConsumeParams
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.badlogic.gdx.Gdx
import com.stickclasharena.data.IapProductConfig
import com.stickclasharena.data.MonetizationConfig
import com.stickclasharena.monetization.AdsService
import com.stickclasharena.monetization.BillingService
import com.stickclasharena.monetization.ConsentService

/**
 * Google Play Billing 6+ implementation supporting non-consumable acknowledgment
 * (remove_ads), consumable consumption (coin packs), and purchase restoration.
 */
class AndroidBillingService(private val activity: Activity) : BillingService, PurchasesUpdatedListener {
    private var billingClient: BillingClient? = null
    private var catalog: List<IapProductConfig> = emptyList()
    private var pendingSuccess: ((String) -> Unit)? = null
    private var pendingFailure: ((String) -> Unit)? = null

    override fun initialize(products: List<IapProductConfig>, onReady: () -> Unit) {
        catalog = products
        billingClient = BillingClient.newBuilder(activity)
            .setListener(this)
            .enablePendingPurchases()
            .build()

        billingClient?.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                    Gdx.app.postRunnable { onReady() }
                }
            }

            override fun onBillingServiceDisconnected() = Unit
        })
    }

    override fun purchase(productId: String, onSuccess: (String) -> Unit, onFailure: (String) -> Unit) {
        val client = billingClient
        if (client == null || !client.isReady) {
            onFailure("Billing unavailable (offline)")
            return
        }
        pendingSuccess = onSuccess
        pendingFailure = onFailure

        val queryList = listOf(
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(productId)
                .setProductType(BillingClient.ProductType.INAPP)
                .build()
        )
        val params = QueryProductDetailsParams.newBuilder().setProductList(queryList).build()
        client.queryProductDetailsAsync(params) { result, productDetailsList ->
            val details = productDetailsList.firstOrNull()
            if (result.responseCode != BillingClient.BillingResponseCode.OK || details == null) {
                Gdx.app.postRunnable { onFailure("Product unavailable") }
                return@queryProductDetailsAsync
            }
            val flowParams = BillingFlowParams.newBuilder()
                .setProductDetailsParamsList(
                    listOf(
                        BillingFlowParams.ProductDetailsParams.newBuilder()
                            .setProductDetails(details)
                            .build()
                    )
                )
                .build()
            activity.runOnUiThread {
                client.launchBillingFlow(activity, flowParams)
            }
        }
    }

    override fun onPurchasesUpdated(result: BillingResult, purchases: MutableList<Purchase>?) {
        if (result.responseCode == BillingClient.BillingResponseCode.OK && purchases != null) {
            for (purchase in purchases) {
                handlePurchase(purchase)
            }
        } else {
            val msg = result.debugMessage.ifEmpty { "Purchase cancelled" }
            Gdx.app.postRunnable { pendingFailure?.invoke(msg) }
        }
    }

    private fun handlePurchase(purchase: Purchase) {
        if (purchase.purchaseState != Purchase.PurchaseState.PURCHASED) return
        val client = billingClient ?: return
        val productId = purchase.products.firstOrNull() ?: return
        val productCfg = catalog.firstOrNull { it.id == productId }

        if (productCfg?.consumable == true) {
            val consumeParams = ConsumeParams.newBuilder()
                .setPurchaseToken(purchase.purchaseToken)
                .build()
            client.consumeAsync(consumeParams) { result, _ ->
                if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                    Gdx.app.postRunnable { pendingSuccess?.invoke(productId) }
                }
            }
        } else if (!purchase.isAcknowledged) {
            val ackParams = AcknowledgePurchaseParams.newBuilder()
                .setPurchaseToken(purchase.purchaseToken)
                .build()
            client.acknowledgePurchase(ackParams) { result ->
                if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                    Gdx.app.postRunnable { pendingSuccess?.invoke(productId) }
                }
            }
        } else {
            Gdx.app.postRunnable { pendingSuccess?.invoke(productId) }
        }
    }

    override fun restorePurchases(onRestored: (List<String>) -> Unit, onFailure: (String) -> Unit) {
        val client = billingClient
        if (client == null || !client.isReady) {
            onFailure("Billing unavailable (offline)")
            return
        }
        val params = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.INAPP)
            .build()
        client.queryPurchasesAsync(params) { result, purchases ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                val ids = purchases.filter { it.purchaseState == Purchase.PurchaseState.PURCHASED }
                    .flatMap { it.products }
                Gdx.app.postRunnable { onRestored(ids) }
            } else {
                Gdx.app.postRunnable { onFailure(result.debugMessage) }
            }
        }
    }
}

/**
 * Android AdMob adapter using test ad unit IDs from monetization.json.
 * TODO: Add Google Mobile Ads SDK dependency + AdMob App ID in AndroidManifest.xml
 *       and replace test IDs in monetization.json before production release.
 */
class AndroidAdsService : AdsService {
    private var initialized = false
    private var maxRating = "T"

    override fun initialize(config: MonetizationConfig) {
        maxRating = config.adUnits.maxAdContentRating
        // TODO: MobileAds.setRequestConfiguration(maxAdContentRating = maxRating)
        // TODO: MobileAds.initialize(context)
        // TODO: Preload interstitial with config.adUnits.androidInterstitialTestId
        // TODO: Preload rewarded with config.adUnits.androidRewardedTestId
        initialized = true
    }

    override fun isInterstitialReady(): Boolean = initialized
    override fun showInterstitial(onClosed: () -> Unit) {
        // TODO: Show loaded InterstitialAd; invoke onClosed() in FullScreenContentCallback
        onClosed()
    }

    override fun isRewardedReady(): Boolean = initialized
    override fun showRewarded(onRewardEarned: () -> Unit, onClosed: () -> Unit) {
        // TODO: Show loaded RewardedAd; invoke onRewardEarned() + onClosed()
        onRewardEarned()
        onClosed()
    }
}

/**
 * Google UMP (User Messaging Platform) EU/UK consent adapter.
 * TODO: Add com.google.android.ump:user-messaging-platform dependency when enabling live AdMob.
 */
class AndroidConsentService : ConsentService {
    override fun requestConsentIfNeeded(onComplete: () -> Unit) {
        // TODO: UserMessagingPlatform.getConsentInformation(activity).requestConsentInfoUpdate(...)
        onComplete()
    }
}
