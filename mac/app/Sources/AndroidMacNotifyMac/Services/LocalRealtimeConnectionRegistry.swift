import Foundation
import Network

struct LocalRealtimeConnectionRegistry {
    private var sseConnections: [UUID: NWConnection] = [:]
    private var webSocketConnections: [UUID: NWConnection] = [:]

    var sseConnectionCount: Int {
        sseConnections.count
    }

    var webSocketConnectionCount: Int {
        webSocketConnections.count
    }

    var sseConnectionEntries: [(UUID, NWConnection)] {
        sseConnections.map { ($0.key, $0.value) }
    }

    var webSocketConnectionEntries: [(UUID, NWConnection)] {
        webSocketConnections.map { ($0.key, $0.value) }
    }

    mutating func insertSSE(_ connection: NWConnection) -> UUID {
        let id = UUID()
        sseConnections[id] = connection
        return id
    }

    mutating func insertWebSocket(_ connection: NWConnection) -> UUID {
        let id = UUID()
        webSocketConnections[id] = connection
        return id
    }

    mutating func removeSSE(id: UUID) {
        sseConnections.removeValue(forKey: id)?.cancel()
    }

    mutating func removeWebSocket(id: UUID) {
        webSocketConnections.removeValue(forKey: id)?.cancel()
    }

    mutating func cancelAll() {
        for connection in sseConnections.values {
            connection.cancel()
        }
        sseConnections.removeAll()

        for connection in webSocketConnections.values {
            connection.cancel()
        }
        webSocketConnections.removeAll()
    }
}
