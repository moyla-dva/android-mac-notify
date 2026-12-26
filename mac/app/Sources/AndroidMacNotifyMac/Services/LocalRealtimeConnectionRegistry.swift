import Foundation
import Network

struct LocalRealtimeConnectionRegistry {
    private struct Entry {
        let connection: NWConnection
        let deviceId: String?
    }

    private var sseConnections: [UUID: Entry] = [:]
    private var webSocketConnections: [UUID: Entry] = [:]

    var sseConnectionCount: Int {
        sseConnections.count
    }

    var webSocketConnectionCount: Int {
        webSocketConnections.count
    }

    var sseConnectionEntries: [(UUID, NWConnection)] {
        sseConnections.map { ($0.key, $0.value.connection) }
    }

    var webSocketConnectionEntries: [(UUID, NWConnection)] {
        webSocketConnections.map { ($0.key, $0.value.connection) }
    }

    mutating func insertSSE(_ connection: NWConnection, deviceId: String? = nil) -> UUID {
        let id = UUID()
        sseConnections[id] = Entry(connection: connection, deviceId: deviceId)
        return id
    }

    mutating func insertWebSocket(_ connection: NWConnection, deviceId: String? = nil) -> UUID {
        let id = UUID()
        webSocketConnections[id] = Entry(connection: connection, deviceId: deviceId)
        return id
    }

    mutating func removeSSE(id: UUID) {
        sseConnections.removeValue(forKey: id)?.connection.cancel()
    }

    mutating func removeWebSocket(id: UUID) {
        webSocketConnections.removeValue(forKey: id)?.connection.cancel()
    }

    mutating func cancelConnections(forDeviceId deviceId: String) {
        let sseIds = sseConnections.filter { $0.value.deviceId == deviceId }.map(\.key)
        for id in sseIds {
            removeSSE(id: id)
        }

        let wsIds = webSocketConnections.filter { $0.value.deviceId == deviceId }.map(\.key)
        for id in wsIds {
            removeWebSocket(id: id)
        }
    }

    mutating func cancelAll() {
        for entry in sseConnections.values {
            entry.connection.cancel()
        }
        sseConnections.removeAll()

        for entry in webSocketConnections.values {
            entry.connection.cancel()
        }
        webSocketConnections.removeAll()
    }
}
