import SwiftUI

struct TrustedDevicesView: View {
    @ObservedObject var appState: AppState

    var body: some View {
        VStack(alignment: .leading, spacing: 14) {
            RelaySectionHeader(
                title: "已信任设备",
                detail: appState.registeredDevices.isEmpty ? "暂无" : "\(appState.registeredDevices.count) 台"
            )

            if !appState.pendingPairingRequests.isEmpty {
                VStack(alignment: .leading, spacing: 10) {
                    RelaySectionHeader(title: "待确认配对", detail: "\(appState.pendingPairingRequests.count) 个")
                    ForEach(appState.pendingPairingRequests, id: \.requestId) { request in
                        PairingApprovalRow(request: request, appState: appState)
                            .padding(10)
                            .background(RelayMacTheme.warning.opacity(0.12), in: RoundedRectangle(cornerRadius: 8))
                    }
                }
            }

            if appState.registeredDevices.isEmpty {
                RelayEmptyState(
                    systemImage: "iphone.slash",
                    title: "还没有信任设备",
                    message: "配对通过后，设备会出现在这里。"
                )
            } else {
                let devices = appState.registeredDevices
                VStack(spacing: 0) {
                    ForEach(devices, id: \.deviceId) { device in
                        TrustedDeviceRow(device: device)
                        if device.deviceId != devices.last?.deviceId {
                            RelayInsetDivider()
                        }
                    }
                }
            }
        }
    }
}

private struct TrustedDeviceRow: View {
    let device: LocalRegisteredDevice

    var body: some View {
        HStack(alignment: .top, spacing: 12) {
            Image(systemName: "iphone.gen3")
                .foregroundStyle(RelayMacTheme.secondaryText)
                .frame(width: 22, height: 22)

            VStack(alignment: .leading, spacing: 4) {
                Text(device.displayName)
                    .font(.callout.weight(.medium))
                    .foregroundStyle(RelayMacTheme.primaryText)
                Text("\(device.platform) · \(lastSeenText)")
                    .font(.caption2.monospaced())
                    .foregroundStyle(RelayMacTheme.secondaryText)
            }

            Spacer(minLength: 12)

            StateBadge(text: relayStateText, tone: relayStateTone)
        }
        .padding(.horizontal, 0)
        .padding(.vertical, 10)
    }

    private var lastSeenText: String {
        let date = Date(timeIntervalSince1970: TimeInterval(device.lastSeenAt) / 1000)
        return "最后在线 \(date.formatted(date: .omitted, time: .shortened))"
    }

    private var relayStateText: String {
        switch device.relayState {
        case .active:
            return "可用"
        case .paused:
            return "已暂停"
        case .none:
            return "未知"
        }
    }

    private var relayStateTone: StateBadge.Tone {
        switch device.relayState {
        case .active:
            return .success
        case .paused:
            return .warning
        case .none:
            return .neutral
        }
    }
}
