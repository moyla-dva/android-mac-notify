import Foundation

enum LocalHTTPRoute: Equatable, Sendable {
    case pairApprovalRequest
    case pairApprovalStatus
    case pairRegister
    case notificationEvent
    case heartbeat
    case relayState
    case sessionForget
    case sessionStatus
    case discovery
    case shareText
    case shareFile
    case outboxList
    case outboxDownload(fileId: String)
    case outboxAck(fileId: String)
    case sseEvents
    case websocket
    case notFound
}

struct LocalHTTPRouteDispatcher: Sendable {
    func route(for request: HTTPRequest) -> LocalHTTPRoute {
        route(method: request.method, path: request.path)
    }

    func route(for head: HTTPRequestHead) -> LocalHTTPRoute {
        route(method: head.method, path: head.path)
    }

    func route(method: String, path: String) -> LocalHTTPRoute {
        switch (method.uppercased(), path) {
        case ("POST", "/api/v1/pair/request"):
            return .pairApprovalRequest
        case ("GET", "/api/v1/pair/request/status"):
            return .pairApprovalStatus
        case ("POST", "/api/v1/pair/register"):
            return .pairRegister
        case ("POST", "/api/v1/events/notification"):
            return .notificationEvent
        case ("POST", "/api/v1/session/heartbeat"):
            return .heartbeat
        case ("POST", "/api/v1/session/relay-state"):
            return .relayState
        case ("POST", "/api/v1/session/forget"):
            return .sessionForget
        case ("GET", "/api/v1/session/status"):
            return .sessionStatus
        case ("GET", "/api/v1/session/events"):
            return .sseEvents
        case ("GET", "/api/v1/session/ws"):
            return .websocket
        case ("GET", "/api/v1/discovery"):
            return .discovery
        case ("POST", "/api/v1/share/text"):
            return .shareText
        case ("POST", "/api/v1/share/file"):
            return .shareFile
        case ("GET", "/api/v1/outbox/files"):
            return .outboxList
        default:
            return routeOutboxItem(method: method.uppercased(), path: path)
        }
    }

    func isStreamedShareFileRequest(_ head: HTTPRequestHead) -> Bool {
        route(for: head) == .shareFile &&
            head.headers["x-amn-upload-mode"]?.lowercased() == "stream"
    }

    private func routeOutboxItem(method: String, path: String) -> LocalHTTPRoute {
        let prefix = "/api/v1/outbox/files/"
        guard path.hasPrefix(prefix) else {
            return .notFound
        }

        let tail = String(path.dropFirst(prefix.count))
        if method == "GET", tail.hasSuffix("/content") {
            let fileId = String(tail.dropLast("/content".count))
            return fileId.isEmpty ? .notFound : .outboxDownload(fileId: fileId)
        }
        if method == "POST", tail.hasSuffix("/ack") {
            let fileId = String(tail.dropLast("/ack".count))
            return fileId.isEmpty ? .notFound : .outboxAck(fileId: fileId)
        }
        return .notFound
    }
}
