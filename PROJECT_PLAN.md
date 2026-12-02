# Stick Clash Arena — Project Plan (Android)

## 1. Overview & Platform
- **Working Title:** Stick Clash Arena
- **Platform:** Android — Kotlin + libGDX (`1.13.1`) + Box2D (`gdx-box2d`), `minSdk = 24`, `targetSdk = 35`, landscape-only.
- **Language & Rendering:** Native Kotlin with libGDX `SpriteBatch` / `ShapeRenderer` / `Scene2D` UI. No React Native, Flutter, Unity, or web wrappers.
- **Scope:** Offline-only, English UI, v1.0 feature set strictly enforced.
  - **8 Weapons:** Sword, Hammer, Spear, Bow, Shield, Bomb, Hook, Lightning Wand
  - **5 Maps:** Arena Classic, Steps Platform, Moving Dock, Bounce Pad, Hazard Zone
  - **3 Modes:** 1v1 vs AI (Easy/Normal/Hard, BO3), 2P Local (split-side controls), Survival Waves (pick 1 of 3 random buffs after each wave: `+HP`, `+ATK`, `+Speed`, `Heal`)
  - **10 Original Stickman Characters:** Cosmetic + tiny stat differences, coins & unlocks, local save
  - **Out of Scope:** Online/Wi-Fi multiplayer, map editor, sports mini-games, 3–4 players.

---

## 2. Project Structure & Main Classes

### Gradle Modules
```
StickClashArena/
├── build.gradle.kts
├── settings.gradle.kts
├── gradle.properties
├── PROJECT_PLAN.md
├── PROGRESS.md
├── core/
│   ├── build.gradle.kts
│   └── src/main/kotlin/com/stickclasharena/
│       ├── core/
│       ├── physics/
│       ├── characters/
│       ├── combat/
│       ├── weapons/
│       ├── maps/
│       ├── modes/
│       ├── ai/
│       ├── ui/
│       ├── data/
│       └── monetization/
└── android/
    ├── build.gradle.kts
    ├── src/main/AndroidManifest.xml
    ├── src/main/kotlin/com/stickclasharena/android/
    │   └── AndroidLauncher.kt
    └── assets/
        └── config/
            ├── balance.json
            ├── weapons.json
            ├── maps.json
            ├── characters.json
            └── ai.json
```

### Module Responsibilities & Main Classes

| Module | Package | Main Classes | Responsibility |
| :--- | :--- | :--- | :--- |
| **core** | `com.stickclasharena.core` | `StickClashGame`, `GameScreen`, `MatchStateMachine`, `MatchTimer`, `BestOfThreeTracker` | libGDX `Game` entry, fixed-timestep loop, match states (`COUNTDOWN`, `FIGHTING`, `ROUND_OVER`, `MATCH_OVER`, `PAUSED`), 60s round timer, BO3 tracking. |
| **physics** | `com.stickclasharena.physics` | `PhysicsWorld`, `RagdollBuilder`, `RagdollRig`, `RagdollPart`, `JointController`, `KnockbackSolver`, `OutOfBoundsDetector` | Box2D `World`, stickman ragdoll bodies (head, torso, upper/lower arms, upper/lower legs), revolute/distance joints with active balance/pose springs, knockback impulses, OOB ring-out detection. |
| **characters** | `com.stickclasharena.characters` | `CharacterDefinition`, `CharacterStats`, `CharacterRenderer`, `CharacterRegistry` | Loads 10 original stickman fighters from `characters.json`, procedural stickman/silhouette rendering, tiny stat modifiers. |
| **combat** | `com.stickclasharena.combat` | `HitboxComponent`, `HurtboxComponent`, `CombatResolver`, `ProjectileManager`, `ExplosionSystem`, `HitStopController`, `ScreenShakeController` | Collision filtering, damage & knockback calculation, projectiles, AoE explosions, hit-stop freeze frames, camera shake. |
| **weapons** | `com.stickclasharena.weapons` | `WeaponDefinition`, `WeaponBehavior`, `WeaponRegistry`, `SwordBehavior`, `HammerBehavior`, `SpearBehavior`, `BowBehavior`, `ShieldBehavior`, `BombBehavior`, `HookBehavior`, `LightningWandBehavior` | Data-driven weapon behaviors, cooldowns, attack/skill execution, visual weapon attachment on ragdoll hand. |
| **maps** | `com.stickclasharena.maps` | `MapDefinition`, `MapBuilder`, `MapRegistry`, `ArenaPlatform`, `MovingDockEntity`, `BouncePadEntity`, `HazardZoneEntity` | Builds static/kinematic/sensor Box2D bodies from `maps.json`, handles moving platforms, bounce pads, and hazard zones. |
| **modes** | `com.stickclasharena.modes` | `GameMode`, `OneVsOneAiMode`, `LocalTwoPlayerMode`, `SurvivalMode`, `BuffDefinition`, `BuffSelector` | Mode rules, wave spawning & scaling, 1-of-3 random buff draft (`+HP`, `+ATK`, `+Speed`, `Heal`). |
| **ai** | `com.stickclasharena.ai` | `AiController`, `AiDifficultyConfig`, `AiStateMachine`, `AiEvaluator` | AI decision loop driven by `ai.json` (reaction delay, spacing, jump/dash/attack/skill probabilities, hazard avoidance). |
| **ui** | `com.stickclasharena.ui` | `HudOverlay`, `VirtualJoystick`, `ActionButtonGroup`, `SplitScreenInputRouter`, `SafeAreaHelper`, `MainMenuScreen`, `ModeSelectScreen`, `CharacterSelectScreen`, `WeaponSelectScreen`, `MapSelectScreen`, `PauseOverlay`, `MatchResultOverlay` | Safe-area-aware landscape HUD (top-corner health + BO3 pips, center 60s timer, top-right Pause), bottom-left joystick + Dash, bottom-right Attack/Skill + Jump, 2P split controls, all menus. |
| **data** | `com.stickclasharena.data` | `ConfigLoader`, `SaveManager`, `PlayerSaveData` | JSON deserialization for all 5 config files, local encrypted/JSON save for coins, unlocked characters, and settings. |
| **monetization** | `com.stickclasharena.monetization` | `MonetizationManager`, `AdService`, `IapService`, `NoOpAdService`, `NoOpIapService` | Abstraction for rewarded/interstitial ads and Remove Ads / Coin Pack IAPs (implemented in Phase 10). |

