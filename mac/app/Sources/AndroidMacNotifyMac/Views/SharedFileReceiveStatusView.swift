import Foundation
import SwiftUI

struct SharedFileReceiveInlineCardView: View {
    @ObservedObject var appState: AppState

    var body: some View {
        if let status = appState.sharedFileReceiveStatus {
            SharedFileReceiveCardContent(status: status, appState: appState) {
                appState.dismissSharedFileReceiveStatus()
            }
        }
    }
}

private struct SharedFileReceiveCardContent: View {
    let status: SharedFileReceiveStatus
    @ObservedObject var appState: AppState
    let onClose: () -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            HStack {
                Text("文件传输")
                    .font(.system(size: 11, weight: .semibold, design: .monospaced))
                    .foregroundStyle(RelayMacTheme.mutedText)
                Spacer()
                Text(status.stage == .receiving ? "接收中" : "失败")
                    .font(.system(size: 11, weight: .semibold, design: .monospaced))
                    .foregroundStyle(status.accentColor)
            }
            .padding(.horizontal, RelayMacTheme.space3)
            .padding(.top, RelayMacTheme.space3)
            .padding(.bottom, RelayMacTheme.space1)

            VStack(alignment: .leading, spacing: RelayMacTheme.space2) {
                Text(status.stage == .receiving ? status.fileName : "文件接收失败")
                    .font(.system(size: 13, weight: .semibold))
                    .foregroundStyle(RelayMacTheme.primaryText)
                    .lineLimit(1)
                    .truncationMode(.middle)

                HStack {
                    Text(status.bytesText)
                        .font(.system(size: 11, design: .monospaced))
                        .monospacedDigit()
                        .foregroundStyle(RelayMacTheme.secondaryText)

                    Spacer()

                    if let speedText = status.speedText {
                        Text(speedText)
                            .font(.system(size: 11, design: .monospaced))
                            .monospacedDigit()
                            .foregroundStyle(RelayMacTheme.secondaryText)
                    }
                }

                if status.stage == .receiving {
                    ProgressView(value: status.totalBytes > 0 ? status.progress : 0.0)
                        .tint(status.accentColor)
                }
            }
            .padding(.horizontal, RelayMacTheme.space3)
            .padding(.bottom, RelayMacTheme.space3)

            Divider()
                .overlay(status.accentColor.opacity(0.18))

            HStack(spacing: 0) {
                Button {
                    appState.toggleReceiverPause()
                } label: {
                    Text(appState.isReceiverPaused ? "恢复" : "暂停")
                        .font(.system(size: 12, weight: .semibold, design: .monospaced))
                        .foregroundStyle(status.accentColor)
                        .frame(maxWidth: .infinity, minHeight: 34)
                }
                .buttonStyle(RelayInteractiveCellButtonStyle(hoverColor: status.accentColor.opacity(0.10)))

                Divider()
                    .frame(height: 34)
                    .overlay(status.accentColor.opacity(0.18))

                Button {
                    onClose()
                } label: {
                    Text("关闭")
                        .font(.system(size: 12, weight: .medium, design: .monospaced))
                        .foregroundStyle(RelayMacTheme.secondaryText)
                        .frame(maxWidth: .infinity, minHeight: 34)
                }
                .buttonStyle(RelayInteractiveCellButtonStyle())
            }
        }
        .background(
            RoundedRectangle(cornerRadius: RelayMacTheme.radiusMD)
                .fill(RelayMacTheme.surface)
        )
        .clipShape(RoundedRectangle(cornerRadius: RelayMacTheme.radiusMD))
        .overlay(
            RoundedRectangle(cornerRadius: RelayMacTheme.radiusMD)
                .stroke(status.accentColor.opacity(0.24), lineWidth: 1)
        )
    }
}

private struct FileReceiveDismissButtonStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .font(.caption.weight(.semibold))
            .frame(width: 22, height: 22)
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

private struct StatusBadge: View {
    let text: String
    let color: Color

    var body: some View {
        Text(text)
            .font(.caption.weight(.medium))
            .foregroundStyle(color)
            .padding(.horizontal, 8)
            .padding(.vertical, 3)
            .background(color.opacity(0.12), in: Capsule())
    }
}

private extension SharedFileReceiveStatus {
    var title: String {
        switch stage {
        case .receiving:
            return "正在接收文件"
        case .failed:
            return "文件接收失败"
        }
    }

    var systemImageName: String {
        switch stage {
        case .receiving:
            return "tray.and.arrow.down"
        case .failed:
            return "exclamationmark.triangle.fill"
        }
    }

    var accentColor: Color {
        switch stage {
        case .receiving:
            return RelayMacTheme.action
        case .failed:
            return RelayMacTheme.danger
        }
    }

    var bytesText: String {
        guard totalBytes > 0 else {
            return "\(Self.byteText(receivedBytes)) 已接收"
        }
        return "\(Self.byteText(receivedBytes)) / \(Self.byteText(totalBytes))"
    }

    var speedText: String? {
        guard let speedBytesPerSecond, speedBytesPerSecond > 0 else {
            return nil
        }
        return "\(Self.byteText(speedBytesPerSecond))/s"
    }

    var remainingText: String? {
        guard stage == .receiving, let remainingSeconds, remainingSeconds > 0 else {
            return nil
        }

        if remainingSeconds < 60 {
            return "剩余 \(remainingSeconds) 秒"
        }

        let minutes = remainingSeconds / 60
        let seconds = remainingSeconds % 60
        if minutes < 60 {
            return seconds > 0 ? "剩余 \(minutes) 分 \(seconds) 秒" : "剩余 \(minutes) 分"
        }

        let hours = minutes / 60
        let tailMinutes = minutes % 60
        return tailMinutes > 0 ? "剩余 \(hours) 小时 \(tailMinutes) 分" : "剩余 \(hours) 小时"
    }

    var updatedDate: Date {
        Date(timeIntervalSince1970: TimeInterval(updatedAt) / 1000)
    }

    static func byteText(_ bytes: Int64) -> String {
        ByteCountFormatter.string(fromByteCount: bytes, countStyle: .file)
    }
}
