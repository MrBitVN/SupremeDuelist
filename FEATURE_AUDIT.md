# Stick Clash Arena — Completeness & Parity Audit

**Audit Date:** 2026-12-03  
**Verification Run:** `.\gradlew.bat :core:test --tests "com.stickclasharena.v2.*" --tests "com.stickclasharena.ui.design.MainMenuScreenshotTest" :android:compileDebugKotlin --info --no-daemon` — **BUILD SUCCESSFUL** (0 failures).

---

## 1. Placeholder, "Coming Soon" & TODO Audit

- **`"Coming soon"` UI text:** **0 remaining.** Removed the last `"Coming Soon"` string in [DesignGalleryScreen.kt](core/src/main/kotlin/com/stickclasharena/ui/design/DesignGalleryScreen.kt) (replaced with `"Lv 9 Lock"`); `MainMenuView` has 0 locked/placeholder tiles (`MainMenuScreenshotTest.mainMenuLayoutAdaptsToSafeAreasWithoutOverlap` passed).
- **`"placeholder"` text:** **0 remaining** in UI/code (cleaned comment in `MainMenuView.kt`).
- **`TODO` comments:** Only Android AdMob/UMP SDK integration stubs in [AndroidMonetization.kt](android/src/main/kotlin/com/stickclasharena/android/AndroidMonetization.kt) (lines 149–185) remain for live AdMob/UMP SDK wiring; no gameplay or UI `TODO`s exist.

---

## 2. Shared JSON & Asset Parity

- **Single Source of Truth:** [ios/project.yml](ios/project.yml) bundles `../android/assets/config` directly as a resource folder, guaranteeing **100% identical JSON** between Android and iOS.
- **Verified Counts (`CompletenessAuditTest.auditSharedJsonAssetsAndCounts`):**
  - `weapons.json`: **32 weapons** (all instantiable in `WeaponRegistry`) + `fists` fallback.
  - `maps.json`: **24 maps**, all with layered parallax art (`android/assets/maps/<id>/{far,mid,near,platform}.png` + `layers.json`).
  - **Sports arenas:** **6 themed arenas** (`pitch_bridge`, `pitch_stadium`, `pitch_beach`, `court_dino`, `court_street`, `court_neon`), all with `layers.json` + layered PNGs.
  - `cosmetics.json`: color swatches + head accessories verified non-empty.
  - `characters.json`: character presets verified non-empty.
- **Missing Milestone B JSONs:** `modes.json`, `bosses.json`, and `economy.json` (defined in `PROJECT_PLAN.md` Milestone B) are not yet created.

---

## 3. Feature Completeness Matrix

