import Foundation
import SwiftUI

struct FileLedgerView: View {
    @ObservedObject var appState: AppState

    var body: some View {
        VStack(alignment: .leading, spacing: 18) {
            FileDirectoryOverviewCard(appState: appState)

            if appState.sharedFileReceiveStatus != nil {
                SharedFileReceiveInlineCardView(appState: appState)
            }

            if !appState.pendingOutboundFiles.isEmpty {
                RelaySectionHeader(title: "等待手机接收", detail: "\(appState.pendingOutboundFiles.count) 个")
                let pendingFiles = appState.pendingOutboundFiles
                VStack(spacing: 0) {
                    ForEach(pendingFiles) { file in
                        PendingOutboundFileLedgerRow(file: file)
                        if file.id != pendingFiles.last?.id {
                            Divider()
                                .overlay(RelayMacTheme.border)
                                .padding(.leading, 38)
                        }
                    }
                }
            }

            RelaySectionHeader(
                title: "来自 Android",
                detail: appState.recentSharedFileDeliveryGroups.isEmpty ? "暂无" : "\(appState.recentSharedFileDeliveryGroups.count) 批"
            )

            if appState.recentSharedFileDeliveryGroups.isEmpty {
                FileLedgerPlaceholderRow(
                    systemImage: "doc",
                    title: "还没有文件投递记录",
                    message: "收到的文件会在这里显示保存路径。"
                )
            } else {
                let recentGroups = Array(appState.recentSharedFileDeliveryGroups.prefix(8))
                VStack(alignment: .leading, spacing: 0) {
                    ForEach(recentGroups) { group in
                        SharedFileDeliveryHistoryRow(group: group, appState: appState)
                        if group.id != recentGroups.last?.id {
                            Divider()
                                .overlay(RelayMacTheme.border)
                                .padding(.leading, 38)
                        }
                    }
                }
            }
        }
    }
}

private struct FileDirectoryOverviewCard: View {
    @ObservedObject var appState: AppState

    var body: some View {
        VStack(alignment: .leading, spacing: 14) {
            Button {
                appState.chooseOutboundFilesForAndroid()
            } label: {
                HStack(spacing: 14) {
                    RoundedRectangle(cornerRadius: 12)
                        .fill(RelayMacTheme.surface)
                        .overlay(
                            RoundedRectangle(cornerRadius: 12)
                                .stroke(RelayMacTheme.borderStrong, lineWidth: 1)
                        )
                        .frame(width: 58, height: 58)
                        .overlay {
                            Image(systemName: "folder")
                                .font(.title3.weight(.semibold))
                                .foregroundStyle(RelayMacTheme.accent)
                        }

                    VStack(alignment: .leading, spacing: 6) {
                        Text("发送入口")
                            .font(.caption2.monospaced().weight(.semibold))
                            .foregroundStyle(RelayMacTheme.mutedText)

                        Text("点击文件夹选择要发送到手机的文件")
                            .font(.callout.weight(.medium))
                            .foregroundStyle(RelayMacTheme.primaryText)
                            .lineLimit(1)

                        Text("打开文件选择器，从 Mac 挑选要发送到手机的文件。")
                            .font(.caption)
                            .foregroundStyle(RelayMacTheme.secondaryText)
                            .fixedSize(horizontal: false, vertical: true)
                    }

                    Spacer(minLength: 12)

                    Text("选择文件发送")
                        .font(.caption2.monospaced().weight(.semibold))
                        .foregroundStyle(Color.black.opacity(0.82))
                        .padding(.horizontal, 9)
                        .padding(.vertical, 6)
                        .background(RelayMacTheme.accent, in: Capsule())
                }
                .padding(14)
                .frame(maxWidth: .infinity, alignment: .leading)
                .background(RelayMacTheme.surfaceRaised, in: RoundedRectangle(cornerRadius: 8))
                .overlay(
                    RoundedRectangle(cornerRadius: 8)
                        .stroke(RelayMacTheme.border, lineWidth: 1)
                )
            }
            .buttonStyle(.plain)

            Divider()
                .overlay(RelayMacTheme.border)

            HStack(alignment: .top, spacing: 12) {
                Image(systemName: "folder")
                    .foregroundStyle(RelayMacTheme.secondaryText)
                    .frame(width: 22, height: 22)

                VStack(alignment: .leading, spacing: 6) {
                    HStack(alignment: .firstTextBaseline, spacing: 8) {
                        Text("接收保存目录")
                            .font(.caption2.monospaced().weight(.semibold))
                            .foregroundStyle(RelayMacTheme.mutedText)

                        StateBadge(
                            text: appState.sharedFileSaveDirectoryURL == nil ? "默认" : "自定义",
                            tone: appState.sharedFileSaveDirectoryURL == nil ? .neutral : .accent
                        )
                    }

                    Text(appState.effectiveSharedFileSaveDirectoryURL.path)
                        .font(.callout.weight(.medium))
                        .foregroundStyle(RelayMacTheme.primaryText)
                        .textSelection(.enabled)
                        .lineLimit(2)
                        .truncationMode(.middle)

                    Text(receiveDirectoryNote)
                        .font(.caption)
                        .foregroundStyle(RelayMacTheme.secondaryText)
                        .fixedSize(horizontal: false, vertical: true)
                }

                Spacer(minLength: 12)
            }

            HStack(spacing: 8) {
                Button {
                    appState.chooseSharedFileSaveDirectory()
                } label: {
                    Label("更改目录", systemImage: "folder.badge.gearshape")
                }
                .buttonStyle(AnyButtonStyle(MenuActionButtonStyle(tone: .ghost)))

                Button {
                    appState.revealSharedFileSaveDirectory()
                } label: {
                    Label("打开目录", systemImage: "folder")
                }
                .buttonStyle(AnyButtonStyle(MenuActionButtonStyle(tone: .ghost)))

                if appState.sharedFileSaveDirectoryURL != nil {
                    Button {
                        appState.resetSharedFileSaveDirectory()
                    } label: {
                        Label("恢复默认", systemImage: "arrow.uturn.backward")
                    }
                    .buttonStyle(AnyButtonStyle(MenuActionButtonStyle(tone: .ghost)))
                }
            }
        }
        .padding(14)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(RelayMacTheme.surfaceRaised, in: RoundedRectangle(cornerRadius: 8))
        .overlay(
            RoundedRectangle(cornerRadius: 8)
                .stroke(RelayMacTheme.border, lineWidth: 1)
        )
    }

