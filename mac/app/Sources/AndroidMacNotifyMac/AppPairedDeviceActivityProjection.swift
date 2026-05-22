import Foundation

struct AppPairedDeviceActivityProjection: Equatable {
    let connectionState: ConnectionState?
    let lastError: String?
}

enum AppPairedDeviceActivityProjector {
    static func project(
        pairedDeviceName: String?,
        lastError: String?,
        networkUnavailableMessage: String
    ) -> AppPairedDeviceActivityProjection {
        let clearProjection = AppNetworkPathProjector.clearNetworkUnavailableError(
            lastError: lastError,
            networkUnavailableMessage: networkUnavailableMessage
        )
        return AppPairedDeviceActivityProjection(
            connectionState: pairedDeviceName.map(ConnectionState.connected),
            lastError: clearProjection.lastError
        )
    }
}
