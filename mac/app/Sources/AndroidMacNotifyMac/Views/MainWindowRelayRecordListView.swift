import SwiftUI

enum LedgerFilter: String, CaseIterable, Identifiable {
    case all
    case codes
    case links
    case files

    var id: String { rawValue }

    var title: String {
        switch self {
        case .all: return "全部"
        case .codes: return "验证码"
        case .links: return "链接"
        case .files: return "文件"
        }
    }
}

struct RelayRecordListView: View {
    @ObservedObject var appState: AppState
    let notifications: [LocalNotificationSummary]
    @State private var selectedFilter: LedgerFilter = .all

    private var filteredNotifications: [LocalNotificationSummary] {
        switch selectedFilter {
        case .all:
            return notifications
        case .codes:
            return notifications.filter { $0.verificationCode != nil }
        case .links:
            return notifications.filter {
                $0.ruleDecision.reasonCodes.contains("link_detected")
                    || $0.visibleActionCandidates.contains(where: { $0.kind == .openLink })
            }
        case .files:
            return notifications.filter(\.isSharedFileReceipt)
        }
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 14) {
            HStack(spacing: 6) {
                ForEach(LedgerFilter.allCases) { filter in
                    FilterPill(
                        title: filter.title,
                        isSelected: selectedFilter == filter
                    ) {
                        selectedFilter = filter
                    }
                }
                Spacer()
                if !notifications.isEmpty {
                    Button("清空") {
                        appState.clearNotificationHistory()
                    }
                    .buttonStyle(RelayFooterButtonStyle(foreground: RelayMacTheme.mutedText))
                    .font(.system(size: 11.5))
                }
            }

            if filteredNotifications.isEmpty {
                HStack(spacing: 12) {
                    Image(systemName: "tray")
                        .font(.system(size: 16))
                        .foregroundStyle(RelayMacTheme.mutedText)
                    VStack(alignment: .leading, spacing: 2) {
                        Text("暂无接力记录")
                            .font(.system(size: 13, weight: .semibold))
                            .foregroundStyle(.white)
                        Text("收到的文件与手机分享链接会保留在这里。")
                            .font(.system(size: 12))
                            .foregroundStyle(RelayMacTheme.secondaryText)
                    }
                    Spacer()
                }
                .padding(16)
                .background(Color.white.opacity(0.04), in: RoundedRectangle(cornerRadius: 12, style: .continuous))
                .overlay(
                    RoundedRectangle(cornerRadius: 12, style: .continuous)
                        .stroke(Color.white.opacity(0.08), lineWidth: 1)
                )
            } else {
                let rows = Array(filteredNotifications.prefix(40))
                VStack(spacing: 0) {
                    ForEach(rows, id: \.eventId) { summary in
                        RelayRecordRow(summary: summary, appState: appState)
                        if summary.eventId != rows.last?.eventId {
                            Rectangle()
                                .fill(Color.white.opacity(0.07))
                                .frame(height: 1)
                                .padding(.leading, 44)
                        }
                    }
                }
                .background(Color.white.opacity(0.04), in: RoundedRectangle(cornerRadius: 12, style: .continuous))
                .overlay(
                    RoundedRectangle(cornerRadius: 12, style: .continuous)
                        .stroke(Color.white.opacity(0.08), lineWidth: 1)
                )
            }
        }
    }
}

private struct FilterPill: View {
    let title: String
    let isSelected: Bool
    let action: () -> Void

    @State private var isHovered = false

    var body: some View {
        Button(action: action) {
            Text(title)
                .font(.system(size: 11.5, weight: isSelected ? .semibold : .medium))
                .foregroundStyle(isSelected ? RelayMacTheme.primaryButtonInk : (isHovered ? .white : RelayMacTheme.secondaryText))
                .padding(.horizontal, 12)
                .padding(.vertical, 5)
                .background(
                    Capsule()
                        .fill(isSelected ? RelayMacTheme.primaryButtonBackground : Color.white.opacity(isHovered ? 0.08 : 0.04))
                )
                .overlay(
                    Capsule()
                        .stroke(isSelected ? Color.clear : Color.white.opacity(0.10), lineWidth: 1)
                )
        }
        .buttonStyle(ConduitTactileButtonStyle())
        .onHover { isHovered = $0 }
    }
}

