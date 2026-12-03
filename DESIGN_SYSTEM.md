# Stick Clash Arena — Design System

## 1. Visual Direction
- **Theme:** Bright arcade stickman brawler with bold, high-contrast cartoon surfaces, thick dark-navy outlines (`#0A1526`), chunky 3D bottom bevels (`6dp`), and flat-vector icons.
- **Orientation:** Landscape only, safe-area aware across small phones, large phones, and tablets.

## 2. Color Tokens
| Token | Hex | Usage |
| :--- | :--- | :--- |
| `bgTop` | `#1866B8` | Background vertical gradient top |
| `bgBottom` | `#0A356B` | Background vertical gradient bottom |
| `topBar` | `#0D4C8F` | Top HUD bar strip with 4dp soft shadow |
| `navyOutline` | `#0A1526` | 3px text outline, icon outlines, card borders |
| `pillBg` | `#0D1B33` | PillDropdown, CoinCounter, XP bar track |
| `tileBlue` | `#2688F5` | Primary action / 1-Player tile (bevel `#1759A8`) |
| `tileGreen` | `#42C438` | Confirm / 2-Player tile (bevel `#278521`) |
| `tileYellow` | `#F2C21B` | Rewards / GO! / 3-Player tile (bevel `#B5870A`) |
| `tileRed` | `#C93A2B` | Boss / 4-Player / Danger tile (bevel `#872117`) |
| `tileOrange` | `#ED7628` | Map Editor / Accent tile (bevel `#A84B10`) |
| `tileSlate` | `#28374E` | Secondary / Shop / Survival tile (bevel `#172130`) |
| `cardBody` | `#5496E8` | ItemCard icon container fill |
| `textWhite` | `#FFFFFF` | Primary outlined text fill |

## 3. Radii, Spacing & Shadows
- **Corner Radius:** `14dp` (`GameButton`, `MenuTile`), `12dp` (`ItemCard`, `Popup`), `999dp` (`PillDropdown`, `CoinCounter`).
- **Button Bevel:** `6dp` darker bottom edge; pressed state shifts `+4dp` down and scales to `0.96` over `80ms`, then bounces on release.
- **Top Bar Shadow:** `4dp` vertical gradient fade (`#000000` at `35%` alpha).
- **Spacing Scale:** `4dp`, `8dp`, `12dp`, `16dp`, `24dp`, `32dp`.

## 4. Typography
- **Font:** Bold rounded display font (`LilitaOne-Regular.ttf`, OFL, bundled or `GameBold.ttf` Apache 2.0 fallback via `gdx-freetype`).
- **Styling:** White fill (`#FFFFFF`), `3px` dark navy outline (`#0A1526`), subtle drop shadow (`+2px, +2px`, `45%` black).

## 5. Motion Rules
- **Screen Transitions:** `220ms` cubic ease-out slide/fade.
- **Button Press / Release:** `80ms` press down (`+4dp`, `0.96x`), spring bounce on release.
- **Idle Bob:** Subtle vertical sine bob (`±1.5dp` at `2.2 rad/s`) on featured menu tiles.
- **Coin Counter:** Smoothly ticks up toward target wallet balance when coins change.
