# iOS Port Audit Report

**Audit Date:** 2026-12-03  
**Host Environment:** Windows (no local `xcodegen`, `xcodebuild`, `xcrun simctl`, or `adb`).

| Issue | Severity | File | Status |
| :--- | :--- | :--- | :--- |
| Duplicate root `ConfigModels.swift` superseded by `Data/ConfigModels.swift` | High | `ios/StickClashArena/ConfigModels.swift` | **Fixed** (removed) |
| Missing `NSLocalNetworkUsageDescription` for WiFi/LAN (`Network.framework`) | High | `ios/StickClashArena/Info.plist` | **Fixed** |
| Missing `PrivacyInfo.xcprivacy` (`UserDefaults` CA92.1 declaration) | High | `ios/StickClashArena/PrivacyInfo.xcprivacy` | **Fixed** |
| Missing `AudioManager`, `SaveManager`, `PickerPanelView`, `MapEditorView`, `WifiLobbyView`, `MonetizationService` | High | `ios/StickClashArena/**` | **Implemented** (`done`, awaiting macOS Xcode build) |
| Simulator build, `xcodebuild test`, and `xcrun simctl` visual diff not runnable on Windows | Medium | `ios/project.yml` | **Open (Blocked on Windows host; run on macOS CI)** |
| AdMob SwiftPM live SDK hooks use test IDs from `monetization.json` | Low | `ios/StickClashArena/Services/MonetizationService.swift` | **Expected** (test IDs until release) |
