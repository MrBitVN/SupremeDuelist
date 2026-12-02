import SwiftUI
import SpriteKit

enum IosScreen {
    case mainMenu
    case preMatch
    case shop
    case settings
    case inGame
}

@main
struct StickClashArenaApp: App {
    @StateObject private var config = SharedConfigStore()

    var body: some Scene {
        WindowGroup {
            RootView(config: config)
                .preferredColorScheme(.dark)
        }
    }
}

struct RootView: View {
    @ObservedObject var config: SharedConfigStore
    @State private var screen: IosScreen = .mainMenu
    @State private var selectedMode: String = "1v1 vs AI"
    @State private var selectedMapIdx: Int = 0
    @State private var selectedWeaponIdx: Int = 0
    @State private var selectedCharIdx: Int = 0
    @State private var coins: Int = 0

    var body: some View {
        ZStack {
            Color(red: 0.07, green: 0.09, blue: 0.14).ignoresSafeArea()

            switch screen {
            case .mainMenu:
                VStack(spacing: 16) {
                    Text("STICK CLASH ARENA")
                        .font(.largeTitle.bold())
                        .foregroundColor(.yellow)
                    Text("Coins: \(coins)  |  Weapons: \(config.weapons.count)  |  Maps: \(config.maps.count)")
                        .font(.subheadline)
                        .foregroundColor(.white.opacity(0.8))
                    HStack(spacing: 12) {
                        menuButton("1v1 vs AI", .blue) { selectedMode = "1v1 vs AI"; screen = .preMatch }
                        menuButton("2P / 4P Local", .orange) { selectedMode = "Local Multi"; screen = .preMatch }
                        menuButton("Survival Horde", .purple) { selectedMode = "Survival Horde"; screen = .preMatch }
                    }
                    HStack(spacing: 12) {
                        menuButton("Shop (10 Chars)", .yellow.opacity(0.85)) { screen = .shop }
                        menuButton("Settings", .gray) { screen = .settings }
                    }
                }
                .padding()

            case .preMatch:
                VStack(spacing: 14) {
                    Text(selectedMode).font(.title2.bold())
                    if !config.characters.isEmpty && !config.weapons.isEmpty && !config.maps.isEmpty {
                        Button("Character: \(config.characters[selectedCharIdx].name)") {
                            selectedCharIdx = (selectedCharIdx + 1) % config.characters.count
                        }
                        Button("Weapon: \(config.weapons[selectedWeaponIdx].name)") {
                            selectedWeaponIdx = (selectedWeaponIdx + 1) % config.weapons.count
                        }
                        Button("Map: \(config.maps[selectedMapIdx].name)") {
                            selectedMapIdx = (selectedMapIdx + 1) % config.maps.count
                        }
                    }
                    HStack(spacing: 16) {
                        menuButton("Back", .gray) { screen = .mainMenu }
                        menuButton("START", .green) { screen = .inGame }
                    }
                }

            case .shop:
                VStack(spacing: 12) {
                    Text("CHARACTER SHOP").font(.title2.bold())
                    if !config.characters.isEmpty {
                        let ch = config.characters[selectedCharIdx]
                        Text("\(ch.name) — \(ch.statSummary)")
                        Text("Cost: \(ch.unlockCost) Coins").foregroundColor(.yellow)
                        HStack {
                            menuButton("Prev", .blue) {
                                selectedCharIdx = (selectedCharIdx - 1 + config.characters.count) % config.characters.count
                            }
                            menuButton("Next", .blue) {
                                selectedCharIdx = (selectedCharIdx + 1) % config.characters.count
                            }
                        }
                    }
                    menuButton("Back", .gray) { screen = .mainMenu }
                }

            case .settings:
                VStack(spacing: 14) {
                    Text("SETTINGS").font(.title2.bold())
                    Text("English UI • Offline Mode • Safe-Area Landscape")
                        .foregroundColor(.white.opacity(0.8))
                    menuButton("Back", .gray) { screen = .mainMenu }
                }

            case .inGame:
                ZStack(alignment: .topTrailing) {
                    if !config.maps.isEmpty {
                        let m = config.maps[selectedMapIdx]
                        let grav = CGFloat(config.balance?.physics.gravityY ?? -22.0)
                        SpriteView(scene: ArenaScene(size: CGSize(width: 844, height: 390), map: m, gravityY: grav))
                            .ignoresSafeArea()
                    }
                    Button("Pause") { screen = .mainMenu }
                        .padding(12)
                        .background(.ultraThinMaterial)
                        .cornerRadius(10)
                        .padding()
                }
            }
        }
    }

    private func menuButton(_ title: String, _ color: Color, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Text(title)
                .font(.headline)
                .foregroundColor(.white)
                .padding(.horizontal, 18)
                .padding(.vertical, 12)
                .background(color)
                .cornerRadius(12)
        }
    }
}
