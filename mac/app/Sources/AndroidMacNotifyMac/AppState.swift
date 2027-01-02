import AppKit
import Combine
import Foundation

@MainActor
final class AppState: ObservableObject {
    @Published private(set) var connectionState: ConnectionState = .unpaired
    @Published private(set) var serverStatus: ServerStatus = .stopped
    @Published var currentHost: String = NetworkAddressResolver.preferredIPv4Address() ?? "127.0.0.1"
    @Published var currentPort: Int = 38471
    @Published var pairedDeviceName: String?
    @Published private(set) var pairingToken: String?
    @Published private(set) var pairingTokenExpiresAt: Int64?
    @Published private(set) var macDeviceId: String?
    @Published private(set) var macDisplayName: String = Host.current().localizedName ?? "Mac"
    @Published private(set) var notificationsReceived: Int = 0
    @Published private(set) var lastNotificationSummary: LocalNotificationSummary?
    @Published private(set) var recentNotifications: [LocalNotificationSummary] = []
    @Published private(set) var transientNotifications: [LocalNotificationSummary] = []
    @Published private(set) var pendingPairingRequests: [PairingApprovalRequest] = []
    @Published private(set) var sharedFileReceiveStatus: SharedFileReceiveStatus?
    @Published private(set) var pendingOutboundFiles: [OutboundFileRecord] = []
    @Published var actionFeedbackMessage: String?
    @Published var lastActionResult: ActionResult?
    @Published var actionResultsById: [String: ActionResult] = [:]
    @Published private(set) var isReceiverPaused: Bool = false
    @Published private(set) var autoCopyVerificationCodes: Bool = true
    @Published private(set) var launchAtLoginEnabled: Bool = false
    @Published private(set) var launchAtLoginStatus: LaunchAtLoginStatus = .disabled
    @Published private(set) var sharedFileSaveDirectoryPath: String?
    @Published var lastError: String?

    let actionPromptSubject = PassthroughSubject<LocalNotificationSummary, Never>()
    let actionCompletedSubject = PassthroughSubject<ActionResult, Never>()
    let commandCompletedSubject = PassthroughSubject<AppCommandResult, Never>()
    let hudNoticeSubject = PassthroughSubject<ConduitHUDItem, Never>()

    private static let sharedFileSaveDirectoryDefaultsKey = "sharedFileSaveDirectoryPath"
    private static let autoCopyVerificationCodesDefaultsKey = "autoCopyVerificationCodes"
    static let networkUnavailableErrorMessage = "当前网络不可用"

    private let localServer: LocalServer
    private let localServerLifecycleController: AppLocalServerLifecycleController
    let actionResultPersistenceController = AppActionResultPersistenceController()
    let diagnosticStateWriter = AppDiagnosticStateWriter()
    let connectionStateProjector = AppConnectionStateProjector()
    var lastDiagnosticStateWriteAt: Date?
    var pendingDiagnosticStateWriteTask: Task<Void, Never>?
    private let connectivityMonitor = AppConnectivityMonitor()
    private let pairingApprovalPresenter = AppPairingApprovalPresenter()
    private let sharedFileCommandController: AppSharedFileCommandController
    private let outboundFileCommandController: AppOutboundFileCommandController
    private let launchAtLoginController: any LaunchAtLoginControlling
    let screenLockChecker: any ScreenLockChecking
    let verificationClipboardCoordinator: VerificationClipboardCoordinator
    var registeredDevices: [LocalRegisteredDevice] = []
    var transientActionSummaries: [String: LocalNotificationSummary] = [:]
    init(
        localServer: LocalServer = LocalServer(),
        verificationClipboardCoordinator: VerificationClipboardCoordinator = VerificationClipboardCoordinator(),
        launchAtLoginController: any LaunchAtLoginControlling = SystemLaunchAtLoginController(),
        screenLockChecker: any ScreenLockChecking = SystemScreenLockChecker()
    ) {
        self.localServer = localServer
        self.verificationClipboardCoordinator = verificationClipboardCoordinator
        self.launchAtLoginController = launchAtLoginController
        self.screenLockChecker = screenLockChecker
        localServerLifecycleController = AppLocalServerLifecycleController(localServer: localServer)
        let sharedFileCommandController = AppSharedFileCommandController()
        self.sharedFileCommandController = sharedFileCommandController
        outboundFileCommandController = AppOutboundFileCommandController()
        if UserDefaults.standard.object(forKey: Self.autoCopyVerificationCodesDefaultsKey) != nil {
            autoCopyVerificationCodes = UserDefaults.standard.bool(forKey: Self.autoCopyVerificationCodesDefaultsKey)
        } else {
            autoCopyVerificationCodes = true
        }
        let initialLoginStatus = launchAtLoginController.status
        launchAtLoginStatus = initialLoginStatus
        launchAtLoginEnabled = initialLoginStatus == .enabled
        sharedFileSaveDirectoryPath = sharedFileCommandController.savedDirectoryPath(
            forKey: Self.sharedFileSaveDirectoryDefaultsKey
        )
        startConnectivityMonitoring()
        Task { [weak self] in
            guard let self else { return }
            await self.localServer.setEventSink { [weak self] event in
                Task { @MainActor [weak self] in
                    self?.handle(serverEvent: event)
                }
            }
            await self.localServer.setSharedFileDirectoryURL(self.sharedFileSaveDirectoryURL)
            await self.loadPersistedActionResults()
            self.startLocalServer()
        }
    }

