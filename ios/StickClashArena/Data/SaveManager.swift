// Mirrors: core/src/main/kotlin/com/stickclasharena/data/SaveManager.kt

import Combine
import Foundation

final class SaveManager: ObservableObject {
    private enum Keys {
        static let coins = "coins"
        static let level = "player_level"
        static let unlockedChars = "unlocked_chars"
        static let unlockedWeapons = "unlocked_weapons"
        static let unlockedCosmetics = "unlocked_cosmetics"
        static let lastP1Char = "last_p1_char"
        static let lastP2Char = "last_p2_char"
        static let lastP1Wpn = "last_p1_wpn"
        static let lastP2Wpn = "last_p2_wpn"
        static let lastMap = "last_map"
        static let sfxEnabled = "sfx_enabled"
        static let musicEnabled = "music_enabled"
        static let vibrationEnabled = "vibration_enabled"
        static let joyScale = "joystick_scale"
        static let joyOpacity = "joystick_opacity"
        static let leftHanded = "left_handed"
        static let showFps = "show_fps"
        static let textScale = "text_scale"
        static let colorSafe = "color_safe"
        static let adsRemoved = "ads_removed"
        static let customMapJson = "custom_map_json"
        static let bossesCleared = "bosses_cleared"
        static let dailyGiftLastDay = "daily_gift_last_day"
        static let showHealthBars = "show_health_bars"
        static let p1RandomWpn = "p1_random_wpn"
        static let p2RandomWpn = "p2_random_wpn"
        static let sportsDuration = "sports_duration_sec"
        static let sportsTargetScore = "sports_target_score"
        static let prefixSurvivalBest = "survival_best_"
    }

    private let defaults: UserDefaults

    @Published var coins: Int = 0
    @Published var playerLevel: Int = 1
    @Published var adsRemoved: Bool = false
    @Published var leftHanded: Bool = false
    @Published var sfxEnabled: Bool = true
    @Published var musicEnabled: Bool = true
    @Published var vibrationEnabled: Bool = true
    @Published var showFps: Bool = false
    @Published var colorSafeBars: Bool = false
    @Published var textScale: Float = 1.0
    @Published var joystickScale: Float = 1.0
    @Published var joystickOpacity: Float = 0.72
    @Published var bossesCleared: Int = 0
    @Published var canClaimDailyGiftNow: Bool = true
    @Published var showHealthBars: Bool = true
    @Published var p1RandomWeapon: Bool = false
    @Published var p2RandomWeapon: Bool = false
    @Published var sportsDurationSeconds: Int = 90
    @Published var sportsTargetScore: Int = 5

    init(defaults: UserDefaults = .standard) {
        self.defaults = defaults
        refreshPublished()
    }

    func refreshPublished() {
        coins = defaults.integer(forKey: Keys.coins)
        let lvl = defaults.integer(forKey: Keys.level)
        playerLevel = lvl > 0 ? lvl : 1
        adsRemoved = defaults.bool(forKey: Keys.adsRemoved)
        leftHanded = defaults.bool(forKey: Keys.leftHanded)
        sfxEnabled = defaults.object(forKey: Keys.sfxEnabled) as? Bool ?? true
        musicEnabled = defaults.object(forKey: Keys.musicEnabled) as? Bool ?? true
        vibrationEnabled = defaults.object(forKey: Keys.vibrationEnabled) as? Bool ?? true
        showFps = defaults.bool(forKey: Keys.showFps)
        colorSafeBars = defaults.bool(forKey: Keys.colorSafe)
        let ts = defaults.float(forKey: Keys.textScale)
        textScale = ts > 0 ? ts : 1.0
        let js = defaults.float(forKey: Keys.joyScale)
        joystickScale = js > 0 ? js : 1.0
        let jo = defaults.float(forKey: Keys.joyOpacity)
        joystickOpacity = jo > 0 ? jo : 0.72
        bossesCleared = defaults.integer(forKey: Keys.bossesCleared)
        canClaimDailyGiftNow = canClaimDailyGift()
        showHealthBars = defaults.object(forKey: Keys.showHealthBars) as? Bool ?? true
        p1RandomWeapon = defaults.bool(forKey: Keys.p1RandomWpn)
        p2RandomWeapon = defaults.bool(forKey: Keys.p2RandomWpn)
        let dur = defaults.integer(forKey: Keys.sportsDuration)
        sportsDurationSeconds = dur > 0 ? dur : 90
        let tgt = defaults.integer(forKey: Keys.sportsTargetScore)
        sportsTargetScore = tgt > 0 ? tgt : 5
    }

    func addCoins(_ amount: Int) {
        guard amount != 0 else { return }
        let updated = max(0, coins + amount)
        defaults.set(updated, forKey: Keys.coins)
        coins = updated
    }

    @discardableResult
    func spendCoins(_ amount: Int) -> Bool {
        guard amount >= 0, coins >= amount else { return false }
        let updated = coins - amount
        defaults.set(updated, forKey: Keys.coins)
        coins = updated
        return true
    }

    func incrementLevel() {
        let next = playerLevel + 1
        defaults.set(next, forKey: Keys.level)
        playerLevel = next
    }

    func isWeaponUnlocked(_ id: String, unlockCost: Int) -> Bool {
        unlockCost == 0 || unlockedSet(Keys.unlockedWeapons).contains(id)
    }

    func unlockWeapon(_ id: String) {
        addToSet(Keys.unlockedWeapons, id)
    }

