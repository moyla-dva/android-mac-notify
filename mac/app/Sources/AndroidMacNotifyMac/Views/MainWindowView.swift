import AppKit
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
                MainWindowHeader(section: selectedSection, appState: appState)
                    .padding(.horizontal, 18)
                    .padding(.top, 16)
                    .padding(.bottom, 10)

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
                notifications: appState.recentNotifications,
                emptyState: RelayListEmptyState(
                    systemImage: "tray",
                    title: "还没有接力记录",
                    message: "处理过的接力事件会出现在这里。"
                )
            )
        case .files:
            FileLedgerView(appState: appState)
        case .connectionDevices:
            ConnectionDevicesView(appState: appState)
        }
    }
}

private enum MainWindowSection: String, CaseIterable, Identifiable {
    case history
    case files
    case connectionDevices

    var id: String {
        rawValue
    }

    var title: String {
        switch self {
        case .history:
            return "历史"
        case .files:
            return "文件"
        case .connectionDevices:
            return "连接与设备"
        }
    }

    var subtitle: String {
        switch self {
        case .history:
            return "回看今天的接力记录"
        case .files:
            return "文件投递、待接收队列与保存路径"
        case .connectionDevices:
            return "查看当前连接、设备与恢复信息"
        }
    }

    var systemImage: String {
        switch self {
        case .history:
            return "clock.arrow.circlepath"
        case .files:
            return "doc"
        case .connectionDevices:
            return "bolt.horizontal.circle"
        }
    }

    static let actionSections: [MainWindowSection] = [.history, .files]
    static let systemSections: [MainWindowSection] = [.connectionDevices]
}

private struct MainWindowSidebar: View {
    @Binding var selectedSection: MainWindowSection
    @ObservedObject var appState: AppState

    var body: some View {
        VStack(alignment: .leading, spacing: 20) {
            SidebarGroup(
                title: "动作",
                sections: MainWindowSection.actionSections,
                selectedSection: $selectedSection,
                countProvider: count(for:)
            )
            .padding(.top, 18)

            SidebarGroup(
                title: "系统",
                sections: MainWindowSection.systemSections,
                selectedSection: $selectedSection,
                countProvider: count(for:)
            )

            Spacer()

            VStack(alignment: .leading, spacing: 8) {
                HStack(spacing: 8) {
                    Circle()
                        .fill(connectionAccent)
                        .frame(width: 9, height: 9)
                    Text(sidebarDeviceName)
                        .font(.callout.weight(.semibold))
                        .foregroundStyle(RelayMacTheme.primaryText)
                        .lineLimit(1)
                }

                Text(sidebarDeviceMeta)
                    .font(.caption2.monospaced())
                    .foregroundStyle(RelayMacTheme.secondaryText)
                    .lineLimit(2)
                Button {
                    SettingsWindowPresenter.show(appState: appState)
                } label: {
                    Label("设置", systemImage: "gearshape")
                        .frame(maxWidth: .infinity, alignment: .leading)
                }
                .buttonStyle(.plain)
                .font(.callout)
                .foregroundStyle(RelayMacTheme.secondaryText)
            }
            .padding(.horizontal, 14)
            .padding(.bottom, 18)
        }
        .frame(width: 188)
        .background(RelayMacTheme.sidebar)
    }

