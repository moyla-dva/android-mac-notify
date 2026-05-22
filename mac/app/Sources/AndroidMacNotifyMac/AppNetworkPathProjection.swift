import Foundation

struct AppNetworkPathProjection: Equatable {
    let currentHost: String
    let lastError: String?
    let connectionState: ConnectionState
    let restartHost: String?
    let shouldRefreshConnectionFreshness: Bool
    let shouldWriteDiagnosticState: Bool
}

struct AppNetworkUnavailableClearProjection: Equatable {
    let lastError: String?
    let didClear: Bool
}

enum AppNetworkPathProjector {
    static func project(
        isSatisfied: Bool,
        resolvedHost: String?,
        currentHost: String,
        serverStatus: ServerStatus,
        connectionState: ConnectionState,
        lastError: String?,
        networkUnavailableMessage: String
    ) -> AppNetworkPathProjection {
        guard isSatisfied else {
            return AppNetworkPathProjection(
                currentHost: currentHost,
                lastError: networkUnavailableMessage,
                connectionState: .networkUnavailable,
                restartHost: nil,
                shouldRefreshConnectionFreshness: false,
                shouldWriteDiagnosticState: true
            )
        }

        let clearProjection = clearNetworkUnavailableError(
            lastError: lastError,
            networkUnavailableMessage: networkUnavailableMessage
        )
        let nextHost = resolvedHost ?? currentHost
        let hostChanged = nextHost != currentHost
        let shouldRefreshConnectionFreshness = !hostChanged && connectionState == .networkUnavailable
        let shouldRestart = hostChanged && serverStatus.isRunning

        return AppNetworkPathProjection(
            currentHost: nextHost,
            lastError: clearProjection.lastError,
            connectionState: connectionState,
            restartHost: shouldRestart ? nextHost : nil,
            shouldRefreshConnectionFreshness: shouldRefreshConnectionFreshness,
            shouldWriteDiagnosticState: !hostChanged
                && !shouldRefreshConnectionFreshness
                && clearProjection.didClear
        )
    }

    static func clearNetworkUnavailableError(
        lastError: String?,
        networkUnavailableMessage: String
    ) -> AppNetworkUnavailableClearProjection {
        guard lastError == networkUnavailableMessage else {
            return AppNetworkUnavailableClearProjection(lastError: lastError, didClear: false)
        }
        return AppNetworkUnavailableClearProjection(lastError: nil, didClear: true)
    }
}

private extension ServerStatus {
    var isRunning: Bool {
        if case .running = self {
            return true
        }
        return false
    }
}