    var actionPromptPublisher: AnyPublisher<LocalNotificationSummary, Never> {
        actionPromptSubject.eraseToAnyPublisher()
    }

    var actionCompletedPublisher: AnyPublisher<ActionResult, Never> {
        actionCompletedSubject.eraseToAnyPublisher()
    }

    var commandCompletedPublisher: AnyPublisher<AppCommandResult, Never> {
        commandCompletedSubject.eraseToAnyPublisher()
    }

    var hudNoticePublisher: AnyPublisher<ConduitHUDItem, Never> {
        hudNoticeSubject.eraseToAnyPublisher()
    }

    func refreshLaunchAtLoginStatus() {
        let status = launchAtLoginController.status
        launchAtLoginStatus = status
        launchAtLoginEnabled = status == .enabled
    }

    func openLaunchAtLoginSettings() {
        launchAtLoginController.openSystemSettings()
    }

    func setLaunchAtLoginEnabled(_ enabled: Bool) {
        do {
            try launchAtLoginController.setEnabled(enabled)
            refreshLaunchAtLoginStatus()
            switch launchAtLoginStatus {
            case .enabled:
                actionFeedbackMessage = "已开启登录时自动启动"
            case .requiresApproval:
                actionFeedbackMessage = "请在系统设置「登录项」中允许自动启动"
            case .disabled:
                actionFeedbackMessage = "已关闭登录时自动启动"
            }
            lastError = nil
        } catch {
            refreshLaunchAtLoginStatus()
            lastError = "无法更新开机启动：\(error.localizedDescription)"
        }
        writeDiagnosticState()
    }