private struct RelayRecordRow: View {
    let summary: LocalNotificationSummary
    @ObservedObject var appState: AppState
    @State private var isHovered = false

    var body: some View {
        let primaryAction = appState.visibleActionCandidates(for: summary, hidingCompletedActions: false).first

        HStack(alignment: .center, spacing: 12) {
            ZStack {
                RoundedRectangle(cornerRadius: 8, style: .continuous)
                    .fill(Color.white.opacity(0.07))
                    .overlay(
                        RoundedRectangle(cornerRadius: 8, style: .continuous)
                            .stroke(Color.white.opacity(0.08), lineWidth: 1)
                    )
                Text(glyph)
                    .font(.system(size: 12, weight: .medium, design: .monospaced))
                    .foregroundStyle(.white)
            }
            .frame(width: 28, height: 28)

            VStack(alignment: .leading, spacing: 2) {
                Text(primaryLine)
                    .font(.system(size: 13, weight: .medium, design: summary.verificationCode != nil ? .monospaced : .default))
                    .monospacedDigit()
                    .foregroundStyle(.white)
                    .lineLimit(1)
                    .truncationMode(.middle)

                Text("\(summary.displayAppName) · \(typeText)")
                    .font(.system(size: 11))
                    .foregroundStyle(RelayMacTheme.mutedText)
                    .lineLimit(1)
            }
            .frame(maxWidth: .infinity, alignment: .leading)

            Text(summary.receivedDate, style: .time)
                .font(.system(size: 11, design: .monospaced))
                .monospacedDigit()
                .foregroundStyle(RelayMacTheme.mutedText)

            if let primaryAction {
                Button(actionTitle(for: primaryAction)) {
                    appState.execute(action: primaryAction, from: summary)
                }
                .buttonStyle(ConduitGhostPillButtonStyle())
            } else {
                Text(outcomeText)
                    .font(.system(size: 11, weight: .medium))
                    .foregroundStyle(outcomeColor)
                    .frame(minWidth: 44, alignment: .trailing)
            }
        }
        .padding(.horizontal, 14)
        .padding(.vertical, 10)
        .background(isHovered ? Color.white.opacity(0.04) : Color.clear)
        .onHover { isHovered = $0 }
    }

    private var glyph: String {
        if summary.verificationCode != nil { return "#" }
        if summary.isSharedFileReceipt { return "↓" }
        if summary.visibleActionCandidates.contains(where: { $0.kind == .openLink }) { return "↗" }
        return "T"
    }

    private var typeText: String {
        if summary.verificationCode != nil { return "验证码" }
        if summary.isSharedFileReceipt { return "文件" }
        if summary.visibleActionCandidates.contains(where: { $0.kind == .openLink }) { return "链接" }
        return "文本"
    }

    private var primaryLine: String {
        if let code = summary.verificationCode {
            let grouped = VerificationCodeFormatter.groupedDisplay(code)
            if let sender = summary.verificationSenderLabel {
                return "\(grouped)  \(sender)"
            }
            return grouped
        }
        if summary.isSharedFileReceipt {
            if let size = summary.sharedFileSizeText {
                return "\(summary.title) · \(size)"
            }
            return summary.title
        }
        let cleaned = summary.title.trimmingCharacters(in: .whitespacesAndNewlines)
        return cleaned.isEmpty ? summary.primaryPreview : cleaned
    }

    private var outcomeText: String {
        if !appState.failedActionResults(for: summary).isEmpty { return "失败" }
        if appState.isEventHandled(summary) {
            if summary.verificationCode != nil { return "已复制" }
            if summary.isSharedFileReceipt { return "已保存" }
            return "已处理"
        }
        return "已记录"
    }

    private var outcomeColor: Color {
        switch outcomeText {
        case "失败": return RelayMacTheme.danger
        case "已复制", "已保存", "已处理": return RelayMacTheme.accent
        default: return RelayMacTheme.mutedText
        }
    }

    private func actionTitle(for action: ActionCandidate) -> String {
        switch action.kind {
        case .copyVerificationCode, .copyText, .copyFilePath: return "复制"
        case .openLink, .openFile: return "打开"
        case .revealFile: return "定位"
        case .showNotification, .recordHistory: return action.title
        }
    }
}