    private var receiveDirectoryNote: String {
        if appState.sharedFileSaveDirectoryURL == nil {
            return "当前使用默认目录。收到的文件会保存在这里。"
        }
        return "当前使用自定义目录。收到的文件会保存在这里。"
    }
}

private struct PendingOutboundFileLedgerRow: View {
    let file: OutboundFileRecord

    var body: some View {
        HStack(alignment: .top, spacing: 12) {
            Image(systemName: "iphone.and.arrow.forward")
                .foregroundStyle(RelayMacTheme.accent)
                .frame(width: 22, height: 22)

            VStack(alignment: .leading, spacing: 4) {
                Text(file.fileName)
                    .font(.callout.weight(.medium))
                    .foregroundStyle(RelayMacTheme.primaryText)
                    .lineLimit(1)
                    .truncationMode(.middle)
                Text(parentDirectoryPath)
                    .font(.caption2.monospaced())
                    .foregroundStyle(RelayMacTheme.secondaryText)
                    .lineLimit(1)
                    .truncationMode(.middle)
            }

            Spacer(minLength: 12)

            VStack(alignment: .trailing, spacing: 6) {
                Text(createdDate, style: .time)
                    .font(.caption2.monospacedDigit())
                    .foregroundStyle(RelayMacTheme.secondaryText)
                HStack(spacing: 6) {
                    StateBadge(text: fileSizeLabel, tone: .neutral)
                    StateBadge(text: "待接收", tone: .success)
                }
            }
        }
        .padding(.horizontal, 0)
        .padding(.vertical, 10)
    }

    private var fileSizeLabel: String {
        ByteCountFormatter.string(fromByteCount: file.size, countStyle: .file)
    }

    private var parentDirectoryPath: String {
        URL(fileURLWithPath: file.path).deletingLastPathComponent().path
    }

    private var createdDate: Date {
        Date(timeIntervalSince1970: TimeInterval(file.createdAt) / 1000)
    }
}

private struct FileLedgerPlaceholderRow: View {
    let systemImage: String
    let title: String
    let message: String

    var body: some View {
        HStack(alignment: .top, spacing: 12) {
            Image(systemName: systemImage)
                .foregroundStyle(RelayMacTheme.secondaryText)
                .frame(width: 22, height: 22)

            VStack(alignment: .leading, spacing: 4) {
                Text(title)
                    .font(.callout.weight(.medium))
                    .foregroundStyle(RelayMacTheme.primaryText)
                Text(message)
                    .font(.caption)
                    .foregroundStyle(RelayMacTheme.secondaryText)
                    .fixedSize(horizontal: false, vertical: true)
            }

            Spacer()
        }
        .padding(14)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(RelayMacTheme.surface, in: RoundedRectangle(cornerRadius: 8))
        .overlay(
            RoundedRectangle(cornerRadius: 8)
                .stroke(RelayMacTheme.border, lineWidth: 1)
        )
    }
}
