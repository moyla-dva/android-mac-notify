import Foundation
import SwiftUI
import UniformTypeIdentifiers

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
                title: "手机发来的文件",
                detail: appState.recentSharedFileDeliveryGroups.isEmpty ? "暂无" : "\(appState.recentSharedFileDeliveryGroups.count) 批"
            )

            if appState.recentSharedFileDeliveryGroups.isEmpty {
                FileLedgerPlaceholderRow(
                    systemImage: "doc",
                    title: "还没有收到的文件",
                    message: "从手机发送过来的文件会显示在这里。"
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
    @State private var isDropTargeted = false

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            Button {
                appState.chooseOutboundFilesForAndroid()
            } label: {
                HStack(spacing: 14) {
                    RoundedRectangle(cornerRadius: 10, style: .continuous)
                        .fill(Color.white.opacity(0.07))
                        .overlay(
                            RoundedRectangle(cornerRadius: 10, style: .continuous)
                                .stroke(Color.white.opacity(0.10), lineWidth: 1)
                        )
                        .frame(width: 46, height: 46)
                        .overlay {
                            Image(systemName: "arrow.up.doc")
                                .font(.system(size: 18, weight: .medium))
                                .foregroundStyle(.white)
                        }

                    VStack(alignment: .leading, spacing: 3) {
                        Text("发送文件到 \(appState.pairedDeviceName ?? "手机")")
                            .font(.system(size: 13.5, weight: .semibold))
                            .foregroundStyle(.white)
                            .lineLimit(1)

                        Text("拖入文件至此、拖到菜单栏图标，或右键「打开方式」发送。")
                            .font(.system(size: 11.5))
                            .foregroundStyle(RelayMacTheme.secondaryText)
                            .fixedSize(horizontal: false, vertical: true)
                    }

                    Spacer(minLength: 12)

                    Text("选择文件")
                        .font(.system(size: 12, weight: .semibold))
                        .foregroundStyle(RelayMacTheme.primaryButtonInk)
                        .padding(.horizontal, 12)
                        .padding(.vertical, 6)
                        .background(RelayMacTheme.primaryButtonBackground, in: Capsule())
                }
                .padding(14)
                .frame(maxWidth: .infinity, alignment: .leading)
                .background(
                    RoundedRectangle(cornerRadius: 12, style: .continuous)
                        .fill(isDropTargeted ? RelayMacTheme.accent.opacity(0.10) : Color.white.opacity(0.04))
                )
                .overlay(
                    RoundedRectangle(cornerRadius: 12, style: .continuous)
                        .strokeBorder(
                            isDropTargeted ? RelayMacTheme.accent : Color.white.opacity(0.10),
                            style: StrokeStyle(lineWidth: 1, dash: isDropTargeted ? [5, 3] : [])
                        )
                )
            }
            .buttonStyle(ConduitTactileButtonStyle())
            .onDrop(of: [UTType.fileURL], isTargeted: $isDropTargeted) { providers in
                let fileProviders = providers.filter { $0.hasItemConformingToTypeIdentifier(UTType.fileURL.identifier) }
                guard !fileProviders.isEmpty else { return false }
                Task {
                    var urls: [URL] = []
                    for provider in fileProviders {
                        if let url = await loadDroppedURL(from: provider) {
                            urls.append(url)
                        }
                    }
                    if !urls.isEmpty {
                        await MainActor.run {
                            appState.enqueueOutboundFiles(urls)
                        }
                    }
                }
                return true
            }

            VStack(alignment: .leading, spacing: 10) {
                HStack(alignment: .center, spacing: 10) {
                    Image(systemName: "folder")
                        .foregroundStyle(RelayMacTheme.secondaryText)
                        .frame(width: 20, height: 20)

                    VStack(alignment: .leading, spacing: 2) {
                        HStack(spacing: 8) {
                            Text("接收保存目录")
                                .font(.system(size: 12.5, weight: .semibold))
                                .foregroundStyle(.white)
                            Text(appState.sharedFileSaveDirectoryURL == nil ? "默认" : "自定义")
                                .font(.system(size: 10.5))
                                .foregroundStyle(RelayMacTheme.mutedText)
                                .padding(.horizontal, 6)
                                .padding(.vertical, 1)
                                .background(Color.white.opacity(0.06), in: Capsule())
                        }

                        Text(appState.effectiveSharedFileSaveDirectoryURL.path.replacingOccurrences(of: NSHomeDirectory(), with: "~"))
                            .font(.system(size: 11.5, design: .monospaced))
                            .foregroundStyle(RelayMacTheme.secondaryText)
                            .textSelection(.enabled)
                            .lineLimit(1)
                            .truncationMode(.middle)
                    }

                    Spacer(minLength: 8)

                    HStack(spacing: 6) {
                        Button("更改") {
                            appState.chooseSharedFileSaveDirectory()
                        }
                        .buttonStyle(ConduitGhostPillButtonStyle())

                        Button("打开") {
                            appState.revealSharedFileSaveDirectory()
                        }
                        .buttonStyle(ConduitGhostPillButtonStyle())

                        if appState.sharedFileSaveDirectoryURL != nil {
                            Button("恢复默认") {
                                appState.resetSharedFileSaveDirectory()
                            }
                            .buttonStyle(ConduitGhostPillButtonStyle())
                        }
                    }
                }
            }
            .padding(14)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(Color.white.opacity(0.04), in: RoundedRectangle(cornerRadius: 12, style: .continuous))
            .overlay(
                RoundedRectangle(cornerRadius: 12, style: .continuous)
                    .stroke(Color.white.opacity(0.08), lineWidth: 1)
            )
        }
    }

    private func loadDroppedURL(from provider: NSItemProvider) async -> URL? {
        await withCheckedContinuation { continuation in
            provider.loadItem(forTypeIdentifier: UTType.fileURL.identifier, options: nil) { item, _ in
                if let data = item as? Data,
                   let url = URL(dataRepresentation: data, relativeTo: nil) {
                    continuation.resume(returning: url)
                } else if let url = item as? URL {
                    continuation.resume(returning: url)
                } else {
                    continuation.resume(returning: nil)
                }
            }
        }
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