    func sendClipboardTextToAndroid() {
        let maxClipboardBytes = 64 * 1024
        let rawText = NSPasteboard.general.string(forType: .string)?
            .trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
        guard !rawText.isEmpty else {
            actionFeedbackMessage = "剪贴板里还没有文本或链接"
            hudNoticeSubject.send(
                .statusNotice(
                    id: "clipboard-empty-\(UUID().uuidString)",
                    title: "剪贴板为空",
                    detail: "请先复制文本或链接",
                    badge: "未发送"
                )
            )
            writeDiagnosticState()
            return
        }

        guard rawText.utf8.count <= maxClipboardBytes else {
            actionFeedbackMessage = "剪贴板文本超过 64 KB，建议保存为文件发送"
            hudNoticeSubject.send(
                .statusNotice(
                    id: "clipboard-too-large-\(UUID().uuidString)",
                    title: "文本过长",
                    detail: "超过 64 KB，请改用发文件",
                    badge: "未发送"
                )
            )
            writeDiagnosticState()
            return
        }

        let target = pairedDeviceName ?? "手机"
        let preview = rawText.count > 32 ? "\(rawText.prefix(32))…" : rawText
        Task {
            let deliveredCount = await localServer.broadcastSharedText(rawText)
            if deliveredCount > 0 {
                actionFeedbackMessage = "已发送剪贴板到 \(target)"
                hudNoticeSubject.send(
                    .statusNotice(
                        id: "clipboard-sent-\(UUID().uuidString)",
                        title: "发给 \(target)",
                        detail: preview,
                        badge: "已发送"
                    )
                )
            } else {
                actionFeedbackMessage = "手机当前未连上实时通道，请先保持连接"
                hudNoticeSubject.send(
                    .statusNotice(
                        id: "clipboard-offline-\(UUID().uuidString)",
                        title: "未送达 \(target)",
                        detail: "请确认手机已连接",
                        badge: "未连接"
                    )
                )
            }
            writeDiagnosticState()
        }
    }

    func copyReceivedImageToClipboard(atPath path: String, fileName: String) {
        if ConduitImagePreviewSupport.copyImageToPasteboard(atPath: path) {
            actionFeedbackMessage = "已复制图片 \(fileName)"
            hudNoticeSubject.send(
                .statusNotice(
                    id: "image-copied-\(UUID().uuidString)",
                    title: "已复制图片",
                    detail: fileName,
                    badge: "⌘V 粘贴"
                )
            )
        } else {
            actionFeedbackMessage = "无法复制图片 \(fileName)"
        }
        writeDiagnosticState()
    }

    func chooseSharedFileSaveDirectory() {
        guard let directoryURL = sharedFileCommandController.chooseSaveDirectory(
            currentDirectoryURL: effectiveSharedFileSaveDirectoryURL
        ) else {
            return
        }

        setSharedFileSaveDirectoryURL(directoryURL)
    }

    func resetSharedFileSaveDirectory() {
        setSharedFileSaveDirectoryURL(nil)
    }

    func revealSharedFileSaveDirectory() {
        apply(commandResult: sharedFileCommandController.revealSaveDirectory(effectiveSharedFileSaveDirectoryURL))
        writeDiagnosticState()
    }

    func setAutoCopyVerificationCodes(_ enabled: Bool) {
        autoCopyVerificationCodes = enabled
        UserDefaults.standard.set(enabled, forKey: Self.autoCopyVerificationCodesDefaultsKey)
        if !enabled {
            verificationClipboardCoordinator.cancelPendingExpiration()
        }
        actionFeedbackMessage = enabled
            ? "已开启验证码自动复制（60 秒后安全清理）"
            : "已关闭验证码自动复制"
        writeDiagnosticState()
    }

    func chooseOutboundFilesForAndroid() {
        guard let fileURLs = outboundFileCommandController.chooseFiles() else {
            return
        }

        enqueueOutboundFiles(fileURLs)
    }

    func enqueueOutboundFiles(_ fileURLs: [URL]) {
        let validURLs = StatusBarFileDropValidator.extractRegularFileURLs(from: fileURLs)
        guard !validURLs.isEmpty else {
            actionFeedbackMessage = "没有可发送的文件"
            hudNoticeSubject.send(
                .statusNotice(
                    id: "outbound-empty-\(UUID().uuidString)",
                    title: "无法发送",
                    detail: "仅支持发送普通文件",
                    badge: "已忽略"
                )
            )
            writeDiagnosticState()
            return
        }

        let target = pairedDeviceName ?? "手机"
        let detail = validURLs.count == 1 ? validURLs[0].lastPathComponent : "\(validURLs.count) 个文件"
        Task {
            guard let update = await outboundFileCommandController.enqueue(validURLs, using: localServer) else {
                return
            }
            apply(outboundFileQueueUpdate: update)
            hudNoticeSubject.send(
                .statusNotice(
                    id: "outbound-\(UUID().uuidString)",
                    title: "发给 \(target)",
                    detail: detail,
                    badge: update.pendingOutboundFiles.isEmpty ? "失败" : "已入队"
                )
            )
        }
    }

