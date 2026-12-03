// Mirrors: core/src/main/kotlin/com/stickclasharena/ui/design/DesignTokens.kt
//           core/src/main/kotlin/com/stickclasharena/ui/design/DesignComponents.kt

import SwiftUI

enum DesignTokens {
    enum Colors {
        static let bgTop = Color(hex: "#1866B8")
        static let bgBottom = Color(hex: "#0A356B")
        static let topBar = Color(hex: "#0D4C8F")
        static let navyOutline = Color(hex: "#0A1526")
        static let pillBg = Color(hex: "#0D1B33")
        static let cardBody = Color(hex: "#5496E8")
        static let textWhite = Color.white
        static let textMuted = Color(hex: "#B8CCE6")

        static let tileBlue = Color(hex: "#2688F5")
        static let tileGreen = Color(hex: "#42C438")
        static let tileYellow = Color(hex: "#F2C21B")
        static let tileRed = Color(hex: "#C93A2B")
        static let tileBoss = Color(hex: "#7D2018")
        static let tileSurvival = Color(hex: "#19202B")
        static let tileOrange = Color(hex: "#ED7628")
        static let tileSlate = Color(hex: "#28374E")
        static let badgeNew = Color(hex: "#E53935")
        static let badgeHex = Color(hex: "#26A6F5")

        static func bevel(for hex: String) -> Color {
            Color(hex: hex).darker(by: 0.40)
        }
    }

    enum Radii {
        static let button: CGFloat = 14
        static let card: CGFloat = 12
        static let pill: CGFloat = 999
    }

    enum Spacing {
        static let xs: CGFloat = 4
        static let sm: CGFloat = 8
        static let md: CGFloat = 12
        static let lg: CGFloat = 16
        static let xl: CGFloat = 24
        static let xxl: CGFloat = 32
    }

    enum Elevation {
        static let bevelDepth: CGFloat = 6
        static let pressOffset: CGFloat = 4
        static let pressScale: CGFloat = 0.96
    }

    enum Motion {
        static let transitionSeconds: Double = 0.22
        static let pressSeconds: Double = 0.08
    }
}

extension Color {
    init(hex: String) {
        let cleaned = hex.trimmingCharacters(in: CharacterSet.alphanumerics.inverted)
        var int: UInt64 = 0
        Scanner(string: cleaned).scanHexInt64(&int)
        let a, r, g, b: UInt64
        switch cleaned.count {
        case 6:
            (a, r, g, b) = (255, (int >> 16) & 0xFF, (int >> 8) & 0xFF, int & 0xFF)
        case 8:
            (a, r, g, b) = ((int >> 24) & 0xFF, (int >> 16) & 0xFF, (int >> 8) & 0xFF, int & 0xFF)
        default:
            (a, r, g, b) = (255, 255, 255, 255)
        }
        self.init(
            .sRGB,
            red: Double(r) / 255.0,
            green: Double(g) / 255.0,
            blue: Double(b) / 255.0,
            opacity: Double(a) / 255.0
        )
    }

    func darker(by factor: Double) -> Color {
        let ui = UIColor(self)
        var r: CGFloat = 0, g: CGFloat = 0, b: CGFloat = 0, a: CGFloat = 0
        ui.getRed(&r, green: &g, blue: &b, alpha: &a)
        let m = max(0, 1.0 - factor)
        return Color(red: Double(r) * m, green: Double(g) * m, blue: Double(b) * m, opacity: Double(a))
    }
}

struct OutlinedArcadeText: View {
    let text: String
    var size: CGFloat = 16
    var color: Color = .white

    var body: some View {
        Text(text)
            .font(.system(size: size, weight: .heavy, design: .rounded))
            .foregroundColor(color)
            .shadow(color: DesignTokens.Colors.navyOutline, radius: 0, x: 1.5, y: 1.5)
            .shadow(color: DesignTokens.Colors.navyOutline, radius: 0, x: -1.5, y: -1.5)
            .shadow(color: DesignTokens.Colors.navyOutline, radius: 0, x: 1.5, y: -1.5)
            .shadow(color: DesignTokens.Colors.navyOutline, radius: 0, x: -1.5, y: 1.5)
            .shadow(color: .black.opacity(0.45), radius: 1, x: 2, y: 2)
    }
}

struct ArcadeBevelTileStyle: ButtonStyle {
    let fill: Color
    var radius: CGFloat = DesignTokens.Radii.button

    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .background(
                ZStack {
                    RoundedRectangle(cornerRadius: radius)
                        .fill(DesignTokens.Colors.navyOutline)
                        .offset(y: configuration.isPressed ? 2 : DesignTokens.Elevation.bevelDepth)
                    RoundedRectangle(cornerRadius: radius)
                        .fill(fill.darker(by: 0.35))
                        .offset(y: configuration.isPressed ? 1 : DesignTokens.Elevation.bevelDepth - 2)
                    RoundedRectangle(cornerRadius: radius)
                        .fill(fill)
                        .overlay(
                            RoundedRectangle(cornerRadius: radius)
                                .stroke(DesignTokens.Colors.navyOutline, lineWidth: 2.5)
                        )
                }
            )
            .scaleEffect(configuration.isPressed ? DesignTokens.Elevation.pressScale : 1.0)
            .offset(y: configuration.isPressed ? DesignTokens.Elevation.pressOffset : 0)
            .animation(.easeOut(duration: DesignTokens.Motion.pressSeconds), value: configuration.isPressed)
    }
}
