import SwiftUI

private let maxExpandedSharedFileGroupItems = 5

struct SharedFileDeliveryHistoryRow: View {
    let group: SharedFileDeliveryGroup
    @ObservedObject var appState: AppState

    var body: some View {
        HStack(alignment: .top, spacing: 12) {
            Image(systemName: group.fileCount > 1 ? "doc.on.doc" : "doc")
                .font(.body.weight(.medium))
                .foregroundStyle(RelayMacTheme.accent)
                .frame(width: 22, height: 22)

            VStack(alignment: .leading, spacing: 4) {
                HStack(alignment: .firstTextBaseline, spacing: 6) {
                    Text(titleText)
                        .font(.callout.weight(.medium))
                        .foregroundStyle(RelayMacTheme.primaryText)
                        .lineLimit(1)
                        .truncationMode(.middle)

                    if group.summaries.contains(where: \.sharedFileWasSavedWithNewName) {
                        StateBadge(text: "改名", tone: .warning)
                    }
                }

                Text(sharedFileSubtitle)
                    .font(.caption2.monospaced())
                    .foregroundStyle(RelayMacTheme.secondaryText)
                    .lineLimit(1)
                    .truncationMode(.middle)
            }

            Spacer(minLength: 12)

            VStack(alignment: .trailing, spacing: 6) {
                Text(group.receivedDate, style: .time)
                    .font(.caption2.monospacedDigit())
                    .foregroundStyle(RelayMacTheme.secondaryText)

                HStack(spacing: 6) {
                    StateBadge(text: "已保存", tone: .success)
                    if group.fileCount > 1 {
                        StateBadge(text: "\(group.fileCount) 个", tone: .neutral)
                    } else if let sizeText = group.latestSummary.sharedFileSizeText {
                        StateBadge(text: sizeText, tone: .neutral)
                    }
                    SharedFileCompactActionButtons(group: group, appState: appState)
                }
            }
        }
        .padding(.horizontal, 0)
        .padding(.vertical, 10)
    }

    private var titleText: String {
        if group.fileCount == 1 {
            return group.latestSummary.title
        }
        return "收到 \(group.fileCount) 个文件"
    }

    private var sharedFileSubtitle: String {
        if group.fileCount > 1 {
            let previewNames = group.summaries
                .prefix(3)
                .map(\.title)
                .joined(separator: "、")
            let suffix = group.fileCount > 3 ? " 等" : ""
            return "\(previewNames)\(suffix)"
        }
        let summary = group.latestSummary
        if let path = summary.sharedFilePath {
            return URL(fileURLWithPath: path).deletingLastPathComponent().path
        }
        return summary.primaryPreview
    }
}

private struct SharedFileCompactActionButtons: View {
    let group: SharedFileDeliveryGroup
    @ObservedObject var appState: AppState

    var body: some View {
        HStack(spacing: 6) {
            Button {
                appState.revealSharedFileDeliveryGroup(group)
            } label: {
                Image(systemName: "folder")
            }
            .buttonStyle(AnyButtonStyle(FileMicroActionButtonStyle()))
            .help(group.fileCount > 1 ? "在 Finder 中显示这批文件" : "在 Finder 中显示文件")
            .accessibilityLabel(group.fileCount > 1 ? "显示全部" : "显示文件")

            Button {
                appState.copySharedFileDeliveryGroupPaths(group)
            } label: {
                Image(systemName: "doc.on.clipboard")
            }
            .buttonStyle(AnyButtonStyle(FileMicroActionButtonStyle()))
            .help(group.fileCount > 1 ? "复制这批文件的保存路径" : "复制文件路径")
            .accessibilityLabel(group.fileCount > 1 ? "复制全部路径" : "复制路径")
        }
        .fixedSize()
    }
}

private struct FileMicroActionButtonStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .font(.caption.weight(.semibold))
            .frame(width: 24, height: 22)
            .foregroundStyle(RelayMacTheme.secondaryText.opacity(configuration.isPressed ? 0.82 : 1))
            .background(
                RoundedRectangle(cornerRadius: 5)
                    .fill(RelayMacTheme.surfaceRaised.opacity(configuration.isPressed ? 0.72 : 1))
            )
            .overlay(
                RoundedRectangle(cornerRadius: 5)
                    .stroke(RelayMacTheme.border, lineWidth: 1)
            )
    }
}

struct SharedFileDeliveryGroupCard: View {
    let group: SharedFileDeliveryGroup
    @ObservedObject var appState: AppState
    @State private var isHovered = false

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack(alignment: .center, spacing: 12) {
                Image(systemName: group.fileCount > 1 ? "doc.on.doc" : "doc")
                    .font(.title2)
                    .foregroundStyle(Color.accentColor)
                    .frame(width: 28)

                VStack(alignment: .leading, spacing: 3) {
                    HStack(alignment: .firstTextBaseline, spacing: 8) {
                        Text(titleText)
                            .font(.headline)
                            .lineLimit(1)
                            .truncationMode(.middle)

                        StateBadge(text: "已保存", tone: .success)
                        if group.fileCount > 1 {
                            StateBadge(text: "多文件", tone: .accent)
                        }
                        if group.summaries.contains(where: \.sharedFileWasSavedWithNewName) {
                            StateBadge(text: group.fileCount > 1 ? "含改名" : "已改名", tone: .warning)
                        }
                    }

                    Text(sharedFileSubtitle)
                        .font(.callout)
                        .foregroundStyle(.secondary)
                        .lineLimit(1)
                        .truncationMode(.middle)
                        .textSelection(.enabled)
                }

                Spacer()

                Text(group.receivedDate, style: .time)
                    .font(.caption)
                    .foregroundStyle(.secondary)
            }

