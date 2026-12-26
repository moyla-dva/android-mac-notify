import SwiftUI

enum RelayMacTheme {
    // Surfaces (single warm charcoal hue stepped gently by lightness)
    static let window = Color(red: 0.039, green: 0.039, blue: 0.039)        // #0A0A0A
    static let surface = Color(red: 0.067, green: 0.067, blue: 0.067)       // #111111
    static let sidebar = Color(red: 0.075, green: 0.075, blue: 0.075)       // #131313
    static let surfaceRaised = Color(red: 0.094, green: 0.094, blue: 0.094) // #181818
    static let surfaceMuted = Color(red: 0.125, green: 0.125, blue: 0.125)  // #202020
    static let selected = Color(red: 0.140, green: 0.140, blue: 0.140)
    static let hoverFill = Color.white.opacity(0.06)

    // Hairline borders (borders-only depth strategy)
    static let border = Color.white.opacity(0.08)
    static let borderStrong = Color.white.opacity(0.14)

    // Four-tier text hierarchy
    static let primaryText = Color(red: 0.941, green: 0.929, blue: 0.910)   // #F0EDE8
    static let secondaryText = Color(red: 0.639, green: 0.608, blue: 0.576) // #A39B93
    static let mutedText = Color(red: 0.404, green: 0.384, blue: 0.361)     // #67625C

    // Semantic accents (~10% visual budget)
    static let accent = Color(red: 0.204, green: 0.827, blue: 0.600)        // #34D399
    static let success = Color(red: 0.204, green: 0.827, blue: 0.600)
    static let action = Color(red: 0.376, green: 0.647, blue: 0.980)        // #60A5FA
    static let warning = Color(red: 0.984, green: 0.749, blue: 0.141)       // #FBBF24
    static let warningMuted = warning.opacity(0.14)
    static let danger = Color(red: 0.973, green: 0.443, blue: 0.443)        // #F87171
    static let dangerMuted = danger.opacity(0.14)
    static let primaryButtonBackground = Color(red: 0.961, green: 0.957, blue: 0.941) // #F5F4F0
    static let primaryButtonInk = Color(red: 0.051, green: 0.055, blue: 0.063)        // #0D0E10

    // 4px spacing scale
    static let space1: CGFloat = 4
    static let space2: CGFloat = 8
    static let space3: CGFloat = 12
    static let space4: CGFloat = 16

    // Concentric radius scale
    static let radiusSM: CGFloat = 6
    static let radiusMD: CGFloat = 8
    static let radiusLG: CGFloat = 12
}

/// Reusable tactile cell button style for menu bar card actions with hover + press feedback.
struct RelayInteractiveCellButtonStyle: ButtonStyle {
    var hoverColor: Color = RelayMacTheme.hoverFill

    func makeBody(configuration: Configuration) -> some View {
        HoverableCellBody(configuration: configuration, hoverColor: hoverColor)
    }

    private struct HoverableCellBody: View {
        let configuration: Configuration
        let hoverColor: Color
        @State private var isHovered = false

        var body: some View {
            configuration.label
                .contentShape(Rectangle())
                .background(
                    configuration.isPressed
                        ? hoverColor.opacity(1.5)
                        : (isHovered ? hoverColor : Color.clear)
                )
                .scaleEffect(configuration.isPressed ? 0.98 : 1.0)
                .animation(.easeOut(duration: 0.12), value: configuration.isPressed)
                .animation(.easeOut(duration: 0.12), value: isHovered)
                .onHover { isHovered = $0 }
        }
    }
}

/// Reusable compact footer / inline utility button with hover fill and tactile press.
struct RelayFooterButtonStyle: ButtonStyle {
    var foreground: Color = RelayMacTheme.secondaryText

    func makeBody(configuration: Configuration) -> some View {
        HoverableFooterBody(configuration: configuration, foreground: foreground)
    }

    private struct HoverableFooterBody: View {
        let configuration: Configuration
        let foreground: Color
        @State private var isHovered = false

        var body: some View {
            configuration.label
                .foregroundStyle(isHovered ? RelayMacTheme.primaryText : foreground)
                .padding(.horizontal, RelayMacTheme.space2)
                .padding(.vertical, RelayMacTheme.space1)
                .background(
                    RoundedRectangle(cornerRadius: RelayMacTheme.radiusSM)
                        .fill(isHovered ? RelayMacTheme.hoverFill : Color.clear)
                )
                .scaleEffect(configuration.isPressed ? 0.97 : 1.0)
                .animation(.easeOut(duration: 0.12), value: configuration.isPressed)
                .animation(.easeOut(duration: 0.12), value: isHovered)
                .onHover { isHovered = $0 }
        }
    }
}
