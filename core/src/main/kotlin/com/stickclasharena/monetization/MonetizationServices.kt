package com.stickclasharena.monetization

import com.stickclasharena.data.IapProductConfig
import com.stickclasharena.data.MonetizationConfig
import com.stickclasharena.data.SaveManager

interface AdsService {
    fun initialize(config: MonetizationConfig)
    fun isInterstitialReady(): Boolean
    fun showInterstitial(onClosed: () -> Unit)
    fun isRewardedReady(): Boolean
    fun showRewarded(onRewardEarned: () -> Unit, onClosed: () -> Unit)
}

interface BillingService {
    fun initialize(products: List<IapProductConfig>, onReady: () -> Unit)
    fun purchase(productId: String, onSuccess: (String) -> Unit, onFailure: (String) -> Unit)
    fun restorePurchases(onRestored: (List<String>) -> Unit, onFailure: (String) -> Unit)
}

interface ConsentService {
    /**
     * Android: Google UMP EU/UK consent flow.
     * iOS: App Tracking Transparency prompt before ad SDK initialization.
     */
    fun requestConsentIfNeeded(onComplete: () -> Unit)
}

/**
 * Ensures ad presentation cleanly pauses and restores game audio focus
 * without leaving audio muted or broken after an ad closes.
 */
class AudioFocusHandler(private val saveManager: SaveManager) {
    var isAudioMutedForAd: Boolean = false
        private set
    var sfxActive: Boolean = saveManager.isSfxEnabled()
        private set
    var musicActive: Boolean = saveManager.isMusicEnabled()
        private set

    fun onAdWillShow() {
        isAudioMutedForAd = true
        sfxActive = false
        musicActive = false
    }

    fun onAdDidDismiss() {
        isAudioMutedForAd = false
        sfxActive = saveManager.isSfxEnabled()
        musicActive = saveManager.isMusicEnabled()
    }
}

class FakeAdsService : AdsService {
    var interstitialShowCount = 0
        private set
    var rewardedShowCount = 0
        private set

    override fun initialize(config: MonetizationConfig) = Unit
    override fun isInterstitialReady(): Boolean = true
    override fun showInterstitial(onClosed: () -> Unit) {
        interstitialShowCount++
        onClosed()
    }

    override fun isRewardedReady(): Boolean = true
    override fun showRewarded(onRewardEarned: () -> Unit, onClosed: () -> Unit) {
        rewardedShowCount++
        onRewardEarned()
        onClosed()
    }
}

class FakeBillingService : BillingService {
    private val ownedNonConsumables = mutableSetOf<String>()
    private var catalog: List<IapProductConfig> = emptyList()

    override fun initialize(products: List<IapProductConfig>, onReady: () -> Unit) {
        catalog = products
        onReady()
    }

    override fun purchase(productId: String, onSuccess: (String) -> Unit, onFailure: (String) -> Unit) {
        val product = catalog.firstOrNull { it.id == productId }
        if (product == null) {
            onFailure("Unknown product: $productId")
            return
        }
        if (!product.consumable) {
            ownedNonConsumables.add(productId)
        }
        onSuccess(productId)
    }

    override fun restorePurchases(onRestored: (List<String>) -> Unit, onFailure: (String) -> Unit) {
        onRestored(ownedNonConsumables.toList())
    }
}

class FakeConsentService : ConsentService {
    var consentRequested = false
        private set

    override fun requestConsentIfNeeded(onComplete: () -> Unit) {
        consentRequested = true
        onComplete()
    }
}
