import SwiftUI

enum MainWindowSection: String, CaseIterable, Identifiable {
    case history
    case files
    case connectionDevices

    var id: String { rawValue }

    var title: String {
        switch self {
        case .history:
            return "记录"
        case .files:
            return "文件"
        case .connectionDevices:
            return "连接"
        }
    }
}

struct MainWindowTopBar: View {
    @Binding var selectedSection: MainWindowSection
    @ObservedObject var appState: AppState

    var body: some View {
        HStack(spacing: 12) {
            HStack(spacing: 4) {
                ForEach(MainWindowSection.allCases) { section in
                    TopTabPill(
                        title: section.title,
                        badgeCount: badgeCount(for: section),
                        isSelected: selectedSection == section
                    ) {
                        selectedSection = section
                    }
                }
            }
            .padding(3)
            .background(Color.white.opacity(0.05), in: RoundedRectangle(cornerRadius: 10, style: .continuous))
            .overlay(
                RoundedRectangle(cornerRadius: 10, style: .continuous)
                    .stroke(Color.white.opacity(0.08), lineWidth: 1)
            )

            Spacer()

            HStack(spacing: 8) {
                Circle()
                    .fill(connectionAccent)
                    .frame(width: 7, height: 7)
                    .shadow(color: isConnected ? RelayMacTheme.accent.opacity(0.45) : .clear, radius: 4)

                Text(deviceLabel)
                    .font(.system(size: 12, weight: .medium))
                    .foregroundStyle(RelayMacTheme.primaryText)
                    .lineLimit(1)

                Button(receiverControlTitle) {
                    switch appState.serverStatus {
                    case .running:
                        appState.toggleReceiverPause()
                    case .stopped, .failed:
                        appState.startLocalServer()
                    }
                }
                .buttonStyle(ConduitGhostPillButtonStyle())
            }
        }
        .padding(.horizontal, 20)
        .padding(.vertical, 12)
    }

    private var receiverControlTitle: String {
        switch appState.serverStatus {
        case .running:
            return appState.isReceiverPaused ? "恢复" : "暂停"
        case .stopped, .failed:
            return "启动"
        }
    }

    private var isConnected: Bool {
        if case .connected = appState.connectionState {
            return true
        }
        return false
    }

    private var connectionAccent: Color {
        if appState.isReceiverPaused {
            return Color.white.opacity(0.32)
        }
        switch appState.connectionState {
        case .connected:
            return RelayMacTheme.accent
        case .waitingForPair, .disconnectedRetrying, .deviceRelayPaused:
            return RelayMacTheme.warning
        default:
            return Color.white.opacity(0.32)
        }
    }

    private var deviceLabel: String {
        appState.pairedDeviceName ?? appState.registeredDevices.first?.displayName ?? "等待手机连接"
    }

    private func badgeCount(for section: MainWindowSection) -> Int {
        switch section {
        case .history:
            return 0
        case .files:
            return appState.pendingOutboundFiles.count
        case .connectionDevices:
            return appState.pendingPairingRequests.count
        }
    }
}

private struct TopTabPill: View {
    let title: String
    let badgeCount: Int
    let isSelected: Bool
    let action: () -> Void

    @State private var isHovered = false

    var body: some View {
        Button(action: action) {
            HStack(spacing: 5) {
                Text(title)
                    .font(.system(size: 12, weight: isSelected ? .semibold : .medium))
                    .foregroundStyle(isSelected ? RelayMacTheme.primaryButtonInk : (isHovered ? .white : RelayMacTheme.secondaryText))

                if badgeCount > 0 {
                    Text("\(badgeCount)")
                        .font(.system(size: 10, weight: .semibold, design: .monospaced))
                        .monospacedDigit()
                        .foregroundStyle(isSelected ? RelayMacTheme.primaryButtonInk : .white)
                        .padding(.horizontal, 5)
                        .padding(.vertical, 1)
                        .background(
                            Capsule()
                                .fill(isSelected ? Color.black.opacity(0.14) : RelayMacTheme.accent.opacity(0.35))
                        )
                }
            }
            .padding(.horizontal, 14)
            .padding(.vertical, 6)
            .background(
                RoundedRectangle(cornerRadius: 7, style: .continuous)
                    .fill(isSelected ? RelayMacTheme.primaryButtonBackground : (isHovered ? Color.white.opacity(0.06) : Color.clear))
            )
        }
        .buttonStyle(ConduitTactileButtonStyle())
        .onHover { isHovered = $0 }
    }
}
