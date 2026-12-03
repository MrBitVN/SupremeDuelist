// Mirrors: core/src/main/kotlin/com/stickclasharena/ui/MainMenuView.kt

import SwiftUI

struct MainMenuView: View {
    @EnvironmentObject var router: AppRouter
    @State private var showMiniGameChooser = false
    @State private var noticeText: String? = nil

    var body: some View {
        ZStack {
            LinearGradient(
                colors: [DesignTokens.Colors.bgTop, DesignTokens.Colors.bgBottom],
                startPoint: .top,
                endPoint: .bottom
            )
            .ignoresSafeArea()

            VStack(spacing: 0) {
                topBar
                Spacer()
                HStack(alignment: .bottom) {
                    leftColumn
                    Spacer()
                    silhouetteStage
                    Spacer()
                    rightColumn
                }
                .padding(.horizontal, 20)
                .padding(.bottom, 16)
            }

            if let msg = noticeText {
                OutlinedArcadeText(text: msg, size: 18)
                    .padding(.horizontal, 18)
                    .padding(.vertical, 10)
                    .background(Capsule().fill(DesignTokens.Colors.pillBg))
                    .overlay(Capsule().stroke(DesignTokens.Colors.navyOutline, lineWidth: 2))
                    .transition(.scale)
            }

            if showMiniGameChooser {
                miniGameModal
            }
        }
    }

