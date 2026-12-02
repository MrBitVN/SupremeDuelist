package com.stickclasharena.android

import android.os.Bundle
import com.badlogic.gdx.backends.android.AndroidApplication
import com.badlogic.gdx.backends.android.AndroidApplicationConfiguration
import com.stickclasharena.core.StickClashGame

/**
 * Android launcher configuring landscape immersive mode and starting StickClashGame.
 */
class AndroidLauncher : AndroidApplication() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val config = AndroidApplicationConfiguration().apply {
            useAccelerometer = false
            useCompass = false
            useImmersiveMode = true
        }
        val game = StickClashGame(
            adsService = AndroidAdsService(),
            billingService = AndroidBillingService(this),
            consentService = AndroidConsentService()
        )
        initialize(game, config)
    }
}
