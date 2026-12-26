import SwiftUI

struct MainWindowView: View {
    @ObservedObject var appState: AppState
    @State private var selectedSection: MainWindowSection = .history

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            MainWindowTopBar(selectedSection: $selectedSection, appState: appState)

            Rectangle()
                .fill(Color.white.opacity(0.08))
                .frame(height: 1)

            ScrollView {
                sectionContent
                    .padding(.horizontal, 20)
                    .padding(.vertical, 16)
                    .frame(maxWidth: .infinity, alignment: .topLeading)
            }
        }
        .background(
            VisualEffectView(material: .underWindowBackground, blendingMode: .behindWindow, state: .active)
                .overlay(Color.black.opacity(0.32))
        )
        .foregroundStyle(RelayMacTheme.primaryText)
        .tint(RelayMacTheme.accent)
        .preferredColorScheme(.dark)
        .frame(minWidth: 580, minHeight: 440)
    }

    @ViewBuilder
    private var sectionContent: some View {
        switch selectedSection {
        case .history:
            RelayRecordListView(
                appState: appState,
                notifications: mergedHistoryNotifications
            )
        case .files:
            FileLedgerView(appState: appState)
        case .connectionDevices:
            ConnectionDevicesView(appState: appState)
        }
    }

    private var mergedHistoryNotifications: [LocalNotificationSummary] {
        var seen: Set<String> = []
        var merged: [LocalNotificationSummary] = []
        for summary in appState.transientNotifications + appState.recentNotifications {
            if seen.insert(summary.eventId).inserted {
                merged.append(summary)
            }
        }
        return merged.sorted { $0.receivedAt > $1.receivedAt }
    }
}
