// Mirrors: core/src/main/kotlin/com/stickclasharena/ui/MainMenuView.kt

import SwiftUI

struct MainMenuView: View {
    @EnvironmentObject var router: AppRouter
    @State private var showMiniGameChooser = false
    @State private var noticeText: String? = nil

    var body: some View {
        GeometryReader { geo in
            let w = max(320, geo.size.width)
            let h = max(200, geo.size.height)
            let topBarH = h * 0.13
            let leftTileW = w * 0.132
            let leftTileH = h * 0.145
            let smallW = w * 0.112
            let smallH = h * 0.125
            let rightTileW = w * 0.130
            let rightTileH = h * 0.136
            let brW = w * 0.115
            let brH = h * 0.136

            ZStack {
                LinearGradient(
                    colors: [DesignTokens.Colors.bgTop, DesignTokens.Colors.bgBottom],
                    startPoint: .top,
                    endPoint: .bottom
                )
                .ignoresSafeArea()

                VStack(spacing: 0) {
                    topBar(w: w, barH: topBarH)
                    Spacer()
                    HStack(alignment: .bottom, spacing: 0) {
                        // Left column: Daily Gifts + bottom row (Battle Mode, Map Editor, Mini-Game)
                        VStack(alignment: .leading, spacing: h * 0.05) {
                            menuTile(
                                "Daily Gifts",
                                icon: "gift.fill",
                                color: DesignTokens.Colors.tileYellow,
                                width: leftTileW,
                                height: leftTileH,
                                redDot: router.saveManager.canClaimDailyGiftNow
                            ) {
                                if router.saveManager.claimDailyGift(rewardCoins: 100) {
                                    showNotice("Daily Gift Claimed: +100 Coins!")
                                } else {
                                    showNotice("Daily Gift already claimed!")
                                }
                            }

                            HStack(spacing: w * 0.012) {
                                menuTile("Battle Mode", icon: "figure.boxing", color: DesignTokens.Colors.tileSlate, width: smallW, height: smallH) {
                                    router.openMode(.oneVsAi)
                                }
                                menuTile("Map Editor", icon: "map.fill", color: DesignTokens.Colors.tileOrange, width: smallW, height: smallH) {
                                    router.screen = .mapEditor
                                }
                                menuTile("Mini-Game", icon: "soccerball", color: DesignTokens.Colors.tileSlate, width: smallW, height: smallH) {
                                    showMiniGameChooser = true
                                }
                            }
                        }

                        Spacer()

                        // Center dual stickman silhouettes
                        HStack(spacing: w * 0.08) {
                            StickmanSilhouetteView(scale: h / 420.0)
                            StickmanSilhouetteView(scale: h / 420.0)
                        }
                        .opacity(0.45)

                        Spacer()

                        // Right: Boss Fight + Survival + stacked 1P/2P/3P/4P
                        HStack(alignment: .bottom, spacing: w * 0.012) {
                            menuTile(
                                "Boss Fight",
                                icon: "shield.lefthalf.filled",
                                color: DesignTokens.Colors.tileBoss,
                                width: brW,
                                height: brH,
                                hexBadge: router.saveManager.bossesCleared
                            ) {
                                router.openMode(.oneVsAi)
                            }

                            menuTile(
                                "Survival",
                                icon: "flame.fill",
                                color: DesignTokens.Colors.tileSurvival,
                                width: brW,
                                height: brH,
                                hexBadge: router.saveManager.getBestWave("sword")
                            ) {
                                router.openMode(.survival)
                            }

                            VStack(spacing: h * 0.032) {
                                menuTile("1 Player", icon: "wand.and.stars", color: DesignTokens.Colors.tileBlue, width: rightTileW, height: rightTileH, isNew: true) {
                                    router.openMode(.oneVsAi)
                                }
                                menuTile("2 Player", icon: "person.2.fill", color: DesignTokens.Colors.tileGreen, width: rightTileW, height: rightTileH) {
                                    router.openMode(.twoPlayerLocal)
                                }
                                menuTile("3 Player", icon: "person.3.fill", color: DesignTokens.Colors.tileYellow, width: rightTileW, height: rightTileH) {
                                    router.openMode(.threePlayerLocal)
                                }
                                menuTile("4 Player", icon: "person.3.sequence.fill", color: DesignTokens.Colors.tileRed, width: rightTileW, height: rightTileH) {
                                    router.openMode(.fourPlayerLocal)
                                }
                            }
                        }
                    }
                    .padding(.horizontal, w * 0.025)
                    .padding(.bottom, h * 0.04)
                }

                if let msg = noticeText {
                    OutlinedArcadeText(text: msg, size: 16)
                        .padding(.horizontal, 16)
                        .padding(.vertical, 8)
                        .background(Capsule().fill(DesignTokens.Colors.pillBg))
                        .overlay(Capsule().stroke(DesignTokens.Colors.navyOutline, lineWidth: 2))
                }

                if showMiniGameChooser {
                    miniGameModal
                }
            }
        }
    }