---

## 3. Shared Config Schemas (Physics Parity)

All gameplay numbers live in `android/assets/config/*.json` (identical across Android and iOS). No magic numbers in code.

### `balance.json`
```json
{
  "physics": {
    "fixedTimeStep": 0.0166667,
    "velocityIterations": 8,
    "positionIterations": 3,
    "gravityY": -22.0,
    "maxVelocityX": 18.0,
    "maxVelocityY": 24.0
  },
  "ragdoll": {
    "totalMass": 12.0,
    "restitution": 0.15,
    "friction": 0.6,
    "linearDamping": 0.3,
    "angularDamping": 1.2,
    "balanceTorque": 45.0,
    "partMassRatios": {
      "head": 0.14,
      "torso": 0.36,
      "upperArm": 0.06,
      "forearm": 0.05,
      "thigh": 0.08,
      "shin": 0.06
    }
  },
  "movement": {
    "moveSpeed": 9.5,
    "moveAcceleration": 48.0,
    "jumpImpulse": 13.5,
    "dashImpulse": 16.0,
    "dashCooldown": 1.4,
    "dashDuration": 0.18
  },
  "combat": {
    "baseMaxHp": 100.0,
    "knockbackScale": 1.0,
    "hitStopBaseSeconds": 0.045,
    "screenShakeScale": 1.0,
    "roundDurationSeconds": 60,
    "roundsToWin": 2
  }
}
```

### `weapons.json`
```json
{
  "weapons": [
    {
      "id": "sword",
      "name": "Blade",
      "type": "MELEE",
      "damage": 14.0,
      "knockback": 7.5,
      "attackCooldown": 0.42,
      "skillCooldown": 2.8,
      "range": 2.2,
      "projectileSpeed": 0.0,
      "aoeRadius": 0.0,
      "skillDamageMultiplier": 1.6
    }
  ]
}
```
*(Covers all 8 weapons: `sword`, `hammer`, `spear`, `bow`, `shield`, `bomb`, `hook`, `lightning_wand`.)*

### `maps.json`
```json
{
  "maps": [
    {
      "id": "arena_classic",
      "name": "Arena Classic",
      "bounds": { "minX": -18.0, "maxX": 18.0, "minY": -12.0, "maxY": 16.0 },
      "spawnPoints": [
        { "x": -6.0, "y": 2.0 },
        { "x": 6.0, "y": 2.0 }
      ],
      "platforms": [
        { "x": 0.0, "y": -2.0, "width": 20.0, "height": 1.2, "type": "STATIC" }
      ],
      "movingDocks": [],
      "bouncePads": [],
      "hazards": []
    }
  ]
}
```
*(Covers all 5 maps: `arena_classic`, `steps_platform`, `moving_dock`, `bounce_pad`, `hazard_zone`.)*