    func handleOutboundFileDelivered(_ file: OutboundFileRecord) {
        Task {
            let update = await outboundFileCommandController.delivered(file, using: localServer)
            apply(outboundFileQueueUpdate: update)
        }
    }

    func startLocalServer() {
        apply(
            localServerStartProjection: AppLocalServerRuntimeProjector.startRequested(
                resolvedHost: NetworkAddressResolver.preferredIPv4Address(),
                currentHost: currentHost
            )
        )

        localServerLifecycleController.start(
            host: currentHost,
            port: currentPort,
            onSuccess: { [weak self] snapshot in
                self?.apply(localServerStartedProjection: AppLocalServerRuntimeProjector.started())
                self?.apply(snapshot: snapshot)
            },
            onFailure: { [weak self] message in
                self?.applyLocalServerFailure(message: message)
            }
        )
    }

    func stopLocalServer() {
        localServerLifecycleController.stop { [weak self] in
            self?.applyLocalServerStopped()
        }
    }

    func pauseReceiver() {
        guard case .running = serverStatus else {
            return
        }

        localServerLifecycleController.setReceiverPaused(true) { [weak self] _ in
            guard let self else { return }
            self.apply(receiverPauseProjection: AppReceiverPauseProjector.paused(pairedDeviceName: self.pairedDeviceName))
            self.writeDiagnosticState()
        }
    }

    func resumeReceiver() {
        guard case .running = serverStatus else {
            startLocalServer()
            return
        }

        localServerLifecycleController.setReceiverPaused(false) { [weak self] _ in
            guard let self else { return }
            self.apply(receiverPauseProjection: AppReceiverPauseProjector.resumed())
            self.refreshConnectionFreshness()
            self.writeDiagnosticState()
        }
    }

    func toggleReceiverPause() {
        if isReceiverPaused {
            resumeReceiver()
        } else {
            pauseReceiver()
        }
    }

    private func setSharedFileSaveDirectoryURL(_ directoryURL: URL?) {
        let storedPath = sharedFileCommandController.storeSaveDirectory(
            directoryURL,
            defaultsKey: Self.sharedFileSaveDirectoryDefaultsKey
        )
        let projection = AppSharedFileSaveDirectoryProjector.updated(storedPath: storedPath)
        apply(sharedFileSaveDirectoryProjection: projection)
        Task {
            await localServer.setSharedFileDirectoryURL(projection.serverDirectoryURL)
        }
        writeDiagnosticState()
    }

    private func apply(outboundFileQueueUpdate update: AppOutboundFileQueueUpdate) {
        pendingOutboundFiles = update.pendingOutboundFiles
        actionFeedbackMessage = update.feedbackMessage
        writeDiagnosticState()
    }

    func resetPairing() {
        Task {
            let snapshot = await localServer.resetPairing()
            apply(pairingResetProjection: AppPairingResetProjector.reset())
            verificationClipboardCoordinator.cancelPendingExpiration()
            pairingApprovalPresenter.reset()
            await clearPersistedActionResults()
            if let snapshot {
                apply(snapshot: snapshot)
            } else {
                connectionState = .unpaired
            }
            writeDiagnosticState()
        }
    }

    func approvePairingRequest(_ request: PairingApprovalRequest) {
        Task {
            _ = await localServer.approvePairingRequest(request.requestId)
        }
    }

    func rejectPairingRequest(_ request: PairingApprovalRequest) {
        Task {
            _ = await localServer.rejectPairingRequest(request.requestId)
        }
    }

    func dismissSharedFileReceiveStatus() {
        sharedFileReceiveStatus = nil
        writeDiagnosticState()
    }

    func revealSharedFileDeliveryGroup(_ group: SharedFileDeliveryGroup) {
        apply(commandResult: sharedFileCommandController.revealDeliveryGroup(group))
        writeDiagnosticState()
    }

