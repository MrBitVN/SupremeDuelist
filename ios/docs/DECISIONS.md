# iOS Port Architecture & Implementation Decisions

1. **Source of Truth (`ANDROID_DIR`):**
   - The Android app spans `android/` (launcher, manifest, Play Billing / AdMob / UMP adapters, resources) and `core/` (game engine, physics, combat, 32 weapons, 24 maps + 6 sports arenas, modes, UI, persistence, monetization).
   - Android files are **never edited** during the iOS port.

2. **iOS Tech Stack (iOS 16+, Swift 5.9, SwiftPM only):**
   - **UI Screens:** SwiftUI (`MainMenuView`, `MatchSetupView`, `PickerPanelView`, `ShopView`, `SettingsView`, `MapEditorView`, `WifiLobbyView`, `MatchHudView`, `ResultOverlayView`).
   - **Game & Physics Engine:** SpriteKit (`ArenaScene` + `SportsScene` + `SurvivalScene`) using `SKPhysicsWorld` with `1/60s` fixed timestep updates and exact constants/configs loaded from the shared `android/assets/config/*.json` files.
   - **Audio:** `AVFoundation` (`AVAudioPlayer` for `music_loop.wav` and preloaded SFX buffers for `hit_1..3`, `swing`, `ko`, `explosion`, `ui_click`), with `AVAudioSession` ducking/muting during ads matching `AudioFocusHandler`.
   - **Persistence:** `UserDefaults` in `SaveManager.swift` using the **exact same keys** as Android's `SaveManager.kt` (`coins`, `player_level`, `unlocked_chars`, `unlocked_weapons`, `unlocked_cosmetics`, `last_p1_char`, `last_p2_char`, `last_p1_wpn`, `last_p2_wpn`, `last_map`, `sfx_enabled`, `music_enabled`, `vibration_enabled`, `joystick_scale`, `joystick_opacity`, `left_handed`, `show_fps`, `text_scale`, `color_safe`, `ads_removed`, `custom_map_json`, `bosses_cleared`, `daily_gift_last_day`, `survival_best_<wpn>`).
   - **WiFi / LAN Multiplayer:** `Network.framework` (`NWListener` / `NWConnection`) on TCP port `24680`, using the exact same comma-delimited input line protocol as `WifiLanService.kt`, unlocked at Level `9`.
   - **Monetization:** StoreKit 2 (`Product.purchase()`, `Transaction.currentEntitlements`, `AppStore.sync()`) for `remove_ads`, `coins_s`, `coins_m`, `coins_l`; AdMob test IDs (`iosInterstitialTestId`, `iosRewardedTestId` from `monetization.json`) + `AppTrackingTransparency` (`NSUserTrackingUsageDescription`) behind protocol adapters so the project compiles cleanly without external CocoaPods.
   - **Host Environment Note:** This workspace runs on Windows, so `xcodegen`, `xcodebuild`, `xcrun simctl`, and `adb` cannot execute locally; all Swift sources, `project.yml`, `tools/sync_assets.sh`, `Info.plist`, `PrivacyInfo.xcprivacy`, and docs are authored cleanly for macOS/Xcode 15+ and GitHub Actions `macos-14` CI.
