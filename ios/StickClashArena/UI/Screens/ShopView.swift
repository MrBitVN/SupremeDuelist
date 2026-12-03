// Mirrors: core/src/main/kotlin/com/stickclasharena/ui/MenuOverlay.kt (AppScreen.SHOP)

import SwiftUI

struct ShopView: View {
    @EnvironmentObject var router: AppRouter
    @State private var selectedIdx: Int = 0

    var body: some View {
        ZStack {
            LinearGradient(
                colors: [DesignTokens.Colors.bgTop, DesignTokens.Colors.bgBottom],
                startPoint: .top,
                endPoint: .bottom
            ).ignoresSafeArea()

            VStack(spacing: 16) {
                HStack {
                    Button {
                        router.audioManager.playSfx("ui_click")
                        router.screen = .mainMenu
                    } label: {
                        OutlinedArcadeText(text: "Back", size: 15)
                            .padding(.horizontal, 16)
                            .padding(.vertical, 8)
                    }
                    .buttonStyle(ArcadeBevelTileStyle(fill: DesignTokens.Colors.tileSlate))

                    Spacer()
                    OutlinedArcadeText(text: "SHOP", size: 24)
                    Spacer()
                    OutlinedArcadeText(text: "Coins: \(router.saveManager.coins)", size: 16)
                        .padding(.horizontal, 12)
                        .padding(.vertical, 6)
                        .background(Capsule().fill(DesignTokens.Colors.pillBg))
                }
                .padding(.horizontal, 24)

                HStack(spacing: 24) {
                    if !router.config.characters.isEmpty {
                        let ch = router.config.characters[selectedIdx % router.config.characters.count]
                        let owned = router.saveManager.isCharacterUnlocked(ch.id, unlockCost: ch.unlockCost)

                        VStack(spacing: 12) {
                            OutlinedArcadeText(text: ch.name, size: 20)
                            Circle()
                                .fill(Color(hex: ch.bodyColor))
                                .frame(width: 68, height: 68)
                                .overlay(Circle().stroke(DesignTokens.Colors.navyOutline, lineWidth: 3))
                            Text(ch.statSummary)
                                .font(.caption)
                                .foregroundColor(DesignTokens.Colors.textMuted)

                            HStack(spacing: 12) {
                                Button("<") {
                                    selectedIdx = (selectedIdx - 1 + router.config.characters.count) % router.config.characters.count
                                }
                                .buttonStyle(ArcadeBevelTileStyle(fill: DesignTokens.Colors.tileBlue))
                                .frame(width: 48, height: 40)

                                Button(owned ? "Equip" : "Buy \(ch.unlockCost)") {
                                    if owned {
                                        router.p1CharIdx = selectedIdx
                                    } else if router.saveManager.spendCoins(ch.unlockCost) {
                                        router.saveManager.unlockCharacter(ch.id)
                                        router.p1CharIdx = selectedIdx
                                    }
                                }
                                .buttonStyle(ArcadeBevelTileStyle(fill: owned ? DesignTokens.Colors.tileGreen : DesignTokens.Colors.tileYellow))
                                .frame(width: 120, height: 40)

                                Button(">") {
                                    selectedIdx = (selectedIdx + 1) % router.config.characters.count
                                }
                                .buttonStyle(ArcadeBevelTileStyle(fill: DesignTokens.Colors.tileBlue))
                                .frame(width: 48, height: 40)
                            }
                        }
                        .padding(16)
                        .background(RoundedRectangle(cornerRadius: 14).fill(DesignTokens.Colors.topBar))
                    }

                    VStack(alignment: .leading, spacing: 10) {
                        OutlinedArcadeText(text: "STORE PACKS", size: 17)
                        ForEach(router.config.monetization?.products ?? []) { prod in
                            Button {
                                router.monetization.purchaseProduct(prod.id)
                            } label: {
                                HStack {
                                    OutlinedArcadeText(text: prod.title, size: 14)
                                    Spacer()
                                    OutlinedArcadeText(text: prod.priceDisplay, size: 14)
                                }
                                .padding(.horizontal, 14)
                                .frame(width: 240, height: 40)
                            }
                            .buttonStyle(ArcadeBevelTileStyle(fill: DesignTokens.Colors.tileBlue))
                        }
                    }
                }
                Spacer()
            }
            .padding(.top, 14)
        }
    }
}