    func copySharedFileDeliveryGroupPaths(_ group: SharedFileDeliveryGroup) {
        apply(commandResult: sharedFileCommandController.copyDeliveryGroupPaths(group))
        writeDiagnosticState()
    }

    func clearNotification(_ summary: LocalNotificationSummary) {
        Task {
            _ = await localServer.clearNotification(eventId: summary.eventId)
            apply(
                notificationCommandProjection: AppNotificationCommandProjector.remove(
                    eventId: summary.eventId,
                    notificationsReceived: notificationsReceived,
                    lastNotificationSummary: lastNotificationSummary,
                    recentNotifications: recentNotifications,
                    transientNotifications: transientNotifications,
                    transientActionSummaries: transientActionSummaries,
                    actionResultsById: actionResultsById
                )
            )
            persistActionResults()
            writeDiagnosticState()
        }
    }

    func clearNotificationHistory() {
        Task {
            let snapshot = await localServer.clearNotificationHistory()
            await clearPersistedActionResults()
            if let snapshot {
                apply(snapshot: snapshot)
            }
            apply(notificationCommandProjection: AppNotificationCommandProjector.clearHistory())
            writeDiagnosticState()
        }
    }

    func applyLocalServerStopped() {
        apply(localServerStoppedProjection: AppLocalServerRuntimeProjector.stopped(pairedDeviceName: pairedDeviceName))
    }

    func applyLocalServerFailure(message: String) {
        apply(localServerFailureProjection: AppLocalServerRuntimeProjector.failed(message: message))
        writeDiagnosticState()
    }

    private func apply(localServerStartProjection projection: AppLocalServerStartProjection) {
        currentHost = projection.currentHost
        lastError = projection.lastError
    }

    private func apply(localServerStartedProjection projection: AppLocalServerStartedProjection) {
        isReceiverPaused = projection.isReceiverPaused
    }

    private func apply(sharedFileSaveDirectoryProjection projection: AppSharedFileSaveDirectoryProjection) {
        sharedFileSaveDirectoryPath = projection.sharedFileSaveDirectoryPath
        actionFeedbackMessage = projection.actionFeedbackMessage
    }

    private func apply(localServerSnapshotProjection projection: AppLocalServerSnapshotProjection) {
        currentHost = projection.currentHost
        currentPort = projection.currentPort
        pairingToken = projection.pairingToken
        pairingTokenExpiresAt = projection.pairingTokenExpiresAt
        macDeviceId = projection.macDeviceId
        macDisplayName = projection.macDisplayName
        serverStatus = projection.serverStatus
        registeredDevices = projection.registeredDevices
        recentNotifications = projection.recentNotifications
        transientNotifications = projection.transientNotifications
        transientActionSummaries = projection.transientActionSummaries
        lastNotificationSummary = projection.lastNotificationSummary
        notificationsReceived = projection.notificationsReceived
        pairedDeviceName = projection.pairedDeviceName
        connectionState = projection.connectionState
    }

    private func apply(localServerStoppedProjection projection: AppLocalServerStoppedProjection) {
        serverStatus = projection.serverStatus
        isReceiverPaused = projection.isReceiverPaused
        pairingToken = projection.pairingToken
        pairingTokenExpiresAt = projection.pairingTokenExpiresAt
        connectionState = projection.connectionState
        sharedFileReceiveStatus = projection.sharedFileReceiveStatus
    }

    private func apply(localServerFailureProjection projection: AppLocalServerFailureProjection) {
        lastError = projection.lastError
        serverStatus = projection.serverStatus
        connectionState = projection.connectionState
    }

    private func apply(localServerRestartSucceededProjection projection: AppLocalServerRestartSucceededProjection) {
        isReceiverPaused = projection.isReceiverPaused
        lastError = projection.lastError
    }

    func apply(deviceSessionProjection projection: AppDeviceSessionProjection) {
        registeredDevices = projection.registeredDevices
        pairedDeviceName = projection.pairedDeviceName
        connectionState = projection.connectionState
    }