    private var topBar: some View {
        HStack(spacing: 14) {
            Button {
                router.audioManager.playSfx("ui_click")
                router.screen = .settings
            } label: {
                Image(systemName: "list.bullet")
                    .font(.title2.bold())
                    .foregroundColor(.white)
                    .frame(width: 40, height: 40)
            }
            .accessibilityLabel("Settings")

            HStack(spacing: 6) {
                ZStack {
                    Image(systemName: "hexagon.fill")
                        .font(.system(size: 34))
                        .foregroundColor(DesignTokens.Colors.badgeHex)
                    OutlinedArcadeText(text: "\(router.saveManager.playerLevel)", size: 14)
                }
                VStack(alignment: .leading, spacing: 2) {
                    OutlinedArcadeText(text: "LEVEL", size: 11)
                    RoundedRectangle(cornerRadius: 4)
                        .fill(DesignTokens.Colors.pillBg)
                        .frame(width: 72, height: 10)
                        .overlay(alignment: .leading) {
                            RoundedRectangle(cornerRadius: 4)
                                .fill(DesignTokens.Colors.tileBlue)
                                .frame(width: 44, height: 10)
                        }
                }
            }

            Spacer()

            VStack(spacing: -2) {
                OutlinedArcadeText(text: "STICK CLASH", size: 16)
                    .padding(.horizontal, 14)
                    .padding(.vertical, 3)
                    .background(Capsule().fill(Color(hex: "#122654")).overlay(Capsule().stroke(.white, lineWidth: 2)))
                OutlinedArcadeText(text: "ARENA", size: 11)
                    .padding(.horizontal, 10)
                    .padding(.vertical, 2)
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
                    Image(systemName: "play.rectangle.fill")
                        .foregroundColor(.white)
                    OutlinedArcadeText(text: "+50", size: 13)
                }
                .padding(.horizontal, 10)
                .padding(.vertical, 6)
                .background(Capsule().fill(DesignTokens.Colors.pillBg))
            }
            .accessibilityLabel("Watch ad for 50 coins")

            HStack(spacing: 6) {
                OutlinedArcadeText(text: "\(router.saveManager.coins)", size: 15)
                Circle()
                    .fill(DesignTokens.Colors.tileYellow)
                    .frame(width: 22, height: 22)
                    .overlay(Circle().stroke(DesignTokens.Colors.navyOutline, lineWidth: 2))
            }
            .padding(.horizontal, 12)
            .padding(.vertical, 6)
            .background(Capsule().fill(DesignTokens.Colors.pillBg))
        }
        .padding(.horizontal, 18)
        .padding(.vertical, 8)
        .background(DesignTokens.Colors.topBar)
        .shadow(color: .black.opacity(0.35), radius: 4, y: 3)
    }

    private var leftColumn: some View {
        VStack(alignment: .leading, spacing: 14) {
            menuTile("Shop", icon: "bag.fill", color: DesignTokens.Colors.tileSlate, width: 120, height: 64) {
                router.screen = .shop
            }

            menuTile(
                "Daily Gifts",
                icon: "gift.fill",
                color: DesignTokens.Colors.tileYellow,
                width: 120,
                height: 64,
                redDot: router.saveManager.canClaimDailyGiftNow
            ) {
                if router.saveManager.claimDailyGift(rewardCoins: 100) {
                    showNotice("Daily Gift Claimed: +100 Coins!")
                } else {
                    showNotice("Daily Gift already claimed!")
                }
            }

            HStack(spacing: 10) {
                menuTile("Battle Mode", icon: "figure.boxing", color: DesignTokens.Colors.tileSlate, width: 106, height: 58) {
                    router.openMode(.oneVsAi)
                }
                menuTile("Map Editor", icon: "map.fill", color: DesignTokens.Colors.tileOrange, width: 106, height: 58) {
                    router.screen = .mapEditor
                }
                menuTile("Mini-Game", icon: "soccerball", color: DesignTokens.Colors.tileSlate, width: 106, height: 58) {
                    showMiniGameChooser = true
                }
            }
        }
    }

    private var rightColumn: some View {
        HStack(alignment: .bottom, spacing: 10) {
            menuTile(
                "Boss Fight",
                icon: "shield.lefthalf.filled",
                color: DesignTokens.Colors.tileBoss,
                width: 112,
                height: 60,
                hexBadge: router.saveManager.bossesCleared
            ) {
                router.openMode(.oneVsAi)
            }

            menuTile(
                "Survival",
                icon: "flame.fill",
                color: DesignTokens.Colors.tileSurvival,
                width: 112,
                height: 60,
                hexBadge: router.saveManager.getBestWave("sword")
            ) {
                router.openMode(.survival)
            }

            VStack(spacing: 10) {
                menuTile("1 Player", icon: "wand.and.stars", color: DesignTokens.Colors.tileBlue, width: 122, height: 58, isNew: true) {
                    router.openMode(.oneVsAi)
                }
                menuTile("2 Player", icon: "person.2.fill", color: DesignTokens.Colors.tileGreen, width: 122, height: 58) {
                    router.openMode(.twoPlayerLocal)
                }
                menuTile("3 Player", icon: "person.3.fill", color: DesignTokens.Colors.tileYellow, width: 122, height: 58) {
                    router.openMode(.threePlayerLocal)
                }
                menuTile("4 Player", icon: "person.3.sequence.fill", color: DesignTokens.Colors.tileRed, width: 122, height: 58) {
                    router.openMode(.fourPlayerLocal)
                }
            }
        }
    }

    private var silhouetteStage: some View {
        HStack(spacing: 56) {
            StickmanSilhouetteView()
            StickmanSilhouetteView()
        }
        .opacity(0.45)
    }

    private var miniGameModal: some View {
        ZStack {
            Color.black.opacity(0.6).ignoresSafeArea()
                .onTapGesture { showMiniGameChooser = false }

            VStack(spacing: 18) {
                HStack {
                    Spacer()
                    OutlinedArcadeText(text: "MINI-GAME", size: 22)
                    Spacer()
                    Button {
                        showMiniGameChooser = false
                    } label: {
                        Image(systemName: "xmark.circle.fill")
                            .font(.title2)
                            .foregroundColor(.white)
                    }
                }
                HStack(spacing: 18) {
                    menuTile("Football", icon: "soccerball", color: DesignTokens.Colors.tileGreen, width: 140, height: 84) {
                        showMiniGameChooser = false
                        router.openMode(.football)
                    }
                    menuTile("Basketball", icon: "basketball.fill", color: DesignTokens.Colors.tileOrange, width: 140, height: 84) {
                        showMiniGameChooser = false
                        router.openMode(.basketball)
                    }
                }
            }
            .padding(22)
            .frame(width: 360)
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
            VStack(spacing: 4) {
                Image(systemName: icon)
                    .font(.system(size: 18, weight: .bold))
                    .foregroundColor(.white)
                OutlinedArcadeText(text: title, size: 13)
            }
            .frame(width: width, height: height)
        }
        .buttonStyle(ArcadeBevelTileStyle(fill: color))
        .overlay(alignment: .topTrailing) {
            if isNew {
                OutlinedArcadeText(text: "NEW", size: 9)
                    .padding(.horizontal, 6)
                    .padding(.vertical, 2)
                    .background(RoundedRectangle(cornerRadius: 4).fill(DesignTokens.Colors.badgeNew))
                    .overlay(RoundedRectangle(cornerRadius: 4).stroke(DesignTokens.Colors.navyOutline, lineWidth: 1.5))
                    .offset(x: 4, y: -6)
            } else if redDot {
                Circle()
                    .fill(DesignTokens.Colors.badgeNew)
                    .frame(width: 14, height: 14)
                    .overlay(Circle().stroke(DesignTokens.Colors.navyOutline, lineWidth: 2))
                    .offset(x: 4, y: -4)
            } else if let badge = hexBadge {
                ZStack {
                    Image(systemName: "hexagon.fill")
                        .font(.system(size: 24))
                        .foregroundColor(DesignTokens.Colors.badgeHex)
                    OutlinedArcadeText(text: "\(badge)", size: 11)
                }
                .offset(x: 6, y: -8)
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
    var body: some View {
        VStack(spacing: 2) {
            Circle().fill(DesignTokens.Colors.navyOutline).frame(width: 24, height: 24)
            RoundedRectangle(cornerRadius: 4).fill(DesignTokens.Colors.navyOutline).frame(width: 10, height: 34)
            HStack(spacing: 14) {
                RoundedRectangle(cornerRadius: 4).fill(DesignTokens.Colors.navyOutline).frame(width: 9, height: 32).rotationEffect(.degrees(18))
                RoundedRectangle(cornerRadius: 4).fill(DesignTokens.Colors.navyOutline).frame(width: 9, height: 32).rotationEffect(.degrees(-18))
            }
        }
    }
}
