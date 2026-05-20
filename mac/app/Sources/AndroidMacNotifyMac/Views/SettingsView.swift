import AppKit
import SwiftUI

struct SettingsView: View {
    @ObservedObject var appState: AppState
    @State private var isShowingClearHistoryConfirmation = false
    @State private var isShowingResetPairingConfirmation = false
    @State private var isEditingServiceEndpoint = false

    private static let portFormatter: NumberFormatter = {
        let formatter = NumberFormatter()
        formatter.allowsFloats = false
        formatter.minimum = 1024
        formatter.maximum = 65535
        return formatter
    }()

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            SettingsHeader()
                .padding(.horizontal, 18)
                .padding(.top, 14)
                .padding(.bottom, 10)

            Divider()
                .overlay(RelayMacTheme.border)

            ScrollView {
                VStack(alignment: .leading, spacing: 0) {
                    SettingsOverviewContent(
                        appState: appState,
                        portFormatter: Self.portFormatter,
                        isEditingServiceEndpoint: $isEditingServiceEndpoint,
                        onClearHistory: { isShowingClearHistoryConfirmation = true },
                        onResetPairing: { isShowingResetPairingConfirmation = true },
                        onCopyPairingMaterials: copyPairingMaterials,
                        onServiceControl: performServiceControl
                    )
                    .padding(.horizontal, 18)
                    .padding(.bottom, 18)
                }
                .frame(maxWidth: 780, alignment: .topLeading)
            }
            .frame(maxWidth: .infinity, alignment: .topLeading)
            .background(RelayMacTheme.window)
        }
        .background(RelayMacTheme.window)
        .foregroundStyle(RelayMacTheme.primaryText)
        .tint(RelayMacTheme.accent)
        .preferredColorScheme(.dark)
        .frame(minWidth: 620, minHeight: 420)
        .confirmationDialog("清空通知历史？", isPresented: $isShowingClearHistoryConfirmation) {
            Button("清空", role: .destructive) {
                appState.clearNotificationHistory()
            }
            Button("取消", role: .cancel) {}
        } message: {
            Text("会移除当前保留的接力记录和动作结果。")
        }
        .confirmationDialog("重置当前配对状态？", isPresented: $isShowingResetPairingConfirmation) {
            Button("重置", role: .destructive) {
                appState.resetPairing()
            }
            Button("取消", role: .cancel) {}
        } message: {
            Text("会清空当前的 Android 配对关系与待处理状态。")
        }
    }

    private func performServiceControl() {
        switch appState.serverStatus {
        case .stopped, .failed:
            appState.startLocalServer()
        case .running:
            appState.toggleReceiverPause()
        }
    }

    private func copyPairingMaterials() {
        let token = appState.pairingToken ?? "暂无 Pairing Token"
        let payload = appState.qrPayloadPreview
        let text = "Pairing Token\n\(token)\n\nQR Payload\n\(payload)"
        NSPasteboard.general.clearContents()
        NSPasteboard.general.setString(text, forType: .string)
    }
}

private struct SettingsHeader: View {
    var body: some View {
        HStack(alignment: .firstTextBaseline) {
            Text("稳定偏好")
                .font(.system(size: 12.5, weight: .semibold))
                .foregroundStyle(RelayMacTheme.primaryText)

            Spacer()
        }
    }
}

private struct SettingsOverviewContent: View {
    @ObservedObject var appState: AppState
    let portFormatter: NumberFormatter
    @Binding var isEditingServiceEndpoint: Bool
    let onClearHistory: () -> Void
    let onResetPairing: () -> Void
    let onCopyPairingMaterials: () -> Void
    let onServiceControl: () -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            SettingsGroupHeader(
                title: "历史与隐私"
            )

            SettingsSpecRow(
                symbol: .text("•"),
                tone: .muted,
                title: "历史保留策略",
                source: "仅保留可回看的接力事件；临时动作单独短保留。",
                trailingText: "100 条 / 24 小时",
                tagText: nil,
                tagTone: .muted
            )

            SettingsActionRow(topPadding: 10, bottomPadding: 16) {
                Button("清空通知历史", role: .destructive, action: onClearHistory)
                    .buttonStyle(AnyButtonStyle(SettingsQuietButtonStyle(tone: .subtleDanger)))
            }

            SettingsGroupHeader(
                title: "高级"
            )

            SettingsSpecRow(
                symbol: .system("arrow.left.arrow.right"),
                tone: .link,
                title: "接力服务",
                source: "管理 Host / Port 与低频恢复动作。",
                trailingText: configuredReceiverSummary,
                tagText: nil,
                tagTone: .muted
            )

