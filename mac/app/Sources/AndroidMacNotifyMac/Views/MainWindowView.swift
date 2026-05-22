import SwiftUI

struct MainWindowView: View {
    @ObservedObject var appState: AppState
    @State private var selectedSection: MainWindowSection = .history

    var body: some View {
        HStack(spacing: 0) {
            MainWindowSidebar(selectedSection: $selectedSection, appState: appState)

            Divider()
                .overlay(RelayMacTheme.border)

            VStack(alignment: .leading, spacing: 0) {
                MainWindowTitleBar()

                Divider()
                    .overlay(RelayMacTheme.border)

                ScrollView {
                    sectionContent
                        .padding(.horizontal, 18)
                        .padding(.vertical, 14)
                        .frame(maxWidth: .infinity, alignment: .topLeading)
                }
                .background(RelayMacTheme.window)
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
        }
        .background(RelayMacTheme.window)
        .foregroundStyle(RelayMacTheme.primaryText)
        .tint(RelayMacTheme.accent)
        .preferredColorScheme(.dark)
        .frame(minWidth: 860, minHeight: 600)
    }

    @ViewBuilder
    private var sectionContent: some View {
        switch selectedSection {
        case .history:
            RelayRecordListView(
                appState: appState,
                notifications: appState.recentNotifications
            )
        case .files:
            FileLedgerView(appState: appState)
        case .connectionDevices:
            ConnectionDevicesView(appState: appState)
        }
    }
}
