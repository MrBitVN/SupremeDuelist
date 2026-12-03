# Stick Clash Arena — Project Plan (Feature-Complete Scope)

## 1. Overview & Platform
- **Title:** Stick Clash Arena
- **Platforms:**
  - **Android:** Kotlin + libGDX (`1.13.1`) + Box2D (`gdx-box2d`), `minSdk = 24`, `targetSdk = 35`, landscape-only.
  - **iOS:** Native Swift + SpriteKit (`ios/StickClashArena`), consuming the same shared JSON configs.
- **Language & UI Policy:** 100% English UI across Android and iOS. **Zero "Coming soon" tiles or placeholder screens anywhere** — every menu tile and mode is playable end-to-end.
- **Data-Driven Rule:** Adding any new weapon, map, boss, mode variant, or cosmetic requires **JSON + art assets only** (no hardcoded item lists or per-item switch logic in code).

---

## 2. Full Feature Scope

### Game Modes
- **1 Player:** 1v1 vs AI (`Easy`, `Normal`, `Hard`, Best-of-3).
- **2 Player:** Local same-device multiplayer (split-screen multi-touch controls).
- **3 Player & 4 Player:** Local same-device 3P/4P arenas with dedicated multi-zone touch clusters.
- **WiFi / LAN Multiplayer:** Host & join rooms on the same local WiFi network (unlocked at **Player Level 9**).
- **Survival (Zombie Horde):** Endless escalating waves, 1-of-3 random skill/buff draft after each wave, per-weapon high-wave records, and coin/XP rewards.
- **Boss Fight:** Multi-phase boss encounters defined in `bosses.json` with unique size, weapon, phase transitions, and rewards.
- **Battle Mode:** Rule-variant matches configured in `modes.json` (e.g., Low Gravity, Sudden Death, Giant Weapons, One-Hit KO, Hyper Speed).
- **Mini-Games:** **Football** and **Basketball**, each supporting an optional **No-Weapon (Bare Fists)** toggle.
- **Meta & Creation Tools:** **Map Editor** (portals, lasers, moving blocks, directional blocks, save & play custom maps), **Daily Gifts**, **Shop**, and **Level / XP** progression.

### Content & Customization
- **Weapons:** **32 weapons** + **Random** + **Bare Fists** (`fists`), all defined in `weapons.json`.
- **Maps:** **24 maps** + **Random**, all defined in `maps.json` with layered parallax art (`android/assets/maps/<map_id>/{far,mid,near,platform}.png`, `layers.json`).
- **Cosmetics:** **Heads (hats)** + **2 color slots** (`color 1`, `color 2`) defined in `cosmetics.json`, unlocked with coins or rewarded ads.

---

## 3. Architecture & Main Modules

```
StickClashArena/
├── core/src/main/kotlin/com/stickclasharena/
│   ├── core/          # StickClashGame, MatchStateMachine, BestOfThreeTracker, AudioManager
│   ├── physics/       # PhysicsWorld (1/60s + interpolation), RagdollBuilder, RagdollRig, StandUpController
│   ├── characters/    # CharacterRegistry, StickmanRenderer (hybrid skeleton + ragdoll), FighterController
│   ├── combat/        # CombatResolver, ProjectileManager, ExplosionSystem, HitStop, ScreenShake
│   ├── weapons/       # WeaponRegistry + generic type-driven behaviors (MELEE, RANGED, DEFENSE, THROWN, MAGIC, UTILITY, UNARMED)
│   ├── maps/          # MapRegistry, MapBuilder, MapAssetManager (lazy 4MB budget), MapRenderer (parallax + mood)
│   ├── modes/         # SurvivalMode, SportsMode (Football/Basketball), BossFightMode, BattleMode, WifiLanService
│   ├── ai/            # AiController driven by ai.json + BossAiController
│   ├── ui/            # MainMenuView, MatchSetupView, PickerPanelView, MatchHudView, TouchCluster, MapEditorOverlay
│   ├── data/          # ConfigLoader, SaveManager, EconomyManager, Cosmetics/Mode/Boss configs
│   └── monetization/  # AdsService, BillingService, MonetizationManager (UMP/ATT + test IDs)
├── android/assets/
│   ├── config/        # balance.json, weapons.json, maps.json, modes.json, bosses.json, cosmetics.json, economy.json, ai.json, characters.json, monetization.json
│   ├── maps/          # <map_id>/{far,mid,near,platform}.png + layers.json
│   ├── atlases/       # ui.atlas / game.atlas
│   ├── fonts/         # LilitaOne-Regular.ttf / GameBold.ttf
│   └── audio/         # SFX + music_loop.wav
└── ios/               # Native XcodeGen + SwiftUI/SpriteKit project & GitHub Actions IPA workflow
```

---

## 4. Shared Data Files (`android/assets/config/*.json`)

