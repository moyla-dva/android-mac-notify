import SwiftUI

enum LedgerFilter: String, CaseIterable, Identifiable {
    case all
    case codes
    case links
    case files
    case blocked

    var id: String { rawValue }

    var title: String {
        switch self {
        case .all: return "ALL"
        case .codes: return "CODES"
        case .links: return "LINKS"
        case .files: return "FILES"
        case .blocked: return "BLOCKED"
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
            return notifications.filter { $0.ruleDecision.reasonCodes.contains("link_detected") }
        case .files:
            return notifications.filter(\.isSharedFileReceipt)
        case .blocked:
            return notifications.filter(\.isLowValueHistoryOnly)
        }
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 14) {
            HStack(spacing: 8) {
                ForEach(LedgerFilter.allCases) { filter in
                    Button {
                        selectedFilter = filter
                    } label: {
                        Text(filter.title)
                            .font(.system(size: 9.5, design: .monospaced).weight(.semibold))
                            .padding(.horizontal, 12)
                            .padding(.vertical, 5)
                            .foregroundStyle(selectedFilter == filter ? RelayMacTheme.primaryText : RelayMacTheme.secondaryText)
                            .background(
                                selectedFilter == filter ? RelayMacTheme.selected : Color.clear,
                                in: Capsule()
                            )
                            .overlay(
                                Capsule()
                                    .stroke(selectedFilter == filter ? RelayMacTheme.primaryText : RelayMacTheme.borderStrong, lineWidth: 1)
                            )
                    }
                    .buttonStyle(.plain)
                }
            }
            .padding(.bottom, 6)

            if filteredNotifications.isEmpty {
                RelayRecordEmptyState(
                    systemImage: "tray",
                    title: "没有匹配的记录",
                    message: "当前筛选条件下暂无接力记录。"
                )
            } else {
                let rows = Array(filteredNotifications.prefix(40))

                VStack(spacing: 0) {
                    ForEach(rows, id: \.eventId) { summary in
                        RelayRecordRow(summary: summary, appState: appState)
                        if summary.eventId != rows.last?.eventId {
                            DottedDivider()
                        }
                    }
                }
            }
        }
    }
}

private struct LedgerTypeTag: View {
    let text: String
    let color: Color

    var body: some View {
        Text(text)
            .font(.system(size: 9, weight: .bold, design: .monospaced))
            .foregroundStyle(color)
            .padding(.horizontal, 5)
            .padding(.vertical, 2)
            .background(color.opacity(0.12), in: RoundedRectangle(cornerRadius: 3))
            .overlay(
                RoundedRectangle(cornerRadius: 3)
                    .stroke(color.opacity(0.22), lineWidth: 1)
            )
    }
}

private struct DottedDivider: View {
    var body: some View {
        Line()
            .stroke(style: StrokeStyle(lineWidth: 1, dash: [2]))
            .foregroundStyle(RelayMacTheme.borderStrong)
            .frame(height: 1)
            .opacity(0.6)
    }
}

private struct Line: Shape {
    func path(in rect: CGRect) -> Path {
        var path = Path()
        path.move(to: CGPoint(x: 0, y: 0))
        path.addLine(to: CGPoint(x: rect.width, y: 0))
        return path
    }
}

private struct RelayRecordRow: View {
    let summary: LocalNotificationSummary
    @ObservedObject var appState: AppState

    var body: some View {
        HStack(alignment: .center, spacing: 14) {
            Text(summary.receivedDate, style: .time)
                .font(.system(.caption2, design: .monospaced))
                .foregroundStyle(RelayMacTheme.secondaryText)
                .frame(width: 58, alignment: .leading)

            LedgerTypeTag(text: typeText, color: typeColor)
                .frame(width: 52, alignment: .center)

            Text(summary.displayAppName)
                .font(.system(.caption2, design: .monospaced))
                .foregroundStyle(RelayMacTheme.secondaryText)
                .lineLimit(1)
                .frame(width: 80, alignment: .leading)

            Text(primaryLine)
                .font(.system(.caption, design: .monospaced))
                .foregroundStyle(primaryColor)
                .lineLimit(1)
                .truncationMode(.tail)
                .frame(maxWidth: .infinity, alignment: .leading)

            Text(outcomeText)
                .font(.system(.caption2, design: .monospaced).weight(.bold))
                .foregroundStyle(outcomeColor)
                .frame(width: 66, alignment: .trailing)
        }
        .padding(.horizontal, 4)
        .padding(.vertical, 8)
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
            return RelayMacTheme.mutedText
        }
    }

    private var primaryLine: String {
        if let verificationCode = summary.verificationCode {
            if let sender = summary.verificationSenderLabel {
                return "\(verificationCode) (\(sender))"
            }
            return verificationCode
        }
        if summary.isSharedFileReceipt {
            if let size = summary.sharedFileSizeText {
                return "\(summary.title) (\(size))"
            }
            return summary.title
        }
        if summary.isLowValueHistoryOnly {
            return "\(summary.title)：\"\(summary.text)\""
        }
        if summary.displayAppName.lowercased().contains("heartbeat") || summary.displayAppName.lowercased().contains("system") {
            return "\(summary.title) - \(summary.text)"
        }
        let cleanedTitle = summary.title.trimmingCharacters(in: .whitespacesAndNewlines)
        return cleanedTitle.isEmpty ? summary.displaySourceTitle : cleanedTitle
    }

    private var primaryColor: Color {
        summary.isLowValueHistoryOnly ? RelayMacTheme.secondaryText : RelayMacTheme.primaryText
    }

    private var outcomeText: String {
        if !appState.failedActionResults(for: summary).isEmpty {
            return "FAILED"
        }
        if appState.isEventHandled(summary) {
            if summary.verificationCode != nil {
                return "COPIED"
            }
            if summary.ruleDecision.reasonCodes.contains("link_detected") {
                return "OPENED"
            }
            if summary.isSharedFileReceipt {
                return "SAVED"
            }
            return "DONE"
        }
        if summary.displayAppName.lowercased().contains("heartbeat") || summary.displayAppName.lowercased().contains("system") {
            return "ACTIVE"
        }
        if summary.isLowValueHistoryOnly {
            return "SILENT"
        }
        if summary.routesToActionInbox {
            return "PENDING"
        }
        if summary.routesToHistory {
            return "LOGGED"
        }
        return "IGNORED"
    }

    private var outcomeColor: Color {
        switch outcomeText {
        case "FAILED":
            return RelayMacTheme.danger
        case "COPIED", "OPENED", "SAVED", "DONE", "ACTIVE":
            return RelayMacTheme.accent
        case "PENDING":
            return RelayMacTheme.warning
        case "SILENT":
            return RelayMacTheme.mutedText
        default:
            return RelayMacTheme.mutedText
        }
    }
}

private struct RelayRecordEmptyState: View {
    let systemImage: String
    let title: String
    let message: String

    var body: some View {
        HStack(alignment: .top, spacing: 12) {
            Image(systemName: systemImage)
                .foregroundStyle(RelayMacTheme.secondaryText)
                .frame(width: 24)

            VStack(alignment: .leading, spacing: 3) {
                Text(title)
                    .font(.callout.weight(.semibold))
                Text(message)
                    .font(.callout)
                    .foregroundStyle(RelayMacTheme.secondaryText)
            }

            Spacer()
        }
        .padding(14)
        .background(RelayMacTheme.surface, in: RoundedRectangle(cornerRadius: 8))
    }
}