### `characters.json`
```json
{
  "characters": [
    {
      "id": "striker",
      "name": "Volt",
      "primaryColor": "#00E5FF",
      "accentColor": "#FFFFFF",
      "headShape": "CIRCLE",
      "unlockCost": 0,
      "hpMultiplier": 1.0,
      "atkMultiplier": 1.0,
      "speedMultiplier": 1.0
    }
  ]
}
```
*(Covers 10 original stickman characters with cosmetic variations and tiny stat differences within ~0.95–1.05x.)*

### `ai.json`
```json
{
  "difficulties": {
    "EASY": {
      "reactionInterval": 0.45,
      "attackProbability": 0.45,
      "skillProbability": 0.2,
      "dashProbability": 0.15,
      "jumpProbability": 0.25,
      "hazardAwareness": 0.35,
      "preferredRangeScale": 1.15
    },
    "NORMAL": {
      "reactionInterval": 0.24,
      "attackProbability": 0.72,
      "skillProbability": 0.48,
      "dashProbability": 0.4,
      "jumpProbability": 0.45,
      "hazardAwareness": 0.75,
      "preferredRangeScale": 1.0
    },
    "HARD": {
      "reactionInterval": 0.12,
      "attackProbability": 0.92,
      "skillProbability": 0.78,
      "dashProbability": 0.7,
      "jumpProbability": 0.68,
      "hazardAwareness": 0.95,
      "preferredRangeScale": 0.95
    }
  }
}
```

---

## 4. Phase List & Definition of Done (DoD)

| Phase | Name | Definition of Done |
| :--- | :--- | :--- |
| **0** | Project Bootstrap | Repo structured with `:core` and `:android`, dependencies configured, landscape-only `AndroidManifest.xml`, builds cleanly and renders a blank scene on Android emulator. |
| **1** | Physics and Ragdoll | `ConfigLoader` reads `balance.json`. Box2D `PhysicsWorld` steps at fixed timestep. `RagdollBuilder` spawns articulated stickman with joints, balance torque, gravity, max velocity clamping, and OOB detection. Verified on emulator. |
| **2** | Controls and Combat Core | Virtual joystick + Dash (bottom-left) and Attack/Skill + Jump (bottom-right) drive ragdoll movement. Hitbox/hurtbox collision, knockback, HP reduction, hit-stop, and screen shake work end-to-end. |
| **3** | Weapons | All 8 weapons (`sword`, `hammer`, `spear`, `bow`, `shield`, `bomb`, `hook`, `lightning_wand`) loaded from `weapons.json` with distinct primary attacks, skills, projectiles/AoE, and visual rendering. |
| **4** | Maps | All 5 maps (`arena_classic`, `steps_platform`, `moving_dock`, `bounce_pad`, `hazard_zone`) loaded from `maps.json` with functional moving docks, bounce impulses, hazard damage/knockback, and OOB ring-outs. |
| **5** | Match Flow and AI | `MatchStateMachine` (countdown, fighting, round over, match over, pause), 60s timer, BO3 round tracking, and 1v1 vs AI (`EASY`/`NORMAL`/`HARD`) driven by `ai.json` playable from start to finish. |
| **6** | 2P Local | Split-screen left/right multi-touch controls allow two players on one device to fight a full BO3 match with independent joysticks and action buttons. |
| **7** | Survival | Survival Waves mode spawns escalating AI waves, awards coins, and presents 1-of-3 random buffs (`+HP`, `+ATK`, `+Speed`, `Heal`) between waves until defeat. |
| **8** | Characters, Coins, and Save | 10 original characters loaded from `characters.json` with cosmetic differences & tiny stat modifiers. Coins earned from matches, character unlock flow, and persistent local `SaveManager`. |
| **9** | UI and Menus | Complete English UI: Main Menu, Mode Select, Character/Weapon/Map Select, safe-area-aware Top HUD (health bars, BO3 pips, 60s timer, Pause), Pause overlay, and Match Result screen. |
| **10** | Monetization | `MonetizationManager` integrated with AdMob/Google Play Billing (or clean SDK-ready adapters + test IDs) for optional rewarded ads (bonus coins) and IAP (Remove Ads / Coin Packs), strictly offline-safe when unavailable. |
| **11** | Polish | Procedural/original SFX & hit particles, ragdoll impact feedback, smooth transitions, memory/FPS profiling (steady 60 FPS on mid-range Android), and safe-area edge-case checks. |
| **12** | Audit and Release | Zero magic numbers in code (all verified against JSON configs), ProGuard/R8 release build passes, full manual & automated test pass across all 3 modes, 8 weapons, 5 maps, 10 characters. |
