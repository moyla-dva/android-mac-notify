import Foundation

struct LocalWebSocketEventMessage: Codable, Equatable, Sendable {
    let event: String
    let data: String
}

enum LocalWebSocketEventCodec {
    static let outboxChangedEventName = "outbox_changed"
    static let sharedTextEventName = "shared_text"

    static func message(name: String, data: String) -> LocalWebSocketEventMessage {
        LocalWebSocketEventMessage(event: name, data: data)
    }

    static func text(
        name: String,
        data: String,
        encoder: JSONEncoder = JSONEncoder()
    ) throws -> String {
        try text(for: message(name: name, data: data), encoder: encoder)
    }

    static func text(
        for message: LocalWebSocketEventMessage,
        encoder: JSONEncoder = JSONEncoder()
    ) throws -> String {
        let payloadData = try encoder.encode(message)
        return String(decoding: payloadData, as: UTF8.self)
    }
}
