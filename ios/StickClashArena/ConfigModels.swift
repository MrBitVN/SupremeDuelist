import Foundation

struct BalanceRoot: Decodable {
    let physics: PhysicsCfg
    let combat: CombatCfg
}

struct PhysicsCfg: Decodable {
    let gravityY: Double
    let maxVelocityX: Double
    let maxVelocityY: Double
}

struct CombatCfg: Decodable {
    let baseMaxHp: Double
    let roundDurationSeconds: Int
    let roundsToWin: Int
}

struct WeaponsRoot: Decodable {
    let weapons: [WeaponCfg]
}

struct WeaponCfg: Decodable, Identifiable {
    let id: String
    let name: String
    let type: String
    let damage: Double
    let knockback: Double
    let color: String
}

struct MapsRoot: Decodable {
    let maps: [MapCfg]
}

struct MapCfg: Decodable, Identifiable {
    let id: String
    let name: String
    let platforms: [PlatformCfg]
}

struct PlatformCfg: Decodable {
    let x: Double
    let y: Double
    let width: Double
    let height: Double
    let oneWay: Bool?
}

struct CharactersRoot: Decodable {
    let characters: [CharacterCfg]
}

struct CharacterCfg: Decodable, Identifiable {
    let id: String
    let name: String
    let bodyColor: String
    let statSummary: String
    let unlockCost: Int
}

final class SharedConfigStore: ObservableObject {
    @Published var balance: BalanceRoot?
    @Published var weapons: [WeaponCfg] = []
    @Published var maps: [MapCfg] = []
    @Published var characters: [CharacterCfg] = []

    init() {
        loadAll()
    }

    private func loadAll() {
        balance = decode("balance", as: BalanceRoot.self)
        weapons = decode("weapons", as: WeaponsRoot.self)?.weapons ?? []
        maps = decode("maps", as: MapsRoot.self)?.maps ?? []
        characters = decode("characters", as: CharactersRoot.self)?.characters ?? []
    }

    private func decode<T: Decodable>(_ name: String, as type: T.Type) -> T? {
        guard let url = Bundle.main.url(forResource: name, withExtension: "json", subdirectory: "config"),
              let data = try? Data(contentsOf: url) else {
            return nil
        }
        return try? JSONDecoder().decode(T.self, from: data)
    }
}
