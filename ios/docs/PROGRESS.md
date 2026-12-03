# iOS Port Progress

## Current Step
- **Completed:**
  - **STEP 1:** Full Android + Core inventory, `DECISIONS.md`, `PLATFORM_MAPPING.md`, `PARITY_MATRIX.md`.
  - **STEP 2:** `DesignTokens.swift`, `Localizable.strings`, `tools/sync_assets.sh`, `SaveManager.swift`, `ConfigModels.swift`, `ConfigChecksumTests.swift`, `Info.plist`, `PrivacyInfo.xcprivacy`, `project.yml`.
  - **STEP 3 & STEP 4:** Ported all SwiftUI screens (`SplashView`, `MainMenuView`, `MatchSetupView`, `PickerPanelView`, `ShopView`, `SettingsView`, `MapEditorView`, `WifiLobbyView`, `MatchHudView`), core services (`GameState`, `AudioManager`, `WifiLanService`, `MonetizationService`), and SpriteKit `ArenaScene.swift`.
  - **STEP 6 Docs:** `RELEASE_IOS.md`, `AUDIT_REPORT.md`.

## Blocked Items (Requires macOS / Xcode)
- `xcodegen generate`, `xcodebuild build/test`, `xcrun simctl io booted screenshot`, and `adb exec-out screencap` visual diff (STEP 5) cannot run on this Windows host. Run on macOS / GitHub Actions `macos-14` runner to compile, execute `ConfigChecksumTests`, and capture simulator screenshots into `ios/docs/ios/`.
