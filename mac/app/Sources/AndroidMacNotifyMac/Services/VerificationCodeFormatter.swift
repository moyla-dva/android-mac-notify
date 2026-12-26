import Foundation

/// Formats verification codes with clean visual grouping for 2-second scanning
/// (e.g. "727520" -> "727 520") while keeping clipboard values unspaced.
enum VerificationCodeFormatter {
    static func groupedDisplay(_ rawCode: String) -> String {
        let trimmed = rawCode.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else {
            return trimmed
        }

        let isAllDigits = trimmed.allSatisfy(\.isNumber)
        guard isAllDigits else {
            return trimmed
        }

        switch trimmed.count {
        case 6:
            let mid = trimmed.index(trimmed.startIndex, offsetBy: 3)
            return "\(trimmed[..<mid]) \(trimmed[mid...])"
        case 8:
            let mid = trimmed.index(trimmed.startIndex, offsetBy: 4)
            return "\(trimmed[..<mid]) \(trimmed[mid...])"
        default:
            return trimmed
        }
    }
}
