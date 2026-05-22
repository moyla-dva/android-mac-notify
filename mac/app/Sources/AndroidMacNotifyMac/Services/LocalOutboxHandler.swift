import Foundation

struct LocalOutboxRouteResult: Sendable {
    let response: HTTPResponse
    let shouldPersist: Bool
    let event: LocalServerEvent?
}

struct LocalOutboxHandler: Sendable {
    private let deviceAuthenticator: LocalDeviceAuthenticator

    init(deviceAuthenticator: LocalDeviceAuthenticator = LocalDeviceAuthenticator()) {
        self.deviceAuthenticator = deviceAuthenticator
    }

    func handleList(
        headers: [String: String],
        registry: inout LocalDeviceRegistry,
        outbox: OutboundFileStore,
        now: Int64
    ) throws -> LocalOutboxRouteResult {
        _ = try deviceAuthenticator.requireAuthenticatedDeviceId(
            headers: headers,
            registry: registry
        )

        return try LocalOutboxRouteResult(
            response: .json(
                OutboundFileListResponse(
                    files: outbox.pendingRecords.map(\.summary),
                    serverTime: now
                ),
                statusCode: 200,
                reasonPhrase: "OK"
            ),
            shouldPersist: false,
            event: nil
        )
    }

    func handleDownload(
        fileId: String,
        headers: [String: String],
        registry: inout LocalDeviceRegistry,
        outbox: OutboundFileStore
    ) throws -> LocalOutboxRouteResult {
        _ = try deviceAuthenticator.requireAuthenticatedDeviceId(
            headers: headers,
            registry: registry
        )

        guard let record = outbox.record(withId: fileId) else {
            return LocalOutboxRouteResult(response: .notFound(), shouldPersist: false, event: nil)
        }

        let url = URL(fileURLWithPath: record.path)
        guard let data = try? Data(contentsOf: url) else {
            return LocalOutboxRouteResult(
                response: HTTPResponse.error(
                    statusCode: 410,
                    reasonPhrase: "Gone",
                    code: "OUTBOUND_FILE_UNAVAILABLE",
                    message: "The selected file is no longer available on this Mac.",
                    retryable: false
                ),
                shouldPersist: false,
                event: nil
            )
        }

        return LocalOutboxRouteResult(
            response: HTTPResponse(
                statusCode: 200,
                reasonPhrase: "OK",
                headers: [
                    "Content-Type": record.mimeType ?? "application/octet-stream",
                    "Content-Length": "\(data.count)",
                    "Connection": "close",
                    "X-AMN-File-Id": record.id,
                    "X-AMN-File-Name-B64": Data(record.fileName.utf8).base64EncodedString(),
                ],
                body: data
            ),
            shouldPersist: false,
            event: nil
        )
    }

    func handleDownloadStream(
        fileId: String,
        headers: [String: String],
        registry: inout LocalDeviceRegistry,
        outbox: OutboundFileStore
    ) throws -> HTTPFileResponse {
        _ = try deviceAuthenticator.requireAuthenticatedDeviceId(
            headers: headers,
            registry: registry
        )

        guard let record = outbox.record(withId: fileId) else {
            throw LocalHTTPRequestError.response(.notFound())
        }

        let url = URL(fileURLWithPath: record.path)
        guard let size = readableRegularFileSize(at: url) else {
            throw LocalHTTPRequestError.response(unavailableFileResponse())
        }

        if let rangeHeader = headers["range"] {
            if let parsedRange = parseRangeHeader(rangeHeader, fileSize: size) {
                let (start, end) = parsedRange
                let contentLength = end - start + 1
                return HTTPFileResponse(
                    statusCode: 206,
                    reasonPhrase: "Partial Content",
                    headers: [
                        "Content-Type": record.mimeType ?? "application/octet-stream",
                        "Content-Range": "bytes \(start)-\(end)/\(size)",
                        "Content-Length": "\(contentLength)",
                        "Connection": "close",
                        "X-AMN-File-Id": record.id,
                        "X-AMN-File-Name-B64": Data(record.fileName.utf8).base64EncodedString(),
                    ],
                    fileURL: url,
                    range: start...end
                )
            }
        }

        return HTTPFileResponse(
            statusCode: 200,
            reasonPhrase: "OK",
            headers: [
                "Content-Type": record.mimeType ?? "application/octet-stream",
                "Content-Length": "\(size)",
                "Connection": "close",
                "X-AMN-File-Id": record.id,
                "X-AMN-File-Name-B64": Data(record.fileName.utf8).base64EncodedString(),
            ],
            fileURL: url,
            range: nil
        )
    }

    private func parseRangeHeader(_ rangeHeader: String, fileSize: Int64) -> (Int64, Int64)? {
        let prefix = "bytes="
        guard rangeHeader.hasPrefix(prefix) else { return nil }
        let rangeSpec = String(rangeHeader.dropFirst(prefix.count)).trimmingCharacters(in: .whitespaces)
        let parts = rangeSpec.components(separatedBy: "-")
        guard parts.count == 2 else { return nil }

        let startStr = parts[0].trimmingCharacters(in: .whitespaces)
        let endStr = parts[1].trimmingCharacters(in: .whitespaces)

        var start: Int64 = 0
        var end: Int64 = fileSize - 1

        if !startStr.isEmpty {
            guard let s = Int64(startStr), s >= 0 else { return nil }
            start = s
        } else if !endStr.isEmpty {
            guard let e = Int64(endStr), e >= 0 else { return nil }
            start = max(0, fileSize - e)
            end = fileSize - 1
            return (start, end)
        } else {
            return nil
        }

        if !endStr.isEmpty {
            guard let e = Int64(endStr), e >= start else { return nil }
            end = min(e, fileSize - 1)
        }

        guard start < fileSize else { return nil }
        return (start, end)
    }

    func handleAck(
        fileId: String,
        headers: [String: String],
        payload: OutboundFileAckRequest,
        registry: inout LocalDeviceRegistry,
        outbox: inout OutboundFileStore,
        now: Int64
    ) throws -> LocalOutboxRouteResult {
        let authenticatedDeviceId = try deviceAuthenticator.requireAuthenticatedDeviceId(
            headers: headers,
            suppliedDeviceId: payload.deviceId,
            registry: registry
        )

        guard let deliveredRecord = outbox.markDelivered(fileId: fileId) else {
            return LocalOutboxRouteResult(response: .notFound(), shouldPersist: false, event: nil)
        }

        return try LocalOutboxRouteResult(
            response: .json(
                OutboundFileAckResponse(ok: true, fileId: fileId, serverTime: now),
                statusCode: 200,
                reasonPhrase: "OK"
            ),
            shouldPersist: false,
            event: .outboundFileDelivered(deviceId: authenticatedDeviceId, file: deliveredRecord)
        )
    }

    private func readableRegularFileSize(at url: URL) -> Int64? {
        guard FileManager.default.isReadableFile(atPath: url.path),
              let attributes = try? FileManager.default.attributesOfItem(atPath: url.path),
              attributes[.type] as? FileAttributeType == .typeRegular,
              let size = attributes[.size] as? NSNumber
        else {
            return nil
        }
        return size.int64Value
    }

    private func unavailableFileResponse() -> HTTPResponse {
        HTTPResponse.error(
            statusCode: 410,
            reasonPhrase: "Gone",
            code: "OUTBOUND_FILE_UNAVAILABLE",
            message: "The selected file is no longer available on this Mac.",
            retryable: false
        )
    }
}
