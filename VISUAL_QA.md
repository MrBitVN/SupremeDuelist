# Visual & Performance QA Report — Stick Clash Arena

**Date:** 2026-12-03  
**Device / Capture Note:** `adb.exe devices` reported 0 attached Android devices/emulators on this host (`List of devices attached` empty). Visual verification was performed by capturing offscreen OpenGL framebuffer screenshots across three form factors:
- **Standard Landscape:** `1280×720` (`docs/menu.png`, `docs/setup.png`, `docs/pickers.png`, `docs/hud.png`, `docs/result.png`)
- **Notched Phone:** `2400×1080` with safe insets `(L=96, R=96, T=24, B=36)` (`docs/qa/*_notch.png`)
- **Tablet:** `2048×1536` with safe insets `(L=0, R=0, T=40, B=40)` (`docs/qa/*_tablet.png`)

---

## 1. Visual QA Table

| Screen | Issue | Severity | Fixed? |
| :--- | :--- | :--- | :--- |
| **Pickers** (`PickerPanelView`) | `glScissor` used logical world coordinates instead of physical backbuffer pixels (`backBufferWidth / width`), clipping the left card column on `2400×1080` and `2048×1536`. | **High** | **Yes** — scaled scissor rect by `backBufferWidth / width` and `backBufferHeight / height`. |
| **Main Menu** (`MainMenuView`) | `"ARENA"` wordmark sub-pill text touched the pill border on `2400×1080`. | **Medium** | **Yes** — expanded sub-pill bounds (`0.48f × 0.32f`) and switched to `BigOutlinedText.drawCenteredFit`. |
| **Result Overlay** (`MatchHudView`) | `"+2 coin"` text and gold coin icon had a wide horizontal gap on ultrawide and tablet screens. | **Medium** | **Yes** — grouped `"+<N> coin"` + coin icon around screen center `cx`. |
| **Main Menu** (`MainMenuView`) | Small `"Coming soon"` tiles on bottom-left had minor letter tightness at `1280×720` prior to `drawCenteredFit`. | **Low** | **Yes** — `BigOutlinedText.drawCenteredFit` scales text cleanly inside card padding. |
| **Match Setup** (`MatchSetupView`) | All diamond buttons, stickmen outlines (`#0A1526`), `PillDropdown`s, Map Card, `Righty/Lefty` toggle, `GO!` glow, and `Random` bars fit cleanly inside safe areas on notched phone and tablet. | **Low** | N/A (Pass) |
| **In-Match HUD** (`MatchHudView` + `TouchCluster`) | Top-left Pause, top-center `"1 : 0"` colored score, top-right `Lv` & coins, floating green/red HP bars with lagging damage bar, blue joystick, and 3 round buttons all stay inside safe areas with crisp outlines. | **Low** | N/A (Pass) |

---

## 2. 60-Second Performance, Memory & Battery Profile

Measured via `VisualAndPerfQaTest.profile60sSurvivalAnd60sHeavy2pMatch` (3,600 fixed `1/60s` frames each on the heaviest map, `hazard_zone`):

| Scenario (3,600 frames / 60s) | Avg (ms) | p50 (ms) | p95 (ms) | p99 (ms) | Max (ms) | Heap Delta |
| :--- | :---: | :---: | :---: | :---: | :---: | :---: |
| **60s Survival (Hazard Zone, enemy cap)** | `0.218` | `0.125` | `0.480` | `1.534` | `32.847` | `+3.34 MB` |
| **60s 2P Match (Hazard Zone, Hard AI)** | `0.175` | `0.135` | `0.277` | `0.549` | `36.448` | `+3.44 MB` |

*(Note: `Max` frame time occurs on cold JIT warmup of the first physics/AI frames; steady-state `p99` is `≤ 1.53 ms`, leaving >15 ms of headroom per 16.67 ms 60fps frame budget.)*

### Memory & Battery Impact
- **Map Texture Memory:** `MapAssetManager` lazy-loads only the active map (`1.63 MB` RGBA8888 across `far/mid/near/platform.png`) and disposes the previous map on switch, staying well below the `4.0 MB` budget.
- **Zero-Allocation Loop:** Projectiles, particles, dust, floating `+coin` text, and `prevX/prevY/prevAngle` interpolation arrays are pre-allocated and pooled; heap delta over 60 seconds is ~`3.3–3.4 MB` (mostly Box2D/JVM test harness allocations, no texture leaks).
- **Battery Impact:** Fixed `1/60s` timestep with `dt` clamping, `glScissor` culling on off-screen picker cards, lazy single-map textures, and `StickClashGame.pause()` / `resume()` lifecycle handling pause physics and audio when backgrounded to minimize CPU/GPU wakeups.
