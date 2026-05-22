import Foundation
import Testing
@testable import AndroidMacNotifyMac

struct LocalSSEEventCodecTests {
    @Test
    func testResponseHeadersUseEventStreamAndKeepAlive() {
        let headers = String(decoding: LocalSSEEventCodec.responseHeaders, as: UTF8.self)

        #expect(headers == "HTTP/1.1 200 OK\r\nContent-Type: text/event-stream\r\nCache-Control: no-cache\r\nConnection: keep-alive\r\n\r\n")
    }

    @Test
    func testCommentFormat() {
        let comment = String(decoding: LocalSSEEventCodec.comment("keepalive"), as: UTF8.self)

        #expect(comment == ": keepalive\n\n")
    }

    @Test
    func testEventFormatPreservesCurrentSingleDataLineShape() {
        let event = String(
            decoding: LocalSSEEventCodec.event(name: "outbox_changed", data: ""),
            as: UTF8.self
        )

        #expect(event == "event: outbox_changed\ndata: \n\n")
    }
}
