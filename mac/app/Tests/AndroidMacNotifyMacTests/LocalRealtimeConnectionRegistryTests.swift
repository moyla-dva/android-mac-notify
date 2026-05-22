import Network
import Testing
@testable import AndroidMacNotifyMac

struct LocalRealtimeConnectionRegistryTests {
    @Test
    func testInsertAndRemoveSSEConnection() {
        var registry = LocalRealtimeConnectionRegistry()
        let connection = testConnection()

        let id = registry.insertSSE(connection)

        #expect(registry.sseConnectionCount == 1)
        #expect(registry.sseConnectionEntries.map(\.0) == [id])

        registry.removeSSE(id: id)

        #expect(registry.sseConnectionCount == 0)
        #expect(registry.sseConnectionEntries.isEmpty)
    }

    @Test
    func testInsertAndRemoveWebSocketConnection() {
        var registry = LocalRealtimeConnectionRegistry()
        let connection = testConnection()

        let id = registry.insertWebSocket(connection)

        #expect(registry.webSocketConnectionCount == 1)
        #expect(registry.webSocketConnectionEntries.map(\.0) == [id])

        registry.removeWebSocket(id: id)

        #expect(registry.webSocketConnectionCount == 0)
        #expect(registry.webSocketConnectionEntries.isEmpty)
    }

    @Test
    func testCancelAllClearsAllConnectionTypes() {
        var registry = LocalRealtimeConnectionRegistry()
        _ = registry.insertSSE(testConnection())
        _ = registry.insertWebSocket(testConnection())

        registry.cancelAll()

        #expect(registry.sseConnectionCount == 0)
        #expect(registry.webSocketConnectionCount == 0)
    }

    private func testConnection() -> NWConnection {
        NWConnection(
            host: NWEndpoint.Host("127.0.0.1"),
            port: NWEndpoint.Port(integerLiteral: 9),
            using: .tcp
        )
    }
}
