// Mirrors: core/src/main/kotlin/com/stickclasharena/ui/MatchHudView.kt
//          core/src/main/kotlin/com/stickclasharena/ui/TouchControlsOverlay.kt

import SpriteKit
import SwiftUI

struct MatchHudView: View {
    @EnvironmentObject var router: AppRouter
    @StateObject private var matchState = ArenaMatchState()
    @State private var scene: ArenaScene? = nil

    var body: some View {
        GeometryReader { geo in
            ZStack {
                if let activeScene = scene {
                    SpriteView(scene: activeScene)
                        .ignoresSafeArea()
                }

                // Top HUD
                VStack {
                    HStack {
                        Button {
                            matchState.isPaused.toggle()
                        } label: {
                            Image(systemName: "pause.fill")
                                .font(.title3.bold())
                                .foregroundColor(.white)
                                .frame(width: 40, height: 40)
                                .background(Circle().fill(DesignTokens.Colors.pillBg).overlay(Circle().stroke(DesignTokens.Colors.navyOutline, lineWidth: 2)))
                        }

                        Spacer()

                        if router.mode == .football || router.mode == .basketball {
                            OutlinedArcadeText(text: "\(matchState.p1Score) : \(matchState.p2Score)  [\(matchState.timeRemaining)s]", size: 22)
                        } else {
                            OutlinedArcadeText(text: "\(matchState.p1Score) : \(matchState.p2Score)", size: 26)
                        }

                        Spacer()

                        HStack(spacing: 8) {
                            OutlinedArcadeText(text: "Lv \(router.saveManager.playerLevel)", size: 14)
                            OutlinedArcadeText(text: "\(router.saveManager.coins)", size: 14)
                                .padding(.horizontal, 10)
                                .padding(.vertical, 4)
                                .background(Capsule().fill(DesignTokens.Colors.pillBg))
                        }
                    }
                    .padding(.horizontal, 18)
                    .padding(.top, 10)

                    Spacer()

                    // Touch controls (respects Left-Handed setting)
                    controlsRow
                        .padding(.horizontal, 22)
                        .padding(.bottom, 16)
                }

                if matchState.isPaused && !matchState.isFinished {
                    pauseOverlay
                }

                if matchState.isFinished {
                    resultOverlay
                }
            }
            .onAppear {
                if scene == nil {
                    let m = router.activeMap()
                    let grav = CGFloat(router.config.balance?.physics.gravityY ?? -22.0)
                    scene = ArenaScene(
                        size: geo.size.width > 0 ? geo.size : CGSize(width: 844, height: 390),
                        map: m,
                        mode: router.mode,
                        gravityY: grav,
                        p1Hex: router.p1ColorHex,
                        p2Hex: router.p2ColorHex,
                        state: matchState,
                        audio: router.audioManager,
                        onFinish: { _, coins in
                            router.saveManager.addCoins(coins)
                            router.monetization.recordMatchCompleted()
                        }
                    )
                }
            }
        }
    }

    @ViewBuilder
    private var controlsRow: some View {
        let joy = VirtualJoystickView { dx in
            scene?.p1MoveX = dx
        }
        let buttons = HStack(spacing: 12) {
            actionCircle("bolt.fill", color: DesignTokens.Colors.tileYellow) { scene?.triggerAttack(player: 0) }
            actionCircle("arrow.up", color: DesignTokens.Colors.tileBlue) { scene?.triggerJump(player: 0) }
            actionCircle("flame.fill", color: DesignTokens.Colors.tileRed) { scene?.triggerAttack(player: 0) }
        }

        if router.saveManager.leftHanded {
            HStack {
                buttons
                Spacer()
                joy
            }
        } else {
            HStack {
                joy
                Spacer()
                buttons
            }
        }
    }

    private func actionCircle(_ icon: String, color: Color, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Image(systemName: icon)
                .font(.title3.bold())
                .foregroundColor(.white)
                .frame(width: 52, height: 52)
                .background(Circle().fill(color).overlay(Circle().stroke(DesignTokens.Colors.navyOutline, lineWidth: 2.5)))
        }
    }

    private var pauseOverlay: some View {
        ZStack {
            Color.black.opacity(0.55).ignoresSafeArea()
            VStack(spacing: 14) {
                OutlinedArcadeText(text: "PAUSED", size: 24)
                Button("Resume") { matchState.isPaused = false }
                    .buttonStyle(ArcadeBevelTileStyle(fill: DesignTokens.Colors.tileGreen))
                    .frame(width: 160, height: 42)
                    .foregroundColor(.white)
                Button("Main Menu") {
                    router.customEditorMap = nil
                    router.screen = .mainMenu
                }
                .buttonStyle(ArcadeBevelTileStyle(fill: DesignTokens.Colors.tileRed))
                .frame(width: 160, height: 42)
                .foregroundColor(.white)
            }
        }
    }

    private var resultOverlay: some View {
        ZStack {
            Color.black.opacity(0.60).ignoresSafeArea()
            VStack(spacing: 16) {
                OutlinedArcadeText(text: matchState.winnerText, size: 28)
                OutlinedArcadeText(text: "+\(matchState.coinsEarned) coins", size: 20, color: DesignTokens.Colors.tileYellow)
                HStack(spacing: 16) {
                    Button("Play Again") {
                        router.monetization.tryShowInterstitialBetweenMatches {
                            scene = nil
                            router.screen = .preMatch
                            DispatchQueue.main.async { router.screen = .inGame }
                        }
                    }
                    .buttonStyle(ArcadeBevelTileStyle(fill: DesignTokens.Colors.tileGreen))
                    .frame(width: 140, height: 46)
                    .foregroundColor(.white)

                    Button("Main Menu") {
                        router.customEditorMap = nil
                        router.screen = .mainMenu
                    }
                    .buttonStyle(ArcadeBevelTileStyle(fill: DesignTokens.Colors.tileBlue))
                    .frame(width: 140, height: 46)
                    .foregroundColor(.white)
                }
            }
        }
    }
}

private struct VirtualJoystickView: View {
    let onChange: (CGFloat) -> Void
    @State private var knobOffset: CGSize = .zero

    var body: some View {
        ZStack {
            Circle()
                .fill(DesignTokens.Colors.tileBlue.opacity(0.35))
                .frame(width: 96, height: 96)
                .overlay(Circle().stroke(.white.opacity(0.5), lineWidth: 2))
            Circle()
                .fill(DesignTokens.Colors.tileBlue.opacity(0.85))
                .frame(width: 38, height: 38)
                .offset(knobOffset)
        }
        .gesture(
            DragGesture(minimumDistance: 0)
                .onChanged { value in
                    let dx = min(36, max(-36, value.translation.width))
                    let dy = min(36, max(-36, value.translation.height))
                    knobOffset = CGSize(width: dx, height: dy)
                    onChange(dx / 36.0)
                }
                .onEnded { _ in
                    knobOffset = .zero
                    onChange(0)
                }
        )
    }
}
