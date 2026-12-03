// Mirrors: core/src/main/kotlin/com/stickclasharena/ui/PickerPanelView.kt

import SwiftUI

struct PickerPanelView: View {
    @EnvironmentObject var router: AppRouter
    let kind: PickerKind
    let playerIdx: Int
    let onClose: () -> Void

    @State private var purchasePrompt: (id: String, name: String, cost: Int, isWeapon: Bool)? = nil

    private let columns = [GridItem(.flexible()), GridItem(.flexible()), GridItem(.flexible())]

    var body: some View {
        ZStack {
            Color.black.opacity(0.45).ignoresSafeArea().onTapGesture { onClose() }

            HStack {
                if playerIdx != 0 { Spacer() }

                VStack(spacing: 10) {
                    HStack {
                        OutlinedArcadeText(text: kind.rawValue, size: 18)
                        Spacer()
                        OutlinedArcadeText(text: "\(router.saveManager.coins)", size: 14)
                            .padding(.horizontal, 10)
                            .padding(.vertical, 4)
                            .background(Capsule().fill(DesignTokens.Colors.pillBg))
                        Button { onClose() } label: {
                            Image(systemName: "xmark.circle.fill").font(.title3).foregroundColor(.white)
                        }
                    }

                    ScrollView {
                        LazyVGrid(columns: columns, spacing: 10) {
                            gridContent
                        }
                        .padding(4)
                    }
                }
                .padding(14)
                .frame(width: 320)
                .background(DesignTokens.Colors.topBar)
                .overlay(RoundedRectangle(cornerRadius: 14).stroke(DesignTokens.Colors.navyOutline, lineWidth: 3))
                .cornerRadius(14)

                if playerIdx == 0 { Spacer() }
            }
            .padding(12)

            if let p = purchasePrompt {
                VStack(spacing: 12) {
                    OutlinedArcadeText(text: "Unlock \(p.name)?", size: 18)
                    HStack(spacing: 12) {
                        Button("Coins (\(p.cost))") {
                            if router.saveManager.spendCoins(p.cost) {
                                if p.isWeapon { router.saveManager.unlockWeapon(p.id) } else { router.saveManager.unlockCosmetic(p.id) }
                                equipItem(p.id)
                                purchasePrompt = nil
                            }
                        }
                        .buttonStyle(ArcadeBevelTileStyle(fill: DesignTokens.Colors.tileYellow))
                        .frame(width: 120, height: 38)

                        Button("Free (Ad)") {
                            router.monetization.showRewardedAd {
                                if p.isWeapon { router.saveManager.unlockWeapon(p.id) } else { router.saveManager.unlockCosmetic(p.id) }
                                equipItem(p.id)
                                purchasePrompt = nil
                            }
                        }
                        .buttonStyle(ArcadeBevelTileStyle(fill: DesignTokens.Colors.tileGreen))
                        .frame(width: 110, height: 38)
                    }
                    Button("Cancel") { purchasePrompt = nil }.foregroundColor(.white)
                }
                .padding(18)
                .background(RoundedRectangle(cornerRadius: 14).fill(DesignTokens.Colors.pillBg).overlay(RoundedRectangle(cornerRadius: 14).stroke(.white, lineWidth: 2)))
            }
        }
    }

    @ViewBuilder
    private var gridContent: some View {
        switch kind {
        case .weapon:
            ForEach(router.config.weapons) { w in
                let owned = router.saveManager.isWeaponUnlocked(w.id, unlockCost: w.unlockCost)
                itemCard(title: w.name, color: Color(hex: w.color), owned: owned, cost: w.unlockCost) {
                    if owned { equipItem(w.id); onClose() } else { purchasePrompt = (w.id, w.name, w.unlockCost, true) }
                }
            }
        case .head:
            ForEach(router.config.cosmetics.heads) { h in
                let owned = router.saveManager.isCosmeticUnlocked(h.id, unlockCost: h.unlockCost)
                itemCard(title: h.name, color: DesignTokens.Colors.cardBody, owned: owned, cost: h.unlockCost) {
                    if owned { equipItem(h.style); onClose() } else { purchasePrompt = (h.id, h.name, h.unlockCost, false) }
                }
            }
        case .color1, .color2:
            ForEach(router.config.cosmetics.colors) { c in
                let owned = router.saveManager.isCosmeticUnlocked(c.id, unlockCost: c.unlockCost)
                itemCard(title: c.name, color: Color(hex: c.hex), owned: owned, cost: c.unlockCost) {
                    if owned { equipItem(c.hex); onClose() } else { purchasePrompt = (c.id, c.name, c.unlockCost, false) }
                }
            }
        case .map:
            itemCard(title: "Random", color: DesignTokens.Colors.tileYellow, owned: true, cost: 0) {
                router.randomMapSelected = true
                onClose()
            }
            ForEach(Array(router.config.maps.enumerated()), id: \.element.id) { idx, m in
                itemCard(title: m.name, color: DesignTokens.Colors.cardBody, owned: true, cost: 0) {
                    router.randomMapSelected = false
                    router.selectedMapIdx = idx
                    router.saveManager.setLastMapId(m.id)
                    onClose()
                }
            }
        }
    }

    private func equipItem(_ val: String) {
        switch kind {
        case .weapon:
            if playerIdx == 0 {
                router.p1WeaponId = val
                router.saveManager.setLastP1Weapon(val)
            } else {
                router.p2WeaponId = val
                router.saveManager.setLastP2Weapon(val)
            }
        case .head:
            if playerIdx == 0 { router.p1HeadStyle = val } else { router.p2HeadStyle = val }
        case .color1:
            if playerIdx == 0 { router.p1ColorHex = val } else { router.p2ColorHex = val }
        case .color2:
            if playerIdx == 0 { router.p1AccentHex = val } else { router.p2AccentHex = val }
        case .map:
            break
        }
    }

    private func itemCard(title: String, color: Color, owned: Bool, cost: Int, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            VStack(spacing: 4) {
                OutlinedArcadeText(text: title, size: 10)
                    .lineLimit(1)
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 3)
                    .background(DesignTokens.Colors.pillBg)
                RoundedRectangle(cornerRadius: 6)
                    .fill(color)
                    .frame(height: 36)
                HStack {
                    Image(systemName: "dice.fill").font(.caption2).foregroundColor(.white)
                    Spacer()
                    if owned {
                        Image(systemName: "checkmark.circle.fill").font(.caption2).foregroundColor(.green)
                    } else {
                        OutlinedArcadeText(text: "\(cost)", size: 10)
                        Image(systemName: "lock.fill").font(.caption2).foregroundColor(.yellow)
                    }
                }
                .padding(.horizontal, 6)
                .padding(.bottom, 4)
            }
            .background(RoundedRectangle(cornerRadius: 8).fill(DesignTokens.Colors.tileSlate).overlay(RoundedRectangle(cornerRadius: 8).stroke(DesignTokens.Colors.navyOutline, lineWidth: 2)))
        }
    }
}
