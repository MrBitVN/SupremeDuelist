// Mirrors: core/src/main/kotlin/com/stickclasharena/ui/MenuOverlay.kt (AppScreen.SETTINGS)

import SwiftUI

struct SettingsView: View {
    @EnvironmentObject var router: AppRouter
    @State private var resetConfirmPending = false
    @State private var noticeText: String? = nil

    var body: some View {
        ZStack {
            LinearGradient(
                colors: [DesignTokens.Colors.bgTop, DesignTokens.Colors.bgBottom],
                startPoint: .top,
                endPoint: .bottom
            ).ignoresSafeArea()

            VStack(spacing: 14) {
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
                    OutlinedArcadeText(text: "SETTINGS", size: 24)
                    Spacer()
                    Spacer().frame(width: 72)
                }
                .padding(.horizontal, 24)

                HStack(spacing: 24) {
                    VStack(spacing: 10) {
                        toggleRow("Sound FX", value: router.saveManager.sfxEnabled) {
                            router.saveManager.setSfxEnabled(!router.saveManager.sfxEnabled)
                        }
                        toggleRow("Music", value: router.saveManager.musicEnabled) {
                            router.saveManager.setMusicEnabled(!router.saveManager.musicEnabled)
                            router.audioManager.updateMusicState()
                        }
                        toggleRow("Vibration", value: router.saveManager.vibrationEnabled) {
                            router.saveManager.setVibrationEnabled(!router.saveManager.vibrationEnabled)
                        }
                        toggleRow("Left-Handed Controls", value: router.saveManager.leftHanded) {
                            router.saveManager.setLeftHanded(!router.saveManager.leftHanded)
                        }
                    }
                    VStack(spacing: 10) {
                        toggleRow("Color-Safe Bars", value: router.saveManager.colorSafeBars) {
                            router.saveManager.setColorSafeBars(!router.saveManager.colorSafeBars)
                        }
                        toggleRow("Show FPS", value: router.saveManager.showFps) {
                            router.saveManager.setShowFps(!router.saveManager.showFps)
                        }
                        Button {
                            router.monetization.restorePurchases()
                            noticeText = router.monetization.lastNotice ?? "Restore requested..."
                        } label: {
                            OutlinedArcadeText(text: "Restore Purchases", size: 14)
                                .frame(width: 240, height: 40)
                        }
                        .buttonStyle(ArcadeBevelTileStyle(fill: DesignTokens.Colors.tileBlue))

                        Button {
                            if !resetConfirmPending {
                                resetConfirmPending = true
                                noticeText = "Tap Reset Progress again to confirm!"
                            } else {
                                resetConfirmPending = false
                                router.saveManager.resetProgress()
                                noticeText = "Progress Reset."
                            }
                        } label: {
                            OutlinedArcadeText(text: resetConfirmPending ? "Confirm Reset!" : "Reset Progress", size: 14)
                                .frame(width: 240, height: 40)
                        }
                        .buttonStyle(ArcadeBevelTileStyle(fill: DesignTokens.Colors.tileRed))
                    }
                }

                if let msg = noticeText {
                    OutlinedArcadeText(text: msg, size: 14)
                }
                Spacer()
            }
            .padding(.top, 14)
        }
    }

    private func toggleRow(_ label: String, value: Bool, action: @escaping () -> Void) -> some View {
        Button {
            router.audioManager.playSfx("ui_click")
            action()
        } label: {
            HStack {
                OutlinedArcadeText(text: label, size: 14)
                Spacer()
                OutlinedArcadeText(text: value ? "ON" : "OFF", size: 14)
            }
            .padding(.horizontal, 14)
            .frame(width: 260, height: 40)
        }
        .buttonStyle(ArcadeBevelTileStyle(fill: value ? DesignTokens.Colors.tileGreen : DesignTokens.Colors.tileSlate))
    }
}