            if group.fileCount == 1 {
                NotificationActionList(
                    summary: group.latestSummary,
                    appState: appState,
                    compact: false,
                    hidingCompletedActions: false
                )
            } else {
                VStack(alignment: .leading, spacing: 6) {
                    SharedFileGroupActionBar(group: group, appState: appState)

                    ForEach(group.summaries.prefix(maxExpandedSharedFileGroupItems), id: \.eventId) { summary in
                        SharedFileGroupItemRow(summary: summary, appState: appState)
                    }

                    let remainingCount = group.summaries.count - maxExpandedSharedFileGroupItems
                    if remainingCount > 0 {
                        SharedFileGroupMoreRow(remainingCount: remainingCount)
                    }
                }
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(14)
        .background {
            RoundedRectangle(cornerRadius: 8)
                .fill(Color.accentColor.opacity(0.055))
                .overlay {
                    if isHovered {
                        RoundedRectangle(cornerRadius: 8)
                            .fill(Color.primary.opacity(0.035))
                    }
                }
        }
        .overlay(
            RoundedRectangle(cornerRadius: 8)
                .stroke(Color.accentColor.opacity(0.18), lineWidth: 1)
        )
        .onHover { isHovered = $0 }
        .animation(.easeInOut(duration: 0.12), value: isHovered)
    }

    private var titleText: String {
        if group.fileCount == 1 {
            return group.latestSummary.title
        }
        return "收到 \(group.fileCount) 个文件"
    }

    private var sharedFileSubtitle: String {
        if group.fileCount > 1 {
            let previewNames = group.summaries
                .prefix(3)
                .map(\.title)
                .joined(separator: "、")
            let suffix = group.fileCount > 3 ? " 等" : ""
            return "\(previewNames)\(suffix)"
        }
        let summary = group.latestSummary
        if let size = summary.sharedFileSizeText, let path = summary.sharedFilePath {
            return "\(size) · \(path)"
        }
        if let path = summary.sharedFilePath {
            return path
        }
        return summary.primaryPreview
    }
}

private struct SharedFileGroupMoreRow: View {
    let remainingCount: Int

    var body: some View {
        HStack(spacing: 8) {
            Image(systemName: "ellipsis.circle")
                .foregroundStyle(.secondary)
                .frame(width: 16)

            Text("还有 \(remainingCount) 个文件，可用上方批量按钮处理")
                .font(.caption)
                .foregroundStyle(.secondary)
                .lineLimit(1)

            Spacer()
        }
        .padding(.horizontal, 10)
        .padding(.vertical, 8)
    }
}

private struct SharedFileGroupActionBar: View {
    let group: SharedFileDeliveryGroup
    @ObservedObject var appState: AppState

    var body: some View {
        HStack(spacing: 8) {
            Button {
                appState.revealSharedFileDeliveryGroup(group)
            } label: {
                Label("显示全部", systemImage: "folder")
            }
            .help("在 Finder 中显示这批文件")

            Button {
                appState.copySharedFileDeliveryGroupPaths(group)
            } label: {
                Label("复制全部路径", systemImage: "doc.on.clipboard")
            }
            .help("复制这批文件的保存路径")

            Spacer()
        }
        .controlSize(.small)
    }
}

private struct SharedFileGroupItemRow: View {
    let summary: LocalNotificationSummary
    @ObservedObject var appState: AppState

    var body: some View {
        HStack(alignment: .center, spacing: 8) {
            Image(systemName: "doc")
                .foregroundStyle(.secondary)
                .frame(width: 16)

            VStack(alignment: .leading, spacing: 2) {
                Text(summary.title)
                    .font(.callout.weight(.medium))
                    .lineLimit(1)
                    .truncationMode(.middle)
                if let size = summary.sharedFileSizeText {
                    Text(size)
                        .font(.caption)
                        .foregroundStyle(.secondary)
                        .lineLimit(1)
                }
            }

            Spacer(minLength: 8)

            SharedFileMiniActionButtons(summary: summary, appState: appState)
        }
        .padding(.horizontal, 10)
        .padding(.vertical, 8)
        .background(Color.secondary.opacity(0.055), in: RoundedRectangle(cornerRadius: 8))
    }
}

private struct SharedFileMiniActionButtons: View {
    let summary: LocalNotificationSummary
    @ObservedObject var appState: AppState

    var body: some View {
        HStack(spacing: 6) {
            ForEach(actionCandidates) { action in
                Button {
                    appState.execute(action: action, from: summary)
                } label: {
                    Image(systemName: action.fileActionSystemImageName)
                }
                .buttonStyle(.borderless)
                .help(action.title)
                .accessibilityLabel(action.title)
            }
        }
        .fixedSize()
    }

    private var actionCandidates: [ActionCandidate] {
        appState.visibleActionCandidates(
            for: summary,
            hidingCompletedActions: false
        )
    }
}

private extension ActionCandidate {
    var fileActionSystemImageName: String {
        switch kind {
        case .openFile:
            return "doc"
        case .revealFile:
            return "folder"
        case .copyFilePath:
            return "doc.on.clipboard"
        default:
            return "bolt"
        }
    }
}
