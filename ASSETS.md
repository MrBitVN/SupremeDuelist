# Assets Inventory — Stick Clash Arena

All visual and audio assets are original or properly licensed open-source resources.

| Asset | Path | Source | License |
| :--- | :--- | :--- | :--- |
| Bold Display Font | `android/assets/fonts/GameBold.ttf` (supports `LilitaOne-Regular.ttf`) | Android Studio JBR (`DroidSans-Bold.ttf`) / Google Fonts Lilita One | Apache 2.0 / SIL OFL 1.1 |
| UI Texture Atlas | `android/assets/atlases/ui.atlas`, `ui.png` | Project Original (Procedural Flat Vector) | CC0 / Project Original |
| Game Texture Atlas | `android/assets/atlases/game.atlas`, `game.png` | Project Original (Procedural Flat Vector) | CC0 / Project Original |
| Hit SFX (3 variations) | `android/assets/audio/hit_1..3.wav` | Project Original (Procedural WAV) | CC0 / Project Original |
| Swing, Explosion, KO, UI SFX | `android/assets/audio/swing.wav`, `explosion.wav`, `ko.wav`, `ui_click.wav` | Project Original (Procedural WAV) | CC0 / Project Original |
| Background Music Loop | `android/assets/audio/music_loop.wav` | Project Original (Procedural WAV) | CC0 / Project Original |
| Launcher Icons | `android/src/main/res/mipmap-*/ic_launcher.png` | Project Original (Procedural Vector PNG) | CC0 / Project Original |
| Layered Map Art (5 Maps) | `android/assets/maps/<map_id>/{far,mid,near,platform}.png`, `layers.json` | Project Original (Procedural Flat Vector) | CC0 / Project Original |

## Texture Memory Budget
- **Map Texture Budget:** **4.0 MB** max resident GPU memory for map backgrounds & platforms.
- **Per-Map Footprint:** `far.png` (512×256) + `mid.png` (512×256) + `near.png` (512×256) + `platform.png` (256×64) = **1.63 MB** RGBA8888.
- **Lazy Loading:** `MapAssetManager` loads only the active map's folder on demand and disposes the previous map's textures on map switch, keeping resident map texture memory at ~1.63 MB (well under the 4.0 MB cap).
- **Easy Swap Path:** Drop replacement PNGs and edit `layers.json` (parallax factors, offsets, scale, sky/platform mood colors, animated element type) in `android/assets/maps/<map_id>/`.
