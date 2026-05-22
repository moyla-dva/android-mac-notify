import Foundation
import Testing
@testable import AndroidMacNotifyMac

struct LocalWebSocketEventCodecTests {
    @Test
    func testMessageUsesProtocolFieldNames() {
        let message = LocalWebSocketEventCodec.message(name: "outbox_changed", data: "")

        #expect(message == LocalWebSocketEventMessage(event: "outbox_changed", data: ""))
    }

    @Test
    func testTextEncodesEventNameAndData() throws {
        let text = try LocalWebSocketEventCodec.text(name: "outbox_changed", data: "abc")
        let message = try JSONDecoder().decode(LocalWebSocketEventMessage.self, from: Data(text.utf8))

        #expect(message.event == "outbox_changed")
        #expect(message.data == "abc")
    }

    @Test
    func testTextEscapesJSONContentWithoutChangingData() throws {
        let originalData = "line 1\n{\"file\":\"report.pdf\"}"
        let text = try LocalWebSocketEventCodec.text(name: "outbox_changed", data: originalData)
        let message = try JSONDecoder().decode(LocalWebSocketEventMessage.self, from: Data(text.utf8))

        #expect(message == LocalWebSocketEventMessage(event: "outbox_changed", data: originalData))
    }
}