            SettingsActionRow(topPadding: 10, bottomPadding: isEditingServiceEndpoint ? 8 : 16) {
                Button(isEditingServiceEndpoint ? "收起 Host / Port" : "编辑 Host / Port") {
                    withAnimation(.easeInOut(duration: 0.16)) {
                        isEditingServiceEndpoint.toggle()
                    }
                }
                .buttonStyle(AnyButtonStyle(SettingsQuietButtonStyle(tone: .ghost)))

                Button(serviceControlTitle, action: onServiceControl)
                    .buttonStyle(AnyButtonStyle(SettingsQuietButtonStyle(tone: .ghost)))
            }

            if isEditingServiceEndpoint {
                SettingsInlineEditor {
                    SettingsInlineField(label: "Host") {
                        TextField("Host", text: $appState.currentHost)
                    }
                    .frame(width: 236)

                    SettingsInlineField(label: "Port") {
                        TextField("Port", value: $appState.currentPort, formatter: portFormatter)
                    }
                    .frame(width: 132)
                }
                .transition(.opacity.combined(with: .move(edge: .top)))
            }

            SettingsSpecRow(
                symbol: .text("#"),
                tone: .code,
                title: "配对与重置",
                source: "复制配对材料，或重置当前配对状态。",
                trailingText: nil,
                tagText: nil,
                tagTone: .warn
            )

            SettingsActionRow(topPadding: 12, bottomPadding: 12) {
                Button("复制 QR / Token", action: onCopyPairingMaterials)
                    .buttonStyle(AnyButtonStyle(SettingsQuietButtonStyle(tone: .ghost)))

                Button("重置配对状态", role: .destructive, action: onResetPairing)
                    .buttonStyle(AnyButtonStyle(SettingsQuietButtonStyle(tone: .ghost)))
            }
        }
        .animation(.easeInOut(duration: 0.16), value: isEditingServiceEndpoint)
    }

    private var configuredReceiverSummary: String {
        "\(appState.currentHost):\(appState.currentPort)"
    }

    private var serviceControlTitle: String {
        switch appState.serverStatus {
        case .stopped, .failed:
            return "启动接力"
        case .running:
            return appState.isReceiverPaused ? "恢复接力" : "暂停接力"
        }
    }
}

private struct SettingsGroupHeader: View {
    let title: String
    var meta: String? = nil

    var body: some View {
        HStack(alignment: .firstTextBaseline) {
            Text(title)
                .font(.system(size: 11.5, weight: .semibold))
                .foregroundStyle(RelayMacTheme.primaryText)

            Spacer()

            if let meta, !meta.isEmpty {
                Text(meta)
                    .font(.system(size: 9.5, design: .monospaced))
                    .foregroundStyle(RelayMacTheme.mutedText)
            }
        }
        .padding(.top, 14)
        .padding(.bottom, 8)
    }
}

private struct SettingsSpecRow: View {
    enum Symbol {
        case system(String)
        case text(String)
    }

    enum Tone {
        case muted
        case link
        case code
    }

    enum TagTone {
        case muted
        case warn
    }

    let symbol: Symbol
    let tone: Tone
    let title: String
    let source: String
    let trailingText: String?
    let tagText: String?
    let tagTone: TagTone

    var body: some View {
        HStack(alignment: .center, spacing: 12) {
            SettingsSpecGlyph(
                symbol: symbol,
                foreground: typeForeground,
                background: typeBackground,
                border: typeBorder
            )

            VStack(alignment: .leading, spacing: 2) {
                Text(title)
                    .font(.system(size: 11.5, weight: .semibold))
                    .foregroundStyle(RelayMacTheme.primaryText)

                Text(source)
                    .font(.system(size: 9, design: .monospaced))
                    .foregroundStyle(RelayMacTheme.secondaryText)
                    .lineSpacing(1.6)
                    .fixedSize(horizontal: false, vertical: true)
            }
            .frame(maxWidth: .infinity, alignment: .leading)

            VStack(alignment: .trailing, spacing: 4) {
                if let trailingText, !trailingText.isEmpty {
                    Text(trailingText)
                        .font(.system(size: 8.5, design: .monospaced))
                        .foregroundStyle(RelayMacTheme.secondaryText)
                }

                if let tagText, !tagText.isEmpty {
                    Text(tagText)
                        .font(.system(size: 8.5, weight: .medium, design: .monospaced))
                        .foregroundStyle(tagForeground)
                        .padding(.horizontal, 5)
                        .padding(.vertical, 1)
                        .background(tagBackground, in: Capsule())
                }
            }
            .frame(minWidth: 98, alignment: .trailing)
        }
        .padding(.vertical, 11)
        .overlay(alignment: .bottom) {
            Divider()
                .overlay(RelayMacTheme.border)
        }
    }