    func isCosmeticUnlocked(_ id: String, unlockCost: Int) -> Bool {
        unlockCost == 0 || unlockedSet(Keys.unlockedCosmetics).contains(id)
    }

    func unlockCosmetic(_ id: String) {
        addToSet(Keys.unlockedCosmetics, id)
    }

    func isCharacterUnlocked(_ id: String, unlockCost: Int) -> Bool {
        let base = Set(["ember", "volt"])
        return unlockCost == 0 || base.contains(id) || unlockedSet(Keys.unlockedChars).contains(id)
    }

    func unlockCharacter(_ id: String) {
        addToSet(Keys.unlockedChars, id)
    }

    func getLastP1Weapon() -> String { defaults.string(forKey: Keys.lastP1Wpn) ?? "sword" }
    func setLastP1Weapon(_ id: String) { defaults.set(id, forKey: Keys.lastP1Wpn) }
    func getLastP2Weapon() -> String { defaults.string(forKey: Keys.lastP2Wpn) ?? "hammer" }
    func setLastP2Weapon(_ id: String) { defaults.set(id, forKey: Keys.lastP2Wpn) }
    func getLastMapId() -> String { defaults.string(forKey: Keys.lastMap) ?? "dojo" }
    func setLastMapId(_ id: String) { defaults.set(id, forKey: Keys.lastMap) }

    func getBestWave(_ weaponId: String) -> Int {
        defaults.integer(forKey: Keys.prefixSurvivalBest + weaponId)
    }

    @discardableResult
    func recordSurvivalWave(_ weaponId: String, waveReached: Int) -> Bool {
        let prev = getBestWave(weaponId)
        if waveReached > prev {
            defaults.set(waveReached, forKey: Keys.prefixSurvivalBest + weaponId)
            return true
        }
        return false
    }

    func recordBossCleared(_ count: Int? = nil) {
        let target = count ?? (bossesCleared + 1)
        if target > bossesCleared {
            defaults.set(target, forKey: Keys.bossesCleared)
            bossesCleared = target
        }
    }

    func canClaimDailyGift(now: Date = Date()) -> Bool {
        let today = Int(now.timeIntervalSince1970 / 86_400.0)
        let lastDay = defaults.object(forKey: Keys.dailyGiftLastDay) as? Int ?? -1
        return lastDay != today
    }

    @discardableResult
    func claimDailyGift(rewardCoins: Int = 100, now: Date = Date()) -> Bool {
        guard canClaimDailyGift(now: now) else { return false }
        let today = Int(now.timeIntervalSince1970 / 86_400.0)
        defaults.set(today, forKey: Keys.dailyGiftLastDay)
        addCoins(rewardCoins)
        canClaimDailyGiftNow = false
        return true
    }

    func setAdsRemoved(_ removed: Bool) {
        defaults.set(removed, forKey: Keys.adsRemoved)
        adsRemoved = removed
    }

    func setLeftHanded(_ enabled: Bool) {
        defaults.set(enabled, forKey: Keys.leftHanded)
        leftHanded = enabled
    }

    func setSfxEnabled(_ enabled: Bool) {
        defaults.set(enabled, forKey: Keys.sfxEnabled)
        sfxEnabled = enabled
    }

    func setMusicEnabled(_ enabled: Bool) {
        defaults.set(enabled, forKey: Keys.musicEnabled)
        musicEnabled = enabled
    }

    func setVibrationEnabled(_ enabled: Bool) {
        defaults.set(enabled, forKey: Keys.vibrationEnabled)
        vibrationEnabled = enabled
    }

    func setShowFps(_ enabled: Bool) {
        defaults.set(enabled, forKey: Keys.showFps)
        showFps = enabled
    }

    func setColorSafeBars(_ enabled: Bool) {
        defaults.set(enabled, forKey: Keys.colorSafe)
        colorSafeBars = enabled
    }

    func setShowHealthBars(_ enabled: Bool) {
        defaults.set(enabled, forKey: Keys.showHealthBars)
        showHealthBars = enabled
    }

    func setP1RandomWeapon(_ enabled: Bool) {
        defaults.set(enabled, forKey: Keys.p1RandomWpn)
        p1RandomWeapon = enabled
    }

    func setP2RandomWeapon(_ enabled: Bool) {
        defaults.set(enabled, forKey: Keys.p2RandomWpn)
        p2RandomWeapon = enabled
    }

    func setSportsDurationAndTarget(seconds: Int, target: Int) {
        defaults.set(seconds, forKey: Keys.sportsDuration)
        defaults.set(target, forKey: Keys.sportsTargetScore)
        sportsDurationSeconds = seconds
        sportsTargetScore = target
    }

    func getCustomMapJson() -> String { defaults.string(forKey: Keys.customMapJson) ?? "" }
    func setCustomMapJson(_ json: String) { defaults.set(json, forKey: Keys.customMapJson) }

    func resetProgress() {
        if let domain = Bundle.main.bundleIdentifier {
            defaults.removePersistentDomain(forName: domain)
        }
        refreshPublished()
    }

    private func unlockedSet(_ key: String) -> Set<String> {
        let raw = defaults.string(forKey: key) ?? ""
        return Set(raw.split(separator: ",").map(String.init).filter { !$0.isEmpty })
    }

    private func addToSet(_ key: String, _ id: String) {
        var set = unlockedSet(key)
        set.insert(id)
        defaults.set(set.sorted().joined(separator: ","), forKey: key)
    }
}
