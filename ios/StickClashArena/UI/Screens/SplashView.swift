// Mirrors: core/src/main/kotlin/com/stickclasharena/ui/MenuOverlay.kt (AppScreen.SPLASH)

import SwiftUI

struct SplashView: View {
    @EnvironmentObject var router: AppRouter

    var body: some View {
        ZStack {
            LinearGradient(
                colors: [DesignTokens.Colors.bgTop, DesignTokens.Colors.bgBottom],
                startPoint: .top,
                endPoint: .bottom
            ).ignoresSafeArea()

            VStack(spacing: 12) {
                OutlinedArcadeText(text: "STICK CLASH ARENA", size: 32)
                OutlinedArcadeText(text: "Loading Arena...", size: 15, color: DesignTokens.Colors.textMuted)
            }
        }
        .onTapGesture { router.screen = .mainMenu }
        .onAppear {
            DispatchQueue.main.asyncAfter(deadline: .now() + 1.0) {
                if router.screen == .splash { router.screen = .mainMenu }
            }
        }
    }
}
