import SwiftUI

struct MenuNotificationRow: View {
    let summary: LocalNotificationSummary
    @ObservedObject var appState: AppState
    var compact = false

    var body: some View {
        let presentation = NotificationActionPresentation(
            summary: summary,
            actions: actionCandidates
        )

        HStack(alignment: .top, spacing: 12) {
            MenuActionGlyph(
                label: glyphText,
                color: presentation.color,
                fill: glyphFill
            )

            VStack(alignment: .leading, spacing: 6) {
                Text(sourceLine)
                    .font(.caption2.monospaced())
                    .foregroundStyle(RelayMacTheme.secondaryText)
                    .lineLimit(1)

                actionContent(presentation: presentation)

                if !actionCandidates.isEmpty {
                    NotificationActionList(
                        summary: summary,
                        appState: appState,
                        compact: true,
                        hidingCompletedActions: false
                    )
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)

            Text(summary.receivedDate, style: .time)
                .font(.caption2.monospacedDigit())
                .foregroundStyle(RelayMacTheme.secondaryText)
                .padding(.top, 2)
        }
        .padding(.horizontal, 2)
        .padding(.vertical, 8)
    }

    @ViewBuilder
    private func actionContent(presentation: NotificationActionPresentation) -> some View {
        if let verificationCode = summary.verificationCode {
            Text("验证码 \(verificationCode)")
                .font(.callout.weight(.semibold))
                .foregroundStyle(RelayMacTheme.primaryText)
                .textSelection(.enabled)
                .lineLimit(1)
        } else {
            Text(primaryLine(presentation: presentation))
                .font(.callout.weight(.semibold))
                .foregroundStyle(primaryTone)
                .lineLimit(compact ? 1 : 2)
        }

        if let secondaryLine {
            Text(secondaryLine)
                .font(.caption2)
                .foregroundStyle(RelayMacTheme.secondaryText)
                .lineLimit(2)
        }
    }

    private var hidingCompletedActions: Bool {
        !compact
    }

    private var actionCandidates: [ActionCandidate] {
        appState.visibleActionCandidates(
            for: summary,
            hidingCompletedActions: hidingCompletedActions
        )
    }

    private var glyphText: String {
        if summary.verificationCode != nil {
            return "#"
        }
        if summary.ruleDecision.reasonCodes.contains("link_detected") {
            return "↗"
        }
        if summary.isSharedFileReceipt {
            return "F"
        }
        if summary.isLowValueHistoryOnly {
            return "·"
        }
        return "•"
    }

    private var glyphFill: Color {
        if summary.verificationCode != nil {
            return RelayMacTheme.warningMuted
        }
        if summary.ruleDecision.reasonCodes.contains("link_detected") {
            return RelayMacTheme.action.opacity(0.14)
        }
        if summary.isSharedFileReceipt {
            return RelayMacTheme.accent.opacity(0.14)
        }
        return RelayMacTheme.surfaceMuted
    }

    private var sourceLine: String {
        if let verificationSenderLabel = summary.verificationSenderLabel, !verificationSenderLabel.isEmpty {
            return "\(summary.displayAppName) · \(verificationSenderLabel)"
        }
        return presentationSourceLine
    }

    private var presentationSourceLine: String {
        let parts = summary.displaySourceTitle.split(separator: "·").map {
            $0.trimmingCharacters(in: .whitespacesAndNewlines)
        }
        guard parts.count >= 2 else {
            return summary.displaySourceTitle
        }
        return "\(parts[0]) · \(parts[1])"
    }

    private func primaryLine(presentation: NotificationActionPresentation) -> String {
        if summary.ruleDecision.reasonCodes.contains("link_detected") {
            return presentation.preview
        }
        if summary.isSharedFileReceipt {
            return summary.title
        }
        return presentation.title
    }

    private var secondaryLine: String? {
        if summary.verificationCode != nil {
            return summary.primaryPreview
        }
        if summary.ruleDecision.reasonCodes.contains("link_detected") {
            return nil
        }
        if summary.isSharedFileReceipt, let size = summary.sharedFileSizeText {
            return "\(summary.displayAppName) · 分享 · \(size)"
        }
        let preview = summary.primaryPreview.trimmingCharacters(in: .whitespacesAndNewlines)
        return preview.isEmpty ? nil : preview
    }

    private var primaryTone: Color {
        if summary.isLowValueHistoryOnly {
            return RelayMacTheme.secondaryText
        }
        return RelayMacTheme.primaryText
    }
}

struct MenuSharedFileDeliveryGroupRow: View {
    let group: SharedFileDeliveryGroup
    @ObservedObject var appState: AppState

