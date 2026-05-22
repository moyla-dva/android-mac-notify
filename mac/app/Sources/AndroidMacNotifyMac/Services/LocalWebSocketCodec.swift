import CryptoKit
import Foundation

enum LocalWebSocketOpcode: UInt8 {
    case text = 0x1
    case close = 0x8
    case ping = 0x9
    case pong = 0xA
}

struct LocalWebSocketFrame: Equatable {
    let opcode: UInt8
    let payload: Data
}

enum LocalWebSocketCodec {
    private static let acceptMagic = "258EAFA5-E914-47DA-95CA-C5AB0DC85B11"

    static func acceptKey(for clientKey: String) -> String {
        let data = Data((clientKey + acceptMagic).utf8)
        let digest = Insecure.SHA1.hash(data: data)
        return Data(digest).base64EncodedString()
    }

    static func encodeFrame(opcode: UInt8, payload: Data) -> Data {
        var frame = Data()
        frame.append(0x80 | (opcode & 0x0F))

        let length = payload.count
        if length < 126 {
            frame.append(UInt8(length))
        } else if length <= 0xFFFF {
            frame.append(126)
            frame.append(UInt8((length >> 8) & 0xFF))
            frame.append(UInt8(length & 0xFF))
        } else {
            frame.append(127)
            var remainingLength = UInt64(length)
            var lengthBytes = [UInt8](repeating: 0, count: 8)
            for index in stride(from: 7, through: 0, by: -1) {
                lengthBytes[index] = UInt8(remainingLength & 0xFF)
                remainingLength >>= 8
            }
            frame.append(contentsOf: lengthBytes)
        }

        frame.append(payload)
        return frame
    }

    static func nextFrame(from buffer: inout Data) -> LocalWebSocketFrame? {
        let bytes = [UInt8](buffer)
        guard bytes.count >= 2 else {
            return nil
        }

        let opcode = bytes[0] & 0x0F
        let isMasked = (bytes[1] & 0x80) != 0
        var payloadLength = Int(bytes[1] & 0x7F)
        var headerLength = 2

        if payloadLength == 126 {
            guard bytes.count >= 4 else {
                return nil
            }
            payloadLength = Int(bytes[2]) << 8 | Int(bytes[3])
            headerLength = 4
        } else if payloadLength == 127 {
            guard bytes.count >= 10 else {
                return nil
            }
            var extendedLength: UInt64 = 0
            for index in 2..<10 {
                extendedLength = (extendedLength << 8) | UInt64(bytes[index])
            }
            guard extendedLength <= UInt64(Int.max) else {
                return nil
            }
            payloadLength = Int(extendedLength)
            headerLength = 10
        }

        let maskOffset = headerLength
        if isMasked {
            guard bytes.count >= headerLength + 4 else {
                return nil
            }
            headerLength += 4
        }

        let frameLength = headerLength + payloadLength
        guard bytes.count >= frameLength else {
            return nil
        }

        var payload = Array(bytes[headerLength..<frameLength])
        if isMasked {
            let mask = Array(bytes[maskOffset..<(maskOffset + 4)])
            for index in payload.indices {
                payload[index] = payload[index] ^ mask[index % 4]
            }
        }

        buffer.removeFirst(frameLength)
        return LocalWebSocketFrame(opcode: opcode, payload: Data(payload))
    }
}