    private func topBar(w: CGFloat, barH: CGFloat) -> some View {
        HStack(spacing: w * 0.015) {
            Button {
                router.audioManager.playSfx("ui_click")
                router.screen = .settings
            } label: {
                Image(systemName: "list.bullet")
                    .font(.system(size: barH * 0.45, weight: .bold))
                    .foregroundColor(.white)
                    .frame(width: barH * 0.8, height: barH * 0.8)
            }
            .accessibilityLabel("Settings")

            HStack(spacing: 5) {
                ZStack {
                    Image(systemName: "hexagon.fill")
                        .font(.system(size: barH * 0.65))
                        .foregroundColor(DesignTokens.Colors.badgeHex)
                    OutlinedArcadeText(text: "\(router.saveManager.playerLevel)", size: max(10, barH * 0.28))
                }
                VStack(alignment: .leading, spacing: 2) {
                    OutlinedArcadeText(text: "LEVEL", size: max(9, barH * 0.20))
                    RoundedRectangle(cornerRadius: 4)
                        .fill(DesignTokens.Colors.pillBg)
                        .frame(width: w * 0.08, height: barH * 0.18)
                        .overlay(alignment: .leading) {
                            RoundedRectangle(cornerRadius: 4)
                                .fill(DesignTokens.Colors.tileBlue)
                                .frame(width: w * 0.05, height: barH * 0.18)
                        }
                }
            }

            Spacer()

            VStack(spacing: -2) {
                OutlinedArcadeText(text: "STICK CLASH", size: max(12, barH * 0.30))
                    .padding(.horizontal, 12)
                    .padding(.vertical, 2)
                    .background(Capsule().fill(Color(hex: "#122654")).overlay(Capsule().stroke(.white, lineWidth: 2)))
                OutlinedArcadeText(text: "ARENA", size: max(9, barH * 0.20))
                    .padding(.horizontal, 8)
                    .padding(.vertical, 1)
                    .background(Capsule().fill(DesignTokens.Colors.tileOrange).overlay(Capsule().stroke(.white, lineWidth: 1.5)))
            }

            Spacer()

            Button {
                router.audioManager.playSfx("ui_click")
                router.monetization.showRewardedAd {
                    router.saveManager.addCoins(50)
                    showNotice("+50 Coins!")
                }
            } label: {
                HStack(spacing: 4) {
                    Image(systemName: "play.rectangle.fill").foregroundColor(.white)
                    OutlinedArcadeText(text: "+50", size: max(10, barH * 0.24))
                }
                .padding(.horizontal, 8)
                .padding(.vertical, 4)
                .background(Capsule().fill(DesignTokens.Colors.pillBg))
            }

            HStack(spacing: 5) {
                OutlinedArcadeText(text: "\(router.saveManager.coins)", size: max(11, barH * 0.28))
                Circle()
                    .fill(DesignTokens.Colors.tileYellow)
                    .frame(width: barH * 0.40, height: barH * 0.40)
                    .overlay(Circle().stroke(DesignTokens.Colors.navyOutline, lineWidth: 2))
            }
            .padding(.horizontal, 10)
            .padding(.vertical, 4)
            .background(Capsule().fill(DesignTokens.Colors.pillBg))
        }
        .padding(.horizontal, w * 0.02)
        .frame(height: barH)
        .background(DesignTokens.Colors.topBar)
        .shadow(color: .black.opacity(0.35), radius: 4, y: 3)
    }

