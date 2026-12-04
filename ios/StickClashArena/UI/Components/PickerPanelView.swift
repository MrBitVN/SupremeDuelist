// Mirrors: core/src/main/kotlin/com/stickclasharena/ui/PickerPanelView.kt

import SwiftUI

struct PickerPanelView: View {
    @EnvironmentObject var router: AppRouter
    let kind: PickerKind
    let playerIdx: Int
    let onClose: () -> Void

    private let columns = [GridItem(.flexible()), GridItem(.flexible()), GridItem(.flexible())]

    var body: some View {
        GeometryReader { geo in
            ZStack {
                Color.black.opacity(0.45).ignoresSafeArea().onTapGesture { onClose() }

                HStack {
                    if playerIdx != 0 { Spacer() }

                    VStack(spacing: 8) {
                        HStack {
                            OutlinedArcadeText(text: kind.rawValue, size: 17)
                            Spacer()
                            OutlinedArcadeText(text: "\(router.saveManager.coins)", size: 13)
                                .padding(.horizontal, 10)
                                .padding(.vertical, 4)
                                .background(Capsule().fill(DesignTokens.Colors.pillBg))
                            Button { onClose() } label: {
                                Image(systemName: "xmark.circle.fill").font(.title3).foregroundColor(.white)
                            }
                        }

                        ScrollView {
                            LazyVGrid(columns: columns, spacing: 8) {
                                gridContent
                            }
                            .padding(4)
                        }
                    }
                    .padding(12)
                    .frame(width: min(350, geo.size.width * 0.42))
                    .background(DesignTokens.Colors.topBar)
                    .overlay(RoundedRectangle(cornerRadius: 14).stroke(DesignTokens.Colors.navyOutline, lineWidth: 3))
                    .cornerRadius(14)

                    if playerIdx == 0 { Spacer() }
                }
                .padding(10)
            }
        }
    }

    @ViewBuilder
    private var gridContent: some View {
        switch kind {
        case .weapon:
            itemCard(title: "Random", color: DesignTokens.Colors.tileYellow, owned: true, cost: 0) {
                if let r = router.config.weapons.randomElement() { equipItem(r.id) }
                onClose()
            }
            ForEach(router.config.weapons) { w in
                itemCard(title: w.name, color: Color(hex: w.color), owned: true, cost: 0) {
                    equipItem(w.id)
                    onClose()
                }
            }
        case .head:
            ForEach(router.config.cosmetics.heads) { h in
                itemCard(title: h.name, color: DesignTokens.Colors.cardBody, owned: true, cost: 0) {
                    equipItem(h.style)
                    onClose()
                }
            }
        case .color1, .color2:
            ForEach(router.config.cosmetics.colors) { c in
                itemCard(title: c.name, color: Color(hex: c.hex), owned: true, cost: 0) {
                    equipItem(c.hex)
                    onClose()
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
