import SwiftUI

struct NotificationActionPresentation {
    let title: String
    let subtitle: String
    let preview: String
    let systemImage: String
    let color: Color

    init(summary: LocalNotificationSummary, actions: [ActionCandidate]) {
        if summary.verificationCode != nil {
            let sender = summary.verificationSenderLabel?.trimmingCharacters(in: .whitespacesAndNewlines)
            let subtitle = [summary.displayAppName, sender].compactMap { value -> String? in
                guard let value, !value.isEmpty else {
                    return nil
                }
                return value
            }.joined(separator: " · ")

            self.title = "复制验证码"
            self.subtitle = subtitle.isEmpty ? summary.displaySourceTitle : subtitle
            self.preview = Self.compactedPreview(for: summary)
            self.systemImage = "number.square"
            self.color = RelayMacTheme.warning
            return
        }

        let linkActions = actions.filter { $0.kind == .openLink }
        if let firstLink = linkActions.first {
            let linkLabel = Self.displayHostForLedger(from: firstLink.linkURLString)
                ?? firstLink.linkURLString
                ?? "检测到链接"

            self.title = linkActions.count > 1 ? "打开 \(linkActions.count) 个链接" : "打开链接"
            self.subtitle = summary.displaySourceTitle
            self.preview = linkLabel
            self.systemImage = "safari"
            self.color = RelayMacTheme.action
            return
        }

        if actions.contains(where: { $0.kind == .copyText }) {
            self.title = "复制文本"
            self.subtitle = summary.displaySourceTitle
            self.preview = Self.compactedPreview(for: summary)
            self.systemImage = "text.quote"
            self.color = RelayMacTheme.action
            return
        }

        if actions.contains(where: { $0.kind == .openFile || $0.kind == .revealFile || $0.kind == .copyFilePath }) {
            self.title = "处理文件"
            self.subtitle = summary.displaySourceTitle
            self.preview = Self.compactedPreview(for: summary)
            self.systemImage = "doc"
            self.color = RelayMacTheme.accent
            return
        }

        self.title = "处理通知"
        self.subtitle = summary.displaySourceTitle
        self.preview = Self.compactedPreview(for: summary)
        self.systemImage = "bolt"
        self.color = RelayMacTheme.secondaryText
    }

    private static func compactedPreview(for summary: LocalNotificationSummary) -> String {
        let joined = summary.primaryPreview
            .components(separatedBy: .newlines)
            .map { $0.trimmingCharacters(in: .whitespacesAndNewlines) }
            .filter { !$0.isEmpty }
            .joined(separator: " ")

        let preview = joined.isEmpty ? "无标题内容" : joined
        guard preview.count > 96 else {
            return preview
        }
        let end = preview.index(preview.startIndex, offsetBy: 96)
        return "\(preview[..<end])..."
    }

    static func displayHostForLedger(from rawURL: String?) -> String? {
        guard let rawURL, !rawURL.isEmpty else {
            return nil
        }

        let normalized = rawURL.contains("://") ? rawURL : "https://\(rawURL)"
        guard let host = URL(string: normalized)?.host else {
            return nil
        }
        return host
    }
}
