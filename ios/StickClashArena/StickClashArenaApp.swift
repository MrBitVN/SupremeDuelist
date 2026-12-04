// Mirrors: android/src/main/kotlin/com/stickclasharena/android/AndroidLauncher.kt
//          core/src/main/kotlin/com/stickclasharena/core/StickClashGame.kt

import SwiftUI

@main
struct StickClashArenaApp: App {
    @StateObject private var router = AppRouter()

    var body: some Scene {
        WindowGroup {
            RootRouterView()
                .environmentObject(router)
                .preferredColorScheme(.dark)
        }
    }
}

struct RootRouterView: View {
    @EnvironmentObject var router: AppRouter

    var body: some View {
        ZStack {
            switch router.screen {
            case .splash: SplashView()
            case .mainMenu: MainMenuView()
            case .preMatch: MatchSetupView()
            case .shop: MainMenuView()
            case .settings: SettingsView()
            case .mapEditor: MapEditorView()
            case .wifiLobby: WifiLobbyView()
            case .inGame: MatchHudView()
            }
        }
        .animation(.easeOut(duration: DesignTokens.Motion.transitionSeconds), value: router.screen)
    }
}
