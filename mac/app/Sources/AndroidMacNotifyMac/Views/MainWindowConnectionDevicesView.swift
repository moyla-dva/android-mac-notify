import AppKit
import SwiftUI

struct ConnectionDevicesView: View {
    @ObservedObject var appState: AppState

    var body: some View {
        VStack(alignment: .leading, spacing: 18) {
            HStack(spacing: 12) {
                Circle()
                    .fill(connectionAccent)
                    .frame(width: 9, height: 9)

                VStack(alignment: .leading, spacing: 3) {
                    Text(appState.connectionState.title)
                        .font(.system(size: 14, weight: .semibold))
                        .foregroundStyle(.white)
                    Text(statusDescription)
                        .font(.system(size: 12))
                        .foregroundStyle(RelayMacTheme.secondaryText)
                }
            }
            .padding(16)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(Color.white.opacity(0.04), in: RoundedRectangle(cornerRadius: 12, style: .continuous))
            .overlay(
                RoundedRectangle(cornerRadius: 12, style: .continuous)
                    .stroke(Color.white.opacity(0.08), lineWidth: 1)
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
        switch appState.connectionState {
        case let .connected(deviceName):
            return "\(deviceName) 已连接，验证码、文件与链接将自动在两台设备间接力。"
        case .waitingForPair:
            return "本地接力服务已启动，在手机端发起连接并在 Mac 确认即可完成配对。"
        case .disconnectedRetrying:
            let deviceName = appState.pairedDeviceName ?? "手机"
            return "暂时联系不上 \(deviceName)，请确认两台设备在同一局域网或热点下。"
        case let .macReceiverPaused(deviceName):
            return "Mac 端已暂停接收来自 \(deviceName) 的消息，点击上方「恢复」可继续。"
        case let .deviceRelayPaused(deviceName):
            return "\(deviceName) 已暂停接力，可在手机端轻点连线恢复。"
        case .authFailed:
            return "旧配对凭证已失效，请在手机端重新发起配对。"
        case .networkUnavailable:
            return "当前没有可用的局域网或热点连接。"
        case .unpaired:
            return "在这里查看当前连接状态、设备与恢复信息。"
        }
    }
}

private struct RelayBehaviorSnapshotView: View {
    var body: some View {
        VStack(alignment: .leading, spacing: 14) {
            RelaySectionHeader(title: "常用处理", detail: "默认行为")

            VStack(spacing: 0) {
                RuleExplanationRow(
                    systemImage: "number",
                    title: "短信验证码",
                    detail: "收到后自动写入剪贴板（60 秒后安全清理），顶部悬浮胶囊即时提示。",
                    tone: .accent
                )
                RelayInsetDivider()
                RuleExplanationRow(
                    systemImage: "arrow.left.arrow.right",
                    title: "文件与链接",
                    detail: "支持拖入菜单栏发给手机，或从手机分享文件、网页和文本到 Mac。",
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
                DiagnosticRow(title: "局域网地址", value: "\(appState.currentHost):\(appState.currentPort)", systemImage: "network")

                if let lastError = appState.lastError {
                    RelayInsetDivider()
                    DiagnosticRow(title: "最近错误", value: lastError, systemImage: "exclamationmark.triangle", tone: .warning)
                }
            }

            HStack(spacing: 8) {
                Button("复制诊断摘要") {
                    copyDiagnosticSummary()
                }
                .buttonStyle(ConduitGhostPillButtonStyle())

                Button("重新检查") {
                    appState.startLocalServer()
                }
                .buttonStyle(ConduitGhostPillButtonStyle())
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
        case "局域网地址", "Host", "Mac ID", "Pairing Token", "保存目录":
            return .caption2.monospaced()
        default:
            return .callout
        }
    }
}
