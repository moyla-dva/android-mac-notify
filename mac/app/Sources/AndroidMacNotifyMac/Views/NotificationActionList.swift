import SwiftUI

struct NotificationActionList: View {
    let summary: LocalNotificationSummary
    @ObservedObject var appState: AppState
    var compact = false
    var hidingCompletedActions = false

    var body: some View {
        Group {
            if !actionCandidates.isEmpty {
                if compact {
                    VStack(alignment: .leading, spacing: 6) {
                        ForEach(actionCandidates) { action in
                            actionButton(action)
                        }
                    }
                } else {
                    HStack(spacing: 8) {
                        if let primaryAction {
                            actionButton(primaryAction)
                        }

                        if !secondaryActions.isEmpty {
                            Menu {
                                ForEach(secondaryActions) { action in
                                    Button {
                                        execute(action)
                                    } label: {
                                        Label(actionTitle(for: action), systemImage: systemImageName(for: action))
                                    }
                                }
                            } label: {
                                Label("更多", systemImage: "ellipsis.circle")
                            }
                            .controlSize(.regular)
                            .help("查看其他可执行动作")
                            .fixedSize(horizontal: true, vertical: false)
                        }
                    }
                }
            }
        }
    }

    private var actionCandidates: [ActionCandidate] {
        appState.visibleActionCandidates(
            for: summary,
            hidingCompletedActions: hidingCompletedActions
        )
    }

    private var primaryAction: ActionCandidate? {
        actionCandidates.first
    }

    private var secondaryActions: [ActionCandidate] {
        Array(actionCandidates.dropFirst())
    }

    private func execute(_ action: ActionCandidate) {
        appState.execute(action: action, from: summary)
    }

    @ViewBuilder
    private func actionButton(_ action: ActionCandidate) -> some View {
        let button = Button {
            execute(action)
        } label: {
            Label(actionTitle(for: action), systemImage: systemImageName(for: action))
        }

        if compact {
            button
                .buttonStyle(AnyButtonStyle(MenuActionButtonStyle(tone: actionTone(for: action))))
                .controlSize(.small)
                .help(actionHelp(for: action))
                .fixedSize(horizontal: true, vertical: false)
        } else {
            button
                .buttonStyle(.bordered)
                .controlSize(.regular)
                .help(actionHelp(for: action))
                .fixedSize(horizontal: true, vertical: false)
        }
    }

    private func actionTone(for action: ActionCandidate) -> MenuActionButtonStyle.Tone {
        switch action.kind {
        case .copyVerificationCode:
            return .amber
        case .openLink:
            return .blue
        case .openFile, .revealFile:
            return .green
        case .copyText, .copyFilePath:
            return .ghost
        case .showNotification, .recordHistory:
            return .ghost
        }
    }

    private func actionTitle(for action: ActionCandidate) -> String {
        guard appState.actionResult(for: action)?.status == .failed else {
            return action.title
        }
        return "重试\(action.title)"
    }

    private func systemImageName(for action: ActionCandidate) -> String {
        if appState.actionResult(for: action)?.status == .failed {
            return "arrow.clockwise"
        }
        return action.systemImageName
    }

    private func actionHelp(for action: ActionCandidate) -> String {
        guard let result = appState.actionResult(for: action), result.status == .failed else {
            return action.title
        }
        return result.message ?? "上次执行失败，可重试"
    }
}

struct MenuActionButtonStyle: ButtonStyle {
    enum Tone {
        case amber
        case blue
        case green
        case ghost
    }

    let tone: Tone

    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .font(.caption2.monospaced().weight(.semibold))
            .padding(.horizontal, 8)
            .padding(.vertical, 4)
            .foregroundStyle(foregroundColor.opacity(configuration.isPressed ? 0.86 : 1))
            .background(
                RoundedRectangle(cornerRadius: 5)
                    .fill(backgroundColor.opacity(configuration.isPressed ? pressedOpacity : 1))
            )
            .overlay(
                RoundedRectangle(cornerRadius: 5)
                    .stroke(borderColor, lineWidth: 1)
            )
    }

    private var foregroundColor: Color {
        switch tone {
        case .amber:
            return Color.black.opacity(0.82)
        case .blue:
            return Color.black.opacity(0.82)
        case .green:
            return Color.black.opacity(0.82)
        case .ghost:
            return RelayMacTheme.primaryText
        }
    }

    private var backgroundColor: Color {
        switch tone {
        case .amber:
            return RelayMacTheme.warning
        case .blue:
            return RelayMacTheme.action
        case .green:
            return RelayMacTheme.accent
        case .ghost:
            return .clear
        }
    }

    private var borderColor: Color {
        switch tone {
        case .amber:
            return RelayMacTheme.warning.opacity(0.34)
        case .blue:
            return RelayMacTheme.action.opacity(0.4)
        case .green:
            return RelayMacTheme.accent.opacity(0.4)
        case .ghost:
            return RelayMacTheme.borderStrong
        }
    }

    private var pressedOpacity: Double {
        switch tone {
        case .amber:
            return 0.92
        case .blue, .green, .ghost:
            return 0.78
        }
    }
}

struct AnyButtonStyle: ButtonStyle {
    private let bodyBuilder: (Configuration) -> AnyView

    init<S: ButtonStyle>(_ style: S) {
        bodyBuilder = { configuration in
            AnyView(style.makeBody(configuration: configuration))
        }
    }

    func makeBody(configuration: Configuration) -> some View {
        bodyBuilder(configuration)
    }
}

private extension ActionCandidate {
    var systemImageName: String {
        switch kind {
        case .copyVerificationCode:
            return "doc.on.doc"
        case .openLink:
            return "safari"
        case .copyText:
            return "text.quote"
        case .openFile:
            return "doc"
        case .revealFile:
            return "folder"
        case .copyFilePath:
            return "doc.on.clipboard"
        case .showNotification:
            return "bell"
        case .recordHistory:
            return "clock.arrow.circlepath"
        }
    }
}
