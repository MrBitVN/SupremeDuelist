// Mirrors: core/src/main/kotlin/com/stickclasharena/ui/MatchSetupView.kt

import SwiftUI

enum PickerKind: String {
    case weapon = "WEAPONS"
    case head = "HEADS"
    case color1 = "COLOR 1"
    case color2 = "COLOR 2"
    case map = "MAPS"
}

struct MatchSetupView: View {
    @EnvironmentObject var router: AppRouter
    @State private var activePicker: (kind: PickerKind, playerIdx: Int)? = nil
    @State private var wifiNotice: String? = nil

    private var isSports: Bool {
        router.mode == .football || router.mode == .basketball
    }

    private var isMultiLocal: Bool {
        router.mode == .twoPlayerLocal || router.mode == .threePlayerLocal || router.mode == .fourPlayerLocal
    }

    private var hideWeapons: Bool {
        isSports && router.sportsUnarmedOnly
    }

    var body: some View {
        GeometryReader { geo in
            let w = max(320, geo.size.width)
            let h = max(200, geo.size.height)

            ZStack {
                LinearGradient(
                    colors: [DesignTokens.Colors.bgTop, DesignTokens.Colors.bgBottom],
                    startPoint: .top,
                    endPoint: .bottom
                ).ignoresSafeArea()

                HStack(spacing: w * 0.015) {
                    // Left column: Home + P1 diamonds
                    VStack(spacing: h * 0.03) {
                        cornerButton("house.fill", size: h * 0.10) { router.screen = .mainMenu }
                        Spacer()
                        diamondColumn(playerIdx: 0, h: h)
                        Spacer()
                    }

                    // P1 Preview
                    fighterColumn(
                        playerIdx: 0,
                        label: "Player",
                        pillColor: Color(hex: "#1CE8FF"),
                        bodyHex: router.p1ColorHex,
                        accentHex: router.p1AccentHex,
                        headStyle: router.p1HeadStyle,
                        w: w,
                        h: h
                    )

                    Spacer()

                    // Center Column: Map Card, Sports/WiFi/HealthBar/Handedness toggles, GO!
                    centerColumn(w: w, h: h)

                    Spacer()

                    // P2 Preview
                    fighterColumn(
                        playerIdx: 1,
                        label: (router.mode == .oneVsAi || (isSports && !router.sportsTwoPlayer)) ? router.difficulty.label : "Player 2",
                        pillColor: Color(hex: "#FFE824"),
                        bodyHex: router.p2ColorHex,
                        accentHex: router.p2AccentHex,
                        headStyle: router.p2HeadStyle,
                        w: w,
                        h: h
                    )

                    // Right column: Settings + P2 diamonds
                    VStack(spacing: h * 0.03) {
                        cornerButton("gearshape.fill", size: h * 0.10) { router.screen = .settings }
                        Spacer()
                        diamondColumn(playerIdx: 1, h: h)
                        Spacer()
                    }
                }
                .padding(.horizontal, w * 0.025)
                .padding(.vertical, h * 0.03)

                if let msg = wifiNotice {
                    OutlinedArcadeText(text: msg, size: 15)
                        .padding(.horizontal, 14)
                        .padding(.vertical, 8)
                        .background(Capsule().fill(DesignTokens.Colors.pillBg))
                }

                if let picker = activePicker {
                    PickerPanelView(
                        kind: picker.kind,
                        playerIdx: picker.playerIdx,
                        onClose: { activePicker = nil }
                    )
                    .transition(.move(edge: picker.playerIdx == 0 ? .leading : .trailing))
                }
            }
        }
    }

