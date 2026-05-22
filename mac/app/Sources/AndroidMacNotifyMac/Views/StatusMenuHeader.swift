import SwiftUI

struct MenuHeader: View {
    @ObservedObject var appState: AppState

    var body: some View {
        HStack(alignment: .center) {
            Text("ANDROID MAC NOTIFY")
                .font(.system(size: 9.5, weight: .bold, design: .monospaced))
                .foregroundStyle(RelayMacTheme.mutedText)

            Spacer()

            HStack(spacing: 6) {
                Circle()
                    .fill(headerStateDotColor)
                    .frame(width: 7, height: 7)
                Text(headerStateText)
                    .font(.system(size: 10, weight: .bold, design: .monospaced))
                    .foregroundStyle(RelayMacTheme.primaryText)
            }
        }
        .padding(.vertical, 2)
    }

    private var headerStateDotColor: Color {
        switch appState.connectionState {
        case .connected:
            return RelayMacTheme.accent
        case .waitingForPair, .macReceiverPaused, .deviceRelayPaused, .disconnectedRetrying:
            return RelayMacTheme.warning
        default:
            return RelayMacTheme.secondaryText
        }
    }

    private var headerStateText: String {
        if let deviceName = appState.pairedDeviceName, !deviceName.isEmpty {
            switch appState.connectionState {
            case .connected:
                return "已连接 \(deviceName)"
            case .waitingForPair:
                return "等待确认 \(deviceName)"
            case .macReceiverPaused, .deviceRelayPaused:
                return "已暂停 \(deviceName)"
            case .disconnectedRetrying:
                return "正在重连 \(deviceName)"
            default:
                return "未连接"
            }
        }
        return "未连接"
    }
}
