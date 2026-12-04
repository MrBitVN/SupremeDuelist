// Mirrors: core/src/main/kotlin/com/stickclasharena/core/StickClashGame.kt
//          core/src/main/kotlin/com/stickclasharena/ui/MenuOverlay.kt

import Combine
import Foundation

enum AppScreen {
    case splash
    case mainMenu
    case preMatch
    case shop
    case settings
    case mapEditor
    case wifiLobby
    case inGame
}

enum GameModeType: String, CaseIterable {
    case oneVsAi = "1v1 vs AI"
    case twoPlayerLocal = "2P Local"
    case threePlayerLocal = "3P Local"
    case fourPlayerLocal = "4P Local"
    case survival = "Survival Horde"
    case football = "Football"
    case basketball = "Basketball"
}

enum AiDifficulty: String, CaseIterable {
    case easy = "EASY"
    case normal = "NORMAL"
    case hard = "HARD"

    var label: String {
        switch self {
        case .easy: return "CPU-easy"
        case .normal: return "CPU-normal"
        case .hard: return "CPU-hard"
        }
    }

    func next() -> AiDifficulty {
        let all = Self.allCases
        let idx = all.firstIndex(of: self) ?? 0
        return all[(idx + 1) % all.count]
    }
}

@MainActor
final class AppRouter: ObservableObject {
    let config = SharedConfigStore()
    let saveManager = SaveManager()
    lazy var audioManager = AudioManager(saveManager: saveManager)
    lazy var monetization = MonetizationService(saveManager: saveManager, audioManager: audioManager)
    let wifiLan = WifiLanService()

    @Published var screen: AppScreen = .splash
    @Published var mode: GameModeType = .oneVsAi
    @Published var difficulty: AiDifficulty = .easy

    @Published var p1CharIdx: Int = 0
    @Published var p2CharIdx: Int = 1
    @Published var p1WeaponId: String = "sword"
    @Published var p2WeaponId: String = "hammer"
    @Published var p1ColorHex: String = "#00F5FF"
    @Published var p1AccentHex: String = "#FF4242"
    @Published var p2ColorHex: String = "#FFEE14"
    @Published var p2AccentHex: String = "#00F5FF"
    @Published var p1HeadStyle: String = "NONE"
    @Published var p2HeadStyle: String = "NONE"

    @Published var selectedMapIdx: Int = 0
    @Published var randomMapSelected: Bool = true
    @Published var sportsUnarmedOnly: Bool = true
    @Published var sportsTwoPlayer: Bool = false
    @Published var customEditorMap: MapCfg? = nil

    private var cancellables = Set<AnyCancellable>()

    init() {
        saveManager.objectWillChange
            .sink { [weak self] _ in self?.objectWillChange.send() }
            .store(in: &cancellables)
        wifiLan.objectWillChange
            .sink { [weak self] _ in self?.objectWillChange.send() }
            .store(in: &cancellables)
        monetization.objectWillChange
            .sink { [weak self] _ in self?.objectWillChange.send() }
            .store(in: &cancellables)

        p1WeaponId = saveManager.getLastP1Weapon()
        p2WeaponId = saveManager.getLastP2Weapon()
        if let idx = config.maps.firstIndex(where: { $0.id == saveManager.getLastMapId() }) {
            selectedMapIdx = idx
        }
        monetization.initialize(config: config.monetization)
        audioManager.updateMusicState()
    }

    func openMode(_ newMode: GameModeType) {
        audioManager.playSfx("ui_click")
        mode = newMode
        screen = .preMatch
    }

    func activeMap() -> MapCfg {
        if let custom = customEditorMap { return custom }
        if config.maps.isEmpty {
            return MapCfg(id: "dojo", name: "Dojo", theme: "dojo", platforms: [], hazards: nil, bouncePads: nil, portals: nil)
        }
        let idx = randomMapSelected ? Int.random(in: 0..<config.maps.count) : (selectedMapIdx % config.maps.count)
        return config.maps[idx]
    }
}
