import SwiftUI

struct StatusMenuView: View {
    @ObservedObject var appState: AppState
    let onShowMainWindow: () -> Void
    let onShowSettings: () -> Void

    init(
        appState: AppState,
        onShowMainWindow: @escaping () -> Void = { MainWindowPresenter.show() },
        onShowSettings: @escaping () -> Void = {}
    ) {
        self.appState = appState
        self.onShowMainWindow = onShowMainWindow
        self.onShowSettings = onShowSettings
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            MenuHeader(appState: appState)
                .padding(.horizontal, 16)
                .padding(.top, 14)
                .padding(.bottom, 8)

            ScrollView {
                menuContent
                    .padding(.horizontal, 16)
                    .padding(.bottom, 10)
            }

            Divider()
                .overlay(RelayMacTheme.border)
                .padding(.horizontal, 16)

            footer
                .padding(.horizontal, 16)
                .padding(.vertical, 10)
        }
        .frame(width: 348, height: 452)
        .background(RelayMacTheme.window)
        .foregroundStyle(RelayMacTheme.primaryText)
        .tint(RelayMacTheme.accent)
        .preferredColorScheme(.dark)
    }

    @ViewBuilder
    private var menuContent: some View {
        VStack(alignment: .leading, spacing: 14) {
            if let actionFeedbackMessage = appState.actionFeedbackMessage {
                Label(
                    actionFeedbackMessage,
                    systemImage: appState.actionFeedbackIsFailure ? "exclamationmark.triangle" : "checkmark.circle"
                )
                .font(.callout)
                .foregroundStyle(appState.actionFeedbackIsFailure ? RelayMacTheme.warning : RelayMacTheme.secondaryText)
            }

            if let lastError = appState.lastError {
                Label(lastError, systemImage: "exclamationmark.triangle")
                    .font(.callout)
                    .foregroundStyle(RelayMacTheme.danger)
            }

            if isMenuQuiet {
                MenuQuietStateRow()
            }

            if !appState.actionInboxNotifications.isEmpty {
                MenuSection(title: "待处理动作", systemImage: "bolt.horizontal.circle") {
                    VStack(alignment: .leading, spacing: 0) {
                        ForEach(Array(appState.actionInboxNotifications.prefix(3)), id: \.eventId) { summary in
                            MenuNotificationRow(summary: summary, appState: appState)
                            if summary.eventId != appState.actionInboxNotifications.prefix(3).last?.eventId {
                                Divider()
                                    .overlay(RelayMacTheme.border)
                                    .padding(.leading, 38)
                            }
                        }

                        let remainingCount = appState.actionInboxNotifications.count - 3
                        if remainingCount > 0 {
                            Divider()
                                .overlay(RelayMacTheme.border)
                                .padding(.leading, 38)
                            Button {
                                onShowMainWindow()
                            } label: {
                                Label("还有 \(remainingCount) 条待处理", systemImage: "arrow.right.circle")
                                    .frame(maxWidth: .infinity, alignment: .leading)
                            }
                            .buttonStyle(.borderless)
                            .controlSize(.small)
                            .help("打开接力记录查看全部待处理动作")
                        }
                    }
                }
            }

            if hasFileExchangeContent {
                MenuSection(title: "文件交接", systemImage: "arrow.left.arrow.right") {
                    VStack(alignment: .leading, spacing: 0) {
                        SharedFileReceiveInlineCardView(appState: appState)

                        if appState.sharedFileReceiveStatus != nil && !appState.pendingOutboundFiles.isEmpty {
                            Divider()
                                .overlay(RelayMacTheme.border)
                                .padding(.leading, 38)
                        }

                        ForEach(Array(appState.pendingOutboundFiles.prefix(2).enumerated()), id: \.element.id) { index, file in
                            MenuOutboundFileRow(file: file)
                            if index < min(appState.pendingOutboundFiles.count, 2) - 1 {
                                Divider()
                                    .overlay(RelayMacTheme.border)
                                    .padding(.leading, 38)
                            }
                        }
                    }
                }
            }

            if !appState.pendingPairingRequests.isEmpty {
                MenuSection(title: "配对请求", systemImage: "person.crop.circle.badge.questionmark") {
                    VStack(alignment: .leading, spacing: 8) {
                        ForEach(appState.pendingPairingRequests.prefix(3), id: \.requestId) { request in
                            MenuPairingRow(request: request, appState: appState)
                        }
                    }
                }
            }
        }
    }

    private var footer: some View {
        HStack {
            Button {
                onShowMainWindow()
            } label: {
                Text("查看历史记录")
            }
            .help("打开接力记录")

            Spacer()

            HStack(spacing: 8) {
                Text("⌘K")
                    .font(.caption2.monospaced())
                    .foregroundStyle(RelayMacTheme.mutedText)
                    .padding(.horizontal, 6)
                    .padding(.vertical, 3)
                    .background(RelayMacTheme.surfaceMuted, in: RoundedRectangle(cornerRadius: 6))

                Button {
                    onShowSettings()
                } label: {
                    Text("设置")
                }
            }
        }
        .buttonStyle(.borderless)
        .font(.caption2.monospaced().weight(.semibold))
        .foregroundStyle(RelayMacTheme.secondaryText)
    }

    private var hasFileExchangeContent: Bool {
        appState.sharedFileReceiveStatus != nil ||
            !appState.pendingOutboundFiles.isEmpty
    }

    private var isMenuQuiet: Bool {
        appState.actionFeedbackMessage == nil &&
            appState.lastError == nil &&
            appState.actionInboxNotifications.isEmpty &&
            !hasFileExchangeContent &&
            appState.pendingPairingRequests.isEmpty
    }
}

private struct MenuQuietStateRow: View {
    var body: some View {
        HStack(alignment: .top, spacing: 12) {
            Image(systemName: "checkmark.circle")
                .foregroundStyle(RelayMacTheme.accent)
                .frame(width: 18, height: 18)

            VStack(alignment: .leading, spacing: 3) {
                Text("暂时没有需要你处理的动作")
                    .font(.callout.weight(.semibold))
                Text("低优先级事件会进入历史；新的接力事件会在这里提醒你。")
                    .font(.caption)
                    .foregroundStyle(RelayMacTheme.secondaryText)
            }
        }
        .padding(10)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(RelayMacTheme.surfaceRaised, in: RoundedRectangle(cornerRadius: 8))
        .overlay(
            RoundedRectangle(cornerRadius: 8)
                .stroke(RelayMacTheme.border, lineWidth: 1)
        )
    }
}
