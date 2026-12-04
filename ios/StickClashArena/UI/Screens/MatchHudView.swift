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
                                .frame(width: 48, height: 48)
                                .background(Circle().fill(DesignTokens.Colors.pillBg).overlay(Circle().stroke(DesignTokens.Colors.navyOutline, lineWidth: 2)))
                                .contentShape(Rectangle())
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
                    scene = buildScene(size: geo.size.width > 0 ? geo.size : CGSize(width: 844, height: 390))
                }
            }
        }
    }

    private func buildScene(size: CGSize) -> ArenaScene {
        let m = router.activeMap()
        let grav = CGFloat(router.config.balance?.physics.gravityY ?? -22.0)
        let fallbackWpn = WeaponCfg(id: "sword", name: "Sword", type: "MELEE", damage: 16, knockback: 8, cooldown: 0.35, range: 1.5, color: "#E8F2FF", unlockCost: 0)
        let w1 = router.config.weapons.first(where: { $0.id == router.p1WeaponId }) ?? fallbackWpn
        let w2 = router.config.weapons.first(where: { $0.id == router.p2WeaponId }) ?? fallbackWpn
        return ArenaScene(
            size: size,
            map: m,
            mode: router.mode,
            difficulty: router.difficulty,
            gravityY: grav,
            p1Hex: router.p1ColorHex,
            p1AccentHex: router.p1AccentHex,
            p2Hex: router.p2ColorHex,
            p2AccentHex: router.p2AccentHex,
            p1HeadStyle: router.p1HeadStyle,
            p2HeadStyle: router.p2HeadStyle,
            p1Weapon: w1,
            p2Weapon: w2,
            sportsUnarmed: router.sportsUnarmedOnly,
            showHealthBars: router.saveManager.showHealthBars,
            sportsDuration: router.saveManager.sportsDurationSeconds,
            sportsTargetScore: router.saveManager.sportsTargetScore,
            state: matchState,
            audio: router.audioManager,
            onFinish: { _, coins in
                router.saveManager.addCoins(coins)
                router.monetization.recordMatchCompleted()
            }
        )
    }

    @ViewBuilder
    private var controlsRow: some View {
        let isTwoPlayer = router.mode == .twoPlayerLocal ||
            router.mode == .threePlayerLocal ||
            router.mode == .fourPlayerLocal ||
            ((router.mode == .football || router.mode == .basketball) && router.sportsTwoPlayer)

        if isTwoPlayer {
            HStack {
                HStack(spacing: 10) {
                    VirtualJoystickView(
                        tint: DesignTokens.Colors.tileBlue,
                        onChange: { dx in scene?.p1MoveX = dx },
                        onJumpUp: { scene?.triggerJump(player: 0) }
                    )
                    actionCircle("flame.fill", color: DesignTokens.Colors.tileRed) { scene?.triggerAttack(player: 0) }
                }
                Spacer()
                HStack(spacing: 10) {
                    actionCircle("flame.fill", color: DesignTokens.Colors.tileOrange) { scene?.triggerAttack(player: 1) }
                    VirtualJoystickView(
                        tint: DesignTokens.Colors.tileYellow,
                        onChange: { dx in scene?.p2MoveX = dx },
                        onJumpUp: { scene?.triggerJump(player: 1) }
                    )
                }
            }
        } else {
            let joy = VirtualJoystickView(
                tint: DesignTokens.Colors.tileBlue,
                onChange: { dx in scene?.p1MoveX = dx },
                onJumpUp: { scene?.triggerJump(player: 0) }
            )
            let buttons = HStack(spacing: 12) {
                actionCircle("shield.fill", color: DesignTokens.Colors.tileYellow) { scene?.toggleShield(player: 0) }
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
                    .frame(width: 170, height: 44)
                    .foregroundColor(.white)
                    .contentShape(Rectangle())
                Button("Restart") {
                    matchState.isPaused = false
                    relaunchMatch()
                }
                .buttonStyle(ArcadeBevelTileStyle(fill: DesignTokens.Colors.tileBlue))
                .frame(width: 170, height: 44)
                .foregroundColor(.white)
                .contentShape(Rectangle())
                Button("Exit Match") {
                    matchState.isPaused = false
                    router.customEditorMap = nil
                    router.screen = .mainMenu
                }
                .buttonStyle(ArcadeBevelTileStyle(fill: DesignTokens.Colors.tileRed))
                .frame(width: 170, height: 44)
                .foregroundColor(.white)
                .contentShape(Rectangle())
            }
        }
    }

    private var resultOverlay: some View {
        let count = max(1, router.config.maps.count)
        let curIdx = router.selectedMapIdx % count
        let prevIdx = (curIdx - 1 + count) % count
        let nextIdx = (curIdx + 1) % count
        let prevName = router.config.maps.isEmpty ? "Prev" : router.config.maps[prevIdx].name
        let nextName = router.config.maps.isEmpty ? "Next" : router.config.maps[nextIdx].name

        return ZStack {
            Color.black.opacity(0.62).ignoresSafeArea()
            VStack(spacing: 14) {
                OutlinedArcadeText(text: matchState.winnerText, size: 28)
                OutlinedArcadeText(text: "+\(matchState.coinsEarned) coin", size: 20, color: DesignTokens.Colors.tileYellow)

                // 3-card row: Previous / Play Again / Next (mirrors Android MatchHudView.kt)
                HStack(spacing: 14) {
                    resultMapCard(title: prevName, buttonTitle: "Play", isCenter: false) {
                        router.randomMapSelected = false
                        router.selectedMapIdx = prevIdx
                        relaunchMatch()
                    }
                    resultMapCard(title: "Play Again", buttonTitle: "Play", isCenter: true) {
                        relaunchMatch()
                    }
                    resultMapCard(title: nextName, buttonTitle: "Play", isCenter: false) {
                        router.randomMapSelected = false
                        router.selectedMapIdx = nextIdx
                        relaunchMatch()
                    }
                }

                Button("Main Menu") {
                    router.customEditorMap = nil
                    router.screen = .mainMenu
                }
                .buttonStyle(ArcadeBevelTileStyle(fill: DesignTokens.Colors.tileSlate))
                .frame(width: 140, height: 38)
                .foregroundColor(.white)
            }
        }
    }

    private func resultMapCard(title: String, buttonTitle: String, isCenter: Bool, action: @escaping () -> Void) -> some View {
        VStack(spacing: 8) {
            OutlinedArcadeText(text: title, size: 13)
                .lineLimit(1)
            RoundedRectangle(cornerRadius: 8)
                .fill(DesignTokens.Colors.cardBody)
                .frame(width: isCenter ? 132 : 112, height: isCenter ? 72 : 58)
            Button(buttonTitle, action: action)
                .buttonStyle(ArcadeBevelTileStyle(fill: DesignTokens.Colors.tileGreen))
                .frame(width: isCenter ? 116 : 96, height: 36)
                .foregroundColor(.white)
                .font(.headline)
        }
        .padding(10)
        .background(
            RoundedRectangle(cornerRadius: 12)
                .fill(DesignTokens.Colors.topBar)
                .overlay(RoundedRectangle(cornerRadius: 12).stroke(DesignTokens.Colors.navyOutline, lineWidth: 2.5))
        )
    }

    private func relaunchMatch() {
        router.monetization.tryShowInterstitialBetweenMatches {
            scene = nil
            router.screen = .preMatch
            DispatchQueue.main.async { router.screen = .inGame }
        }
    }
}

