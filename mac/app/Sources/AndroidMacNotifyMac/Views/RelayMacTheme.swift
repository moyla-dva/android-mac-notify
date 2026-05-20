import SwiftUI

enum RelayMacTheme {
    static let window = Color(red: 0.038, green: 0.038, blue: 0.038)
    static let sidebar = Color(red: 0.090, green: 0.090, blue: 0.090)
    static let surface = Color(red: 0.066, green: 0.066, blue: 0.066)
    static let surfaceRaised = Color(red: 0.094, green: 0.094, blue: 0.094)
    static let surfaceMuted = Color(red: 0.125, green: 0.125, blue: 0.125)
    static let selected = Color(red: 0.135, green: 0.135, blue: 0.135)
    static let border = Color.white.opacity(0.08)
    static let borderStrong = Color.white.opacity(0.14)
    static let primaryText = Color(red: 0.945, green: 0.933, blue: 0.910)
    static let secondaryText = Color(red: 0.640, green: 0.610, blue: 0.575)
    static let mutedText = Color(red: 0.405, green: 0.386, blue: 0.360)
    static let accent = Color(red: 0.290, green: 0.871, blue: 0.502)
    static let success = Color(red: 0.290, green: 0.871, blue: 0.502)
    static let action = Color(red: 0.376, green: 0.647, blue: 0.980)
    static let warning = Color(red: 0.984, green: 0.749, blue: 0.141)
    static let warningMuted = warning.opacity(0.14)
    static let danger = Color(red: 0.973, green: 0.443, blue: 0.443)
    static let dangerMuted = danger.opacity(0.14)
}
