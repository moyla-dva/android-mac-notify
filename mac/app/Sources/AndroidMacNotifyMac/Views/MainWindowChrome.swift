import SwiftUI

struct MainWindowTitleBar: View {
    var body: some View {
        HStack {
            Spacer()
            Text("Android Mac Notify – Operational Ledger")
                .font(.system(size: 11.5, design: .monospaced))
                .foregroundStyle(RelayMacTheme.secondaryText)
                .opacity(0.85)
            Spacer()
        }
        .frame(height: 38)
    }
}

enum MainWindowSection: String, CaseIterable, Identifiable {
    case history
    case files
    case connectionDevices

    var id: String {
        rawValue
    }
}

struct MainWindowSidebar: View {
    @Binding var selectedSection: MainWindowSection
    @ObservedObject var appState: AppState

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            Spacer().frame(height: 38)

            Text("WORKSPACE")
                .font(.system(size: 9.5, weight: .semibold, design: .monospaced))
                .foregroundStyle(RelayMacTheme.mutedText)
                .padding(.horizontal, 14)
                .padding(.top, 18)
                .padding(.bottom, 12)

            VStack(alignment: .leading, spacing: 4) {
                ForEach(MainWindowSection.allCases) { section in
                    Button {
                        selectedSection = section
                    } label: {
                        HStack(spacing: 8) {
                            Rectangle()
                                .fill(selectedSection == section ? RelayMacTheme.accent : Color.clear)
                                .frame(width: 2.5, height: 16)

                            Text(sidebarTitle(for: section))
                                .font(.system(size: 12.5, weight: selectedSection == section ? .semibold : .regular, design: .monospaced))
                                .foregroundStyle(selectedSection == section ? RelayMacTheme.primaryText : RelayMacTheme.secondaryText)
                                .lineLimit(1)

                            Spacer()

                            if count(for: section) > 0 {
                                Text("\(count(for: section))")
                                    .font(.system(size: 8.5, weight: .semibold, design: .monospaced))
                                    .foregroundStyle(badgeForeground(for: section))
                                    .padding(.horizontal, 6)
                                    .padding(.vertical, 2)
                                    .background(badgeBackground(for: section), in: Capsule())
                            }
                        }
                        .padding(.vertical, 8)
                        .padding(.trailing, 8)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .background(selectedSection == section ? RelayMacTheme.selected : Color.clear)
                    }
                    .buttonStyle(.plain)
                }
            }

            Spacer()

            Divider()
                .overlay(RelayMacTheme.border)
                .padding(.horizontal, 14)
                .padding(.bottom, 12)

            VStack(alignment: .leading, spacing: 6) {
                HStack(spacing: 6) {
                    Circle()
                        .fill(connectionAccent)
                        .frame(width: 7, height: 7)
                    Text(sidebarDeviceName)
                        .font(.system(size: 11.5, weight: .semibold))
                        .foregroundStyle(RelayMacTheme.primaryText)
                        .lineLimit(1)
                }

                Text(sidebarDeviceIPOnly)
                    .font(.system(size: 9.5, design: .monospaced))
                    .foregroundStyle(RelayMacTheme.mutedText)
                    .lineLimit(1)
            }
            .padding(.horizontal, 14)
            .padding(.bottom, 18)
        }
        .frame(width: 172)
        .background(RelayMacTheme.sidebar)
    }

    private func sidebarTitle(for section: MainWindowSection) -> String {
        switch section {
        case .history:
            return "[L] Ledger 历史"
        case .files:
            return "[F] 共享文件"
        case .connectionDevices:
            return "[D] 设备诊断"
        }
    }

    private func count(for section: MainWindowSection) -> Int {
        switch section {
        case .history:
            return appState.recentNotifications.count
        case .files:
            return appState.recentSharedFileDeliveryGroups.count + appState.pendingOutboundFiles.count
        case .connectionDevices:
            return appState.pendingPairingRequests.count
        }
    }

    private var sidebarDeviceName: String {
        appState.pairedDeviceName ?? appState.registeredDevices.first?.displayName ?? "等待 Android"
    }

    private var sidebarDeviceIPOnly: String {
        appState.currentHost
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

    private func badgeForeground(for section: MainWindowSection) -> Color {
        if section == .history && selectedSection == section {
            return Color.black.opacity(0.82)
        }
        return RelayMacTheme.secondaryText
    }

    private func badgeBackground(for section: MainWindowSection) -> Color {
        if section == .history {
            return RelayMacTheme.warning
        }
        return RelayMacTheme.surfaceMuted
    }
}
