import Foundation
import Network

actor LocalServer {
    static let discoveryProtocolVersion = 1
    static let bonjourServiceType = "_amnotify._tcp"

    private static let pairingTokenLifetimeMillis: Int64 = 10 * 60 * 1000
    private static let pairingApprovalLifetimeMillis: Int64 = 5 * 60 * 1000
    private static let pairingApprovalPollAfterMillis = 2_000

    private let macDisplayName: String
    private let persistenceController: LocalServerPersistenceController
    private let runtime = LocalServerRuntime()

    private var listener: NWListener?
    private var endpoint: LocalServerEndpoint?
    private var routingState: LocalServerRoutingState
    private var eventSink: (@Sendable (LocalServerEvent) -> Void)?
    private let connectionRouter = LocalServerConnectionRouter()
    private let lifecycleCoordinator = LocalServerLifecycleCoordinator()
    private let stateCoordinator = LocalServerStateCoordinator()
    private let routeExecutor: LocalServerRouteExecutor
    private let listenerFactory: LocalServerListenerFactory
    private let usesTLS: Bool
    private var realtimeConnections = LocalRealtimeConnectionRegistry()
    private var keepAliveTask: Task<Void, Never>?
    private var lastRealtimeHeartbeatEmitByDeviceId: [String: Int64] = [:]

    init(
        macDeviceId: String = LocalServerRuntime.generateMacDeviceId(),
        macDisplayName: String = Host.current().localizedName ?? "Mac",
        stateStore: MacStateStore = MacStateStore(),
        usesTLS: Bool = false
    ) {
        self.macDisplayName = macDisplayName
        self.usesTLS = usesTLS
        routingState = LocalServerRoutingState(
            macDeviceId: macDeviceId,
            pairingTokenLifetimeMillis: Self.pairingTokenLifetimeMillis
        )
        persistenceController = LocalServerPersistenceController(stateStore: stateStore)
        listenerFactory = LocalServerListenerFactory(
            discoveryProtocolVersion: Self.discoveryProtocolVersion,
            bonjourServiceType: Self.bonjourServiceType
        )
        let routeHandlers = LocalServerRouteHandlers(
            discovery: LocalDiscoveryHandler(
                protocolVersion: Self.discoveryProtocolVersion,
                serviceType: Self.bonjourServiceType
            ),
            pairing: LocalPairingHandler(
                approvalLifetimeMillis: Self.pairingApprovalLifetimeMillis,
                retainedTerminalRecordMillis: Self.pairingApprovalLifetimeMillis,
                approvalPollAfterMillis: Self.pairingApprovalPollAfterMillis
            )
        )
        routeExecutor = LocalServerRouteExecutor(handlers: routeHandlers)
    }

    func setEventSink(_ sink: @escaping @Sendable (LocalServerEvent) -> Void) {
        eventSink = sink
    }

    func setSharedFileDirectoryURL(_ directoryURL: URL?) {
        routingState.sharedFileDirectoryURL = directoryURL
    }

    func enqueueOutboundFiles(_ fileURLs: [URL]) async -> [OutboundFileRecord] {
        let stagingDir = routingState.outboundFileStore.stagingDirectory
        let now = runtime.nowMillis()
        let records = await Task.detached(priority: .userInitiated) {
            OutboundFileStore.stageFiles(fileURLs: fileURLs, stagingDirectoryURL: stagingDir, now: now)
        }.value
        routingState.outboundFileStore.register(records: records)
        if !records.isEmpty {
            broadcastEvent(name: LocalWebSocketEventCodec.outboxChangedEventName, data: "")
        }
        return records
    }

    func broadcastSharedText(_ text: String) async -> Int {
        let trimmed = text.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else {
            return 0
        }
        let entries = realtimeConnections.webSocketConnectionEntries
        guard !entries.isEmpty,
              let payloadText = try? LocalRealtimeBroadcaster.webSocketEventText(
                  name: LocalWebSocketEventCodec.sharedTextEventName,
                  data: trimmed
              ) else {
            return 0
        }

        var deliveredCount = 0
        for (id, connection) in entries {
            do {
                try await sendWebSocketMessage(payloadText, on: connection)
                deliveredCount += 1
            } catch {
                removeWebSocketConnection(id: id)
            }
        }
        return deliveredCount
    }

    func currentOutboundFiles() -> [OutboundFileRecord] {
        routingState.outboundFileStore.pendingRecords
    }

    func start(host: String, port: Int) async throws -> LocalServerSnapshot {
        try await loadPersistedStateIfNeeded()

        let tlsIdentity = usesTLS ? (try? await LocalTLSManager.shared.getOrCreateIdentity()) : nil
        routingState.tlsSha256Fingerprint = tlsIdentity?.sha256Fingerprint

        if keepAliveTask == nil {
            keepAliveTask = Task { [weak self] in
                while !Task.isCancelled {
                    try? await Task.sleep(nanoseconds: 45_000_000_000)
                    guard !Task.isCancelled else { break }
                    await self?.sendKeepAlives()
                }
            }
        }

        let startPlan = lifecycleCoordinator.prepareStart(
            endpoint: endpoint,
            pairingTokenManager: &routingState.pairingTokenManager,
            now: runtime.nowMillis(),
            tokenFactory: { runtime.generateToken(prefix: "pair") }
        )
        switch startPlan {
        case let .reuseRunningServer(endpoint, pairingToken):
            return snapshot(endpoint: endpoint, pairingToken: pairingToken)
        case let .startListener(pairingToken):
            let startedListener = try await listenerFactory.start(
                host: host,
                port: port,
                macDeviceId: routingState.macDeviceId,
                macDisplayName: macDisplayName,
                identity: tlsIdentity?.identity,
                onConnection: { connection in
                    Task {
                        await self.handle(connection: connection)
                    }
                },
                onFailedAfterReady: { message in
                    Task {
                        await self.emit(.serverFailed(message))
                    }
                }
            )

            listener = startedListener.listener
            endpoint = startedListener.endpoint
            let snapshot = snapshot(endpoint: startedListener.endpoint, pairingToken: pairingToken)
            emit(.serverStarted(snapshot))
            return snapshot
        }
    }

    func stop() async {
        listener?.cancel()
        listener = nil
        endpoint = nil
        lifecycleCoordinator.stop(
            pairingTokenManager: &routingState.pairingTokenManager
        )
        routingState.sessionStore.resetReceiverState()
        keepAliveTask?.cancel()
        keepAliveTask = nil
        realtimeConnections.cancelAll()
        emit(.serverStopped)
    }

    func setReceiverPaused(_ isPaused: Bool) async -> LocalServerSnapshot? {
        routingState.sessionStore.setReceiverPaused(isPaused)

        if let endpoint, let pairingToken = routingState.pairingTokenManager.currentToken {
            return snapshot(endpoint: endpoint, pairingToken: pairingToken)
        }
        return nil
    }

    func resetPairing() async -> LocalServerSnapshot? {
        routingState.mutateRouteStores { _, deviceRegistry, notificationIngestStore, pairingApprovalStore in
            stateCoordinator.resetPairingState(
                deviceRegistry: &deviceRegistry,
                notificationIngestStore: &notificationIngestStore,
                pairingApprovalStore: &pairingApprovalStore
            )
        }
        routingState.outboundFileStore.removeAll()
        realtimeConnections.cancelAll()

        lifecycleCoordinator.rotatePairingTokenIfRunning(
            endpoint: endpoint,
            pairingTokenManager: &routingState.pairingTokenManager,
            now: runtime.nowMillis(),
            tokenFactory: { runtime.generateToken(prefix: "pair") }
        )

        do {
            _ = try await persistenceController.clear(defaultMacDeviceId: routingState.macDeviceId)
        } catch {
            emit(.serverFailed("Failed to clear Mac state: \(error.localizedDescription)"))
        }

        if let endpoint, let pairingToken = routingState.pairingTokenManager.currentToken {
            return snapshot(endpoint: endpoint, pairingToken: pairingToken)
        }
        return nil
    }

    func clearNotificationHistory() async -> LocalServerSnapshot? {
        do {
            try await loadPersistedStateIfNeeded()
        } catch {
            emit(.serverFailed("Failed to load Mac state before clearing history: \(error.localizedDescription)"))
        }

        stateCoordinator.clearNotificationHistory(notificationIngestStore: &routingState.notificationIngestStore)
        await persistCurrentState()

        guard let endpoint, let pairingToken = routingState.pairingTokenManager.currentToken else {
            return nil
        }
        return snapshot(endpoint: endpoint, pairingToken: pairingToken)
    }

    func clearNotification(eventId: String) async -> LocalServerSnapshot? {
        do {
            try await loadPersistedStateIfNeeded()
        } catch {
            emit(.serverFailed("Failed to load Mac state before clearing notification: \(error.localizedDescription)"))
        }

        stateCoordinator.clearNotification(eventId: eventId, notificationIngestStore: &routingState.notificationIngestStore)
        await persistCurrentState()

        guard let endpoint, let pairingToken = routingState.pairingTokenManager.currentToken else {
            return nil
        }
        return snapshot(endpoint: endpoint, pairingToken: pairingToken)
    }

    func approvePairingRequest(_ requestId: String) async -> PairingApprovalRequest? {
        let result = routeExecutor.approvePairingRequest(
            requestId: requestId,
            routingState: &routingState,
            macDisplayName: macDisplayName,
            runtime: runtime
        )
        await finalize(result)
        return result.request
    }

    func rejectPairingRequest(_ requestId: String) async -> PairingApprovalRequest? {
        let result = routeExecutor.rejectPairingRequest(
            requestId: requestId,
            routingState: &routingState,
            runtime: runtime
        )
        await finalize(result)
        return result.request
    }

    private func handle(connection: NWConnection) async {
        await connectionRouter.handle(
            connection: connection,
            server: self
        )
    }

    func route(request: HTTPRequest) async throws -> HTTPResponse {
        let execution = try routeExecutor.route(
            request: request,
            routingState: &routingState,
            endpoint: endpoint,
            macDisplayName: macDisplayName,
            runtime: runtime
        )
        await finalize(execution.finalization)
        return execution.response
    }

    func prepareOutboundFileDownload(fileId: String, request: HTTPRequest) async throws -> HTTPFileResponse {
        try routeExecutor.prepareOutboundFileDownload(
            fileId: fileId,
            request: request,
            routingState: &routingState
        )
    }

    func handleStreamedShareFile(_ head: HTTPRequestHead, on connection: NWConnection) async throws -> HTTPResponse {
        let preparation = try routeExecutor.prepareStreamedShareFile(
            head: head,
            routingState: &routingState,
            runtime: runtime
        )

        let execution: LocalServerRouteExecution
        switch preparation {
        case let .completed(completedResult):
            execution = LocalServerRouteExecution(result: completedResult)
        case let .ready(metadata):
            execution = try await routeExecutor.receiveStreamedShareFile(
                metadata: metadata,
                head: head,
                connection: connection,
                directoryURL: routingState.sharedFileDirectoryURL,
                progressEventSink: eventSink
            )
        }

        await finalize(execution.finalization)
        return execution.response
    }

    private func finalize(_ result: some LocalFinalizableRouteResult) async {
        await finalize(result.finalization)
    }

    private func finalize(_ finalization: LocalRouteFinalization) async {
        let now = runtime.nowMillis()
        for event in finalization.events {
            switch event {
            case let .sharedText(deviceId, text, sharedAt):
                if let summary = SharedTextEventFactory.summary(
                    deviceId: deviceId,
                    text: text,
                    sharedAt: sharedAt
                ) {
                    routingState.notificationIngestStore.recordSummary(summary, now: now)
                }
            case let .sharedFile(receipt):
                let summary = SharedFileActionFactory.summary(from: receipt)
                routingState.notificationIngestStore.recordSummary(summary, now: now)
            case let .deviceUnregistered(deviceId):
                realtimeConnections.cancelConnections(forDeviceId: deviceId)
            default:
                break
            }
        }
        await persistState(for: finalization)
        if finalization.shouldEmitPairingTokenUpdate {
            emitPairingTokenUpdatedIfRunning()
        }
        for event in finalization.events {
            emit(event)
        }
    }

    private func loadPersistedStateIfNeeded() async throws {
        guard let state = try await persistenceController.loadIfNeeded(defaultMacDeviceId: routingState.macDeviceId) else {
            return
        }

        let now = runtime.nowMillis()
        let restoreResult = routingState.mutateRouteStores { _, deviceRegistry, notificationIngestStore, _ in
            stateCoordinator.applyLoadedState(
                state,
                deviceRegistry: &deviceRegistry,
                notificationIngestStore: &notificationIngestStore,
                now: now
            )
        }
        routingState.macDeviceId = restoreResult.macDeviceId
        if restoreResult.didPrunePersistedNotifications {
            await persistCurrentState()
        }
    }

    private func persistState(for finalization: LocalRouteFinalization) async {
        do {
            try await persistenceController.saveIfNeeded(currentPersistenceSnapshot(), for: finalization)
        } catch {
            emit(.serverFailed("Failed to persist Mac state: \(error.localizedDescription)"))
        }
    }

    private func persistCurrentState() async {
        do {
            try await persistenceController.save(currentPersistenceSnapshot())
        } catch {
            emit(.serverFailed("Failed to persist Mac state: \(error.localizedDescription)"))
        }
    }

    private func currentPersistenceSnapshot() -> LocalServerPersistenceSnapshot {
        LocalServerPersistenceSnapshot(
            macDeviceId: routingState.macDeviceId,
            registeredDevices: routingState.sessionStore.currentRegisteredDevices(),
            recentNotifications: routingState.notificationIngestStore.storedSummaries
        )
    }

    private func snapshot(endpoint: LocalServerEndpoint, pairingToken: String) -> LocalServerSnapshot {
        stateCoordinator.snapshot(
            endpoint: endpoint,
            pairingToken: pairingToken,
            pairingTokenExpiresAt: routingState.pairingTokenManager.expiresAt(defaultNow: runtime.nowMillis()),
            macDeviceId: routingState.macDeviceId,
            macDisplayName: macDisplayName,
            deviceRegistry: routingState.sessionStore.deviceRegistry,
            notificationIngestStore: routingState.notificationIngestStore
        )
    }

    private func emitPairingTokenUpdatedIfRunning() {
        guard let endpoint, let pairingToken = routingState.pairingTokenManager.currentToken else {
            return
        }
        emit(.pairingTokenUpdated(snapshot(endpoint: endpoint, pairingToken: pairingToken)))
    }

    func handleSSEConnection(request: HTTPRequest, connection: NWConnection, responder: LocalHTTPConnectionResponder) async {
        let authenticator = LocalDeviceAuthenticator()
        do {
            let deviceId = try authenticator.requireAuthenticatedDeviceId(
                headers: request.headers,
                registry: routingState.sessionStore.deviceRegistry
            )

            try await sendRawData(LocalSSEEventCodec.responseHeaders, on: connection)

            let id = realtimeConnections.insertSSE(connection, deviceId: deviceId)

            connection.stateUpdateHandler = { [weak self] state in
                switch state {
                case .cancelled, .failed:
                    Task { [weak self] in
                        await self?.removeSSEConnection(id: id)
                    }
                default:
                    break
                }
            }

            try await sendRawData(LocalSSEEventCodec.comment("ok"), on: connection)

        } catch {
            await responder.sendErrorResponse(for: error, on: connection)
            responder.cancel(connection)
        }
    }

    private func sendRawData(_ data: Data, on connection: NWConnection) async throws {
        try await withCheckedThrowingContinuation { (continuation: CheckedContinuation<Void, Error>) in
            connection.send(content: data, completion: .contentProcessed { error in
                if let error {
                    continuation.resume(throwing: error)
                } else {
                    continuation.resume()
                }
            })
        }
    }

    private func removeSSEConnection(id: UUID) {
        realtimeConnections.removeSSE(id: id)
    }

    private func sendKeepAlives() {
        LocalRealtimeBroadcaster.sendSSEKeepAlives(to: realtimeConnections.sseConnectionEntries) { [weak self] id in
            Task { [weak self] in
                await self?.removeSSEConnection(id: id)
            }
        }
        for (id, connection) in realtimeConnections.webSocketConnectionEntries {
            Task { [weak self] in
                guard let self else { return }
                do {
                    try await self.sendWebSocketFrame(
                        opcode: LocalWebSocketOpcode.ping.rawValue,
                        payload: Data(),
                        on: connection
                    )
                } catch {
                    await self.removeWebSocketConnection(id: id)
                }
            }
        }
    }

    private func broadcastSSEEvent(name: String, data: String) {
        LocalRealtimeBroadcaster.broadcastSSEEvent(
            name: name,
            data: data,
            to: realtimeConnections.sseConnectionEntries
        ) { [weak self] id in
            Task { [weak self] in
                await self?.removeSSEConnection(id: id)
            }
        }
    }

    private func broadcastWebSocketEvent(name: String, data: String) {
        LocalRealtimeBroadcaster.broadcastWebSocketEvent(
            name: name,
            data: data,
            to: realtimeConnections.webSocketConnectionEntries,
            sendMessage: { [weak self] text, connection in
                guard let self else { return }
                try await self.sendWebSocketMessage(text, on: connection)
            },
            onFailure: { [weak self] id in
                await self?.removeWebSocketConnection(id: id)
            }
        )
    }

    private func broadcastEvent(name: String, data: String) {
        broadcastSSEEvent(name: name, data: data)
        broadcastWebSocketEvent(name: name, data: data)
    }

    private func emit(_ event: LocalServerEvent) {
        eventSink?(event)

        switch event {
        case .outboundFileDelivered:
            broadcastEvent(name: "outbox_changed", data: "")
        default:
            break
        }
    }

    func handleWebSocketConnection(request: HTTPRequest, connection: NWConnection, responder: LocalHTTPConnectionResponder) async {
        let authenticator = LocalDeviceAuthenticator()
        do {
            let deviceId = try authenticator.requireAuthenticatedDeviceId(
                headers: request.headers,
                registry: routingState.sessionStore.deviceRegistry
            )

            guard let clientKey = request.headers["sec-websocket-key"] else {
                throw NSError(domain: "LocalServer", code: 400, userInfo: [NSLocalizedDescriptionKey: "Missing Sec-WebSocket-Key"])
            }

            let acceptKey = LocalWebSocketCodec.acceptKey(for: clientKey)
            let handshakeResponse =
                "HTTP/1.1 101 Switching Protocols\r\n" +
                "Upgrade: websocket\r\n" +
                "Connection: Upgrade\r\n" +
                "Sec-WebSocket-Accept: \(acceptKey)\r\n\r\n"

            try await sendRawData(Data(handshakeResponse.utf8), on: connection)

            let id = realtimeConnections.insertWebSocket(connection, deviceId: deviceId)
            recordRealtimeLiveness(deviceId: deviceId)

            connection.stateUpdateHandler = { [weak self] state in
                switch state {
                case .cancelled, .failed:
                    Task { [weak self] in
                        await self?.removeWebSocketConnection(id: id)
                    }
                default:
                    break
                }
            }

            Task { [weak self] in
                await self?.readWebSocketFrames(id: id, deviceId: deviceId, connection: connection)
            }
        } catch {
            await responder.sendErrorResponse(for: error, on: connection)
            responder.cancel(connection)
        }
    }

    private func recordRealtimeLiveness(deviceId: String) {
        let now = runtime.nowMillis()
        guard routingState.sessionStore.deviceRegistry.updateLastSeen(for: deviceId, at: now) != nil else {
            return
        }
        let lastEmitted = lastRealtimeHeartbeatEmitByDeviceId[deviceId] ?? 0
        if now - lastEmitted >= 15_000 {
            lastRealtimeHeartbeatEmitByDeviceId[deviceId] = now
            emit(.heartbeat(deviceId: deviceId, at: now))
        }
    }

    private func readWebSocketFrames(id: UUID, deviceId: String, connection: NWConnection) async {
        var buffer = Data()
        while true {
            do {
                let chunk = try await receiveRawData(on: connection)
                if chunk.isEmpty {
                    break
                }
                buffer.append(chunk)

                while let frame = LocalWebSocketCodec.nextFrame(from: &buffer) {
                    switch LocalWebSocketOpcode(rawValue: frame.opcode) {
                    case .close:
                        connection.cancel()
                        return
                    case .ping:
                        recordRealtimeLiveness(deviceId: deviceId)
                        try? await sendWebSocketFrame(
                            opcode: LocalWebSocketOpcode.pong.rawValue,
                            payload: frame.payload,
                            on: connection
                        )
                    case .pong:
                        recordRealtimeLiveness(deviceId: deviceId)
                    case .text:
                        recordRealtimeLiveness(deviceId: deviceId)
                        if let text = String(data: frame.payload, encoding: .utf8) {
                            await handleWebSocketMessage(text: text, on: connection)
                        }
                    case .none:
                        break
                    }
                }
            } catch {
                break
            }
        }
        removeWebSocketConnection(id: id)
    }

    private func receiveRawData(on connection: NWConnection) async throws -> Data {
        try await withCheckedThrowingContinuation { continuation in
            connection.receive(minimumIncompleteLength: 1, maximumLength: 65536) { data, _, isComplete, error in
                if let error {
                    continuation.resume(throwing: error)
                    return
                }
                continuation.resume(returning: data ?? Data())
            }
        }
    }

    private func sendWebSocketFrame(opcode: UInt8, payload: Data, on connection: NWConnection) async throws {
        try await sendRawData(LocalWebSocketCodec.encodeFrame(opcode: opcode, payload: payload), on: connection)
    }

    private func sendWebSocketMessage(_ text: String, on connection: NWConnection) async throws {
        try await sendWebSocketFrame(
            opcode: LocalWebSocketOpcode.text.rawValue,
            payload: Data(text.utf8),
            on: connection
        )
    }

    private func handleWebSocketMessage(text: String, on connection: NWConnection) async {
        do {
            let routeRequest = try LocalWebSocketRouteBridge.decodeRequest(from: text)
            let httpRequest = LocalWebSocketRouteBridge.makeHTTPRequest(from: routeRequest)
            let httpResponse = try await route(request: httpRequest)
            let responseText = try LocalWebSocketRouteBridge.responseText(
                requestId: routeRequest.id,
                httpResponse: httpResponse
            )
            try await sendWebSocketMessage(responseText, on: connection)
        } catch {
            print("Failed to route websocket request: \(error)")
        }
    }

    private func removeWebSocketConnection(id: UUID) {
        realtimeConnections.removeWebSocket(id: id)
    }
}