| Feature | Android | iOS | Notes |
| :--- | :--- | :--- | :--- |
| **Main Menu (All Real Tiles)** | **Pass** | Partial | Android `MainMenuView` has all 11 real tiles (`Shop`, `Daily Gifts`, `Battle Mode`, `Map Editor`, `Mini-Game`, `1 Player`, `2 Player`, `3 Player`, `4 Player`, `Boss Fight`, `Survival`) with 0 `"Coming soon"` (`docs/menu.png`). iOS `RootView` has `1v1 vs AI`, `2P / 4P Local`, `Survival Horde`, `Shop`, `Settings`. |
| **1 Player (vs CPU Easy/Normal/Hard)** | **Pass** | **Pass (Basic)** | Android: `tile1Player` -> `MatchSetupView` -> `IN_GAME` -> Best-of-3 result -> coin rewards (`docs/hud.png`, `docs/result.png`). iOS: `1v1 vs AI` -> `preMatch` -> `ArenaScene`. |
| **2 Player Local** | **Pass** | Partial | Android: `tile2Player` -> `MatchSetupView` (with `"Play online on WiFi"` button) -> dual-cluster multi-touch `IN_GAME` -> result -> rewards. iOS shares `2P / 4P Local` entry into `ArenaScene`. |
| **3 Player Local** | **Pass** | Partial | Android: `tile3Player` -> `MatchSetupView` -> 3-fighter `IN_GAME` (`StickClashGame` spawns AI/local slots for 3P) -> result -> rewards. |
| **4 Player Local** | **Pass** | Partial | Android: `tile4Player` -> `MatchSetupView` -> 4-fighter `IN_GAME` -> result -> rewards. Benchmarked on `space_station` hazard map at `0.587 ms` avg. |
| **WiFi / LAN Multiplayer (Lv 9 Gate)** | **Pass (Lobby/Gate)** | **Missing** | Entered from 2P/3P/4P `MatchSetupView` (`"Play online on WiFi"`), locked with `icon_lock` until Level 9 (`WifiLanService.UNLOCK_LEVEL = 9`), opens `AppScreen.WIFI_LOBBY`. Not yet implemented on iOS. |
| **Survival (Zombie Horde)** | **Pass** | Partial | Android: `tileSurvival` (hex badge = best wave) -> `MatchSetupView` -> `SurvivalMode` waves, 1-of-3 buffs, `recordSurvivalWave`, coin rewards. iOS: `Survival Horde` entry into `ArenaScene`. |
| **Mini-Game: Football & Basketball** | **Pass** | **Missing** | Android: `tileMiniGame` opens Football/Basketball chooser -> `MatchSetupView` (`"No weapons"` / `"With weapons"` toggle, CPU Easy/Normal/Hard or 2P) -> 90s match + 24s shot clock -> kickoff/celebration -> rewards (`SportsMiniGamesTest` passed). Not yet on iOS. |
| **32 Weapons + Random + Bare Fists** | **Pass** | Data Loaded | Android: 32 weapons in `weapons.json`, 12 behavior modules, `PickerPanelView` + `fists` (`Phase13V2ExpansionTest` passed). iOS loads all 32 from shared `weapons.json` in `SharedConfigStore`. |
| **24 Maps + Random + Mechanics** | **Pass** | Data Loaded | Android: 24 maps + 6 sports arenas with parallax layers & hazards (`CompletenessAuditTest` passed). iOS loads all 24 from shared `maps.json` and renders platforms in `ArenaScene`. |
| **Cosmetics (Heads + 2 Color Slots)** | **Pass** | **Missing** | Android: `PickerPanelView` (`HEAD`, `COLOR_1`, `COLOR_2`, `WEAPON`, `MAP`) updates stickman preview live (`docs/pickers.png`). |
| **Shop & IAP/Ads Interfaces** | **Pass** | **Pass (Basic)** | Android: `tileShop` -> `AppScreen.SHOP` (character unlock/equip + IAP/rewarded interfaces). iOS: `Shop (10 Chars)` view. |
| **Daily Gifts (Red Dot)** | **Pass** | **Missing** | Android: `tileDailyGifts` shows red dot when `SaveManager.canClaimDailyGift()` is true; tapping claims `+100` coins and clears the dot (`MainMenuScreenshotTest` passed). |
| **Map Editor** | **Pass** | **Missing** | Android: `tileMapEditor` -> `AppScreen.MAP_EDITOR` (`MapEditorOverlay` places platforms/portals/lasers/blocks, builds `custom_editor_map`, saves to `SaveManager`). |
| **Battle Mode (`modes.json`)** | **Partial (Routing)** | **Missing** | `tileBattleMode` navigates to `PRE_MATCH` -> `IN_GAME` -> rewards, but dedicated `BattleMode` rule-variant logic + `modes.json` (Milestone B) is not yet implemented. |
| **Boss Fight (`bosses.json`)** | **Partial (Routing)** | **Missing** | `tileBossFight` shows `SaveManager.getBossesCleared()` hex badge and navigates to `PRE_MATCH` -> `IN_GAME`, but dedicated `BossFightMode` + `bosses.json` (Milestone B) is not yet implemented. |
| **Level / XP System (`economy.json`)** | **Partial** | **Missing** | `SaveManager.getPlayerLevel()` / `incrementLevel()` and `LevelBadge` XP bar work (used by WiFi Lv 9 gate), but `economy.json` & automatic post-match XP gain (Milestone B) are not yet implemented. |

---

## 4. Heaviest Performance Cases (60fps = 16.67 ms Budget)

Measured via `CompletenessAuditTest.auditHeaviestPerformanceCasesStayWellUnder16msBudget` (300 frames at `1/60s` fixed timestep):

| Case | Avg Frame Time | p95 Frame Time | Status |
| :--- | :--- | :--- | :--- |
| **4 Players + Hazard Map (`space_station`)** | `0.587 ms` | `1.559 ms` | **Pass** (< 16.67 ms) |
| **Survival Horde (`dojo`)** | `0.649 ms` | `1.737 ms` | **Pass** (< 16.67 ms) |
| **Sports Mini-Game (Football w/ weapons)** | `0.218 ms` | — | **Pass** (< 16.67 ms) |
| **Sports 90s Full Match (Football / Basketball)** | `0.161 ms` / `0.130 ms` | — | **Pass** (< 16.67 ms) |
| **Boss Fight (dedicated `BossFightMode`)** | Not benchmarked | — | Pending Milestone B `BossFightMode` |
