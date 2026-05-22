import Foundation

struct AppPairingResetProjection: Equatable {
    let pairedDeviceName: String?
    let notificationsReceived: Int
    let lastNotificationSummary: LocalNotificationSummary?
    let recentNotifications: [LocalNotificationSummary]
    let transientNotifications: [LocalNotificationSummary]
    let registeredDevices: [LocalRegisteredDevice]
    let pendingPairingRequests: [PairingApprovalRequest]
    let statusCard: StatusCardState?
    let sharedFileReceiveStatus: SharedFileReceiveStatus?
    let pendingOutboundFiles: [OutboundFileRecord]
    let transientActionSummaries: [String: LocalNotificationSummary]
    let actionFeedbackMessage: String?
    let lastActionResult: ActionResult?
    let actionResultsById: [String: ActionResult]
    let connectionState: ConnectionState
}

enum AppPairingResetProjector {
    static func reset() -> AppPairingResetProjection {
        AppPairingResetProjection(
            pairedDeviceName: nil,
            notificationsReceived: 0,
            lastNotificationSummary: nil,
            recentNotifications: [],
            transientNotifications: [],
            registeredDevices: [],
            pendingPairingRequests: [],
            statusCard: nil,
            sharedFileReceiveStatus: nil,
            pendingOutboundFiles: [],
            transientActionSummaries: [:],
            actionFeedbackMessage: nil,
            lastActionResult: nil,
            actionResultsById: [:],
            connectionState: .unpaired
        )
    }
}
