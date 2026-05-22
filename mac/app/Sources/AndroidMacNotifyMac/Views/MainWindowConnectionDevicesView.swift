import AppKit
import SwiftUI

struct ConnectionDevicesView: View {
    @ObservedObject var appState: AppState

    var body: some View {
        VStack(alignment: .leading, spacing: 18) {
            HStack(spacing: 12) {
                Circle()
                    .fill(connectionAccent)
                    .frame(width: 10, height: 10)

                VStack(alignment: .leading, spacing: 4) {
                    Text(appState.connectionState.title)
                        .font(.headline.weight(.semibold))
                    Text(statusDescription)
                        .font(.callout)
                        .foregroundStyle(RelayMacTheme.secondaryText)
                }
            }
            .padding(16)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(RelayMacTheme.surface, in: RoundedRectangle(cornerRadius: 10))
            .overlay(
                RoundedRectangle(cornerRadius: 10)
                    .stroke(RelayMacTheme.border, lineWidth: 1)
            )

            TrustedDevicesView(appState: appState)
            RelayBehaviorSnapshotView()
            RelayRecoverySnapshotView(appState: appState)
        }
    }

    private var connectionAccent: Color {
        switch appState.connectionState {
        case .connected:
            return RelayMacTheme.accent
        case .waitingForPair, .disconnectedRetrying, .macReceiverPaused, .deviceRelayPaused:
            return RelayMacTheme.warning
        case .unpaired, .authFailed, .networkUnavailable:
            return RelayMacTheme.secondaryText
        }
    }

    private var statusDescription: String {
        if let pairedDeviceName = appState.pairedDeviceName {
            return "\(pairedDeviceName) 已连接。需要查看设备状态或恢复信息时，可在这里查看。"
        }
        return "在这里查看当前连接状态、设备与恢复信息。"
    }
}

private struct RelayBehaviorSnapshotView: View {
    var body: some View {
        VStack(alignment: .leading, spacing: 14) {
            RelaySectionHeader(title: "常用处理", detail: "默认行为")

            VStack(spacing: 0) {
                RuleExplanationRow(
                    systemImage: "number",
                    title: "验证码短信",
                    detail: "检测到 4-8 位验证码时优先提供复制。",
                    tone: .accent
                )
                RelayInsetDivider()
                RuleExplanationRow(
                    systemImage: "safari",
                    title: "链接分享",
                    detail: "保留来源应用与域名，可直接在 Mac 打开。",
                    tone: .success
                )
            }
        }
    }
}

private struct RelayRecoverySnapshotView: View {
    @ObservedObject var appState: AppState

    var body: some View {
        VStack(alignment: .leading, spacing: 14) {
            RelaySectionHeader(title: "恢复与诊断", detail: "服务状态")

            VStack(spacing: 0) {
                DiagnosticRow(title: "接力服务", value: receiverSummary, systemImage: "dot.radiowaves.left.and.right")
                RelayInsetDivider()
                DiagnosticRow(title: "Host", value: "\(appState.currentHost):\(appState.currentPort)", systemImage: "network")

                if let lastError = appState.lastError {
                    RelayInsetDivider()
                    DiagnosticRow(title: "最近错误", value: lastError, systemImage: "exclamationmark.triangle", tone: .warning)
                }
            }

            HStack(spacing: 8) {
                Button("复制诊断摘要") {
                    copyDiagnosticSummary()
                }
                    .buttonStyle(AnyButtonStyle(MenuActionButtonStyle(tone: .ghost)))
                Button("重新检查") {
                    appState.startLocalServer()
                }
                .buttonStyle(AnyButtonStyle(MenuActionButtonStyle(tone: .ghost)))
            }
        }
    }

    private var receiverSummary: String {
        switch appState.serverStatus {
        case let .running(host, port):
            return "\(host):\(port)"
        case .stopped:
            return "未启动"
        case .failed:
            return "异常"
        }
    }

    private func copyDiagnosticSummary() {
        let pasteboard = NSPasteboard.general
        pasteboard.clearContents()
        pasteboard.setString(diagnosticSummary, forType: .string)
        appState.actionFeedbackMessage = "已复制诊断摘要"
    }

    private var diagnosticSummary: String {
        let lines = [
            "连接状态: \(appState.connectionState.title)",
            "接力服务: \(receiverSummary)",
            "Mac: \(appState.macDisplayName)",
            "Android: \(appState.pairedDeviceName ?? "未配对")",
            "已信任设备: \(appState.registeredDevices.count) 台",
            "待批准配对: \(appState.pendingPairingRequests.count) 个",
            "最近错误: \(appState.lastError ?? "无")"
        ]
        return lines.joined(separator: "\n")
    }
}

private struct RuleExplanationRow: View {
    let systemImage: String
    let title: String
    let detail: String
    let tone: StateBadge.Tone

    var body: some View {
        HStack(alignment: .top, spacing: 12) {
            Image(systemName: systemImage)
                .foregroundStyle(iconColor)
                .frame(width: 22, height: 22)

            VStack(alignment: .leading, spacing: 4) {
                Text(title)
                    .font(.callout.weight(.medium))
                    .foregroundStyle(RelayMacTheme.primaryText)
                Text(detail)
                    .font(.caption)
                    .foregroundStyle(RelayMacTheme.secondaryText)
                    .fixedSize(horizontal: false, vertical: true)
            }

            Spacer()

            StateBadge(text: ruleToneText, tone: tone)
        }
        .padding(.horizontal, 0)
        .padding(.vertical, 10)
    }

    private var iconColor: Color {
        switch tone {
        case .accent:
            return RelayMacTheme.accent
        case .success:
            return RelayMacTheme.accent
        case .warning:
            return RelayMacTheme.warning
        case .neutral:
            return RelayMacTheme.secondaryText
        }
    }

    private var ruleToneText: String {
        switch tone {
        case .accent:
            return "即时"
        case .success:
            return "入账"
        case .warning:
            return "注意"
        case .neutral:
            return "静默"
        }
    }
}

private struct DiagnosticRow: View {
    let title: String
    let value: String
    let systemImage: String
    var tone: StateBadge.Tone = .neutral

    var body: some View {
        HStack(alignment: .top, spacing: 12) {
            Image(systemName: systemImage)
                .foregroundStyle(iconColor)
                .frame(width: 22, height: 22)

            Text(title)
                .font(.callout.weight(.medium))
                .foregroundStyle(RelayMacTheme.primaryText)
                .frame(width: 84, alignment: .leading)

            Text(value)
                .font(valueFont)
                .foregroundStyle(RelayMacTheme.secondaryText)
                .textSelection(.enabled)
                .lineLimit(2)
                .truncationMode(.middle)

            Spacer()
        }
        .padding(.horizontal, 0)
        .padding(.vertical, 10)
    }

    private var iconColor: Color {
        switch tone {
        case .warning:
            return RelayMacTheme.warning
        case .success:
            return RelayMacTheme.accent
        case .accent:
            return RelayMacTheme.accent
        case .neutral:
            return RelayMacTheme.secondaryText
        }
    }

    private var valueFont: Font {
        switch title {
        case "Host", "Mac ID", "Pairing Token", "保存目录":
            return .caption2.monospaced()
        default:
            return .callout
        }
    }
}
