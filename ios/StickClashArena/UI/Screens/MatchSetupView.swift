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
        ZStack {
            LinearGradient(
                colors: [DesignTokens.Colors.bgTop, DesignTokens.Colors.bgBottom],
                startPoint: .top,
                endPoint: .bottom
            ).ignoresSafeArea()

            HStack(spacing: 12) {
                // Left column: Home + P1 diamonds
                VStack(spacing: 12) {
                    cornerButton("house.fill") { router.screen = .mainMenu }
                    Spacer()
                    diamondColumn(playerIdx: 0)
                    Spacer()
                }

                // P1 Preview
                fighterColumn(playerIdx: 0, label: "Player", pillColor: Color(hex: "#1CE8FF"), bodyHex: router.p1ColorHex)

                Spacer()

                // Center Column: Map Card, Sports/WiFi/Handedness toggles, GO!
                centerColumn

                Spacer()

                // P2 Preview
                fighterColumn(
                    playerIdx: 1,
                    label: (router.mode == .oneVsAi || (isSports && !router.sportsTwoPlayer)) ? router.difficulty.label : "Player 2",
                    pillColor: Color(hex: "#FFE824"),
                    bodyHex: router.p2ColorHex
                )

                // Right column: Settings + P2 diamonds
                VStack(spacing: 12) {
                    cornerButton("gearshape.fill") { router.screen = .settings }
                    Spacer()
                    diamondColumn(playerIdx: 1)
                    Spacer()
                }
            }
            .padding(.horizontal, 18)
            .padding(.vertical, 12)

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

    private var centerColumn: some View {
        VStack(spacing: 10) {
            let mapName = router.randomMapSelected ? "Random" : (router.config.maps.isEmpty ? "Dojo" : router.config.maps[router.selectedMapIdx % router.config.maps.count].name)
            HStack(spacing: 8) {
                Button("<") {
                    if isSports {
                        router.mode = (router.mode == .football) ? .basketball : .football
                    } else if router.randomMapSelected {
                        router.randomMapSelected = false
                    } else if !router.config.maps.isEmpty {
                        router.selectedMapIdx = (router.selectedMapIdx - 1 + router.config.maps.count) % router.config.maps.count
                    }
                }
                .font(.title2.bold())
                .foregroundColor(.white)

                Button {
                    activePicker = (.map, 0)
                } label: {
                    VStack(spacing: 4) {
                        OutlinedArcadeText(text: isSports ? router.mode.rawValue : "Map", size: 13)
                        RoundedRectangle(cornerRadius: 8)
                            .fill(DesignTokens.Colors.cardBody)
                            .frame(width: 140, height: 64)
                            .overlay(OutlinedArcadeText(text: isSports ? router.mode.rawValue : mapName, size: 14))
                    }
                    .padding(8)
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
                .font(.title2.bold())
                .foregroundColor(.white)
            }

            if isSports {
                Button {
                    router.sportsUnarmedOnly.toggle()
                } label: {
                    OutlinedArcadeText(text: router.sportsUnarmedOnly ? "No weapons" : "With weapons", size: 13)
                        .frame(width: 150, height: 30)
                }
                .buttonStyle(ArcadeBevelTileStyle(fill: router.sportsUnarmedOnly ? DesignTokens.Colors.tileSlate : DesignTokens.Colors.tileGreen, radius: 999))

                Button {
                    let nextDur = router.saveManager.sportsDurationSeconds == 60 ? 90 : (router.saveManager.sportsDurationSeconds == 90 ? 120 : 60)
                    let nextTgt = nextDur == 60 ? 3 : (nextDur == 90 ? 5 : 7)
                    router.saveManager.setSportsDurationAndTarget(seconds: nextDur, target: nextTgt)
                } label: {
                    OutlinedArcadeText(text: "\(router.saveManager.sportsDurationSeconds)s / \(router.saveManager.sportsTargetScore)pt", size: 12)
                        .frame(width: 150, height: 28)
                }
                .buttonStyle(ArcadeBevelTileStyle(fill: DesignTokens.Colors.tileBlue, radius: 999))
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
                    HStack(spacing: 6) {
                        if !unlocked { Image(systemName: "lock.fill").font(.caption).foregroundColor(.white) }
                        OutlinedArcadeText(text: "Play online on WiFi", size: 12)
                    }
                    .frame(width: 174, height: 32)
                }
                .buttonStyle(ArcadeBevelTileStyle(fill: unlocked ? DesignTokens.Colors.tileBlue : DesignTokens.Colors.tileSlate, radius: 999))
            }

            Button {
                router.saveManager.setShowHealthBars(!router.saveManager.showHealthBars)
            } label: {
                OutlinedArcadeText(text: router.saveManager.showHealthBars ? "Health Bar:on" : "Health Bar:off", size: 13)
                    .frame(width: 138, height: 28)
            }
            .buttonStyle(ArcadeBevelTileStyle(fill: router.saveManager.showHealthBars ? DesignTokens.Colors.tileRed : DesignTokens.Colors.tileSlate, radius: 999))

            Button {
                router.saveManager.setLeftHanded(!router.saveManager.leftHanded)
            } label: {
                OutlinedArcadeText(text: router.saveManager.leftHanded ? "Lefty" : "Righty", size: 13)
                    .frame(width: 112, height: 28)
            }
            .buttonStyle(ArcadeBevelTileStyle(fill: DesignTokens.Colors.pillBg, radius: 999))

            Button {
                router.audioManager.playSfx("ui_click")
                router.screen = .inGame
            } label: {
                OutlinedArcadeText(text: "GO!", size: 24)
                    .frame(width: 146, height: 50)
            }
            .buttonStyle(ArcadeBevelTileStyle(fill: DesignTokens.Colors.tileYellow))
        }
    }

    private func fighterColumn(playerIdx: Int, label: String, pillColor: Color, bodyHex: String) -> some View {
        VStack(spacing: 12) {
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
                    }
                }
            } label: {
                OutlinedArcadeText(text: label, size: 13)
                    .padding(.horizontal, 14)
                    .padding(.vertical, 6)
                    .background(Capsule().fill(pillColor).overlay(Capsule().stroke(DesignTokens.Colors.navyOutline, lineWidth: 2)))
            }

            Spacer()

            VStack(spacing: 3) {
                Circle()
                    .fill(Color(hex: bodyHex))
                    .frame(width: 30, height: 30)
                    .overlay(Circle().stroke(DesignTokens.Colors.navyOutline, lineWidth: 3))
                RoundedRectangle(cornerRadius: 4)
                    .fill(Color(hex: bodyHex))
                    .frame(width: 10, height: 42)
                    .overlay(RoundedRectangle(cornerRadius: 4).stroke(DesignTokens.Colors.navyOutline, lineWidth: 2))
                HStack(spacing: 14) {
                    RoundedRectangle(cornerRadius: 4).fill(Color(hex: bodyHex)).frame(width: 9, height: 34).rotationEffect(.degrees(16))
                    RoundedRectangle(cornerRadius: 4).fill(Color(hex: bodyHex)).frame(width: 9, height: 34).rotationEffect(.degrees(-16))
                }
            }

            Spacer()

            let wpnId = (playerIdx == 0) ? router.p1WeaponId : router.p2WeaponId
            let wpnName = router.config.weapons.first(where: { $0.id == wpnId })?.name ?? wpnId.capitalized
            HStack(spacing: 6) {
                if !hideWeapons {
                    Button {
                        activePicker = (.weapon, playerIdx)
                    } label: {
                        OutlinedArcadeText(text: wpnName, size: 11)
                            .lineLimit(1)
                            .padding(.horizontal, 10)
                            .padding(.vertical, 6)
                    }
                    .buttonStyle(ArcadeBevelTileStyle(fill: DesignTokens.Colors.pillBg, radius: 999))
                }
                Button {
                    if let randomColor = router.config.cosmetics.colors.randomElement() {
                        if playerIdx == 0 { router.p1ColorHex = randomColor.hex } else { router.p2ColorHex = randomColor.hex }
                    }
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
                    HStack(spacing: 4) {
                        Image(systemName: "dice.fill").foregroundColor(.white)
                        OutlinedArcadeText(text: "Random", size: 11)
                    }
                    .padding(.horizontal, 10)
                    .padding(.vertical, 6)
                }
                .buttonStyle(ArcadeBevelTileStyle(fill: DesignTokens.Colors.tileSlate, radius: 999))
            }
        }
    }

    private func diamondColumn(playerIdx: Int) -> some View {
        VStack(spacing: 12) {
            if !hideWeapons {
                diamondBtn("wand.and.stars", label: "weapon") { activePicker = (.weapon, playerIdx) }
            }
            diamondBtn("crown.fill", label: "head") { activePicker = (.head, playerIdx) }
            diamondBtn("paintpalette.fill", label: "color 1") { activePicker = (.color1, playerIdx) }
            diamondBtn("paintbrush.fill", label: "color 2") { activePicker = (.color2, playerIdx) }
        }
    }

    private func diamondBtn(_ icon: String, label: String, action: @escaping () -> Void) -> some View {
        Button {
            router.audioManager.playSfx("ui_click")
            action()
        } label: {
            VStack(spacing: 2) {
                Image(systemName: icon)
                    .font(.system(size: 14, weight: .bold))
                    .foregroundColor(.white)
                    .frame(width: 34, height: 34)
                    .background(
                        RoundedRectangle(cornerRadius: 7)
                            .fill(DesignTokens.Colors.tileSlate)
                            .overlay(RoundedRectangle(cornerRadius: 7).stroke(DesignTokens.Colors.navyOutline, lineWidth: 2))
                            .rotationEffect(.degrees(45))
                    )
                OutlinedArcadeText(text: label, size: 10)
            }
        }
    }

    private func cornerButton(_ icon: String, action: @escaping () -> Void) -> some View {
        Button {
            router.audioManager.playSfx("ui_click")
            action()
        } label: {
            Image(systemName: icon)
                .font(.title3.bold())
                .foregroundColor(DesignTokens.Colors.topBar)
                .frame(width: 38, height: 38)
                .background(RoundedRectangle(cornerRadius: 10).fill(.white).overlay(RoundedRectangle(cornerRadius: 10).stroke(DesignTokens.Colors.navyOutline, lineWidth: 2.5)))
        }
    }
}
