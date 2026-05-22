import Foundation

struct AppConnectionFreshnessProjection: Equatable {
    let pairedDeviceName: String?
    let connectionState: ConnectionState
    let shouldWriteDiagnosticState: Bool
}

enum AppConnectionFreshnessProjector {
    static func project(
        nextConnection: AppConnectionProjection,
        currentPairedDeviceName: String?,
        currentConnectionState: ConnectionState
    ) -> AppConnectionFreshnessProjection {
        AppConnectionFreshnessProjection(
            pairedDeviceName: nextConnection.pairedDeviceName,
            connectionState: nextConnection.connectionState,
            shouldWriteDiagnosticState: nextConnection.pairedDeviceName != currentPairedDeviceName
                || nextConnection.connectionState != currentConnectionState
        )
    }
}
