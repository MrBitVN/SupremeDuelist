// Mirrors: core/src/main/kotlin/com/stickclasharena/ui/MapEditorOverlay.kt

import SwiftUI

enum EditorTool: String, CaseIterable {
    case platform = "Platform"
    case movingBlock = "Moving Block"
    case portal = "Portal Pair"
    case laser = "Laser"
    case dirBlock = "Dir Block"
    case bounce = "Bounce Pad"

    func next() -> EditorTool {
        let all = Self.allCases
        return all[((all.firstIndex(of: self) ?? 0) + 1) % all.count]
    }
}

struct PlacedEditorItem: Identifiable {
    let id = UUID()
    let tool: EditorTool
    let xNorm: CGFloat
    let yNorm: CGFloat
}

struct MapEditorView: View {
    @EnvironmentObject var router: AppRouter
    @State private var activeTool: EditorTool = .platform
    @State private var placed: [PlacedEditorItem] = []

    var body: some View {
        ZStack {
            LinearGradient(
                colors: [DesignTokens.Colors.bgTop, DesignTokens.Colors.bgBottom],
                startPoint: .top,
                endPoint: .bottom
            ).ignoresSafeArea()

            VStack(spacing: 10) {
                HStack(spacing: 10) {
                    Button("Back") { router.screen = .mainMenu }
                        .buttonStyle(ArcadeBevelTileStyle(fill: DesignTokens.Colors.tileSlate))
                        .frame(width: 84, height: 38)

                    Button("Tool: \(activeTool.rawValue)") { activeTool = activeTool.next() }
                        .buttonStyle(ArcadeBevelTileStyle(fill: DesignTokens.Colors.tileBlue))
                        .frame(width: 190, height: 38)

                    Button("Clear") { placed.removeAll() }
                        .buttonStyle(ArcadeBevelTileStyle(fill: DesignTokens.Colors.tileRed))
                        .frame(width: 84, height: 38)

                    Spacer()

                    Button("Play") {
                        let plats = [PlatformCfg(x: 0, y: -2.4, width: 18, height: 1.1, oneWay: false)] +
                            placed.filter { $0.tool == .platform || $0.tool == .movingBlock || $0.tool == .dirBlock }.map {
                                PlatformCfg(x: Double(($0.xNorm - 0.5) * 18), y: Double((0.5 - $0.yNorm) * 10), width: 3.2, height: 0.6, oneWay: false)
                            }
                        router.customEditorMap = MapCfg(
                            id: "custom_editor_map",
                            name: "Custom Map",
                            theme: "dojo",
                            platforms: plats,
                            hazards: nil,
                            bouncePads: nil,
                            portals: nil
                        )
                        router.mode = .oneVsAi
                        router.screen = .inGame
                    }
                    .buttonStyle(ArcadeBevelTileStyle(fill: DesignTokens.Colors.tileGreen))
                    .frame(width: 96, height: 38)
                }
                .foregroundColor(.white)
                .font(.subheadline.bold())
                .padding(.horizontal, 16)

                GeometryReader { geo in
                    ZStack {
                        RoundedRectangle(cornerRadius: 12)
                            .fill(DesignTokens.Colors.pillBg)
                            .overlay(RoundedRectangle(cornerRadius: 12).stroke(DesignTokens.Colors.navyOutline, lineWidth: 2.5))

                        // Base floor
                        RoundedRectangle(cornerRadius: 4)
                            .fill(DesignTokens.Colors.tileSlate)
                            .frame(width: geo.size.width * 0.72, height: 18)
                            .position(x: geo.size.width * 0.5, y: geo.size.height * 0.82)

                        ForEach(placed) { item in
                            RoundedRectangle(cornerRadius: 4)
                                .fill(colorFor(item.tool))
                                .frame(width: 64, height: 18)
                                .overlay(Text(item.tool.rawValue.prefix(4)).font(.caption2.bold()).foregroundColor(.white))
                                .position(x: item.xNorm * geo.size.width, y: item.yNorm * geo.size.height)
                        }
                    }
                    .contentShape(Rectangle())
                    .gesture(
                        DragGesture(minimumDistance: 0)
                            .onEnded { value in
                                let nx = min(0.95, max(0.05, value.location.x / geo.size.width))
                                let ny = min(0.92, max(0.08, value.location.y / geo.size.height))
                                placed.append(PlacedEditorItem(tool: activeTool, xNorm: nx, yNorm: ny))
                            }
                    )
                }
                .padding(.horizontal, 16)
                .padding(.bottom, 12)
            }
            .padding(.top, 10)
        }
    }

    private func colorFor(_ tool: EditorTool) -> Color {
        switch tool {
        case .platform: return DesignTokens.Colors.tileSlate
        case .movingBlock: return DesignTokens.Colors.tileBlue
        case .portal: return .purple
        case .laser: return DesignTokens.Colors.tileRed
        case .dirBlock: return DesignTokens.Colors.tileOrange
        case .bounce: return DesignTokens.Colors.tileGreen
        }
    }
}