    private var typeForeground: Color {
        switch tone {
        case .muted:
            return RelayMacTheme.secondaryText
        case .link:
            return RelayMacTheme.action
        case .code:
            return RelayMacTheme.warning
        }
    }

    private var typeBackground: Color {
        typeForeground.opacity(0.12)
    }

    private var typeBorder: Color {
        typeForeground.opacity(0.28)
    }

    private var tagForeground: Color {
        switch tagTone {
        case .muted:
            return RelayMacTheme.secondaryText
        case .warn:
            return RelayMacTheme.warning
        }
    }

    private var tagBackground: Color {
        tagForeground.opacity(0.12)
    }
}

private struct SettingsSpecGlyph: View {
    let symbol: SettingsSpecRow.Symbol
    let foreground: Color
    let background: Color
    let border: Color

    var body: some View {
        ZStack {
            RoundedRectangle(cornerRadius: 6)
                .fill(background)
                .overlay(
                    RoundedRectangle(cornerRadius: 6)
                        .stroke(border, lineWidth: 1)
                )

            switch symbol {
            case let .system(name):
                Image(systemName: name)
                    .font(.system(size: 10, weight: .medium))
                    .foregroundStyle(foreground)
            case let .text(value):
                Text(value)
                    .font(.system(size: 10, weight: .medium, design: .monospaced))
                    .foregroundStyle(foreground)
            }
        }
        .frame(width: 22, height: 22)
    }
}

private struct SettingsInlineEditor<Content: View>: View {
    let content: Content

    init(@ViewBuilder content: () -> Content) {
        self.content = content()
    }

    var body: some View {
        HStack(alignment: .bottom, spacing: 8) {
            content
        }
        .padding(.top, 4)
        .padding(.bottom, 14)
    }
}

private struct SettingsInlineField<Field: View>: View {
    let label: String
    let field: Field

    init(label: String, @ViewBuilder field: () -> Field) {
        self.label = label
        self.field = field()
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 5) {
            Text(label)
                .font(.system(size: 8, weight: .medium, design: .monospaced))
                .foregroundStyle(RelayMacTheme.mutedText)

            field
                .textFieldStyle(.plain)
                .font(.system(size: 10.5, design: .monospaced))
                .padding(.horizontal, 8)
                .padding(.vertical, 6)
                .background(RelayMacTheme.surfaceMuted, in: RoundedRectangle(cornerRadius: 8))
                .overlay(
                    RoundedRectangle(cornerRadius: 8)
                        .stroke(RelayMacTheme.borderStrong, lineWidth: 1)
                )
                .foregroundStyle(RelayMacTheme.primaryText)
        }
    }
}

private struct SettingsActionRow<Content: View>: View {
    let content: Content
    let topPadding: CGFloat
    let bottomPadding: CGFloat

    init(topPadding: CGFloat = 12, bottomPadding: CGFloat = 18, @ViewBuilder content: () -> Content) {
        self.topPadding = topPadding
        self.bottomPadding = bottomPadding
        self.content = content()
    }

    var body: some View {
        HStack(spacing: 6) {
            content
        }
        .padding(.top, topPadding)
        .padding(.bottom, bottomPadding)
    }
}

private struct SettingsQuietButtonStyle: ButtonStyle {
    enum Tone {
        case ghost
        case subtleDanger
    }

    let tone: Tone

    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .font(.system(size: 9, weight: .medium, design: .monospaced))
            .padding(.horizontal, 11)
            .padding(.vertical, 6)
            .foregroundStyle(foregroundColor.opacity(configuration.isPressed ? 0.86 : 1))
            .background(
                RoundedRectangle(cornerRadius: 6)
                    .fill(Color.clear)
            )
            .overlay(
                RoundedRectangle(cornerRadius: 6)
                    .stroke(borderColor, lineWidth: 1)
            )
    }

    private var foregroundColor: Color {
        switch tone {
        case .ghost:
            return RelayMacTheme.primaryText
        case .subtleDanger:
            return RelayMacTheme.danger
        }
    }

    private var borderColor: Color {
        switch tone {
        case .ghost:
            return RelayMacTheme.borderStrong
        case .subtleDanger:
            return RelayMacTheme.danger.opacity(0.18)
        }
    }
}
