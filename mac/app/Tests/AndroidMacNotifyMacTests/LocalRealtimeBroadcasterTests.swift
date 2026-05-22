import Foundation
import Testing
@testable import AndroidMacNotifyMac

struct LocalRealtimeBroadcasterTests {
    @Test
    func testSSEKeepAliveUsesExpectedCommentPayload() {
        let payload = String(
            decoding: LocalRealtimeBroadcaster.sseKeepAliveData(),
            as: UTF8.self
        )

        #expect(payload == ": keepalive\n\n")
    }

    @Test
    func testSSEEventPayloadUsesEventStreamShape() {
        let payload = String(
            decoding: LocalRealtimeBroadcaster.sseEventData(name: "outbox_changed", data: ""),
            as: UTF8.self
        )

        #expect(payload == "event: outbox_changed\ndata: \n\n")
    }

    @Test
    func testWebSocketEventPayloadUsesEventCodecShape() throws {
        let text = try LocalRealtimeBroadcaster.webSocketEventText(name: "outbox_changed", data: "abc")
        let message = try JSONDecoder().decode(LocalWebSocketEventMessage.self, from: Data(text.utf8))

        #expect(message == LocalWebSocketEventMessage(event: "outbox_changed", data: "abc"))
    }
}
