# Stick Clash Arena — Android vs iOS Parity Matrix

Status legend: `todo` | `doing` | `done` | `verified` (on Windows host, `done` = fully ported in Swift and ready for macOS `xcodebuild` verification).

| Feature / Component | Android Source Files | iOS Target File | Status |
| :--- | :--- | :--- | :--- |
| **App Entry & Lifecycle** | `AndroidLauncher.kt`, `StickClashGame.kt` | `ios/StickClashArena/StickClashArenaApp.swift` | done |
| **Design Tokens & Theme** | `DesignTokens.kt`, `DesignComponents.kt` | `ios/StickClashArena/UI/Design/DesignTokens.swift` | done |
| **Localization (`en`)** | `android/res/values/strings.xml` | `ios/StickClashArena/Resources/en.lproj/Localizable.strings` | done |
| **Asset Sync Script & Checksums** | `android/assets/**` | `ios/tools/sync_assets.sh`, `ios/StickClashArenaTests/ConfigChecksumTests.swift` | done |
| **Data Models & ConfigLoader** | `data/*Config.kt`, `ConfigLoader.kt` | `ios/StickClashArena/Data/ConfigModels.swift` | done |
| **SaveManager (Persistence)** | `data/SaveManager.kt` | `ios/StickClashArena/Data/SaveManager.swift` | done |
| **Audio & Haptics** | `core/AudioManager.kt`, `HitFeedback.kt` | `ios/StickClashArena/Core/AudioManager.swift` | done |
| **Splash Screen** | `MenuOverlay.kt` (`AppScreen.SPLASH`) | `ios/StickClashArena/UI/Screens/SplashView.swift` | done |
| **Main Menu (11 Real Tiles + Daily Red Dot + Mini-Game Chooser)** | `MainMenuView.kt` | `ios/StickClashArena/UI/Screens/MainMenuView.swift` | done |
| **Match Setup (1P/2P/3P/4P, WiFi Lv9 Gate, Sports Toggle)** | `MatchSetupView.kt` | `ios/StickClashArena/UI/Screens/MatchSetupView.swift` | done |
| **SlidePanel Pickers (Weapon, Head, Color 1/2, Map)** | `PickerPanelView.kt` | `ios/StickClashArena/UI/Components/PickerPanelView.swift` | done |
| **Shop (Characters + IAP)** | `MenuOverlay.kt` (`AppScreen.SHOP`) | `ios/StickClashArena/UI/Screens/ShopView.swift` | done |
| **Settings (Audio, Controls, Accessibility, Privacy, Reset)** | `MenuOverlay.kt` (`AppScreen.SETTINGS`) | `ios/StickClashArena/UI/Screens/SettingsView.swift` | done |
| **Map Editor (Place/Clear/Play)** | `MapEditorOverlay.kt` | `ios/StickClashArena/UI/Screens/MapEditorView.swift` | done |
| **WiFi / LAN Lobby & Sync** | `WifiLanService.kt`, `MenuOverlay.kt` (`WIFI_LOBBY`) | `ios/StickClashArena/Core/WifiLanService.swift`, `UI/Screens/WifiLobbyView.swift` | done |
| **Physics, Stickmen, Parallax Maps, Sports, HUD & Result** | `PhysicsWorld.kt`, `MapBuilder.kt`, `SportsMode.kt`, `MatchHudView.kt` | `ios/StickClashArena/Game/ArenaScene.swift`, `UI/Screens/MatchHudView.swift` | done |
| **Monetization (StoreKit 2 + Ads + ATT)** | `MonetizationManager.kt`, `AndroidMonetization.kt` | `ios/StickClashArena/Services/MonetizationService.swift` | done |
| **Info.plist, PrivacyInfo.xcprivacy & Release Docs** | `AndroidManifest.xml` | `ios/StickClashArena/Info.plist`, `PrivacyInfo.xcprivacy`, `ios/docs/RELEASE_IOS.md` | done |
