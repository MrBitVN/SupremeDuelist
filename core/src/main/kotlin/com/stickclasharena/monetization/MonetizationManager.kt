package com.stickclasharena.monetization

import com.stickclasharena.data.IapProductConfig
import com.stickclasharena.data.MonetizationConfig
import com.stickclasharena.data.SaveManager

/**
 * Coordinates consent, interstitial cadence/cooldown, rewarded ads,
 * audio focus restoration, and IAP fulfillment.
 */
class MonetizationManager(
    val config: MonetizationConfig,
    private val saveManager: SaveManager,
    private val adsService: AdsService,
    private val billingService: BillingService,
    private val consentService: ConsentService
) {
    val audioFocus = AudioFocusHandler(saveManager)

    var matchesCompleted: Int = 0
        private set
    private var hasShownInterstitial = false
    private var lastInterstitialTimeSeconds: Double = 0.0

    fun initialize() {
        consentService.requestConsentIfNeeded {
            adsService.initialize(config)
        }
        billingService.initialize(config.products) {}
    }

    fun recordMatchCompleted() {
        matchesCompleted++
    }

    fun shouldShowInterstitial(nowSeconds: Double): Boolean {
        if (saveManager.isAdsRemoved()) return false
        if (!adsService.isInterstitialReady()) return false
        if (matchesCompleted <= config.interstitial.skipFirstNMatches) return false
        if (matchesCompleted % config.interstitial.everyNMatches != 0) return false
        if (hasShownInterstitial && (nowSeconds - lastInterstitialTimeSeconds) < config.interstitial.cooldownSeconds) {
            return false
        }
        return true
    }

    fun tryShowInterstitialBetweenMatches(nowSeconds: Double, onDone: () -> Unit): Boolean {
        if (!shouldShowInterstitial(nowSeconds)) {
            onDone()
            return false
        }
        hasShownInterstitial = true
        lastInterstitialTimeSeconds = nowSeconds
        audioFocus.onAdWillShow()
        adsService.showInterstitial {
            audioFocus.onAdDidDismiss()
            onDone()
        }
        return true
    }

    fun showRewardedAd(onRewardEarned: () -> Unit, onClosed: () -> Unit = {}) {
        if (!adsService.isRewardedReady()) {
            onClosed()
            return
        }
        audioFocus.onAdWillShow()
        var earned = false
        adsService.showRewarded(
            onRewardEarned = { earned = true },
            onClosed = {
                audioFocus.onAdDidDismiss()
                if (earned) onRewardEarned()
                onClosed()
            }
        )
    }

    fun purchaseProduct(productId: String, onResult: (Boolean, String) -> Unit) {
        billingService.purchase(
            productId = productId,
            onSuccess = { purchasedId ->
                applyProductFulfillment(purchasedId)
                onResult(true, "Purchased $purchasedId")
            },
            onFailure = { err ->
                onResult(false, err)
            }
        )
    }

    fun restorePurchases(onResult: (String) -> Unit) {
        billingService.restorePurchases(
            onRestored = { restoredIds ->
                restoredIds.forEach { applyProductFulfillment(it) }
                if (restoredIds.contains("remove_ads")) {
                    onResult("Restored: Remove Ads")
                } else {
                    onResult("Purchases Restored")
                }
            },
            onFailure = { err ->
                onResult("Restore failed: $err")
            }
        )
    }

    private fun applyProductFulfillment(productId: String) {
        val product: IapProductConfig = config.products.firstOrNull { it.id == productId } ?: return
        if (product.id == "remove_ads") {
            saveManager.setAdsRemoved(true)
        } else if (product.coins > 0) {
            saveManager.addCoins(product.coins)
        }
    }
}