    func apply(pairingApprovalProjection projection: AppPairingApprovalProjection) {
        pendingPairingRequests = projection.pendingPairingRequests
        actionFeedbackMessage = projection.actionFeedbackMessage
    }

    func apply(notificationEventProjection projection: AppNotificationEventProjection) {
        notificationsReceived = projection.notificationsReceived
        lastNotificationSummary = projection.lastNotificationSummary
        recentNotifications = projection.recentNotifications
        transientActionSummaries = projection.transientActionSummaries
        transientNotifications = projection.transientNotifications
        actionFeedbackMessage = projection.actionFeedbackMessage
    }

    func apply(sharedFileTransferProjection projection: AppSharedFileTransferProjection) {
        sharedFileReceiveStatus = projection.sharedFileReceiveStatus
    }

    func apply(sharedFileReceiptProjection projection: AppSharedFileReceiptProjection) {
        sharedFileReceiveStatus = projection.sharedFileReceiveStatus
        notificationsReceived = projection.notificationsReceived
        lastNotificationSummary = projection.lastNotificationSummary
        recentNotifications = projection.recentNotifications
        transientActionSummaries = projection.transientActionSummaries
        transientNotifications = projection.transientNotifications
        actionFeedbackMessage = projection.actionFeedbackMessage
    }

    private func apply(notificationCommandProjection projection: AppNotificationCommandProjection) {
        notificationsReceived = projection.notificationsReceived
        lastNotificationSummary = projection.lastNotificationSummary
        recentNotifications = projection.recentNotifications
        transientNotifications = projection.transientNotifications
        transientActionSummaries = projection.transientActionSummaries
        actionResultsById = projection.actionResultsById
        actionFeedbackMessage = projection.actionFeedbackMessage
    }

    func apply(actionResultProjection projection: AppActionResultProjection) {
        actionResultsById = projection.actionResultsById
        lastActionResult = projection.lastActionResult
        actionFeedbackMessage = projection.actionFeedbackMessage
    }

    private func apply(receiverPauseProjection projection: AppReceiverPauseProjection) {
        isReceiverPaused = projection.isReceiverPaused
        if let connectionState = projection.connectionState {
            self.connectionState = connectionState
        }
        if let actionFeedbackMessage = projection.actionFeedbackMessage {
            self.actionFeedbackMessage = actionFeedbackMessage
        }
    }

    private func apply(pairingResetProjection projection: AppPairingResetProjection) {
        pairedDeviceName = projection.pairedDeviceName
        notificationsReceived = projection.notificationsReceived
        lastNotificationSummary = projection.lastNotificationSummary
        recentNotifications = projection.recentNotifications
        transientNotifications = projection.transientNotifications
        registeredDevices = projection.registeredDevices
        pendingPairingRequests = projection.pendingPairingRequests
        sharedFileReceiveStatus = projection.sharedFileReceiveStatus
        pendingOutboundFiles = projection.pendingOutboundFiles
        transientActionSummaries = projection.transientActionSummaries
        actionFeedbackMessage = projection.actionFeedbackMessage
        lastActionResult = projection.lastActionResult
        actionResultsById = projection.actionResultsById
        connectionState = projection.connectionState
    }

    private func apply(commandResult result: AppCommandResult) {
        let projection = AppCommandResultProjector.project(result)
        apply(commandResultProjection: projection)
        if let completedCommandResult = projection.completedCommandResult {
            commandCompletedSubject.send(completedCommandResult)
        }
    }

    private func apply(commandResultProjection projection: AppCommandResultProjection) {
        actionFeedbackMessage = projection.actionFeedbackMessage
        if let errorMessage = projection.errorMessage {
            lastError = errorMessage
        }
    }

    func presentPairingApprovalAlertIfNeeded(for request: PairingApprovalRequest) {
        pairingApprovalPresenter.presentIfNeeded(
            for: request,
            onApprove: approvePairingRequest,
            onReject: rejectPairingRequest
        )
    }

