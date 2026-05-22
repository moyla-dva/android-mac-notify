import Foundation
import Testing
@testable import AndroidMacNotifyMac

struct LocalWebSocketCodecTests {
    @Test
    func testAcceptKeyMatchesRFCSample() {
        let acceptKey = LocalWebSocketCodec.acceptKey(for: "dGhlIHNhbXBsZSBub25jZQ==")

        #expect(acceptKey == "s3pPLMBiTxaQ9kYGzzhZRbK+xOo=")
    }

    @Test
    func testEncodeShortTextFrame() {
        let frame = LocalWebSocketCodec.encodeFrame(
            opcode: LocalWebSocketOpcode.text.rawValue,
            payload: Data("Hi".utf8)
        )

        #expect(Array(frame) == [0x81, 0x02, 0x48, 0x69])
    }

    @Test
    func testEncodeExtendedLengthFrame() {
        let payload = Data(repeating: 0x41, count: 126)

        let frame = LocalWebSocketCodec.encodeFrame(
            opcode: LocalWebSocketOpcode.text.rawValue,
            payload: payload
        )

        #expect(Array(frame.prefix(4)) == [0x81, 126, 0, 126])
        #expect(frame.dropFirst(4) == payload)
    }

    @Test
    func testDecodeMaskedTextFrame() {
        var buffer = Data([0x81, 0x85, 0x37, 0xfa, 0x21, 0x3d, 0x7f, 0x9f, 0x4d, 0x51, 0x58])

        let frame = LocalWebSocketCodec.nextFrame(from: &buffer)

        #expect(frame?.opcode == LocalWebSocketOpcode.text.rawValue)
        #expect(frame?.payload == Data("Hello".utf8))
        #expect(buffer.isEmpty)
    }

    @Test
    func testIncompleteFrameLeavesBufferUntouched() {
        let original = Data([0x81, 0x85, 0x37])
        var buffer = original

        let frame = LocalWebSocketCodec.nextFrame(from: &buffer)

        #expect(frame == nil)
        #expect(buffer == original)
    }
}
