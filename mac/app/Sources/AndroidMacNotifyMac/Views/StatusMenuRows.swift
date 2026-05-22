import SwiftUI

struct MenuNotificationRow: View {
    let summary: LocalNotificationSummary
    @ObservedObject var appState: AppState
    var compact = false

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            HStack {
                Text(cardCategoryText)
                    .font(.system(size: 9, weight: .bold, design: .monospaced))
                    .foregroundStyle(RelayMacTheme.mutedText)
                Spacer()
                Text(summary.receivedRelativeText)
                    .font(.system(size: 9, design: .monospaced))
                    .foregroundStyle(RelayMacTheme.mutedText)
            }
            .padding(.horizontal, 12)
            .padding(.top, 10)
            .padding(.bottom, 6)

            VStack(alignment: .leading, spacing: 4) {
                Text(summary.title)
                    .font(.system(size: 12, weight: .bold))
                    .foregroundStyle(RelayMacTheme.primaryText)
                    .lineLimit(1)

                if let code = summary.verificationCode {
                    highlightCode(in: summary.primaryPreview, code: code)
                        .font(.system(size: 11))
                        .foregroundStyle(RelayMacTheme.secondaryText)
                        .lineLimit(2)
                        .textSelection(.enabled)
                } else {
                    Text(summary.primaryPreview)
                        .font(.system(size: 11))
                        .foregroundStyle(RelayMacTheme.secondaryText)
                        .lineLimit(2)
                }
            }
            .padding(.horizontal, 12)
            .padding(.bottom, 10)

            Divider()
                .overlay(typeColor.opacity(0.18))

            HStack(spacing: 0) {
                if let primaryAction = actionCandidates.first {
                    Button {
                        appState.execute(action: primaryAction, from: summary)
                    } label: {
                        Text(buttonTitle(for: primaryAction))
                            .font(.system(size: 11.5, weight: .bold, design: .monospaced))
                            .foregroundStyle(typeColor)
                            .frame(maxWidth: .infinity, minHeight: 32)
                    }
                    .buttonStyle(.plain)

                    Divider()
                        .frame(height: 32)
                        .overlay(typeColor.opacity(0.18))
                }

                Button {
                    appState.clearNotification(summary)
                } label: {
                    Text("忽略")
                        .font(.system(size: 11.5, weight: .bold, design: .monospaced))
                        .foregroundStyle(RelayMacTheme.secondaryText)
                        .frame(maxWidth: .infinity, minHeight: 32)
                }
                .buttonStyle(.plain)
            }
        }
        .background(
            RoundedRectangle(cornerRadius: 8)
                .fill(typeColor.opacity(0.04))
        )
        .overlay(
            RoundedRectangle(cornerRadius: 8)
                .stroke(typeColor.opacity(0.24), lineWidth: 1)
        )
        .padding(.vertical, 4)
    }

    private func highlightCode(in text: String, code: String) -> Text {
        guard let range = text.range(of: code) else {
            return Text(text)
        }
        let before = String(text[..<range.lowerBound])
        let after = String(text[range.upperBound...])
        return Text(before)
            + Text(code).foregroundColor(RelayMacTheme.warning).bold()
            + Text(after)
    }

    private func buttonTitle(for action: ActionCandidate) -> String {
        if action.kind == .copyVerificationCode, let code = summary.verificationCode {
            return "一键拷贝 \(code)"
        }
        return action.title
    }

    private var actionCandidates: [ActionCandidate] {
        appState.visibleActionCandidates(
            for: summary,
            hidingCompletedActions: !compact
        )
    }

    private var cardCategoryText: String {
        switch typeText {
        case "CODE":
            return "SMS MESSAGING"
        case "LINK":
            return "LINK DETECTED"
        case "FILE":
            return "FILE RECEIVED"
        case "BLOCKED":
            return "SPAM FILTER"
        case "SYSTEM":
            return "SYSTEM EVENT"
        default:
            return "INCOMING TEXT"
        }
    }

    private var typeText: String {
        if summary.verificationCode != nil {
            return "CODE"
        }
        if summary.ruleDecision.reasonCodes.contains("link_detected") {
            return "LINK"
        }
        if summary.isSharedFileReceipt {
            return "FILE"
        }
        if summary.isLowValueHistoryOnly {
            return "BLOCKED"
        }
        if summary.displayAppName.lowercased().contains("system") || summary.displayAppName.lowercased().contains("heartbeat") {
            return "SYSTEM"
        }
        return "TEXT"
    }

    private var typeColor: Color {
        switch typeText {
        case "CODE":
            return RelayMacTheme.warning
        case "LINK":
            return RelayMacTheme.action
        case "FILE":
            return RelayMacTheme.accent
        case "BLOCKED":
            return RelayMacTheme.danger
        case "SYSTEM":
            return Color(red: 0.62, green: 0.44, blue: 0.78)
        default:
            return RelayMacTheme.secondaryText
        }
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
        VStack(alignment: .leading, spacing: 0) {
            HStack {
                Text("PAIRING REQUEST")
                    .font(.system(size: 9, weight: .bold, design: .monospaced))
                    .foregroundStyle(RelayMacTheme.mutedText)
                Spacer()
                Text("WAITING")
                    .font(.system(size: 9, design: .monospaced))
                    .foregroundStyle(RelayMacTheme.warning)
            }
            .padding(.horizontal, 12)
            .padding(.top, 10)
            .padding(.bottom, 6)

            VStack(alignment: .leading, spacing: 4) {
                Text(request.device.displayName)
                    .font(.system(size: 12, weight: .bold))
                    .foregroundStyle(RelayMacTheme.primaryText)
                Text("这台手机请求开始接力。批准后会进入已信任设备。")
                    .font(.system(size: 11))
                    .foregroundStyle(RelayMacTheme.secondaryText)
            }
            .padding(.horizontal, 12)
            .padding(.bottom, 10)

            Divider()
                .overlay(RelayMacTheme.warning.opacity(0.18))

            HStack(spacing: 0) {
                Button {
                    appState.approvePairingRequest(request)
                } label: {
                    Text("允许")
                        .font(.system(size: 11.5, weight: .bold, design: .monospaced))
                        .foregroundStyle(RelayMacTheme.warning)
                        .frame(maxWidth: .infinity, minHeight: 32)
                }
                .buttonStyle(.plain)

                Divider()
                    .frame(height: 32)
                    .overlay(RelayMacTheme.warning.opacity(0.18))

                Button {
                    appState.rejectPairingRequest(request)
                } label: {
                    Text("拒绝")
                        .font(.system(size: 11.5, weight: .bold, design: .monospaced))
                        .foregroundStyle(RelayMacTheme.secondaryText)
                        .frame(maxWidth: .infinity, minHeight: 32)
                }
                .buttonStyle(.plain)
            }
        }
        .background(
            RoundedRectangle(cornerRadius: 8)
                .fill(RelayMacTheme.warning.opacity(0.04))
        )
        .overlay(
            RoundedRectangle(cornerRadius: 8)
                .stroke(RelayMacTheme.warning.opacity(0.24), lineWidth: 1)
        )
        .padding(.vertical, 4)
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
