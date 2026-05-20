import SwiftUI

struct MenuHeader: View {
    @ObservedObject var appState: AppState

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack(alignment: .center, spacing: 10) {
                HStack(spacing: 6) {
                    Circle()
                        .fill(connectionColor)
                        .frame(width: 6, height: 6)
                    Text(connectionHeadline)
                        .font(.caption2.monospaced().weight(.semibold))
                        .foregroundStyle(RelayMacTheme.secondaryText)
                }

                Spacer(minLength: 10)

                if let statusSnapshot = compactDeviceState {
                    Text(statusSnapshot)
                        .font(.caption2.monospaced())
                        .foregroundStyle(RelayMacTheme.secondaryText)
                        .lineLimit(1)
                }

                Button {
                    toggleReceiver()
                } label: {
                    Image(systemName: receiverButtonSymbol)
                        .font(.system(size: 13, weight: .medium))
                        .frame(width: 24, height: 24)
                }
                .buttonStyle(.plain)
                .foregroundStyle(RelayMacTheme.primaryText)
                .background(RelayMacTheme.surfaceMuted, in: RoundedRectangle(cornerRadius: 7))
                .help(receiverButtonHelp)
            }

            VStack(alignment: .leading, spacing: 3) {
                Text(appState.connectionState.title)
                    .font(.headline.weight(.semibold))
                    .foregroundStyle(RelayMacTheme.primaryText)
                Text(statusLine)
                    .font(.caption)
                    .foregroundStyle(RelayMacTheme.secondaryText)
                    .lineLimit(2)
            }
        }
        .padding(.bottom, 6)
    }

    private var statusLine: String {
        if let deviceName = appState.pairedDeviceName, !deviceName.isEmpty {
            switch appState.connectionState {
            case .connected:
                return "新的接力事件会先出现在这里。"
            case .waitingForPair:
                return "\(deviceName) 正在等待这台 Mac 确认。"
            case .macReceiverPaused:
                return "\(deviceName) 已暂停接收，恢复后继续接力。"
            case .deviceRelayPaused:
                return "这台手机已暂停接力，配对关系仍然保留。"
            case .disconnectedRetrying:
                return "正在重新确认 \(deviceName) 是否在线。"
            case .authFailed:
                return "\(deviceName) 需要重新配对后才能继续接力。"
            case .networkUnavailable:
                return "本机网络不可用，暂时无法接住来自 \(deviceName) 的事件。"
            case .unpaired:
                break
            }
        }

        if let summary = appState.lastNotificationSummary {
            return "最近接力 \(summary.receivedRelativeText) · 今日 \(appState.notificationsReceived) 条"
        }
        return "等待新的接力事件"
    }

    private var compactDeviceState: String? {
        guard let deviceName = appState.pairedDeviceName, !deviceName.isEmpty else {
            return nil
        }

        switch appState.connectionState {
        case .connected:
            return "\(deviceName) · 同一 Wi-Fi"
        case .waitingForPair:
            return "\(deviceName) · 待确认"
        case .macReceiverPaused:
            return "\(deviceName) · Mac 已暂停"
        case .deviceRelayPaused:
            return "\(deviceName) · 已暂停"
        case .disconnectedRetrying:
            return "\(deviceName) · 重连中"
        case .authFailed:
            return "\(deviceName) · 需重连"
        case .networkUnavailable:
            return "\(deviceName) · 网络异常"
        case .unpaired:
            return nil
        }
    }

    private var connectionHeadline: String {
        switch appState.connectionState {
        case .connected:
            return "接收中"
        case .waitingForPair:
            return "待确认"
        case .macReceiverPaused, .deviceRelayPaused:
            return "已暂停"
        case .disconnectedRetrying:
            return "等待中"
        case .authFailed:
            return "需重连"
        case .networkUnavailable:
            return "网络异常"
        case .unpaired:
            return "未连接"
        }
    }

    private var connectionColor: Color {
        switch appState.connectionState {
        case .connected:
            return RelayMacTheme.accent
        case .waitingForPair, .disconnectedRetrying, .macReceiverPaused, .deviceRelayPaused:
            return RelayMacTheme.warning
        case .unpaired, .authFailed, .networkUnavailable:
            return RelayMacTheme.secondaryText
        }
    }

    private var receiverButtonSymbol: String {
        switch appState.serverStatus {
        case .running:
            return appState.isReceiverPaused ? "play.circle" : "pause.circle"
        case .stopped, .failed:
            return "play.circle"
        }
    }

    private var receiverButtonHelp: String {
        switch appState.serverStatus {
        case .running:
            return appState.isReceiverPaused ? "恢复接力" : "暂停接力"
        case .stopped, .failed:
            return "开始接力"
        }
    }

    private func toggleReceiver() {
        switch appState.serverStatus {
        case .running:
            appState.toggleReceiverPause()
        case .stopped, .failed:
            appState.startLocalServer()
        }
    }
}
