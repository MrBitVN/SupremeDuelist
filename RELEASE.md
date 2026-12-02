# Stick Clash Arena — Release Guide & Store Metadata

## 1. Store Listing Text (English)

**App Name:** Stick Clash Arena  
**Short Description:** Physics-based 2D stickman ragdoll brawler! 8 weapons, 5 arenas, 1v1 AI, 2P Local & Survival.

**Full Description:**  
Enter the arena in **Stick Clash Arena**, a fast, physics-driven 2D stickman fighting game built with real ragdoll physics!

- **Real Ragdoll Combat:** Dynamic 10-body stickman ragdolls with knockback scaling, hit-stop, and ring-out cliff edges.
- **8 Distinct Weapons:** Master the Sword, Hammer, Spear, Bow, Shield, Bomb, Hook, and Lightning Wand.
- **5 Interactive Arenas:** Battle across Arena Classic, Steps Platform (one-way jump-through), Moving Dock, Bounce Pad, and Hazard Zone (telegraphed spikes & lasers).
- **3 Game Modes (Offline):**
  - **1v1 vs AI:** Best-of-3 rounds against Easy, Normal, or Hard AI.
  - **2P Local:** Play together on one device with independent split-screen touch controls.
  - **Survival Waves:** Fight escalating enemy waves and Bosses, draft random buffs between waves, and set per-weapon high scores.
- **10 Original Fighters:** Unlock Ember, Volt, Shade, Frost, Titan, Ronin, Spark, Bloom, Mecha, and Phantom using coins earned in battle.

**Keywords:** stickman fighting, ragdoll physics, 2d brawler, 2 player local, offline fighting game, stickman arena, survival waves

---

## 2. Screenshots List (Landscape)
See [STORE_SCREENSHOTS_PLAN.md](file:///c:/work/SupremeDuelist/STORE_SCREENSHOTS_PLAN.md):
1. Hero Combat Clash (1v1 vs AI — Arena Classic)
2. 8 Unique Weapons Showcase (Steps Platform)
3. Dynamic Maps & Hazards (Hazard Zone / Bounce Pad)
4. 2P Local Split-Screen Controls
5. Survival Waves & Buff Draft
6. 10 Original Characters Shop

---

## 3. Data Safety (Google Play) & Privacy Labels (App Store)
- **Offline Architecture:** Gameplay, local save (`SharedPreferences`), and character progression run 100% offline with zero user accounts or personal data collection.
- **Google Play Data Safety:**
  - *If AdMob/UMP SDK is enabled:* Declare **Device or other IDs** and **App interactions** collected by Google Mobile Ads SDK (Advertising/Analytics), encrypted in transit.
  - *If Ads are disabled:* Declare **No data collected** and **No data shared with third parties**.
- **App Store Privacy Labels:**
  - *If AdMob/ATT is enabled:* **Data Used to Track You / Linked or Not Linked:** Device ID / Advertising Data (only if user grants ATT permission).
- **Age Rating:**
  - **Cartoon / Fantasy Violence (Mild):** Recommended **PEGI 12 / ESRB T / Apple 12+**.
  - **Ad Content Rating:** Configured to `maxAdContentRating: "T"` in `monetization.json`.

---

## 4. Release Build & Signing Instructions

### Android Signed AAB
1. Generate an upload keystore (keep outside git!):
   ```powershell
   keytool -genkey -v -keystore stickclash-upload.jks -keyalg RSA -keysize 2048 -validity 10000 -alias stickclash
   ```
2. Configure `signingConfigs { create("release") { ... } }` in `android/build.gradle.kts` reading store/key passwords from environment variables or a local git-ignored `keystore.properties`.
3. Build the release bundle:
   ```powershell
   .\gradlew.bat :android:bundleRelease --no-daemon
   ```
   Output: `android/build/outputs/bundle/release/android-release.aab` (verified `3,081,812` bytes with R8 minification & resource shrinking).

### iOS Archive Steps (for the companion iOS repo)
1. Verify `config/*.json` SHA-256 checksums match `AUDIT_REPORT.md`.
2. Open the Xcode project, select **Any iOS Device (arm64)**, set Signing & Capabilities (StoreKit 2 In-App Purchase).
3. Run **Product → Archive**, validate in Organizer, and upload to App Store Connect.

---

## 5. Owner Configuration Checklist
- [ ] **AdMob:** Replace test IDs in `android/assets/config/monetization.json`, add `play-services-ads` & `user-messaging-platform`, add `APPLICATION_ID` to `AndroidManifest.xml`, set Max Ad Content Rating to `T`.
- [ ] **Google Play Console:** Create IAPs (`remove_ads`, `coins_s`, `coins_m`, `coins_l`), complete Content Rating (12+/T) and Data Safety form, upload signed `android-release.aab`.
- [ ] **App Store Connect:** Create StoreKit 2 IAPs with identical IDs, set `NSUserTrackingUsageDescription` in `Info.plist`, complete 12+ Age Rating & Privacy labels.
