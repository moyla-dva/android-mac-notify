import Foundation

enum LocalSSEEventCodec {
    static var responseHeaders: Data {
        Data(
            "HTTP/1.1 200 OK\r\nContent-Type: text/event-stream\r\nCache-Control: no-cache\r\nConnection: keep-alive\r\n\r\n"
                .utf8
        )
    }

    static func comment(_ value: String) -> Data {
        Data(": \(value)\n\n".utf8)
    }

    static func event(name: String, data: String) -> Data {
        let normalized = data
            .replacingOccurrences(of: "\r\n", with: "\n")
            .replacingOccurrences(of: "\r", with: "\n")
        let dataLines = normalized
            .split(separator: "\n", omittingEmptySubsequences: false)
            .map { "data: \($0)" }
            .joined(separator: "\n")
        return Data("event: \(name)\n\(dataLines)\n\n".utf8)
    }
}