    private var miniGameModal: some View {
        ZStack {
            Color.black.opacity(0.6).ignoresSafeArea()
                .onTapGesture { showMiniGameChooser = false }

            VStack(spacing: 16) {
                HStack {
                    Spacer()
                    OutlinedArcadeText(text: "MINI-GAME", size: 20)
                    Spacer()
                    Button { showMiniGameChooser = false } label: {
                        Image(systemName: "xmark.circle.fill").font(.title2).foregroundColor(.white)
                    }
                }
                HStack(spacing: 16) {
                    menuTile("Football", icon: "soccerball", color: DesignTokens.Colors.tileGreen, width: 132, height: 78) {
                        showMiniGameChooser = false
                        router.openMode(.football)
                    }
                    menuTile("Basketball", icon: "basketball.fill", color: DesignTokens.Colors.tileOrange, width: 132, height: 78) {
                        showMiniGameChooser = false
                        router.openMode(.basketball)
                    }
                }
            }
            .padding(20)
            .frame(width: 340)
            .background(
                RoundedRectangle(cornerRadius: 16)
                    .fill(DesignTokens.Colors.topBar)
                    .overlay(RoundedRectangle(cornerRadius: 16).stroke(DesignTokens.Colors.navyOutline, lineWidth: 3))
            )
        }
    }

    private func menuTile(
        _ title: String,
        icon: String,
        color: Color,
        width: CGFloat,
        height: CGFloat,
        isNew: Bool = false,
        redDot: Bool = false,
        hexBadge: Int? = nil,
        action: @escaping () -> Void
    ) -> some View {
        Button {
            router.audioManager.playSfx("ui_click")
            router.audioManager.haptic(.light)
            action()
        } label: {
            VStack(spacing: 3) {
                Image(systemName: icon)
                    .font(.system(size: max(12, height * 0.30), weight: .bold))
                    .foregroundColor(.white)
                OutlinedArcadeText(text: title, size: max(9, height * 0.21))
                    .lineLimit(1)
                    .minimumScaleFactor(0.65)
            }
            .frame(width: width, height: height)
        }
        .buttonStyle(ArcadeBevelTileStyle(fill: color))
        .overlay(alignment: .topTrailing) {
            if isNew {
                OutlinedArcadeText(text: "NEW", size: 8)
                    .padding(.horizontal, 5)
                    .padding(.vertical, 2)
                    .background(RoundedRectangle(cornerRadius: 4).fill(DesignTokens.Colors.badgeNew))
                    .overlay(RoundedRectangle(cornerRadius: 4).stroke(DesignTokens.Colors.navyOutline, lineWidth: 1.5))
                    .offset(x: 4, y: -5)
            } else if redDot {
                Circle()
                    .fill(DesignTokens.Colors.badgeNew)
                    .frame(width: 13, height: 13)
                    .overlay(Circle().stroke(DesignTokens.Colors.navyOutline, lineWidth: 2))
                    .offset(x: 3, y: -3)
            } else if let badge = hexBadge {
                ZStack {
                    Image(systemName: "hexagon.fill")
                        .font(.system(size: 22))
                        .foregroundColor(DesignTokens.Colors.badgeHex)
                    OutlinedArcadeText(text: "\(badge)", size: 10)
                }
                .offset(x: 5, y: -7)
            }
        }
    }

    private func showNotice(_ msg: String) {
        noticeText = msg
        DispatchQueue.main.asyncAfter(deadline: .now() + 2.2) {
            if noticeText == msg { noticeText = nil }
        }
    }
}

private struct StickmanSilhouetteView: View {
    var scale: CGFloat = 1.0

    var body: some View {
        VStack(spacing: 2 * scale) {
            Circle().fill(DesignTokens.Colors.navyOutline).frame(width: 24 * scale, height: 24 * scale)
            RoundedRectangle(cornerRadius: 4).fill(DesignTokens.Colors.navyOutline).frame(width: 10 * scale, height: 34 * scale)
            HStack(spacing: 14 * scale) {
                RoundedRectangle(cornerRadius: 4).fill(DesignTokens.Colors.navyOutline).frame(width: 9 * scale, height: 32 * scale).rotationEffect(.degrees(18))
                RoundedRectangle(cornerRadius: 4).fill(DesignTokens.Colors.navyOutline).frame(width: 9 * scale, height: 32 * scale).rotationEffect(.degrees(-18))
            }
        }
    }
}
