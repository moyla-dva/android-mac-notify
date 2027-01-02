import AppKit
import SwiftUI
import UniformTypeIdentifiers

struct StatusMenuView: View {
    @ObservedObject var appState: AppState
    let onChooseOutboundFiles: (() -> Void)?
    let onShowMainWindow: () -> Void
    let onQuit: () -> Void

    @State private var isDropTargeted = false
    @State private var isDropCardHovered = false
    @State private var isShowingInlinePrefs = false
    @State private var isConfirmingReset = false

    init(
        appState: AppState,
        onChooseOutboundFiles: (() -> Void)? = nil,
        onShowMainWindow: @escaping () -> Void = { MainWindowPresenter.show() },
        onQuit: @escaping () -> Void = { NSApplication.shared.terminate(nil) }
    ) {
        self.appState = appState
        self.onChooseOutboundFiles = onChooseOutboundFiles
        self.onShowMainWindow = onShowMainWindow
        self.onQuit = onQuit
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            trayHeader

            if let lastError = appState.lastError {
                errorBanner(lastError)
            }

            if !appState.pendingPairingRequests.isEmpty {
                ForEach(appState.pendingPairingRequests.prefix(2), id: \.requestId) { request in
                    pairingRow(request)
                }
            }

            sendHeroSection

            if !recentItems.isEmpty {
                recentSection
            }

            if isShowingInlinePrefs {
                inlinePreferencesSection
                    .transition(.opacity.combined(with: .move(edge: .top)))
            }

            trayFooter
        }
        .frame(width: 320)
        .background(
            VisualEffectView(material: .popover, blendingMode: .behindWindow, state: .active)
                .overlay(Color.black.opacity(0.32))
        )
        .foregroundStyle(RelayMacTheme.primaryText)
        .tint(RelayMacTheme.accent)
        .preferredColorScheme(.dark)
        .overlay {
            if isDropTargeted {
                RoundedRectangle(cornerRadius: 12, style: .continuous)
                    .strokeBorder(RelayMacTheme.accent, style: StrokeStyle(lineWidth: 1.5, dash: [6, 4]))
                    .background(RelayMacTheme.accent.opacity(0.10), in: RoundedRectangle(cornerRadius: 12, style: .continuous))
                    .overlay {
                        Label("松手发给 \(appState.pairedDeviceName ?? "手机")", systemImage: "arrow.up.doc")
                            .font(.system(size: 12.5, weight: .semibold))
                            .foregroundStyle(.white)
                            .padding(.horizontal, 14)
                            .padding(.vertical, 8)
                            .background(Color.black.opacity(0.75), in: Capsule())
                    }
                    .padding(6)
                    .allowsHitTesting(false)
            }
        }
        .onDrop(of: [UTType.fileURL], isTargeted: $isDropTargeted) { providers in
            handleDroppedProviders(providers)
        }
        .animation(.easeOut(duration: 0.16), value: isShowingInlinePrefs)
        .confirmationDialog("忘记已配对的设备？", isPresented: $isConfirmingReset) {
            Button("忘记设备", role: .destructive) {
                appState.resetPairing()
            }
            Button("取消", role: .cancel) {}
        } message: {
            Text("清除配对关系后，需要重新在手机端发起连接确认。")
        }
    }

    // MARK: - Top Connection Row (No raw IP clutter)

    private var trayHeader: some View {
        HStack(spacing: 8) {
            Circle()
                .fill(statusDotColor)
                .frame(width: 7, height: 7)
                .shadow(color: isConnected ? RelayMacTheme.accent.opacity(0.45) : .clear, radius: 4)

            Text(appState.pairedDeviceName ?? "等待手机连接")
                .font(.system(size: 13.5, weight: .semibold))
                .foregroundStyle(.white)
                .lineLimit(1)

            Text(compactStatusLabel)
                .font(.system(size: 11, weight: .medium))
                .foregroundStyle(isConnected ? RelayMacTheme.accent : RelayMacTheme.mutedText)
                .lineLimit(1)

            Spacer(minLength: 8)

            Toggle("", isOn: Binding(
                get: { isRelayActive },
                set: { enabled in
                    if enabled {
                        if case .running = appState.serverStatus {
                            appState.resumeReceiver()
                        } else {
                            appState.startLocalServer()
                        }
                    } else {
                        appState.pauseReceiver()
                    }
                }
            ))
            .labelsHidden()
            .toggleStyle(.switch)
            .controlSize(.mini)
        }
        .padding(.horizontal, 16)
        .padding(.top, 14)
        .padding(.bottom, 12)
    }

    // MARK: - Breathable Drop-To-Send Hero Card

    private var sendHeroSection: some View {
        VStack(spacing: 8) {
            Button {
                if let onChooseOutboundFiles {
                    onChooseOutboundFiles()
                } else {
                    appState.chooseOutboundFilesForAndroid()
                }
            } label: {
                VStack(spacing: 5) {
                    Image(systemName: "arrow.up.circle")
                        .font(.system(size: 19, weight: .regular))
                        .foregroundStyle(isDropCardHovered ? .white : RelayMacTheme.primaryText.opacity(0.88))

                    Text("发送文件到 \(appState.pairedDeviceName ?? "手机")")
                        .font(.system(size: 13, weight: .semibold))
                        .foregroundStyle(.white)

                    Text("拖入文件至此，或点击选择")
                        .font(.system(size: 11))
                        .foregroundStyle(RelayMacTheme.mutedText)
                }
                .frame(maxWidth: .infinity)
                .padding(.vertical, 16)
                .background(
                    RoundedRectangle(cornerRadius: 12, style: .continuous)
                        .fill(
                            isDropTargeted
                                ? RelayMacTheme.accent.opacity(0.11)
                                : Color.white.opacity(isDropCardHovered ? 0.08 : 0.045)
                        )
                )
                .overlay(
                    RoundedRectangle(cornerRadius: 12, style: .continuous)
                        .strokeBorder(
                            isDropTargeted
                                ? RelayMacTheme.accent.opacity(0.72)
                                : Color.white.opacity(isDropCardHovered ? 0.24 : 0.13),
                            style: StrokeStyle(lineWidth: isDropTargeted ? 1.5 : 1, dash: [4, 3])
                        )
                )
                .scaleEffect(isDropTargeted ? 1.018 : 1.0)
                .animation(.easeOut(duration: 0.18), value: isDropTargeted)
                .animation(.easeOut(duration: 0.15), value: isDropCardHovered)
            }
            .buttonStyle(ConduitTactileButtonStyle())
            .onHover { isDropCardHovered = $0 }

            Button {
                appState.sendClipboardTextToAndroid()
            } label: {
                HStack(spacing: 7) {
                    Image(systemName: "doc.on.clipboard")
                        .font(.system(size: 12, weight: .medium))
                        .foregroundStyle(RelayMacTheme.secondaryText)
                    Text("发送剪贴板文本/链接到 \(appState.pairedDeviceName ?? "手机")")
                        .font(.system(size: 12, weight: .medium))
                        .foregroundStyle(RelayMacTheme.primaryText)
                        .lineLimit(1)
                    Spacer(minLength: 4)
                    Image(systemName: "arrow.up.right")
                        .font(.system(size: 10, weight: .semibold))
                        .foregroundStyle(RelayMacTheme.mutedText)
                }
                .padding(.horizontal, 12)
                .padding(.vertical, 9)
                .background(Color.white.opacity(0.05), in: RoundedRectangle(cornerRadius: 10, style: .continuous))
                .overlay(
                    RoundedRectangle(cornerRadius: 10, style: .continuous)
                        .stroke(Color.white.opacity(0.10), lineWidth: 1)
                )
            }
            .buttonStyle(ConduitTactileButtonStyle())

            if let receiveStatus = appState.sharedFileReceiveStatus {
                activeReceivePill(receiveStatus)
            }

            if !appState.pendingOutboundFiles.isEmpty {
                outboundQueuePill
            }
        }
        .padding(.horizontal, 14)
        .padding(.bottom, 14)
    }

    private func activeReceivePill(_ status: SharedFileReceiveStatus) -> some View {
        VStack(alignment: .leading, spacing: 6) {
            HStack {
                Text(status.fileName)
                    .font(.system(size: 12, weight: .medium))
                    .foregroundStyle(.white)
                    .lineLimit(1)
                    .truncationMode(.middle)
                Spacer()
                Text(status.stage == .receiving ? "接收中" : "失败")
                    .font(.system(size: 11, weight: .medium))
                    .foregroundStyle(status.stage == .receiving ? RelayMacTheme.accent : RelayMacTheme.danger)
            }
            if status.stage == .receiving {
                ProgressView(value: status.totalBytes > 0 ? status.progress : 0.0)
                    .tint(.white)
            }
        }
        .padding(.horizontal, 12)
        .padding(.vertical, 9)
        .background(Color.white.opacity(0.05), in: RoundedRectangle(cornerRadius: 10, style: .continuous))
        .overlay(
            RoundedRectangle(cornerRadius: 10, style: .continuous)
                .stroke(Color.white.opacity(0.10), lineWidth: 1)
        )
    }

    private var outboundQueuePill: some View {
        let count = appState.pendingOutboundFiles.count
        let firstRecord = appState.pendingOutboundFiles.first
        let totalBytes = appState.pendingOutboundFiles.reduce(Int64(0)) { $0 + max(0, $1.size) }
        let formattedSize = totalBytes > 0
            ? ByteCountFormatter.string(fromByteCount: totalBytes, countStyle: .file)
            : nil

        return HStack(spacing: 9) {
            Group {
                if count == 1, let path = firstRecord?.path {
                    Image(nsImage: NSWorkspace.shared.icon(forFile: path))
                        .resizable()
                        .aspectRatio(contentMode: .fit)
                } else {
                    Image(systemName: "doc.on.doc")
                        .font(.system(size: 11, weight: .medium))
                        .foregroundStyle(RelayMacTheme.accent)
                }
            }
            .frame(width: 22, height: 22)
            .padding(2)
            .background(Color.white.opacity(0.08), in: RoundedRectangle(cornerRadius: 6, style: .continuous))

            VStack(alignment: .leading, spacing: 1) {
                Text(count == 1 ? (firstRecord?.fileName ?? "文件") : "\(count) 个文件")
                    .font(.system(size: 12, weight: .medium))
                    .foregroundStyle(.white)
                    .lineLimit(1)
                    .truncationMode(.middle)

                if let formattedSize {
                    Text(formattedSize)
                        .font(.system(size: 10.5, design: .monospaced))
                        .monospacedDigit()
                        .foregroundStyle(RelayMacTheme.secondaryText)
                }
            }

            Spacer(minLength: 6)

            Text("待接收")
                .font(.system(size: 11, weight: .medium))
                .foregroundStyle(RelayMacTheme.accent)
                .padding(.horizontal, 8)
                .padding(.vertical, 3)
                .background(RelayMacTheme.accent.opacity(0.14), in: Capsule())
        }
        .padding(.horizontal, 10)
        .padding(.vertical, 8)
        .background(RelayMacTheme.accent.opacity(0.08), in: RoundedRectangle(cornerRadius: 11, style: .continuous))
        .overlay(
            RoundedRectangle(cornerRadius: 11, style: .continuous)
                .stroke(RelayMacTheme.accent.opacity(0.24), lineWidth: 1)
        )
    }

    // MARK: - Recent Relay List (Only when actionable items exist)

    private var recentItems: [LocalNotificationSummary] {
        var seen: Set<String> = []
        var merged: [LocalNotificationSummary] = []
        for item in appState.actionInboxNotifications + appState.recentNotifications {
            guard isSupportedRelayItem(item) else {
                continue
            }
            if seen.insert(item.eventId).inserted {
                merged.append(item)
            }
            if merged.count >= 3 {
                break
            }
        }
        return merged
    }

    private func isSupportedRelayItem(_ summary: LocalNotificationSummary) -> Bool {
        summary.verificationCode != nil
            || summary.isSharedFileReceipt
            || summary.appPackage == SharedTextEventFactory.sourceAppPackage
            || summary.visibleActionCandidates.contains(where: { $0.kind == .openLink })
    }

    private var recentSection: some View {
        VStack(alignment: .leading, spacing: 0) {
            hairline

            Text("最近")
                .font(.system(size: 11, weight: .medium))
                .foregroundStyle(RelayMacTheme.mutedText)
                .padding(.horizontal, 16)
                .padding(.top, 10)
                .padding(.bottom, 6)

            ForEach(recentItems, id: \.eventId) { summary in
                trayRecentRow(summary)
            }
        }
    }

    private func trayRecentRow(_ summary: LocalNotificationSummary) -> some View {
        let primaryAction = appState.visibleActionCandidates(for: summary, hidingCompletedActions: false).first
        let filePath = summary.visibleActionCandidates.first(where: { $0.fileValue != nil })?.fileValue?.path

        return HStack(spacing: 10) {
            ZStack {
                RoundedRectangle(cornerRadius: 8, style: .continuous)
                    .fill(Color.white.opacity(0.07))
                    .overlay(
                        RoundedRectangle(cornerRadius: 8, style: .continuous)
                            .stroke(Color.white.opacity(0.08), lineWidth: 1)
                    )
                Text(rowGlyph(for: summary))
                    .font(.system(size: 12, weight: .medium, design: .monospaced))
                    .foregroundStyle(.white)
            }
            .frame(width: 28, height: 28)

            VStack(alignment: .leading, spacing: 1) {
                Text(rowTitle(for: summary))
                    .font(.system(size: 12.5, weight: .medium, design: summary.verificationCode != nil ? .monospaced : .default))
                    .monospacedDigit()
                    .foregroundStyle(.white)
                    .lineLimit(1)
                    .truncationMode(.middle)

                Text("\(rowSource(for: summary)) · \(summary.receivedRelativeText)")
                    .font(.system(size: 11))
                    .monospacedDigit()
                    .foregroundStyle(RelayMacTheme.mutedText)
                    .lineLimit(1)
            }

            Spacer(minLength: 6)

            if let primaryAction {
                Button(shortActionTitle(for: primaryAction)) {
                    appState.execute(action: primaryAction, from: summary)
                }
                .buttonStyle(ConduitGhostPillButtonStyle())
            }
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 9)
        .contentShape(Rectangle())
        .overlay(alignment: .top) {
            hairline
        }
        .conditionalFileDrag(
            fileURL: filePath.flatMap { path in
                FileManager.default.fileExists(atPath: path) ? URL(fileURLWithPath: path) : nil
            }
        )
    }

    // MARK: - Inline Collapsible Preferences (Technical details tucked here)

    private var inlinePreferencesSection: some View {
        VStack(spacing: 0) {
            hairline

            HStack {
                Text("验证码自动复制（60 秒清理）")
                    .font(.system(size: 12))
                    .foregroundStyle(RelayMacTheme.secondaryText)
                Spacer()
                Toggle("", isOn: Binding(
                    get: { appState.autoCopyVerificationCodes },
                    set: { appState.setAutoCopyVerificationCodes($0) }
                ))
                .labelsHidden()
                .toggleStyle(.switch)
                .controlSize(.mini)
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 9)

            hairline

            HStack {
                Text("登录时自动启动")
                    .font(.system(size: 12))
                    .foregroundStyle(RelayMacTheme.secondaryText)
                Spacer()
                if appState.launchAtLoginStatus == .requiresApproval {
                    Button("前往批准") {
                        appState.openLaunchAtLoginSettings()
                    }
                    .buttonStyle(ConduitGhostPillButtonStyle())
                } else {
                    Toggle("", isOn: Binding(
                        get: { appState.launchAtLoginEnabled },
                        set: { appState.setLaunchAtLoginEnabled($0) }
                    ))
                    .labelsHidden()
                    .toggleStyle(.switch)
                    .controlSize(.mini)
                }
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 9)

            hairline

            HStack(spacing: 6) {
                Text("保存目录")
                    .font(.system(size: 12))
                    .foregroundStyle(RelayMacTheme.secondaryText)
                Spacer()
                Button("\(saveDirectoryFolderName) ↗") {
                    appState.revealSharedFileSaveDirectory()
                }
                .buttonStyle(ConduitGhostPillButtonStyle())
                .help("在 Finder 中打开：\(appState.effectiveSharedFileSaveDirectoryURL.path)")

                Button("更改") {
                    appState.chooseSharedFileSaveDirectory()
                }
                .buttonStyle(ConduitGhostPillButtonStyle())
                .help("更换文件保存位置")
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 7)

            hairline

            HStack {
                Text("局域网地址")
                    .font(.system(size: 12))
                    .foregroundStyle(RelayMacTheme.secondaryText)
                Spacer()
                Text("\(appState.currentHost):\(appState.currentPort)")
                    .font(.system(size: 11, design: .monospaced))
                    .monospacedDigit()
                    .foregroundStyle(RelayMacTheme.mutedText)
                    .textSelection(.enabled)
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 9)

            hairline

            HStack {
                Button("忘记此设备") {
                    isConfirmingReset = true
                }
                .buttonStyle(RelayFooterButtonStyle(foreground: RelayMacTheme.danger))
                .font(.system(size: 11.5))

                Spacer()

                Button("更多记录 ↗", action: onShowMainWindow)
                    .buttonStyle(RelayFooterButtonStyle(foreground: RelayMacTheme.primaryText))
                    .font(.system(size: 11.5))
            }
            .padding(.horizontal, 12)
            .padding(.vertical, 6)
        }
        .background(Color.black.opacity(0.22))
    }

    // MARK: - Subtle Footer

    private var trayFooter: some View {
        HStack {
            Button(isShowingInlinePrefs ? "收起设置" : "设置") {
                isShowingInlinePrefs.toggle()
            }
            .buttonStyle(RelayFooterButtonStyle(foreground: RelayMacTheme.secondaryText))
            .font(.system(size: 11.5))

            Spacer()

            Button("退出", action: onQuit)
                .buttonStyle(RelayFooterButtonStyle(foreground: RelayMacTheme.mutedText))
                .font(.system(size: 11.5))
        }
        .padding(.horizontal, 12)
        .padding(.vertical, 7)
        .background(Color.black.opacity(0.18))
        .overlay(alignment: .top) {
            hairline
        }
    }

    // MARK: - Conditional Operational Rows

    private func errorBanner(_ message: String) -> some View {
        HStack(spacing: 8) {
            Image(systemName: "exclamationmark.triangle")
                .font(.system(size: 11))
                .foregroundStyle(RelayMacTheme.danger)
            Text(message)
                .font(.system(size: 11.5))
                .foregroundStyle(RelayMacTheme.danger)
                .lineLimit(2)
            Spacer(minLength: 4)
            Button {
                appState.lastError = nil
            } label: {
                Image(systemName: "xmark")
                    .font(.system(size: 9.5, weight: .semibold))
                    .foregroundStyle(RelayMacTheme.danger.opacity(0.85))
            }
            .buttonStyle(.plain)
            .help("关闭错误提示")
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 8)
        .background(RelayMacTheme.dangerMuted)
    }

    private func pairingRow(_ request: PairingApprovalRequest) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack {
                Text("配对请求 · \(request.device.displayName)")
                    .font(.system(size: 12.5, weight: .semibold))
                    .foregroundStyle(.white)
                Spacer()
                Text("待确认")
                    .font(.system(size: 11))
                    .foregroundStyle(RelayMacTheme.warning)
            }
            HStack(spacing: 8) {
                Button("允许连接") {
                    appState.approvePairingRequest(request)
                }
                .buttonStyle(ConduitPrimaryPillButtonStyle())

                Button("拒绝") {
                    appState.rejectPairingRequest(request)
                }
                .buttonStyle(ConduitGhostPillButtonStyle())
            }
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 10)
        .background(Color.white.opacity(0.05))
    }

    // MARK: - Helpers

    private var hairline: some View {
        Rectangle()
            .fill(Color.white.opacity(0.07))
            .frame(height: 1)
    }

    private var isRelayActive: Bool {
        if case .running = appState.serverStatus {
            return !appState.isReceiverPaused
        }
        return false
    }

    private var isConnected: Bool {
        if case .connected = appState.connectionState {
            return true
        }
        return false
    }

    private var statusDotColor: Color {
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

    private var compactStatusLabel: String {
        if appState.isReceiverPaused {
            return "已暂停"
        }
        switch appState.connectionState {
        case .connected:
            return "已连接"
        case .waitingForPair:
            return "等待配对"
        case .deviceRelayPaused:
            return "手机暂停"
        case .disconnectedRetrying:
            return "重连中"
        case .authFailed:
            return "需重配"
        default:
            return "未连接"
        }
    }

    private var saveDirectoryFolderName: String {
        let name = appState.effectiveSharedFileSaveDirectoryURL.lastPathComponent
        return name.isEmpty ? "Downloads" : name
    }

    private func rowGlyph(for summary: LocalNotificationSummary) -> String {
        if summary.verificationCode != nil { return "#" }
        if summary.isSharedFileReceipt { return "↓" }
        if summary.visibleActionCandidates.contains(where: { $0.kind == .openLink }) { return "↗" }
        return "T"
    }

    private func rowTitle(for summary: LocalNotificationSummary) -> String {
        if let code = summary.verificationCode {
            return VerificationCodeFormatter.groupedDisplay(code)
        }
        return summary.title.isEmpty ? summary.primaryPreview : summary.title
    }

    private func rowSource(for summary: LocalNotificationSummary) -> String {
        summary.verificationSenderLabel ?? summary.displayAppName
    }

    private func shortActionTitle(for action: ActionCandidate) -> String {
        switch action.kind {
        case .copyVerificationCode, .copyText, .copyFilePath:
            return "复制"
        case .openLink, .openFile:
            return "打开"
        case .revealFile:
            return "定位"
        case .showNotification, .recordHistory:
            return action.title
        }
    }

    private func handleDroppedProviders(_ providers: [NSItemProvider]) -> Bool {
        let fileProviders = providers.filter { $0.hasItemConformingToTypeIdentifier(UTType.fileURL.identifier) }
        guard !fileProviders.isEmpty else {
            return false
        }

        Task {
            var collectedURLs: [URL] = []
            for provider in fileProviders {
                if let url = await loadFileURL(from: provider) {
                    collectedURLs.append(url)
                }
            }
            if !collectedURLs.isEmpty {
                await MainActor.run {
                    appState.enqueueOutboundFiles(collectedURLs)
                }
            }
        }
        return true
    }

    private func loadFileURL(from provider: NSItemProvider) async -> URL? {
        await withCheckedContinuation { continuation in
            provider.loadItem(forTypeIdentifier: UTType.fileURL.identifier, options: nil) { item, _ in
                if let data = item as? Data,
                   let url = URL(dataRepresentation: data, relativeTo: nil) {
                    continuation.resume(returning: url)
                } else if let url = item as? URL {
                    continuation.resume(returning: url)
                } else {
                    continuation.resume(returning: nil)
                }
            }
        }
    }
}