    private func centerColumn(w: CGFloat, h: CGFloat) -> some View {
        VStack(spacing: h * 0.025) {
            let mapName = router.randomMapSelected ? "Random" : (router.config.maps.isEmpty ? "Dojo" : router.config.maps[router.selectedMapIdx % router.config.maps.count].name)
            HStack(spacing: 6) {
                Button("<") {
                    if isSports {
                        router.mode = (router.mode == .football) ? .basketball : .football
                    } else if router.randomMapSelected {
                        router.randomMapSelected = false
                    } else if !router.config.maps.isEmpty {
                        router.selectedMapIdx = (router.selectedMapIdx - 1 + router.config.maps.count) % router.config.maps.count
                    }
                }
                .font(.title3.bold())
                .foregroundColor(.white)

                Button {
                    activePicker = (.map, 0)
                } label: {
                    VStack(spacing: 3) {
                        OutlinedArcadeText(text: isSports ? router.mode.rawValue : "Map", size: max(10, h * 0.034))
                        RoundedRectangle(cornerRadius: 8)
                            .fill(DesignTokens.Colors.cardBody)
                            .frame(width: w * 0.18, height: h * 0.17)
                            .overlay(OutlinedArcadeText(text: isSports ? router.mode.rawValue : mapName, size: max(11, h * 0.036)).padding(.horizontal, 4))
                    }
                    .padding(6)
                    .background(RoundedRectangle(cornerRadius: 12).fill(DesignTokens.Colors.topBar).overlay(RoundedRectangle(cornerRadius: 12).stroke(DesignTokens.Colors.navyOutline, lineWidth: 2.5)))
                }

                Button(">") {
                    if isSports {
                        router.mode = (router.mode == .football) ? .basketball : .football
                    } else if router.randomMapSelected {
                        router.randomMapSelected = false
                    } else if !router.config.maps.isEmpty {
                        router.selectedMapIdx = (router.selectedMapIdx + 1) % router.config.maps.count
                    }
                }
                .font(.title3.bold())
                .foregroundColor(.white)
            }

            if isSports {
                HStack(spacing: 6) {
                    Button {
                        router.sportsUnarmedOnly.toggle()
                    } label: {
                        OutlinedArcadeText(text: router.sportsUnarmedOnly ? "No weapons" : "With weapons", size: max(9, h * 0.030))
                            .frame(width: w * 0.125, height: h * 0.072)
                    }
                    .buttonStyle(ArcadeBevelTileStyle(fill: router.sportsUnarmedOnly ? DesignTokens.Colors.tileSlate : DesignTokens.Colors.tileGreen, radius: 999))

                    Button {
                        let nextDur = router.saveManager.sportsDurationSeconds == 60 ? 90 : (router.saveManager.sportsDurationSeconds == 90 ? 120 : 60)
                        let nextTgt = nextDur == 60 ? 3 : (nextDur == 90 ? 5 : 7)
                        router.saveManager.setSportsDurationAndTarget(seconds: nextDur, target: nextTgt)
                    } label: {
                        OutlinedArcadeText(text: "\(router.saveManager.sportsDurationSeconds)s/\(router.saveManager.sportsTargetScore)pt", size: max(9, h * 0.030))
                            .frame(width: w * 0.105, height: h * 0.072)
                    }
                    .buttonStyle(ArcadeBevelTileStyle(fill: DesignTokens.Colors.tileBlue, radius: 999))
                }
            }

            if isMultiLocal {
                let unlocked = router.saveManager.playerLevel >= WifiLanService.unlockLevel
                Button {
                    if unlocked {
                        router.screen = .wifiLobby
                    } else {
                        wifiNotice = "Reach Level 9 to unlock WiFi!"
                        DispatchQueue.main.asyncAfter(deadline: .now() + 2.0) { wifiNotice = nil }
                    }
                } label: {
                    HStack(spacing: 5) {
                        if !unlocked { Image(systemName: "lock.fill").font(.caption2).foregroundColor(.white) }
                        OutlinedArcadeText(text: "Play online on WiFi", size: max(9, h * 0.030))
                    }
                    .frame(width: w * 0.21, height: h * 0.075)
                }
                .buttonStyle(ArcadeBevelTileStyle(fill: unlocked ? DesignTokens.Colors.tileBlue : DesignTokens.Colors.tileSlate, radius: 999))
            }

            Button {
                router.saveManager.setShowHealthBars(!router.saveManager.showHealthBars)
            } label: {
                OutlinedArcadeText(text: router.saveManager.showHealthBars ? "Health Bar:on" : "Health Bar:off", size: max(10, h * 0.032))
                    .frame(width: w * 0.165, height: h * 0.070)
            }
            .buttonStyle(ArcadeBevelTileStyle(fill: router.saveManager.showHealthBars ? DesignTokens.Colors.tileRed : DesignTokens.Colors.tileSlate, radius: 999))

            Button {
                router.saveManager.setLeftHanded(!router.saveManager.leftHanded)
            } label: {
                OutlinedArcadeText(text: router.saveManager.leftHanded ? "Lefty" : "Righty", size: max(10, h * 0.032))
                    .frame(width: w * 0.135, height: h * 0.068)
            }
            .buttonStyle(ArcadeBevelTileStyle(fill: DesignTokens.Colors.pillBg, radius: 999))

            Button {
                router.audioManager.playSfx("ui_click")
                router.screen = .inGame
            } label: {
                OutlinedArcadeText(text: "GO!", size: max(18, h * 0.062))
                    .frame(width: w * 0.175, height: h * 0.125)
            }
            .buttonStyle(ArcadeBevelTileStyle(fill: DesignTokens.Colors.tileYellow))
        }
    }

