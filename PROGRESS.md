# Stick Clash Arena — Progress Checklist

## Foundation (Completed)
- [x] **Phases 0–12:** Core Physics, Ragdoll, Combat, AI, Survival, Save, Monetization Interfaces, Polish, Release Audit
- [x] **Visual Design System:** Tokens, Atlases, FreeType Outlined Typography, Reusable Components, `DesignGallery` (`docs/design_gallery.png`)
- [x] **Match Game Feel & Smoothness:** Fixed `1/60` timestep + render interpolation, hybrid skeleton + ragdoll blend, rounded outlined stickmen, camera look-ahead & clamping, juice, Debug frame-time graph
- [x] **Screen Rebuilds & Layered Map Art:** Main Menu (`docs/menu.png`), Match Setup (`docs/setup.png`), SlidePanel Pickers (`docs/pickers.png`), In-Match HUD & Result Overlay (`docs/hud.png`, `docs/result.png`), 5-map layered parallax art (`MapAssetManager` lazy loading)
- [x] **Visual & Performance QA Pass:** `VISUAL_QA.md` + 60s Survival & 2P profiling

## Full-Scope Expansion (Milestones A–C)
- [x] **Milestone A (Part 1 — 32 Weapons):** 32 named weapons in `weapons.json` + 12 reusable behavior modules + `WeaponRenderer`/`PickerPanelView` original vector art + returning/bouncing/chain/portal/reflect/slow mechanics + `W`/`T` debug arena testing + 4-fighter 60fps test (`avg = 0.654 ms`)
- [x] **Milestone A (Part 2 — 24 Maps & Map Select Grid):** 24 themed maps in `maps.json` + layered parallax art (`far/mid/near/platform.png`, `layers.json`) + mechanic modules (static, one-way, moving docks, bounce pads, telegraphed spikes/lasers, portals, wind zones, conveyors, slippery ice, breakable platforms, rotating blades) + `PickerKind.MAP` 3-column select grid + 4-fighter 60fps verification (`worstMapAvg = 2.649 ms`)
- [ ] **Milestone A (Part 3 — Sports, 3P/4P, Menu without placeholders):**
  - [x] **Football & Basketball Mini-Games:** 90s match timer, 24s basketball shot clock, side-view goals/hoops, contact kick + flick-up ballistic arc-assist shoot (`launchBallToHoop`), steal by contact, `"No weapons"` / `"With weapons"` setup toggle, 1P vs CPU (Easy/Normal/Hard) & 2P local controls, 6 themed parallax arenas (`pitch_bridge`, `pitch_stadium`, `pitch_beach`, `court_dino`, `court_street`, `court_neon`), `MainMenuView` Mini-Game tile unlocked, `SportsMiniGamesTest` 90s full-match 60fps verification (`avg = 0.164 ms` Football, `0.144 ms` Basketball)
  - [ ] **3P & 4P Local Modes:** 3-player and 4-player local support on one device + full Milestone A completion
- [ ] **Milestone B:** Boss Fight (`bosses.json`), Battle Mode (`modes.json`), Map Editor, Daily Gifts & Level/XP system (`economy.json`)
- [ ] **Milestone C:** WiFi / LAN multiplayer (unlocked at Level 9), final audit & Android/iOS builds
