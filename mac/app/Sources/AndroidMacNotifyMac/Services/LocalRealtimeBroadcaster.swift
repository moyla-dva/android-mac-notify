import Foundation
import Network

enum LocalRealtimeBroadcaster {
    typealias ConnectionEntry = (UUID, NWConnection)
    typealias SSEFailureHandler = @Sendable (UUID) -> Void
    typealias WebSocketMessageSender = @Sendable (String, NWConnection) async throws -> Void
    typealias WebSocketFailureHandler = @Sendable (UUID) async -> Void

    static func sseKeepAliveData() -> Data {
        LocalSSEEventCodec.comment("keepalive")
    }

    static func sseEventData(name: String, data: String) -> Data {
        LocalSSEEventCodec.event(name: name, data: data)
    }

    static func webSocketEventText(name: String, data: String) throws -> String {
        try LocalWebSocketEventCodec.text(name: name, data: data)
    }

    static func sendSSEKeepAlives(
        to entries: [ConnectionEntry],
        onFailure: @escaping SSEFailureHandler
    ) {
        sendSSEData(sseKeepAliveData(), to: entries, onFailure: onFailure)
    }

    static func broadcastSSEEvent(
        name: String,
        data: String,
        to entries: [ConnectionEntry],
        onFailure: @escaping SSEFailureHandler
    ) {
        sendSSEData(sseEventData(name: name, data: data), to: entries, onFailure: onFailure)
    }

    static func broadcastWebSocketEvent(
        name: String,
        data: String,
        to entries: [ConnectionEntry],
        sendMessage: @escaping WebSocketMessageSender,
        onFailure: @escaping WebSocketFailureHandler
    ) {
        guard let payloadText = try? webSocketEventText(name: name, data: data) else {
            return
        }
        for (id, connection) in entries {
            Task {
                do {
                    try await sendMessage(payloadText, connection)
                } catch {
                    await onFailure(id)
                }
            }
        }
    }

    private static func sendSSEData(
        _ data: Data,
        to entries: [ConnectionEntry],
        onFailure: @escaping SSEFailureHandler
    ) {
        for (id, connection) in entries {
            connection.send(content: data, completion: .contentProcessed { error in
                if error != nil {
                    onFailure(id)
                }
            })
        }
    }
}