    private func rowBackground(for section: MainWindowSection) -> Color {
        selectedSection == section ? RelayMacTheme.selected : Color.clear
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

    private var sidebarDeviceMeta: String {
        if let device = appState.registeredDevices.first {
            let date = Date(timeIntervalSince1970: TimeInterval(device.lastSeenAt) / 1000)
            return "\(appState.currentHost) · \(date.formatted(date: .omitted, time: .shortened))"
        }
        return appState.connectionState.title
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
}

private struct SidebarGroup: View {
    let title: String
    let sections: [MainWindowSection]
    @Binding var selectedSection: MainWindowSection
    let countProvider: (MainWindowSection) -> Int

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            Text(title)
                .font(.caption2.monospaced().weight(.semibold))
                .foregroundStyle(RelayMacTheme.mutedText)
                .padding(.horizontal, 14)

            VStack(alignment: .leading, spacing: 4) {
                ForEach(sections) { section in
                    Button {
                        selectedSection = section
                    } label: {
                        HStack(spacing: 10) {
                            Rectangle()
                                .fill(selectedSection == section ? RelayMacTheme.primaryText : .clear)
                                .frame(width: 2, height: 16)

                            Text(section.title)
                                .lineLimit(1)
                                .foregroundStyle(selectedSection == section ? RelayMacTheme.primaryText : RelayMacTheme.secondaryText)

                            Spacer()

                            if countProvider(section) > 0 {
                                Text("\(countProvider(section))")
                                    .font(.caption2.monospaced().weight(.semibold))
                                    .foregroundStyle(badgeForeground(for: section))
                                    .padding(.horizontal, 7)
                                    .padding(.vertical, 3)
                                    .background(badgeBackground(for: section), in: Capsule())
                            }
                        }
                        .font(.callout.weight(selectedSection == section ? .semibold : .regular))
                        .padding(.horizontal, 8)
                        .padding(.vertical, 6)
                        .frame(maxWidth: .infinity, alignment: .leading)
                    }
                    .buttonStyle(.plain)
                }
            }
            .padding(.horizontal, 8)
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

private struct MainWindowHeader: View {
    let section: MainWindowSection
    @ObservedObject var appState: AppState

    var body: some View {
        HStack(alignment: .center, spacing: 14) {
            VStack(alignment: .leading, spacing: 4) {
                Text(section.title)
                    .font(.title3.weight(.semibold))
                if section != .history {
                    Text(sectionMeta)
                        .font(.caption)
                        .foregroundStyle(RelayMacTheme.secondaryText)
                }
            }

            Spacer()

            if section == .history {
                Text(sectionMeta)
                    .font(.caption2.monospaced())
                    .foregroundStyle(RelayMacTheme.secondaryText)
                    .multilineTextAlignment(.trailing)
            } else {
                MainWindowConnectionBadge(
                    title: badgeTitle,
                    systemImage: appState.menuSymbolName,
                    color: connectionColor
                )
            }
        }
    }

    private var sectionMeta: String {
        switch section {
        case .history:
            return "\(appState.recentNotifications.count) 条事件 · \(handledCount) 已处理 · \(filteredCount) 已过滤"
        case .files:
            return "\(appState.recentSharedFileDeliveryGroups.count) 批记录 · \(appState.pendingOutboundFiles.count) 个待接收"
        case .connectionDevices:
            return section.subtitle
        }
    }

    private var connectionColor: Color {
        switch appState.connectionState {
        case .connected:
            return RelayMacTheme.accent
        case .waitingForPair, .disconnectedRetrying, .macReceiverPaused, .deviceRelayPaused:
            return RelayMacTheme.warning
        case .unpaired, .authFailed, .networkUnavailable:
            return RelayMacTheme.secondaryText
        }
    }

    private var handledCount: Int {
        appState.recentNotifications.filter { appState.isEventHandled($0) }.count
    }

    private var filteredCount: Int {
        appState.recentNotifications.filter(\.isLowValueHistoryOnly).count
    }

    private var badgeTitle: String {
        appState.pairedDeviceName ?? appState.connectionState.title
    }
}

private struct ConnectionDevicesView: View {
    @ObservedObject var appState: AppState

    var body: some View {
        VStack(alignment: .leading, spacing: 18) {
            HStack(spacing: 12) {
                Circle()
                    .fill(connectionAccent)
                    .frame(width: 10, height: 10)

                VStack(alignment: .leading, spacing: 4) {
                    Text(appState.connectionState.title)
                        .font(.headline.weight(.semibold))
                    Text(statusDescription)
                        .font(.callout)
                        .foregroundStyle(RelayMacTheme.secondaryText)
                }
            }
            .padding(16)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(RelayMacTheme.surface, in: RoundedRectangle(cornerRadius: 10))
            .overlay(
                RoundedRectangle(cornerRadius: 10)
                    .stroke(RelayMacTheme.border, lineWidth: 1)
            )

            TrustedDevicesView(appState: appState)
            RelayBehaviorSnapshotView()
            RelayRecoverySnapshotView(appState: appState)
        }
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

    private var statusDescription: String {
        if let pairedDeviceName = appState.pairedDeviceName {
            return "\(pairedDeviceName) 已连接。需要查看设备状态或恢复信息时，可在这里查看。"
        }
        return "在这里查看当前连接状态、设备与恢复信息。"
    }
}

private struct RelayBehaviorSnapshotView: View {
    var body: some View {
        VStack(alignment: .leading, spacing: 14) {
            RelaySectionHeader(title: "常用处理", detail: "默认行为")

            VStack(spacing: 0) {
                RuleExplanationRow(
                    systemImage: "number",
                    title: "验证码短信",
                    detail: "检测到 4-8 位验证码时优先提供复制。",
                    tone: .accent
                )
                RelayInsetDivider()
                RuleExplanationRow(
                    systemImage: "safari",
                    title: "链接分享",
                    detail: "保留来源应用与域名，可直接在 Mac 打开。",
                    tone: .success
                )
            }
        }
    }
}

private struct RelayRecoverySnapshotView: View {
    @ObservedObject var appState: AppState

    var body: some View {
        VStack(alignment: .leading, spacing: 14) {
            RelaySectionHeader(title: "恢复与诊断", detail: "服务状态")

            VStack(spacing: 0) {
                DiagnosticRow(title: "接力服务", value: receiverSummary, systemImage: "dot.radiowaves.left.and.right")
                RelayInsetDivider()
                DiagnosticRow(title: "Host", value: "\(appState.currentHost):\(appState.currentPort)", systemImage: "network")

                if let lastError = appState.lastError {
                    RelayInsetDivider()
                    DiagnosticRow(title: "最近错误", value: lastError, systemImage: "exclamationmark.triangle", tone: .warning)
                }
            }

            HStack(spacing: 8) {
                Button("复制诊断摘要") {
                    copyDiagnosticSummary()
                }
                    .buttonStyle(AnyButtonStyle(MenuActionButtonStyle(tone: .ghost)))
                Button("重新检查") {
                    appState.startLocalServer()
                }
                .buttonStyle(AnyButtonStyle(MenuActionButtonStyle(tone: .ghost)))
            }
        }
    }

    private var receiverSummary: String {
        switch appState.serverStatus {
        case let .running(host, port):
            return "\(host):\(port)"
        case .stopped:
            return "未启动"
        case .failed:
            return "异常"
        }
    }

    private func copyDiagnosticSummary() {
        let pasteboard = NSPasteboard.general
        pasteboard.clearContents()
        pasteboard.setString(diagnosticSummary, forType: .string)
        appState.actionFeedbackMessage = "已复制诊断摘要"
    }

    private var diagnosticSummary: String {
        let lines = [
            "连接状态: \(appState.connectionState.title)",
            "接力服务: \(receiverSummary)",
            "Mac: \(appState.macDisplayName)",
            "Android: \(appState.pairedDeviceName ?? "未配对")",
            "已信任设备: \(appState.registeredDevices.count) 台",
            "待批准配对: \(appState.pendingPairingRequests.count) 个",
            "最近错误: \(appState.lastError ?? "无")"
        ]
        return lines.joined(separator: "\n")
    }
}

private struct MainWindowConnectionBadge: View {
    let title: String
    let systemImage: String
    let color: Color

    var body: some View {
        Label(title, systemImage: systemImage)
            .font(.caption.weight(.semibold))
            .foregroundStyle(color)
            .lineLimit(1)
            .padding(.horizontal, 10)
            .padding(.vertical, 6)
            .background(RelayMacTheme.surfaceRaised, in: Capsule())
    }
}

private struct RelayRecordListView: View {
    @ObservedObject var appState: AppState
    let notifications: [LocalNotificationSummary]
    let emptyState: RelayListEmptyState

    var body: some View {
        if notifications.isEmpty {
            RelayEmptyState(
                systemImage: emptyState.systemImage,
                title: emptyState.title,
                message: emptyState.message
            )
        } else {
            let rows = Array(notifications.prefix(18))

            VStack(spacing: 0) {
                ForEach(rows, id: \.eventId) { summary in
                    RelayRecordRow(summary: summary, appState: appState)
                    if summary.eventId != rows.last?.eventId {
                        Divider()
                            .overlay(RelayMacTheme.border)
                            .padding(.leading, 44)
                    }
                }
            }
        }
    }
}

private struct RelayListEmptyState {
    let systemImage: String
    let title: String
    let message: String
}

private struct RelayRecordRow: View {
    let summary: LocalNotificationSummary
    @ObservedObject var appState: AppState

    var body: some View {
        HStack(alignment: .top, spacing: 14) {
            RelayRecordGlyph(symbol: glyphSymbol, tone: glyphTone)

            VStack(alignment: .leading, spacing: 4) {
                Text(primaryLine)
                    .font(.callout.weight(.medium))
                    .foregroundStyle(primaryColor)
                    .lineLimit(1)

                Text(secondaryLine)
                    .font(.caption2.monospaced())
                    .foregroundStyle(RelayMacTheme.secondaryText)
                    .lineLimit(1)
            }

            Spacer(minLength: 12)

            VStack(alignment: .trailing, spacing: 6) {
                Text(summary.receivedDate, style: .time)
                    .font(.caption2.monospacedDigit())
                    .foregroundStyle(RelayMacTheme.secondaryText)
                RelayHistoryTag(text: resultText, tone: resultTone)
            }
        }
        .padding(.horizontal, 0)
        .padding(.vertical, 10)
    }

    private var primaryLine: String {
        if let verificationCode = summary.verificationCode {
            return "验证码 \(verificationCode)"
        }
        if summary.ruleDecision.reasonCodes.contains("link_detected"),
           let candidate = summary.visibleActionCandidates.first(where: { $0.kind == .openLink }),
           let link = candidate.linkURLString {
            return NotificationActionPresentation.displayHostForLedger(from: link) ?? link
        }
        let cleanedTitle = summary.title.trimmingCharacters(in: .whitespacesAndNewlines)
        return cleanedTitle.isEmpty ? summary.displaySourceTitle : cleanedTitle
    }

    private var secondaryLine: String {
        if summary.isSharedFileReceipt, let size = summary.sharedFileSizeText {
            return "\(summary.displayAppName) · 分享 · \(size)"
        }
        if summary.isLowValueHistoryOnly {
            return "\(summary.displayAppName) · 通知（已过滤）"
        }
        return summary.displaySourceTitle
    }

    private var primaryColor: Color {
        summary.isLowValueHistoryOnly ? RelayMacTheme.secondaryText : RelayMacTheme.primaryText
    }

    private var glyphSymbol: String {
        if summary.verificationCode != nil {
            return "#"
        }
        if summary.ruleDecision.reasonCodes.contains("link_detected") {
            return "↗"
        }
        if summary.isSharedFileReceipt {
            return "F"
        }
        if !appState.failedActionResults(for: summary).isEmpty {
            return "!"
        }
        return "–"
    }

    private var glyphTone: RelayRecordGlyph.Tone {
        if summary.verificationCode != nil {
            return .warning
        }
        if summary.ruleDecision.reasonCodes.contains("link_detected") {
            return .link
        }
        if summary.isSharedFileReceipt {
            return .success
        }
        if !appState.failedActionResults(for: summary).isEmpty {
            return .danger
        }
        return .muted
    }

    private var resultText: String {
        if !appState.failedActionResults(for: summary).isEmpty {
            return "需重试"
        }
        if appState.isEventHandled(summary) {
            if summary.verificationCode != nil {
                return "已复制"
            }
            if summary.ruleDecision.reasonCodes.contains("link_detected") {
                return "已打开"
            }
            if summary.isSharedFileReceipt {
                return "已保存"
            }
            return "已处理"
        }
        if summary.isLowValueHistoryOnly {
            return "已过滤"
        }
        if summary.routesToActionInbox {
            return "待处理"
        }
        if summary.routesToHistory {
            return "已记录"
        }
        return "已忽略"
    }

    private var resultTone: RelayHistoryTag.Tone {
        if !appState.failedActionResults(for: summary).isEmpty {
            return .warning
        }
        if appState.isEventHandled(summary) {
            return summary.ruleDecision.reasonCodes.contains("link_detected") ? .link : .success
        }
        if summary.isLowValueHistoryOnly {
            return .muted
        }
        return .neutral
    }
}

private struct RelayRecordGlyph: View {
    enum Tone {
        case warning
        case link
        case success
        case danger
        case muted
    }

    let symbol: String
    let tone: Tone

    var body: some View {
        Text(symbol)
            .font(.caption.weight(.bold))
            .foregroundStyle(foreground)
            .frame(width: 24, height: 24)
            .background(background, in: RoundedRectangle(cornerRadius: 6))
            .overlay(
                RoundedRectangle(cornerRadius: 6)
                    .stroke(border, lineWidth: 1)
            )
    }

    private var foreground: Color {
        switch tone {
        case .warning:
            return RelayMacTheme.warning
        case .link:
            return RelayMacTheme.action
        case .success:
            return RelayMacTheme.accent
        case .danger:
            return RelayMacTheme.danger
        case .muted:
            return RelayMacTheme.secondaryText
        }
    }

    private var background: Color {
        switch tone {
        case .warning:
            return RelayMacTheme.warningMuted
        case .link:
            return RelayMacTheme.action.opacity(0.14)
        case .success:
            return RelayMacTheme.accent.opacity(0.14)
        case .danger:
            return RelayMacTheme.dangerMuted
        case .muted:
            return RelayMacTheme.surfaceRaised
        }
    }

    private var border: Color {
        foreground.opacity(0.18)
    }
}

private struct RelayHistoryTag: View {
    enum Tone {
        case success
        case link
        case warning
        case muted
        case neutral
    }

    let text: String
    let tone: Tone

    var body: some View {
        Text(text)
            .font(.caption2.monospaced().weight(.semibold))
            .foregroundStyle(foreground)
            .padding(.horizontal, 6)
            .padding(.vertical, 2)
            .background(background, in: Capsule())
            .overlay(
                Capsule()
                    .stroke(border, lineWidth: 1)
            )
    }

    private var foreground: Color {
        switch tone {
        case .success:
            return RelayMacTheme.accent
        case .link:
            return RelayMacTheme.accent
        case .warning:
            return RelayMacTheme.warning
        case .muted:
            return RelayMacTheme.secondaryText
        case .neutral:
            return RelayMacTheme.secondaryText
        }
    }

    private var background: Color {
        switch tone {
        case .success:
            return RelayMacTheme.accent.opacity(0.12)
        case .link:
            return RelayMacTheme.accent.opacity(0.12)
        case .warning:
            return RelayMacTheme.warningMuted
        case .muted, .neutral:
            return RelayMacTheme.surfaceRaised
        }
    }

    private var border: Color {
        switch tone {
        case .success:
            return RelayMacTheme.accent.opacity(0.26)
        case .link:
            return RelayMacTheme.accent.opacity(0.26)
        case .warning:
            return RelayMacTheme.warning.opacity(0.22)
        case .muted, .neutral:
            return RelayMacTheme.border
        }
    }
}

private struct FileLedgerView: View {
    @ObservedObject var appState: AppState

    var body: some View {
        VStack(alignment: .leading, spacing: 18) {
            FileDirectoryOverviewCard(appState: appState)

            if appState.sharedFileReceiveStatus != nil {
                SharedFileReceiveInlineCardView(appState: appState)
            }

            if !appState.pendingOutboundFiles.isEmpty {
                RelaySectionHeader(title: "等待手机接收", detail: "\(appState.pendingOutboundFiles.count) 个")
                let pendingFiles = appState.pendingOutboundFiles
                VStack(spacing: 0) {
                    ForEach(pendingFiles) { file in
                        PendingOutboundFileLedgerRow(file: file)
                        if file.id != pendingFiles.last?.id {
                            Divider()
                                .overlay(RelayMacTheme.border)
                                .padding(.leading, 38)
                        }
                    }
                }
            }

            RelaySectionHeader(
                title: "来自 Android",
                detail: appState.recentSharedFileDeliveryGroups.isEmpty ? "暂无" : "\(appState.recentSharedFileDeliveryGroups.count) 批"
            )

            if appState.recentSharedFileDeliveryGroups.isEmpty {
                FileLedgerPlaceholderRow(
                    systemImage: "doc",
                    title: "还没有文件投递记录",
                    message: "收到的文件会在这里显示保存路径。"
                )
            } else {
                let recentGroups = Array(appState.recentSharedFileDeliveryGroups.prefix(8))
                VStack(alignment: .leading, spacing: 0) {
                    ForEach(recentGroups) { group in
                        SharedFileDeliveryHistoryRow(group: group, appState: appState)
                        if group.id != recentGroups.last?.id {
                            Divider()
                                .overlay(RelayMacTheme.border)
                                .padding(.leading, 38)
                        }
                    }
                }
            }
        }
    }
}

private struct FileDirectoryOverviewCard: View {
    @ObservedObject var appState: AppState

    var body: some View {
        VStack(alignment: .leading, spacing: 14) {
            Button {
                appState.chooseOutboundFilesForAndroid()
            } label: {
                HStack(spacing: 14) {
                    RoundedRectangle(cornerRadius: 12)
                        .fill(RelayMacTheme.surface)
                        .overlay(
                            RoundedRectangle(cornerRadius: 12)
                                .stroke(RelayMacTheme.borderStrong, lineWidth: 1)
                        )
                        .frame(width: 58, height: 58)
                        .overlay {
                            Image(systemName: "folder")
                                .font(.title3.weight(.semibold))
                                .foregroundStyle(RelayMacTheme.accent)
                        }

                    VStack(alignment: .leading, spacing: 6) {
                        Text("发送入口")
                            .font(.caption2.monospaced().weight(.semibold))
                            .foregroundStyle(RelayMacTheme.mutedText)

                        Text("点击文件夹选择要发送到手机的文件")
                            .font(.callout.weight(.medium))
                            .foregroundStyle(RelayMacTheme.primaryText)
                            .lineLimit(1)

                        Text("打开文件选择器，从 Mac 挑选要发送到手机的文件。")
                            .font(.caption)
                            .foregroundStyle(RelayMacTheme.secondaryText)
                            .fixedSize(horizontal: false, vertical: true)
                    }

                    Spacer(minLength: 12)

                    Text("选择文件发送")
                        .font(.caption2.monospaced().weight(.semibold))
                        .foregroundStyle(Color.black.opacity(0.82))
                        .padding(.horizontal, 9)
                        .padding(.vertical, 6)
                        .background(RelayMacTheme.accent, in: Capsule())
                }
                .padding(14)
                .frame(maxWidth: .infinity, alignment: .leading)
                .background(RelayMacTheme.surfaceRaised, in: RoundedRectangle(cornerRadius: 8))
                .overlay(
                    RoundedRectangle(cornerRadius: 8)
                        .stroke(RelayMacTheme.border, lineWidth: 1)
                )
            }
            .buttonStyle(.plain)

            Divider()
                .overlay(RelayMacTheme.border)

            HStack(alignment: .top, spacing: 12) {
                Image(systemName: "folder")
                    .foregroundStyle(RelayMacTheme.secondaryText)
                    .frame(width: 22, height: 22)

                VStack(alignment: .leading, spacing: 6) {
                    HStack(alignment: .firstTextBaseline, spacing: 8) {
                        Text("接收保存目录")
                            .font(.caption2.monospaced().weight(.semibold))
                            .foregroundStyle(RelayMacTheme.mutedText)

                        StateBadge(
                            text: appState.sharedFileSaveDirectoryURL == nil ? "默认" : "自定义",
                            tone: appState.sharedFileSaveDirectoryURL == nil ? .neutral : .accent
                        )
                    }

                    Text(appState.effectiveSharedFileSaveDirectoryURL.path)
                        .font(.callout.weight(.medium))
                        .foregroundStyle(RelayMacTheme.primaryText)
                        .textSelection(.enabled)
                        .lineLimit(2)
                        .truncationMode(.middle)

                    Text(receiveDirectoryNote)
                        .font(.caption)
                        .foregroundStyle(RelayMacTheme.secondaryText)
                        .fixedSize(horizontal: false, vertical: true)
                }

                Spacer(minLength: 12)
            }

            HStack(spacing: 8) {
                Button {
                    appState.chooseSharedFileSaveDirectory()
                } label: {
                    Label("更改目录", systemImage: "folder.badge.gearshape")
                }
                .buttonStyle(AnyButtonStyle(MenuActionButtonStyle(tone: .ghost)))

                Button {
                    appState.revealSharedFileSaveDirectory()
                } label: {
                    Label("打开目录", systemImage: "folder")
                }
                .buttonStyle(AnyButtonStyle(MenuActionButtonStyle(tone: .ghost)))

                if appState.sharedFileSaveDirectoryURL != nil {
                    Button {
                        appState.resetSharedFileSaveDirectory()
                    } label: {
                        Label("恢复默认", systemImage: "arrow.uturn.backward")
                    }
                    .buttonStyle(AnyButtonStyle(MenuActionButtonStyle(tone: .ghost)))
                }
            }
        }
        .padding(14)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(RelayMacTheme.surfaceRaised, in: RoundedRectangle(cornerRadius: 8))
        .overlay(
            RoundedRectangle(cornerRadius: 8)
                .stroke(RelayMacTheme.border, lineWidth: 1)
        )
    }

    private var receiveDirectoryNote: String {
        if appState.sharedFileSaveDirectoryURL == nil {
            return "当前使用默认目录。收到的文件会保存在这里。"
        }
        return "当前使用自定义目录。收到的文件会保存在这里。"
    }
}

private struct PendingOutboundFileLedgerRow: View {
    let file: OutboundFileRecord

    var body: some View {
        HStack(alignment: .top, spacing: 12) {
            Image(systemName: "iphone.and.arrow.forward")
                .foregroundStyle(RelayMacTheme.accent)
                .frame(width: 22, height: 22)

            VStack(alignment: .leading, spacing: 4) {
                Text(file.fileName)
                    .font(.callout.weight(.medium))
                    .foregroundStyle(RelayMacTheme.primaryText)
                    .lineLimit(1)
                    .truncationMode(.middle)
                Text(parentDirectoryPath)
                    .font(.caption2.monospaced())
                    .foregroundStyle(RelayMacTheme.secondaryText)
                    .lineLimit(1)
                    .truncationMode(.middle)
            }

            Spacer(minLength: 12)

            VStack(alignment: .trailing, spacing: 6) {
                Text(createdDate, style: .time)
                    .font(.caption2.monospacedDigit())
                    .foregroundStyle(RelayMacTheme.secondaryText)
                HStack(spacing: 6) {
                    StateBadge(text: fileSizeLabel, tone: .neutral)
                    StateBadge(text: "待接收", tone: .success)
                }
            }
        }
        .padding(.horizontal, 0)
        .padding(.vertical, 10)
    }

    private var fileSizeLabel: String {
        ByteCountFormatter.string(fromByteCount: file.size, countStyle: .file)
    }

    private var parentDirectoryPath: String {
        URL(fileURLWithPath: file.path).deletingLastPathComponent().path
    }

    private var createdDate: Date {
        Date(timeIntervalSince1970: TimeInterval(file.createdAt) / 1000)
    }
}

private struct FileLedgerPlaceholderRow: View {
    let systemImage: String
    let title: String
    let message: String

    var body: some View {
        HStack(alignment: .top, spacing: 12) {
            Image(systemName: systemImage)
                .foregroundStyle(RelayMacTheme.secondaryText)
                .frame(width: 22, height: 22)

            VStack(alignment: .leading, spacing: 4) {
                Text(title)
                    .font(.callout.weight(.medium))
                    .foregroundStyle(RelayMacTheme.primaryText)
                Text(message)
                    .font(.caption)
                    .foregroundStyle(RelayMacTheme.secondaryText)
                    .fixedSize(horizontal: false, vertical: true)
            }

            Spacer()
        }
        .padding(14)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(RelayMacTheme.surface, in: RoundedRectangle(cornerRadius: 8))
        .overlay(
            RoundedRectangle(cornerRadius: 8)
                .stroke(RelayMacTheme.border, lineWidth: 1)
        )
    }
}

private struct RelayRulesView: View {
    var body: some View {
        VStack(alignment: .leading, spacing: 14) {
            RelaySectionHeader(title: "当前路由规则", detail: "第一版先只读")

            VStack(spacing: 0) {
                RuleExplanationRow(
                    systemImage: "number",
                    title: "验证码",
                    detail: "进入菜单栏即时处理，复制后不进入长期历史。",
                    tone: .accent
                )
                RelayInsetDivider()
                RuleExplanationRow(
                    systemImage: "safari",
                    title: "链接",
                    detail: "识别到链接时优先提供 Mac 打开动作，处理结果进入记录。",
                    tone: .accent
                )
                RelayInsetDivider()
                RuleExplanationRow(
                    systemImage: "doc",
                    title: "文件",
                    detail: "文件保存路径进入文件记录，菜单栏只显示进行中或待接收状态。",
                    tone: .success
                )
                RelayInsetDivider()
                RuleExplanationRow(
                    systemImage: "bell.slash",
                    title: "低价值通知",
                    detail: "不打断用户，只在需要追溯时进入记录。",
                    tone: .neutral
                )
            }
        }
    }
}

private struct RuleExplanationRow: View {
    let systemImage: String
    let title: String
    let detail: String
    let tone: StateBadge.Tone

    var body: some View {
        HStack(alignment: .top, spacing: 12) {
            Image(systemName: systemImage)
                .foregroundStyle(iconColor)
                .frame(width: 22, height: 22)

            VStack(alignment: .leading, spacing: 4) {
                Text(title)
                    .font(.callout.weight(.medium))
                    .foregroundStyle(RelayMacTheme.primaryText)
                Text(detail)
                    .font(.caption)
                    .foregroundStyle(RelayMacTheme.secondaryText)
                    .fixedSize(horizontal: false, vertical: true)
            }

            Spacer()

            StateBadge(text: ruleToneText, tone: tone)
        }
        .padding(.horizontal, 0)
        .padding(.vertical, 10)
    }

    private var iconColor: Color {
        switch tone {
        case .accent:
            return RelayMacTheme.accent
        case .success:
            return RelayMacTheme.accent
        case .warning:
            return RelayMacTheme.warning
        case .neutral:
            return RelayMacTheme.secondaryText
        }
    }

    private var ruleToneText: String {
        switch tone {
        case .accent:
            return "即时"
        case .success:
            return "入账"
        case .warning:
            return "注意"
        case .neutral:
            return "静默"
        }
    }
}

private struct TrustedDevicesView: View {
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

private struct DiagnosticsView: View {
    @ObservedObject var appState: AppState

    var body: some View {
        VStack(alignment: .leading, spacing: 14) {
            RelaySectionHeader(title: "运行状态", detail: receiverSummary)

            VStack(spacing: 0) {
                DiagnosticRow(title: "接力服务", value: appState.serverStatus.title, systemImage: "dot.radiowaves.left.and.right")
                RelayInsetDivider()
                DiagnosticRow(title: "Mac", value: appState.macDisplayName, systemImage: "desktopcomputer")
                RelayInsetDivider()
                DiagnosticRow(title: "Host", value: "\(appState.currentHost):\(appState.currentPort)", systemImage: "network")
                RelayInsetDivider()
                DiagnosticRow(title: "保存目录", value: appState.sharedFileSaveDirectoryDisplayText, systemImage: "folder")

                if let pairedDeviceName = appState.pairedDeviceName {
                    RelayInsetDivider()
                    DiagnosticRow(title: "Android", value: pairedDeviceName, systemImage: "iphone")
                }

                if let macDeviceId = appState.macDeviceId {
                    RelayInsetDivider()
                    DiagnosticRow(title: "Mac ID", value: macDeviceId, systemImage: "number")
                }

                if let pairingToken = appState.pairingToken {
                    RelayInsetDivider()
                    DiagnosticRow(title: "Pairing Token", value: pairingToken, systemImage: "key")
                }

                if let lastError = appState.lastError {
                    RelayInsetDivider()
                    DiagnosticRow(title: "最近错误", value: lastError, systemImage: "exclamationmark.triangle", tone: .warning)
                }
            }

            HStack(spacing: 8) {
                Button(appState.isReceiverPaused ? "恢复接力" : "暂停接力") {
                    appState.toggleReceiverPause()
                }
                .buttonStyle(AnyButtonStyle(MenuActionButtonStyle(tone: .green)))
                .disabled(!isServerRunning)

                Button("启动") {
                    appState.startLocalServer()
                }
                .buttonStyle(AnyButtonStyle(MenuActionButtonStyle(tone: .ghost)))

                Button("停止") {
                    appState.stopLocalServer()
                }
                .buttonStyle(AnyButtonStyle(MenuActionButtonStyle(tone: .ghost)))
            }
        }
    }

    private var receiverSummary: String {
        switch appState.serverStatus {
        case let .running(host, port):
            return "\(host):\(port)"
        case .stopped:
            return "未启动"
        case .failed:
            return "异常"
        }
    }

    private var isServerRunning: Bool {
        if case .running = appState.serverStatus {
            return true
        }
        return false
    }
}

private struct DiagnosticRow: View {
    let title: String
    let value: String
    let systemImage: String
    var tone: StateBadge.Tone = .neutral

    var body: some View {
        HStack(alignment: .top, spacing: 12) {
            Image(systemName: systemImage)
                .foregroundStyle(iconColor)
                .frame(width: 22, height: 22)

            Text(title)
                .font(.callout.weight(.medium))
                .foregroundStyle(RelayMacTheme.primaryText)
                .frame(width: 84, alignment: .leading)

            Text(value)
                .font(valueFont)
                .foregroundStyle(RelayMacTheme.secondaryText)
                .textSelection(.enabled)
                .lineLimit(2)
                .truncationMode(.middle)

            Spacer()
        }
        .padding(.horizontal, 0)
        .padding(.vertical, 10)
    }

    private var iconColor: Color {
        switch tone {
        case .warning:
            return RelayMacTheme.warning
        case .success:
            return RelayMacTheme.accent
        case .accent:
            return RelayMacTheme.accent
        case .neutral:
            return RelayMacTheme.secondaryText
        }
    }

    private var valueFont: Font {
        switch title {
        case "Host", "Mac ID", "Pairing Token", "保存目录":
            return .caption2.monospaced()
        default:
            return .callout
        }
    }
}

private struct RelayInsetDivider: View {
    var body: some View {
        Divider()
            .overlay(RelayMacTheme.border)
            .padding(.leading, 34)
    }
}

private struct RelaySectionHeader: View {
    let title: String
    var detail: String?

    var body: some View {
        HStack(alignment: .firstTextBaseline, spacing: 8) {
            Text(title)
                .font(.headline)

            if let detail {
                Text(detail)
                    .font(.caption)
                    .foregroundStyle(RelayMacTheme.secondaryText)
                    .lineLimit(1)
                    .truncationMode(.middle)
            }

            Spacer()
        }
    }
}

private struct RelayEmptyState: View {
    let systemImage: String
    let title: String
    let message: String

    var body: some View {
        HStack(alignment: .top, spacing: 12) {
            Image(systemName: systemImage)
                .foregroundStyle(RelayMacTheme.secondaryText)
                .frame(width: 24)

            VStack(alignment: .leading, spacing: 3) {
                Text(title)
                    .font(.callout.weight(.semibold))
                Text(message)
                    .font(.callout)
                    .foregroundStyle(RelayMacTheme.secondaryText)
            }

            Spacer()
        }
        .padding(14)
        .background(RelayMacTheme.surface, in: RoundedRectangle(cornerRadius: 8))
    }
}
