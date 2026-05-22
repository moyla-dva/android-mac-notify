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
                .padding(.top, 18)
                .padding(.bottom, 12)

            DottedDivider()
                .padding(.horizontal, 16)
                .padding(.bottom, 10)

            ScrollView {
                menuContent
                    .padding(.horizontal, 16)
                    .padding(.bottom, 10)
            }

            DottedDivider()
                .padding(.horizontal, 16)

            footer
                .padding(.horizontal, 16)
                .padding(.vertical, 12)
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

            if appState.statusCard != nil {
                MenuSection(title: "状态卡片", systemImage: "timer") {
                    StatusInlineCardView(appState: appState)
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

            if hasFileExchangeContent {
                MenuSection(title: "文件交接", systemImage: "arrow.left.arrow.right") {
                    VStack(alignment: .leading, spacing: 0) {
                        SharedFileReceiveInlineCardView(appState: appState)

                        if appState.sharedFileReceiveStatus != nil && !appState.pendingOutboundFiles.isEmpty {
                            DottedDivider()
                        }

                        ForEach(Array(appState.pendingOutboundFiles.prefix(2).enumerated()), id: \.element.id) { index, file in
                            MenuOutboundFileRow(file: file)
                            if index < min(appState.pendingOutboundFiles.count, 2) - 1 {
                                DottedDivider()
                            }
                        }
                    }
                }
            }

            if !appState.actionInboxNotifications.isEmpty {
                MenuSection(title: "待处理动作", systemImage: "bolt.horizontal.circle") {
                    VStack(alignment: .leading, spacing: 0) {
                        ForEach(Array(appState.actionInboxNotifications.prefix(3)), id: \.eventId) { summary in
                            MenuNotificationRow(summary: summary, appState: appState)
                            if summary.eventId != appState.actionInboxNotifications.prefix(3).last?.eventId {
                                DottedDivider()
                            }
                        }

                        let remainingCount = appState.actionInboxNotifications.count - 3
                        if remainingCount > 0 {
                            DottedDivider()
                            Button {
                                onShowMainWindow()
                            } label: {
                                HStack {
                                    Text("还有 \(remainingCount) 条待处理")
                                        .font(.system(size: 10.5, weight: .bold, design: .monospaced))
                                    Image(systemName: "arrow.right")
                                        .font(.system(size: 9.5, weight: .bold))
                                }
                                .foregroundStyle(RelayMacTheme.accent)
                                .frame(maxWidth: .infinity, alignment: .leading)
                                .padding(.vertical, 8)
                            }
                            .buttonStyle(.plain)
                            .help("打开接力记录查看全部待处理动作")
                        }
                    }
                }
            }
        }
    }

    private var footer: some View {
        HStack {
            Button {
                appState.toggleReceiverPause()
            } label: {
                Text(appState.isReceiverPaused ? "RESUME RELAY" : "PAUSE RELAY")
                    .font(.system(size: 9.5, weight: .bold, design: .monospaced))
                    .foregroundStyle(RelayMacTheme.mutedText)
            }
            .buttonStyle(.plain)

            Spacer()

            Button {
                onShowMainWindow()
            } label: {
                Text("OPEN LEDGER ↗")
                    .font(.system(size: 9.5, weight: .bold, design: .monospaced))
                    .foregroundStyle(RelayMacTheme.accent)
            }
            .buttonStyle(.plain)
        }
    }

    private var hasFileExchangeContent: Bool {
        appState.sharedFileReceiveStatus != nil ||
            !appState.pendingOutboundFiles.isEmpty
    }

    private var isMenuQuiet: Bool {
        appState.actionFeedbackMessage == nil &&
            appState.lastError == nil &&
            appState.statusCard == nil &&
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

private struct DottedDivider: View {
    var body: some View {
        Line()
            .stroke(style: StrokeStyle(lineWidth: 1, dash: [2]))
            .foregroundStyle(RelayMacTheme.borderStrong)
            .frame(height: 1)
            .opacity(0.6)
    }
}

private struct Line: Shape {
    func path(in rect: CGRect) -> Path {
        var path = Path()
        path.move(to: CGPoint(x: 0, y: 0))
        path.addLine(to: CGPoint(x: rect.width, y: 0))
        return path
    }
}
