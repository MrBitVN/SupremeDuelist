# Android to iOS Platform Mapping

| Android / Core Technology | iOS Equivalent | Notes |
| :--- | :--- | :--- |
| libGDX `Screen` / `MenuOverlay` / `MainMenuView` / `MatchSetupView` | SwiftUI `View`s + `AppRouter` (`ObservableObject`) | Declarative landscape UI with safe-area & Dynamic Island awareness |
| libGDX `Stage` / `ShapeRenderer` / `SpriteBatch` (Game World) | SpriteKit `SKScene` (`ArenaScene`) | 60fps `SKView`, layered `SKSpriteNode` parallax, `SKShapeNode` stickmen & weapons |
| Box2D `World` (`1/60s` fixed step) | `SKPhysicsWorld` (`didEvaluateActions` / fixed accumulator) | Shared gravity, bounds, ragdoll joint limits from `balance.json` |
| `SaveManager` (`Preferences` / `SharedPreferences`) | `SaveManager` (`UserDefaults.standard`) | Identical preference keys and default values |
| `ConfigLoader` (`libGDX Json`) | `ConfigLoader` (`JSONDecoder` + `Codable`) | Reads byte-for-byte identical `android/assets/config/*.json` |
| `AudioManager` (`Gdx.audio` Sound/Music) | `AudioManager` (`AVAudioPlayer` + `AVAudioSession`) | Plays synced `.wav` SFX and looping BGM; honors mute & ad audio focus |
| `Haptics` (`Gdx.input.vibrate`) | `UIImpactFeedbackGenerator` / `UINotificationFeedbackGenerator` | Light/medium/heavy impact on hits, KOs, and button presses |
| `WifiLanService` (`ServerSocket` / `Socket`) | `WifiLanService` (`NWListener` / `NWConnection`) | TCP port `24680`, identical CSV input packet format, Lv 9 gate |
| Google Play Billing (`BillingClient` 6.2.1) | **StoreKit 2** (`StoreKit.Product`, `Transaction`) | Supports `remove_ads` non-consumable, `coins_s/m/l` consumables, restore |
| AdMob (`AdsService`) + UMP (`ConsentService`) | Google Mobile Ads SwiftPM + **ATT** (`ATTrackingManager`) + UMP | Uses `iosInterstitialTestId` / `iosRewardedTestId` & `cooldownSeconds` from `monetization.json` |
| `AndroidManifest.xml` (`sensorLandscape`) | `Info.plist` (`UIInterfaceOrientationLandscapeLeft/Right`) | Landscape-only across iPhone & iPad |
| `android/res/values/strings.xml` | `Localizable.strings` (`en.lproj`) | Identical string keys |
| `android/res/mipmap-*` | `Assets.xcassets/AppIcon.appiconset` + `Colors` | Generated/copied by `tools/sync_assets.sh` |
