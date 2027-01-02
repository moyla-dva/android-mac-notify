import Foundation

extension AppState {
    func handle(serverEvent: LocalServerEvent) {
        switch serverEvent {
        case let .serverStarted(snapshot):
            apply(snapshot: snapshot)
            print(
                """
                [AndroidMacNotifyMac] local server ready
                host=\(snapshot.endpoint.host)
                port=\(snapshot.endpoint.port)
                macDeviceId=\(snapshot.macDeviceId)
                """
            )
            writeDiagnosticState()

        case let .pairingTokenUpdated(snapshot):
            apply(snapshot: snapshot)
            writeDiagnosticState()

        case let .pairingApprovalRequested(request):
            apply(
                pairingApprovalProjection: AppPairingApprovalProjector.project(
                    request: request,
                    currentPendingRequests: pendingPairingRequests
                )
            )
            writeDiagnosticState()
            presentPairingApprovalAlertIfNeeded(for: request)

        case let .pairingApprovalUpdated(request):
            apply(
                pairingApprovalProjection: AppPairingApprovalProjector.project(
                    request: request,
                    currentPendingRequests: pendingPairingRequests
                )
            )
            writeDiagnosticState()

        case .serverStopped:
            applyLocalServerStopped()
            writeDiagnosticState()

        case let .deviceRegistered(device):
            apply(
                deviceSessionProjection: AppDeviceSessionProjector.registered(
                    device: device,
                    existingDevices: registeredDevices,
                    isReceiverPaused: isReceiverPaused,
                    now: nowMillis(),
                    connectionStateProjector: connectionStateProjector
                )
            )
            clearNetworkUnavailableErrorIfNeeded()
            print("[AndroidMacNotifyMac] paired device registered: \(device.displayName) (\(device.deviceId))")
            writeDiagnosticState()

        case let .heartbeat(deviceId, at):
            apply(
                deviceSessionProjection: AppDeviceSessionProjector.heartbeat(
                    deviceId: deviceId,
                    at: at,
                    existingDevices: registeredDevices,
                    currentPairedDeviceName: pairedDeviceName,
                    currentConnectionState: connectionState,
                    isReceiverPaused: isReceiverPaused,
                    connectionStateProjector: connectionStateProjector
                )
            )
            clearNetworkUnavailableErrorIfNeeded()
            writeDiagnosticState()

        case let .deviceSessionUpdated(device):
            apply(
                deviceSessionProjection: AppDeviceSessionProjector.registered(
                    device: device,
                    existingDevices: registeredDevices,
                    isReceiverPaused: isReceiverPaused,
                    now: nowMillis(),
                    connectionStateProjector: connectionStateProjector
                )
            )
            clearNetworkUnavailableErrorIfNeeded()
            writeDiagnosticState()

        case let .deviceUnregistered(deviceId):
            apply(
                deviceSessionProjection: AppDeviceSessionProjector.unregistered(
                    deviceId: deviceId,
                    existingDevices: registeredDevices,
                    isReceiverPaused: isReceiverPaused,
                    now: nowMillis(),
                    connectionStateProjector: connectionStateProjector
                )
            )
            writeDiagnosticState()

        case let .notificationAccepted(summary):
            handleNotificationAccepted(summary)

        case let .sharedText(deviceId, text, sharedAt):
            handleSharedText(deviceId: deviceId, text: text, sharedAt: sharedAt)

        case let .sharedFileTransferUpdated(status):
            handleSharedFileTransferUpdated(status)

        case let .sharedFile(receipt):
            handleSharedFile(receipt)

        case let .outboundFileDelivered(_, file):
            handleOutboundFileDelivered(file)

        case let .serverFailed(message):
            applyLocalServerFailure(message: message)
        }
    }

    private func handleNotificationAccepted(_ summary: LocalNotificationSummary) {
        if summary.verificationCode != nil && screenLockChecker.isScreenLocked() {
            return
        }

        apply(
            notificationEventProjection: AppNotificationEventProjector.accepted(
                summary: summary,
                currentNotificationsReceived: notificationsReceived,
                recentNotifications: recentNotifications,
                transientActionSummaries: transientActionSummaries,
                now: nowMillis()
            )
        )
        if let autoCopyMessage = verificationClipboardCoordinator.autoCopyIfNeeded(
            code: summary.verificationCode,
            enabled: autoCopyVerificationCodes
        ) {
            actionFeedbackMessage = autoCopyMessage
        }
        markPairedDeviceActivity()
        print("[AndroidMacNotifyMac] notification accepted: \(summary.appName) (\(summary.eventId))")
        writeDiagnosticState()
        Task {
            await NotificationPresenter.present(summary: summary)
        }
        publishActionPromptIfNeeded(for: summary)
    }

    private func handleSharedText(deviceId: String, text: String, sharedAt: Int64) {
        guard let summary = SharedTextEventFactory.summary(
            deviceId: deviceId,
            text: text,
            sharedAt: sharedAt
        ) else {
            return
        }
        handleNotificationAccepted(summary)
    }

    private func handleSharedFileTransferUpdated(_ status: SharedFileReceiveStatus) {
        apply(
            sharedFileTransferProjection: AppSharedFileEventProjector.transferUpdated(
                status: status
            )
        )
        if status.stage == .receiving {
            markPairedDeviceActivity()
        }
        writeDiagnosticState()
    }

    private func handleSharedFile(_ receipt: SharedFileReceipt) {
        let projection = AppSharedFileEventProjector.received(
            receipt: receipt,
            currentNotificationsReceived: notificationsReceived,
            recentNotifications: recentNotifications,
            transientActionSummaries: transientActionSummaries,
            now: nowMillis()
        )
        apply(sharedFileReceiptProjection: projection)
        markPairedDeviceActivity()
        writeDiagnosticState()
        if AppSharedFilePromptPolicy.shouldPublishActionPrompt(for: receipt) {
            publishActionPromptIfNeeded(for: projection.summary)
        }
    }

    private func markPairedDeviceActivity() {
        apply(
            pairedDeviceActivityProjection: AppPairedDeviceActivityProjector.project(
                pairedDeviceName: pairedDeviceName,
                lastError: lastError,
                networkUnavailableMessage: AppState.networkUnavailableErrorMessage
            )
        )
    }
}
