# Stick Clash Arena — iOS Release Checklist

## 1. App Identity & Configuration
- **Bundle Identifier:** `com.stickclasharena.ios` (configured in [ios/project.yml](ios/project.yml))
- **Version / Build:** `1.0.0` (`CFBundleShortVersionString`), `1` (`CFBundleVersion`)
- **Deployment Target:** iOS `16.0`, iPhone & iPad (`TARGETED_DEVICE_FAMILY: "1,2"`), Landscape-only (`UIInterfaceOrientationLandscapeLeft`, `UIInterfaceOrientationLandscapeRight`).
- **Privacy Manifest:** [ios/StickClashArena/PrivacyInfo.xcprivacy](ios/StickClashArena/PrivacyInfo.xcprivacy) declares `UserDefaults` (`CA92.1`).

## 2. Owner Actions Required Before App Store Submission
1. **Signing & Capabilities:** Set Apple Developer Team ID in Xcode / CI signing secrets and enable `In-App Purchase` capability for StoreKit 2 products (`remove_ads`, `coins_s`, `coins_m`, `coins_l`).
2. **App Store Connect Products:** Create matching product IDs (`remove_ads` Non-Consumable, `coins_s`/`coins_m`/`coins_l` Consumables) in App Store Connect.
3. **AdMob & UMP:** Replace `iosInterstitialTestId` / `iosRewardedTestId` in `android/assets/config/monetization.json` with live AdMob unit IDs, add `GADApplicationIdentifier` to `Info.plist`, and link the Google Mobile Ads SwiftPM package if enabling live ads.
4. **App Icon & Screenshots:** Provide `Assets.xcassets/AppIcon.appiconset` (1024x1024) and capture App Store landscape screenshots (`6.7"` and `12.9"` iPad) on macOS Xcode Simulator.
5. **Age Rating & Privacy Labels:** Configure App Store Connect Age Rating (`9+` or `12+` for cartoon stickman violence) and App Privacy details matching `PrivacyInfo.xcprivacy`.
