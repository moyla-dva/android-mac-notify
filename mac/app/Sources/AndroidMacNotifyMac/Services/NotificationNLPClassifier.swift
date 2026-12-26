import Foundation
import NaturalLanguage

/// Focused notification category aligned with the verification-code-only relay model.
enum NotificationCategory: String, Codable, Sendable {
    case verificationCode = "verification_code"
    case normal = "normal"
}

/// Delegates verification-code classification directly to `VerificationCodeExtractor`
/// so extraction and routing never drift out of sync.
final class NotificationNLPClassifier: @unchecked Sendable {
    static let shared = NotificationNLPClassifier()

    private let classifierModel: NLModel?

    private init() {
        if let modelURL = Bundle.main.url(forResource: "NotificationIntentClassifier", withExtension: "mlmodelc") {
            self.classifierModel = try? NLModel(contentsOf: modelURL)
        } else {
            self.classifierModel = nil
        }
    }

    func classify(title: String, text: String, appName: String) -> NotificationCategory {
        let combined = "\(appName) \(title) \(text)".trimmingCharacters(in: .whitespacesAndNewlines)
        guard !combined.isEmpty else {
            return .normal
        }

        if VerificationCodeExtractor.extract(from: title, text: text, appName: appName) != nil {
            return .verificationCode
        }

        if let model = classifierModel,
           let predictedLabel = model.predictedLabel(for: combined),
           let category = NotificationCategory(rawValue: predictedLabel) {
            return category
        }

        return .normal
    }

    func extractEntities(from text: String) -> [String: String] {
        let tagger = NLTagger(tagSchemes: [.nameType])
        tagger.string = text
        let options: NLTagger.Options = [.omitWhitespace, .omitPunctuation, .joinNames]

        var results: [String: String] = [:]
        tagger.enumerateTags(in: text.startIndex..<text.endIndex, unit: .word, scheme: .nameType, options: options) { tag, tokenRange in
            guard let tag else { return true }
            let value = String(text[tokenRange])
            switch tag {
            case .personalName:
                results["person"] = value
            case .placeName:
                results["location"] = value
            case .organizationName:
                results["organization"] = value
            default:
                break
            }
            return true
        }
        return results
    }
}