private struct VirtualJoystickView: View {
    var tint: Color = DesignTokens.Colors.tileBlue
    let onChange: (CGFloat) -> Void
    let onJumpUp: () -> Void
    @State private var knobOffset: CGSize = .zero
    @State private var didJumpOnDrag: Bool = false

    var body: some View {
        ZStack {
            Circle()
                .fill(tint.opacity(0.35))
                .frame(width: 96, height: 96)
                .overlay(Circle().stroke(.white.opacity(0.5), lineWidth: 2))
            Circle()
                .fill(tint.opacity(0.85))
                .frame(width: 38, height: 38)
                .offset(knobOffset)
        }
        .contentShape(Circle())
        .gesture(
            DragGesture(minimumDistance: 0)
                .onChanged { value in
                    let dx = min(38, max(-38, value.translation.width))
                    let dy = min(38, max(-38, value.translation.height))
                    knobOffset = CGSize(width: dx, height: dy)
                    onChange(dx / 38.0)
                    if dy < -20 && !didJumpOnDrag {
                        didJumpOnDrag = true
                        onJumpUp()
                    } else if dy > -10 {
                        didJumpOnDrag = false
                    }
                }
                .onEnded { _ in
                    knobOffset = .zero
                    didJumpOnDrag = false
                    onChange(0)
                }
        )
    }
}