    private func fighterColumn(
        playerIdx: Int,
        label: String,
        pillColor: Color,
        bodyHex: String,
        accentHex: String,
        headStyle: String,
        w: CGFloat,
        h: CGFloat
    ) -> some View {
        let figScale = h / 380.0
        return VStack(spacing: h * 0.025) {
            Button {
                if playerIdx == 1 {
                    if isSports {
                        if !router.sportsTwoPlayer && router.difficulty != .hard {
                            router.difficulty = router.difficulty.next()
                        } else {
                            router.sportsTwoPlayer.toggle()
                            if !router.sportsTwoPlayer { router.difficulty = .easy }
                        }
                    } else if router.mode == .oneVsAi {
                        router.difficulty = router.difficulty.next()
                    } else {
                        activePicker = (.weapon, 1)
                    }
                } else {
                    activePicker = (.weapon, 0)
                }
            } label: {
                OutlinedArcadeText(text: label, size: max(10, h * 0.034))
                    .padding(.horizontal, 12)
                    .padding(.vertical, 5)
                    .background(Capsule().fill(pillColor).overlay(Capsule().stroke(DesignTokens.Colors.navyOutline, lineWidth: 2)))
            }

            Spacer()

            // Live stickman preview with head skin & colors; tapping opens weapon picker
            VStack(spacing: 2 * figScale) {
                if headStyle != "NONE" {
                    RoundedRectangle(cornerRadius: 3)
                        .fill(headStyle == "CROWN" || headStyle == "HALO" ? DesignTokens.Colors.tileYellow : Color(hex: accentHex))
                        .frame(width: 24 * figScale, height: 10 * figScale)
                        .overlay(RoundedRectangle(cornerRadius: 3).stroke(DesignTokens.Colors.navyOutline, lineWidth: 2))
                }
                Circle()
                    .fill(Color(hex: bodyHex))
                    .frame(width: 28 * figScale, height: 28 * figScale)
                    .overlay(Circle().stroke(DesignTokens.Colors.navyOutline, lineWidth: 2.5))
                RoundedRectangle(cornerRadius: 4)
                    .fill(Color(hex: bodyHex))
                    .frame(width: 10 * figScale, height: 38 * figScale)
                    .overlay(RoundedRectangle(cornerRadius: 4).stroke(DesignTokens.Colors.navyOutline, lineWidth: 2))
                    .overlay(Rectangle().fill(Color(hex: accentHex)).frame(height: 6 * figScale))
                HStack(spacing: 14 * figScale) {
                    RoundedRectangle(cornerRadius: 4).fill(Color(hex: bodyHex)).frame(width: 8 * figScale, height: 30 * figScale).rotationEffect(.degrees(16))
                    RoundedRectangle(cornerRadius: 4).fill(Color(hex: bodyHex)).frame(width: 8 * figScale, height: 30 * figScale).rotationEffect(.degrees(-16))
                }
            }
            .contentShape(Rectangle())
            .onTapGesture {
                if !hideWeapons { activePicker = (.weapon, playerIdx) }
            }

            Spacer()

            let wpnId = (playerIdx == 0) ? router.p1WeaponId : router.p2WeaponId
            let wpnName = router.config.weapons.first(where: { $0.id == wpnId })?.name ?? wpnId.capitalized
            HStack(spacing: 5) {
                if !hideWeapons {
                    Button {
                        activePicker = (.weapon, playerIdx)
                    } label: {
                        OutlinedArcadeText(text: wpnName, size: max(9, h * 0.030))
                            .lineLimit(1)
                            .padding(.horizontal, 8)
                            .padding(.vertical, 5)
                    }
                    .buttonStyle(ArcadeBevelTileStyle(fill: DesignTokens.Colors.pillBg, radius: 999))
                }
                Button {
                    if let randomWpn = router.config.weapons.randomElement() {
                        if playerIdx == 0 {
                            router.p1WeaponId = randomWpn.id
                            router.saveManager.setLastP1Weapon(randomWpn.id)
                        } else {
                            router.p2WeaponId = randomWpn.id
                            router.saveManager.setLastP2Weapon(randomWpn.id)
                        }
                    }
                } label: {
                    Image(systemName: "dice.fill")
                        .font(.system(size: max(11, h * 0.034)))
                        .foregroundColor(.white)
                        .padding(.horizontal, 8)
                        .padding(.vertical, 5)
                }
                .buttonStyle(ArcadeBevelTileStyle(fill: DesignTokens.Colors.tileSlate, radius: 999))
            }
        }
    }

