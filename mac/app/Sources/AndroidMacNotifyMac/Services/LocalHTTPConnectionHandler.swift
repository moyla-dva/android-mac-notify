import Foundation
import Network

struct LocalHTTPConnectionHandler: Sendable {
    private static let receiveChunkMaximumLength = 256 * 1024
    private static let sendChunkMaximumLength = 256 * 1024
    private static let maxHeaderBytes = 32 * 1024
    private static let headerSeparator = Data("\r\n\r\n".utf8)

    func receiveRequestHead(on connection: NWConnection) async throws -> HTTPRequestHead {
        var buffer = Data()

        while true {
            let chunk = try await receiveChunk(on: connection)
            if !chunk.data.isEmpty {
                buffer.append(chunk.data)
            }

            if let head = try parseRequestHead(from: buffer) {
                return head
            }

            if buffer.count > Self.maxHeaderBytes,
               buffer.range(of: Self.headerSeparator) == nil {
                throw LocalServerError.malformedRequest
            }

            if chunk.isComplete {
                throw LocalServerError.malformedRequest
            }
        }
    }

    func receiveBufferedRequest(_ head: HTTPRequestHead, on connection: NWConnection) async throws -> HTTPRequest {
        var body = head.initialBody
        while body.count < head.contentLength {
            let chunk = try await receiveChunk(on: connection)
            if !chunk.data.isEmpty {
                body.append(chunk.data)
            }

            if chunk.isComplete {
                break
            }
        }

        guard body.count >= head.contentLength else {
            throw LocalServerError.malformedRequest
        }

        return HTTPRequest(
            method: head.method,
            target: head.target,
            path: head.path,
            queryItems: head.queryItems,
            headers: head.headers,
            body: Data(body.prefix(head.contentLength))
        )
    }

    func receiveChunk(on connection: NWConnection) async throws -> (data: Data, isComplete: Bool) {
        try await withCheckedThrowingContinuation { continuation in
            connection.receive(minimumIncompleteLength: 1, maximumLength: Self.receiveChunkMaximumLength) { data, _, isComplete, error in
                if let error {
                    continuation.resume(throwing: error)
                    return
                }

                continuation.resume(returning: (data ?? Data(), isComplete))
            }
        }
    }

    func send(_ response: HTTPResponse, on connection: NWConnection) async {
        try? await sendData(serialize(response: response), on: connection)
    }

    func sendFile(_ response: HTTPFileResponse, on connection: NWConnection) async throws {
        let fileHandle = try FileHandle(forReadingFrom: response.fileURL)
        defer {
            try? fileHandle.close()
        }

        try await sendData(serialize(response: response), on: connection)

        if let range = response.range {
            try fileHandle.seek(toOffset: UInt64(range.lowerBound))
            var remainingBytes = range.upperBound - range.lowerBound + 1
            while remainingBytes > 0 {
                let toRead = min(Int(remainingBytes), Self.sendChunkMaximumLength)
                guard let chunk = try fileHandle.read(upToCount: toRead),
                      !chunk.isEmpty
                else {
                    break
                }
                try await sendData(chunk, on: connection)
                remainingBytes -= Int64(chunk.count)
            }
        } else {
            while true {
                guard let chunk = try fileHandle.read(upToCount: Self.sendChunkMaximumLength),
                      !chunk.isEmpty
                else {
                    break
                }
                try await sendData(chunk, on: connection)
            }
        }
    }

    private func parseRequestHead(from data: Data) throws -> HTTPRequestHead? {
        guard let headerRange = data.range(of: Self.headerSeparator) else {
            return nil
        }

        let headerData = data[..<headerRange.lowerBound]
        let bodyStartIndex = headerRange.upperBound

        guard let headerText = String(data: headerData, encoding: .utf8) else {
            throw LocalServerError.malformedRequest
        }

        let lines = headerText.components(separatedBy: "\r\n")
        guard let requestLine = lines.first else {
            throw LocalServerError.malformedRequest
        }

        let requestParts = requestLine.split(separator: " ", omittingEmptySubsequences: true)
        guard requestParts.count >= 2 else {
            throw LocalServerError.malformedRequest
        }

        let method = String(requestParts[0]).uppercased()
        let target = String(requestParts[1])

        var headers: [String: String] = [:]
        for line in lines.dropFirst() {
            guard let colonIndex = line.firstIndex(of: ":") else { continue }
            let key = line[..<colonIndex].trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
            let value = line[line.index(after: colonIndex)...].trimmingCharacters(in: .whitespacesAndNewlines)
            headers[key] = value
        }

        guard let contentLength = Int(headers["content-length"] ?? "0"),
              contentLength >= 0
        else {
            throw LocalServerError.malformedRequest
        }
        guard bodyStartIndex <= Int.max - contentLength else {
            throw LocalServerError.malformedRequest
        }

        let parsedTarget = LocalHTTPRequestTargetParser.parse(target)

        return HTTPRequestHead(
            method: method,
            target: target,
            path: parsedTarget.path,
            queryItems: parsedTarget.queryItems,
            headers: headers,
            contentLength: contentLength,
            initialBody: Data(data[bodyStartIndex..<data.endIndex])
        )
    }

    private func serialize(response: HTTPResponse) -> Data {
        var data = serializeHead(
            statusCode: response.statusCode,
            reasonPhrase: response.reasonPhrase,
            headers: response.headers
        )
        data.append(response.body)
        return data
    }

    private func serialize(response: HTTPFileResponse) -> Data {
        serializeHead(
            statusCode: response.statusCode,
            reasonPhrase: response.reasonPhrase,
            headers: response.headers
        )
    }

    private func serializeHead(
        statusCode: Int,
        reasonPhrase: String,
        headers: [String: String]
    ) -> Data {
        var responseString = "HTTP/1.1 \(statusCode) \(reasonPhrase)\r\n"
        for (key, value) in headers {
            responseString += "\(key): \(value)\r\n"
        }
        responseString += "\r\n"
        return Data(responseString.utf8)
    }

    private func sendData(_ data: Data, on connection: NWConnection) async throws {
        try await withCheckedThrowingContinuation { (continuation: CheckedContinuation<Void, Error>) in
            connection.send(content: data, completion: .contentProcessed { error in
                if let error {
                    continuation.resume(throwing: error)
                } else {
                    continuation.resume()
                }
            })
        }
    }
}
