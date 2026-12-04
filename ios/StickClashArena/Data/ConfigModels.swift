// Mirrors: core/src/main/kotlin/com/stickclasharena/data/*Config.kt & ConfigLoader.kt

import Combine
import Foundation

struct BalanceRoot: Codable {
    let physics: PhysicsCfg
    let combat: CombatCfg
}

struct PhysicsCfg: Codable {
    let gravityY: Double
    let maxVelocityX: Double
    let maxVelocityY: Double
}

struct CombatCfg: Codable {
    let baseMaxHp: Double
    let roundDurationSeconds: Int
    let roundsToWin: Int
}

struct WeaponsRoot: Codable {
    let weapons: [WeaponCfg]
}

struct WeaponCfg: Codable, Identifiable {
    let id: String
    let name: String
    let type: String
    let damage: Double
    let knockback: Double
    let cooldown: Double
    let range: Double
    let color: String
    let unlockCost: Int
}

struct MapsRoot: Codable {
    let maps: [MapCfg]
}

struct MapCfg: Codable, Identifiable {
    let id: String
    let name: String
    let theme: String?
    let platforms: [PlatformCfg]
    let hazards: [HazardCfg]?
    let bouncePads: [BouncePadCfg]?
    let portals: [PortalPairCfg]?
}

struct PlatformCfg: Codable {
    let x: Double
    let y: Double
    let width: Double
    let height: Double
    let oneWay: Bool?
}

struct HazardCfg: Codable {
    let x: Double
    let y: Double
    let width: Double
    let height: Double
    let damage: Double
}

struct BouncePadCfg: Codable {
    let x: Double
    let y: Double
    let width: Double
    let impulseY: Double
}

struct PortalPairCfg: Codable {
    let ax: Double
    let ay: Double
    let bx: Double
    let by: Double
}

struct CharactersRoot: Codable {
    let characters: [CharacterCfg]
}

struct CharacterCfg: Codable, Identifiable {
    let id: String
    let name: String
    let bodyColor: String
    let accentColor: String?
    let statSummary: String
    let unlockCost: Int
}

struct CosmeticsRoot: Codable {
    let colors: [ColorCosmeticCfg]
    let heads: [HeadCosmeticCfg]
}

struct ColorCosmeticCfg: Codable, Identifiable {
    let id: String
    let name: String
    let hex: String
    let unlockCost: Int
}

struct HeadCosmeticCfg: Codable, Identifiable {
    let id: String
    let name: String
    let style: String
    let unlockCost: Int
}

struct AiRoot: Codable {
    let difficulties: [String: AiDifficultyCfg]
}

struct AiDifficultyCfg: Codable {
    let label: String
    let reactionDelaySeconds: Double
    let aggression: Double
    let winCoins: Int
    let loseCoins: Int
}

struct MonetizationRoot: Codable {
    let interstitial: InterstitialCfg
    let rewarded: RewardedCfg
    let adUnits: AdUnitsCfg
    let products: [IapProductCfg]
}

struct InterstitialCfg: Codable {
    let everyNMatches: Int
    let skipFirstNMatches: Int
    let cooldownSeconds: Double
}

struct RewardedCfg: Codable {
    let doubleCoinsMultiplier: Int
    let survivalRevivesPerRun: Int
}

struct AdUnitsCfg: Codable {
    let iosInterstitialTestId: String
    let iosRewardedTestId: String
    let maxAdContentRating: String
}

struct IapProductCfg: Codable, Identifiable {
    let id: String
    let title: String
    let priceDisplay: String
    let consumable: Bool
    let coins: Int
}

final class SharedConfigStore: ObservableObject {
    @Published var balance: BalanceRoot?
    @Published var weapons: [WeaponCfg] = []
    @Published var maps: [MapCfg] = []
    @Published var characters: [CharacterCfg] = []
    @Published var cosmetics: CosmeticsRoot = CosmeticsRoot(colors: [], heads: [])
    @Published var ai: AiRoot?
    @Published var monetization: MonetizationRoot?

    init() {
        loadAll()
    }

    func loadAll() {
        balance = decode("balance", as: BalanceRoot.self)
        weapons = decode("weapons", as: WeaponsRoot.self)?.weapons ?? []
        maps = decode("maps", as: MapsRoot.self)?.maps ?? []
        characters = decode("characters", as: CharactersRoot.self)?.characters ?? []
        cosmetics = decode("cosmetics", as: CosmeticsRoot.self) ?? CosmeticsRoot(colors: [], heads: [])
        ai = decode("ai", as: AiRoot.self)
        monetization = decode("monetization", as: MonetizationRoot.self)
    }

    private func decode<T: Decodable>(_ name: String, as type: T.Type) -> T? {
        if let url = Bundle.main.url(forResource: name, withExtension: "json", subdirectory: "config"),
           let data = try? Data(contentsOf: url) {
            return try? JSONDecoder().decode(T.self, from: data)
        }
        if let url = Bundle.main.url(forResource: name, withExtension: "json"),
           let data = try? Data(contentsOf: url) {
            return try? JSONDecoder().decode(T.self, from: data)
        }
        return nil
    }
}