    var body: some View {
        HStack(alignment: .top, spacing: 12) {
            MenuActionGlyph(
                label: "F",
                color: RelayMacTheme.accent,
                fill: RelayMacTheme.accent.opacity(0.14)
            )

            VStack(alignment: .leading, spacing: 6) {
                Text(titleText)
                    .font(.callout.weight(.semibold))
                    .lineLimit(1)
                Text(subtitleText)
                    .font(.caption)
                    .foregroundStyle(RelayMacTheme.secondaryText)
                    .lineLimit(2)
                    .truncationMode(.middle)

                if group.fileCount > 1 {
                    HStack(spacing: 6) {
                        Button("显示全部") {
                            appState.revealSharedFileDeliveryGroup(group)
                        }
                        .buttonStyle(AnyButtonStyle(MenuActionButtonStyle(tone: .green)))

                        Button("复制路径") {
                            appState.copySharedFileDeliveryGroupPaths(group)
                        }
                        .buttonStyle(AnyButtonStyle(MenuActionButtonStyle(tone: .ghost)))
                    }
                } else {
                    NotificationActionList(
                        summary: group.latestSummary,
                        appState: appState,
                        compact: true,
                        hidingCompletedActions: false
                    )
                }
            }

            Spacer(minLength: 0)

            Text(group.receivedDate, style: .time)
                .font(.caption2.monospacedDigit())
                .foregroundStyle(RelayMacTheme.secondaryText)
        }
        .padding(.horizontal, 2)
        .padding(.vertical, 8)
    }

    private var titleText: String {
        if group.fileCount == 1 {
            return group.latestSummary.title
        }
        return "收到 \(group.fileCount) 个文件"
    }

    private var subtitleText: String {
        if group.fileCount == 1 {
            return group.latestSummary.primaryPreview
        }
        let previewNames = group.summaries
            .prefix(3)
            .map(\.title)
            .joined(separator: "、")
        let suffix = group.fileCount > 3 ? " 等" : ""
        return "\(previewNames)\(suffix)"
    }
}

struct MenuOutboundFileRow: View {
    let file: OutboundFileRecord

    var body: some View {
        HStack(alignment: .top, spacing: 12) {
            MenuActionGlyph(
                label: "↓",
                color: RelayMacTheme.accent,
                fill: RelayMacTheme.accent.opacity(0.14)
            )

            VStack(alignment: .leading, spacing: 4) {
                Text(file.fileName)
                    .font(.callout.weight(.semibold))
                    .lineLimit(1)
                    .truncationMode(.middle)
                Text("\(fileSizeLabel) · 等待手机接收")
                    .font(.caption)
                    .foregroundStyle(RelayMacTheme.secondaryText)
            }

            Spacer(minLength: 0)
        }
        .padding(.horizontal, 2)
        .padding(.vertical, 8)
    }

    private var fileSizeLabel: String {
        ByteCountFormatter.string(fromByteCount: file.size, countStyle: .file)
    }
}

struct MenuPairingRow: View {
    let request: PairingApprovalRequest
    @ObservedObject var appState: AppState

    var body: some View {
        HStack(alignment: .top, spacing: 12) {
            MenuActionGlyph(
                label: "?",
                color: RelayMacTheme.warning,
                fill: RelayMacTheme.warningMuted
            )

            VStack(alignment: .leading, spacing: 8) {
                Text(request.device.displayName)
                    .font(.callout.weight(.semibold))
                Text("这台手机请求开始接力。批准后会进入已信任设备。")
                    .font(.caption)
                    .foregroundStyle(RelayMacTheme.secondaryText)

                HStack(spacing: 6) {
                    Button("拒绝", role: .destructive) {
                        appState.rejectPairingRequest(request)
                    }
                    .buttonStyle(AnyButtonStyle(MenuActionButtonStyle(tone: .ghost)))

                    Button("允许") {
                        appState.approvePairingRequest(request)
                    }
                    .buttonStyle(AnyButtonStyle(MenuActionButtonStyle(tone: .green)))
                }
            }
        }
        .padding(.horizontal, 10)
        .padding(.vertical, 10)
        .background(RelayMacTheme.warningMuted, in: RoundedRectangle(cornerRadius: 8))
        .overlay(
            RoundedRectangle(cornerRadius: 8)
                .stroke(RelayMacTheme.warning.opacity(0.18), lineWidth: 1)
        )
    }
}

private struct MenuActionGlyph: View {
    let label: String
    let color: Color
    let fill: Color

    var body: some View {
        Text(label)
            .font(.caption.weight(.bold))
            .foregroundStyle(color)
            .frame(width: 26, height: 26)
            .background(fill, in: RoundedRectangle(cornerRadius: 8))
            .overlay(
                RoundedRectangle(cornerRadius: 8)
                    .stroke(color.opacity(0.2), lineWidth: 1)
            )
    }
}
