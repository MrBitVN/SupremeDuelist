// Mirrors: android/src/main/kotlin/com/stickclasharena/android/AndroidLauncher.kt
//          core/src/main/kotlin/com/stickclasharena/core/StickClashGame.kt

import SwiftUI
import UIKit

final class AppDelegate: NSObject, UIApplicationDelegate {
    static var orientationLock: UIInterfaceOrientationMask = .landscape

    func application(
        _ application: UIApplication,
        supportedInterfaceOrientationsFor window: UIWindow?
    ) -> UIInterfaceOrientationMask {
        Self.orientationLock
    }
}

@main
struct StickClashArenaApp: App {
    @UIApplicationDelegateAdaptor(AppDelegate.self) var appDelegate
    @StateObject private var router = AppRouter()
    @Environment(\.scenePhase) private var scenePhase

    var body: some Scene {
        WindowGroup {
            RootRouterView()
                .environmentObject(router)
                .preferredColorScheme(.dark)
                .statusBarHidden(true)
                .onChange(of: scenePhase) { newPhase in
                    if newPhase == .active {
                        enforceLandscape()
                    }
                }
        }
    }

    private func enforceLandscape() {
        AppDelegate.orientationLock = .landscape
        for scene in UIApplication.shared.connectedScenes {
            if let windowScene = scene as? UIWindowScene {
                if #available(iOS 16.0, *) {
                    windowScene.requestGeometryUpdate(.iOS(interfaceOrientations: .landscape)) { _ in }
                }
                windowScene.windows.first?.rootViewController?.setNeedsUpdateOfSupportedInterfaceOrientations()
            }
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
        .onAppear {
            requestLandscapeDelayed()
        }
    }

    private func requestLandscapeDelayed() {
        AppDelegate.orientationLock = .landscape
        for delay in [0.0, 0.15, 0.45] {
            DispatchQueue.main.asyncAfter(deadline: .now() + delay) {
                for scene in UIApplication.shared.connectedScenes {
                    if let windowScene = scene as? UIWindowScene {
                        if #available(iOS 16.0, *) {
                            windowScene.requestGeometryUpdate(.iOS(interfaceOrientations: .landscape)) { _ in }
                        }
                        windowScene.windows.first?.rootViewController?.setNeedsUpdateOfSupportedInterfaceOrientations()
                    }
                }
            }
        }
    }
}