| File | Purpose | Key Schema Fields |
| :--- | :--- | :--- |
| `weapons.json` | 32 weapons + `fists` (Bare Fists) | `id`, `name`, `type`, `damage`, `knockback`, `cooldown`, `range`, `color`, `unlockCost`, `artIcon`, `special{}` |
| `maps.json` | 24 maps | `id`, `name`, `theme`, `bounds`, `spawnPoints[]`, `platforms[]`, `movingDocks[]`, `bouncePads[]`, `hazards[]`, `portals[]`, `directionalBlocks[]` |
| `modes.json` | All modes, unlock levels, & Battle Mode variants | `modes[]{ id, name, tileColor, unlockLevel, supportsUnarmed }`, `battleVariants[]{ id, name, gravityScale, damageScale, speedScale, weaponScale, startingHp }` |
| `bosses.json` | Boss Fight encounters | `bosses[]{ id, name, title, hp, scale, weaponId, colorHex, headStyle, phases[]{ hpThreshold, speedMult, atkMult }, rewardCoins, rewardXp }` |
| `cosmetics.json` | Heads (hats) & 2-slot color swatches | `colors[]{ id, name, hex, unlockCost }`, `heads[]{ id, name, style, unlockCost }` |
| `economy.json` | XP curve, match rewards, Daily Gifts | `xpPerWin`, `xpPerLoss`, `xpPerWave`, `xpPerBoss`, `levelXpThresholds[]`, `dailyGifts[]{ day, coins, cosmeticId }`, `coinsPerWin`, `coinsPerLoss` |
| `balance.json` | Physics, ragdoll, movement, combat & controls | `physics`, `ragdoll`, `standUp`, `movement`, `combat`, `controls` |
| `ai.json` | Easy / Normal / Hard AI parameters | `difficulties{ EASY, NORMAL, HARD }` |
| `characters.json` | Stickman presets & shop characters | `characters[]{ id, name, bodyColor, accentColor, accessory, unlockCost, statSummary }` |
| `monetization.json` | AdMob / Play / StoreKit config & test IDs | `interstitialCooldownSec`, `rewardedCoins`, `products[]` |

---

## 5. Milestones & Definition of Done (DoD)

### Milestone A — Core Content & Modes (No Placeholders)
- **32 Weapons + Random + Bare Fists:** Expand/align `weapons.json` to 32 distinct weapons + `fists`, all selectable in `PickerPanelView` and rendered in-match.
- **24 Maps + Random:** Expand/align `maps.json` to 24 playable maps with layered mood art (`MapAssetManager` lazy loading under 4 MB budget).
- **Mini-Games:** Football & Basketball playable directly from the Main Menu `Mini-Game` tile with an optional **No-Weapon (Bare Fists)** toggle in Match Setup.
- **3 Player & 4 Player Local:** Local same-device 3P and 4P modes playable from the Main Menu with multi-zone touch clusters.
- **Zero Placeholders:** Replace all `"Coming soon"` tiles on the Main Menu with live, working tiles (`Shop`, `Daily Gifts`, `Battle Mode`, `Map Editor`, `Mini-Game`, `1 Player`, `2 Player`, `3 Player`, `4 Player`, `Boss Fight`, `Survival`).

### Milestone B — Meta Modes, Editor & Progression
- **Boss Fight (`bosses.json`):** Multi-phase boss battles selectable from the Main Menu `Boss Fight` tile with boss HP bar, phase transitions, and coin/XP rewards.
- **Battle Mode (`modes.json`):** Rule-variant matches (Low Gravity, Sudden Death, Giant Weapons, One-Hit KO, Hyper Speed) selectable from `Battle Mode`.
- **Map Editor:** Full interactive editor (portals, lasers, moving blocks, directional blocks, save/load, test play) accessible from Main Menu `Map Editor`.
- **Daily Gifts (`economy.json`):** 7-day daily reward calendar popup accessible from Main Menu `Daily Gifts` with persistent claim state.
- **Level / XP System (`economy.json`):** Earn XP from matches, Survival waves, and Bosses; level up automatically; `LevelBadge` XP bar reflects real progress; unlocks WiFi multiplayer at Level 9.

### Milestone C — WiFi Multiplayer & Final Audit
- **WiFi / LAN Multiplayer:** Level-9 gated Host/Join lobby and synchronized local-network matches (with graceful fallback/error messaging).
- **Final Audit & Release:**
  - Verify zero `"Coming soon"` or placeholder UI anywhere (Android & iOS).
  - Verify all new content is 100% data-driven (`weapons.json`, `maps.json`, `modes.json`, `bosses.json`, `cosmetics.json`, `economy.json`).
  - Run full automated test suite, 60s performance/memory checks, and build latest Android APK/AAB + iOS IPA (via GitHub Actions).