    func apply(snapshot: LocalServerSnapshot) {
        apply(
            localServerSnapshotProjection: AppLocalServerRuntimeProjector.snapshot(
                snapshot,
                isReceiverPaused: isReceiverPaused,
                now: nowMillis(),
                connectionStateProjector: connectionStateProjector
            )
        )
    }

    private func startConnectivityMonitoring() {
        connectivityMonitor.start(
            onNetworkPathUpdate: { [weak self] isSatisfied in
                self?.handleNetworkPathUpdate(isSatisfied: isSatisfied)
            },
            onConnectionFreshnessTick: { [weak self] in
                self?.refreshConnectionFreshness()
            }
        )
    }

    private func handleNetworkPathUpdate(isSatisfied: Bool) {
        let projection = AppNetworkPathProjector.project(
            isSatisfied: isSatisfied,
            resolvedHost: NetworkAddressResolver.preferredIPv4Address(),
            currentHost: currentHost,
            serverStatus: serverStatus,
            connectionState: connectionState,
            lastError: lastError,
            networkUnavailableMessage: Self.networkUnavailableErrorMessage
        )
        apply(networkPathProjection: projection)

        if let restartHost = projection.restartHost {
            restartLocalServerForNetworkChange(host: restartHost)
        } else if projection.shouldRefreshConnectionFreshness {
            refreshConnectionFreshness()
        } else if projection.shouldWriteDiagnosticState {
            writeDiagnosticState()
        }
    }

    @discardableResult
    func clearNetworkUnavailableErrorIfNeeded() -> Bool {
        let projection = AppNetworkPathProjector.clearNetworkUnavailableError(
            lastError: lastError,
            networkUnavailableMessage: Self.networkUnavailableErrorMessage
        )
        lastError = projection.lastError
        return projection.didClear
    }

    private func apply(networkPathProjection projection: AppNetworkPathProjection) {
        currentHost = projection.currentHost
        lastError = projection.lastError
        connectionState = projection.connectionState
    }

    private func apply(connectionFreshnessProjection projection: AppConnectionFreshnessProjection) {
        guard projection.shouldWriteDiagnosticState else {
            return
        }
        pairedDeviceName = projection.pairedDeviceName
        connectionState = projection.connectionState
    }

    func apply(pairedDeviceActivityProjection projection: AppPairedDeviceActivityProjection) {
        if let connectionState = projection.connectionState {
            self.connectionState = connectionState
        }
        lastError = projection.lastError
    }

    private func restartLocalServerForNetworkChange(host: String) {
        let shouldRestorePaused = isReceiverPaused
        localServerLifecycleController.restartForNetworkChange(
            host: host,
            port: currentPort,
            shouldRestorePaused: shouldRestorePaused,
            onSuccess: { [weak self] snapshot in
                guard let self else { return }
                self.apply(
                    localServerRestartSucceededProjection: AppLocalServerRuntimeProjector.restartSucceeded(
                        shouldRestorePaused: shouldRestorePaused
                    )
                )
                self.apply(snapshot: snapshot)
                if shouldRestorePaused {
                    self.apply(
                        receiverPauseProjection: AppReceiverPauseProjector.restoredAfterRestart(
                            pairedDeviceName: self.pairedDeviceName
                        )
                    )
                }
                self.writeDiagnosticState()
            },
            onFailure: { [weak self] message in
                self?.applyLocalServerFailure(message: message)
            }
        )
    }

    private func refreshConnectionFreshness() {
        guard case .running = serverStatus else {
            return
        }
        let connectionProjection = connectionStateProjector.project(
            devices: registeredDevices,
            isReceiverPaused: isReceiverPaused,
            now: nowMillis()
        )
        let projection = AppConnectionFreshnessProjector.project(
            nextConnection: connectionProjection,
            currentPairedDeviceName: pairedDeviceName,
            currentConnectionState: connectionState
        )
        apply(connectionFreshnessProjection: projection)
        if projection.shouldWriteDiagnosticState {
            writeDiagnosticState()
        }
    }

    func nowMillis() -> Int64 {
        Int64(Date().timeIntervalSince1970 * 1000)
    }

}
