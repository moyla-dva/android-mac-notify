import SwiftUI

struct StatusFloatingCardView: View {
    @ObservedObject var appState: AppState

    var body: some View {
        if let card = appState.statusCard {
            StatusCardContent(card: card, isFloating: true) {
                appState.dismissStatusCard()
            }
            .padding(10)
        }
    }
}

struct StatusInlineCardView: View {
    @ObservedObject var appState: AppState

    var body: some View {
        if let card = appState.statusCard {
            StatusCardContent(card: card, isFloating: false) {
                appState.dismissStatusCard()
            }
        }
    }
}

private struct StatusCardContent: View {
    let card: StatusCardState
    let isFloating: Bool
    let onClose: () -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack(alignment: .top, spacing: 10) {
                Image(systemName: card.systemImageName)
                    .font(.body.weight(.semibold))
                    .foregroundStyle(card.accentColor)
                    .frame(width: 22, height: 22)

                VStack(alignment: .leading, spacing: 3) {
                    Text(card.title)
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(RelayMacTheme.primaryText)
                    Text(card.appName)
                        .font(.caption2.monospaced())
                        .foregroundStyle(RelayMacTheme.secondaryText)
                }

                Spacer()

                if let etaText = card.etaText {
                    Text(etaText)
                        .font(.caption.monospaced().weight(.semibold))
                        .foregroundStyle(card.accentColor)
                }

                Button(action: onClose) {
                    Image(systemName: "xmark")
                }
                .buttonStyle(AnyButtonStyle(StatusCardDismissButtonStyle()))
                .help("关闭状态卡片")
            }

            ProgressView(value: card.stage.progress)
                .tint(card.accentColor)

            Text(card.detail)
                .font(.caption)
                .foregroundStyle(RelayMacTheme.secondaryText)
                .lineLimit(2)

            Text("更新于 \(card.updatedDate, style: .time)")
                .font(.caption2.monospacedDigit())
                .foregroundStyle(RelayMacTheme.mutedText)
        }
        .padding(12)
        .frame(width: isFloating ? 320 : nil, alignment: .leading)
        .background(isFloating ? RelayMacTheme.surfaceRaised : RelayMacTheme.surface, in: RoundedRectangle(cornerRadius: 8))
        .overlay(
            RoundedRectangle(cornerRadius: 8)
                .stroke(RelayMacTheme.borderStrong, lineWidth: 1)
        )
    }
}

private struct StatusCardDismissButtonStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .font(.caption.weight(.semibold))
            .frame(width: 20, height: 20)
            .foregroundStyle(RelayMacTheme.secondaryText.opacity(configuration.isPressed ? 0.82 : 1))
            .background(
                RoundedRectangle(cornerRadius: 5)
                    .fill(RelayMacTheme.surfaceMuted.opacity(configuration.isPressed ? 0.72 : 1))
            )
            .overlay(
                RoundedRectangle(cornerRadius: 5)
                    .stroke(RelayMacTheme.border, lineWidth: 1)
            )
    }
}

private extension StatusCardState {
    var updatedDate: Date {
        Date(timeIntervalSince1970: TimeInterval(updatedAt) / 1000)
    }

    var systemImageName: String {
        switch (category, stage) {
        case (.delivery, .queued):
            return "checklist"
        case (.delivery, .preparing):
            return "fork.knife"
        case (.delivery, .handoff):
            return "figure.walk"
        case (.delivery, .inProgress):
            return "bicycle"
        case (.delivery, .completed):
            return "checkmark.circle.fill"
        case (.delivery, .issue):
            return "exclamationmark.triangle.fill"
        }
    }

    var accentColor: Color {
        switch stage {
        case .queued, .preparing:
            return RelayMacTheme.action
        case .handoff, .inProgress:
            return RelayMacTheme.warning
        case .completed:
            return RelayMacTheme.success
        case .issue:
            return RelayMacTheme.danger
        }
    }
}
