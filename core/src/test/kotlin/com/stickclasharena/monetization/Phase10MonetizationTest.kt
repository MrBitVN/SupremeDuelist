package com.stickclasharena.monetization

import com.stickclasharena.data.ConfigLoader
import com.stickclasharena.data.InMemorySaveStorage
import com.stickclasharena.data.SaveManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class Phase10MonetizationTest {
    private fun loadMonetization() = ConfigLoader.parseMonetization(
        (listOf(File("../android/assets/config/monetization.json"), File("android/assets/config/monetization.json"))
            .firstOrNull { it.exists() } ?: error("monetization.json not found")).readText(Charsets.UTF_8)
    )

    @Test
    fun interstitialFollowsCadenceSkipFirstTwoCooldownAndRemoveAds() {
        val cfg = loadMonetization()
        val save = SaveManager(InMemorySaveStorage())
        val ads = FakeAdsService()
        val billing = FakeBillingService()
        val consent = FakeConsentService()
        val mgr = MonetizationManager(cfg, save, ads, billing, consent)
        mgr.initialize()
        assertTrue(consent.consentRequested)

        // Match 1 & 2: never show
        mgr.recordMatchCompleted()
        assertFalse(mgr.tryShowInterstitialBetweenMatches(100.0) {})
        mgr.recordMatchCompleted()
        assertFalse(mgr.tryShowInterstitialBetweenMatches(200.0) {})

        // Match 3: shows
        mgr.recordMatchCompleted()
        assertTrue(mgr.tryShowInterstitialBetweenMatches(300.0) {})
        assertEquals(1, ads.interstitialShowCount)

        // Match 4 & 5: not multiple of 3
        mgr.recordMatchCompleted()
        assertFalse(mgr.tryShowInterstitialBetweenMatches(500.0) {})
        mgr.recordMatchCompleted()
        assertFalse(mgr.tryShowInterstitialBetweenMatches(600.0) {})

        // Match 6 within 90s cooldown -> blocked; after 90s -> allowed
        mgr.recordMatchCompleted()
        assertFalse(mgr.tryShowInterstitialBetweenMatches(350.0) {})
        assertTrue(mgr.tryShowInterstitialBetweenMatches(400.0) {})
        assertEquals(2, ads.interstitialShowCount)

        // Purchase Remove Ads -> no more interstitials
        var purchased = false
        mgr.purchaseProduct("remove_ads") { ok, _ -> purchased = ok }
        assertTrue(purchased)
        assertTrue(save.isAdsRemoved())
        mgr.recordMatchCompleted(); mgr.recordMatchCompleted(); mgr.recordMatchCompleted()
        assertFalse(mgr.tryShowInterstitialBetweenMatches(900.0) {})
    }

    @Test
    fun rewardedAdRestoresAudioAndBillingPurchasesAndRestores() {
        val cfg = loadMonetization()
        val storage = InMemorySaveStorage()
        val save = SaveManager(storage)
        val ads = FakeAdsService()
        val billing = FakeBillingService()
        val mgr = MonetizationManager(cfg, save, ads, billing, FakeConsentService())
        mgr.initialize()

        assertTrue(mgr.audioFocus.sfxActive)
        assertTrue(mgr.audioFocus.musicActive)

        var rewarded = false
        mgr.showRewardedAd(onRewardEarned = { rewarded = true })
        assertTrue(rewarded)
        assertFalse(mgr.audioFocus.isAudioMutedForAd)
        assertTrue(mgr.audioFocus.sfxActive)
        assertTrue(mgr.audioFocus.musicActive)

        // Consumable coin pack
        mgr.purchaseProduct("coins_m") { ok, _ -> assertTrue(ok) }
        assertEquals(1800, save.getCoins())

        // Non-consumable Remove Ads + Restore
        mgr.purchaseProduct("remove_ads") { ok, _ -> assertTrue(ok) }
        assertTrue(save.isAdsRemoved())

        save.setAdsRemoved(false)
        mgr.restorePurchases {}
        assertTrue(save.isAdsRemoved())
    }
}