    private func diamondColumn(playerIdx: Int, h: CGFloat) -> some View {
        let diaSz = max(24, h * 0.095)
        return VStack(spacing: h * 0.038) {
            if !hideWeapons {
                diamondBtn("wand.and.stars", label: "weapon", size: diaSz) { activePicker = (.weapon, playerIdx) }
            }
            diamondBtn("crown.fill", label: "skin", size: diaSz) { activePicker = (.head, playerIdx) }
            diamondBtn("paintpalette.fill", label: "color 1", size: diaSz) { activePicker = (.color1, playerIdx) }
            diamondBtn("paintbrush.fill", label: "color 2", size: diaSz) { activePicker = (.color2, playerIdx) }
        }
    }

    private func diamondBtn(_ icon: String, label: String, size: CGFloat, action: @escaping () -> Void) -> some View {
        Button {
            router.audioManager.playSfx("ui_click")
            action()
        } label: {
            VStack(spacing: 2) {
                Image(systemName: icon)
                    .font(.system(size: size * 0.42, weight: .bold))
                    .foregroundColor(.white)
                    .frame(width: size, height: size)
                    .background(
                        RoundedRectangle(cornerRadius: 7)
                            .fill(DesignTokens.Colors.tileSlate)
                            .overlay(RoundedRectangle(cornerRadius: 7).stroke(DesignTokens.Colors.navyOutline, lineWidth: 2))
                            .rotationEffect(.degrees(45))
                    )
                OutlinedArcadeText(text: label, size: max(8, size * 0.28))
            }
        }
    }

    private func cornerButton(_ icon: String, size: CGFloat, action: @escaping () -> Void) -> some View {
        let clamped = max(30, size)
        return Button {
            router.audioManager.playSfx("ui_click")
            action()
        } label: {
            Image(systemName: icon)
                .font(.system(size: clamped * 0.50, weight: .bold))
                .foregroundColor(DesignTokens.Colors.topBar)
                .frame(width: clamped, height: clamped)
                .background(RoundedRectangle(cornerRadius: 10).fill(.white).overlay(RoundedRectangle(cornerRadius: 10).stroke(DesignTokens.Colors.navyOutline, lineWidth: 2.5)))
        }
    }
}
