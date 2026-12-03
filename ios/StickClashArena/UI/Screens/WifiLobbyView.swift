// Mirrors: core/src/main/kotlin/com/stickclasharena/ui/MenuOverlay.kt (AppScreen.WIFI_LOBBY)

import SwiftUI

struct WifiLobbyView: View {
    @EnvironmentObject var router: AppRouter
    @State private var hostIp: String = "192.168.1.2"

    var body: some View {
        ZStack {
            LinearGradient(
                colors: [DesignTokens.Colors.bgTop, DesignTokens.Colors.bgBottom],
                startPoint: .top,
                endPoint: .bottom
            ).ignoresSafeArea()

            VStack(spacing: 16) {
                HStack {
                    Button("Back") {
                        router.wifiLan.stop()
                        router.screen = .preMatch
                    }
                    .buttonStyle(ArcadeBevelTileStyle(fill: DesignTokens.Colors.tileSlate))
                    .frame(width: 90, height: 38)
                    .foregroundColor(.white)

                    Spacer()
                    OutlinedArcadeText(text: "WIFI / LAN LOBBY", size: 22)
                    Spacer()
                    Spacer().frame(width: 90)
                }
                .padding(.horizontal, 24)

                OutlinedArcadeText(text: "Status: \(router.wifiLan.statusText)", size: 15)

                HStack(spacing: 14) {
                    Button("Host Room") {
                        router.wifiLan.hostRoom()
                    }
                    .buttonStyle(ArcadeBevelTileStyle(fill: DesignTokens.Colors.tileBlue))
                    .frame(width: 150, height: 44)

                    TextField("Host IP", text: $hostIp)
                        .textFieldStyle(.roundedBorder)
                        .frame(width: 170)

                    Button("Join Room") {
                        router.wifiLan.joinRoom(hostIp: hostIp)
                    }
                    .buttonStyle(ArcadeBevelTileStyle(fill: DesignTokens.Colors.tileGreen))
                    .frame(width: 150, height: 44)
                }
                .foregroundColor(.white)
                .font(.headline)

                Button {
                    router.mode = .twoPlayerLocal
                    router.screen = .inGame
                } label: {
                    OutlinedArcadeText(text: "START MATCH", size: 18)
                        .frame(width: 190, height: 46)
                }
                .buttonStyle(ArcadeBevelTileStyle(fill: DesignTokens.Colors.tileYellow))

                Spacer()
            }
            .padding(.top, 16)
        }
    }
}
