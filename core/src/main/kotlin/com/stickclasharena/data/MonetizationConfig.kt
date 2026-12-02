package com.stickclasharena.data

data class InterstitialConfig(
    val everyNMatches: Int,
    val skipFirstNMatches: Int,
    val cooldownSeconds: Float
)

data class RewardedConfig(
    val doubleCoinsMultiplier: Int,
    val survivalRevivesPerRun: Int
)

data class AdUnitsConfig(
    val androidInterstitialTestId: String,
    val androidRewardedTestId: String,
    val iosInterstitialTestId: String,
    val iosRewardedTestId: String,
    val maxAdContentRating: String
)

data class IapProductConfig(
    val id: String,
    val title: String,
    val priceDisplay: String,
    val consumable: Boolean,
    val coins: Int
)

data class MonetizationConfig(
    val interstitial: InterstitialConfig,
    val rewarded: RewardedConfig,
    val adUnits: AdUnitsConfig,
    val products: List<IapProductConfig>
)
