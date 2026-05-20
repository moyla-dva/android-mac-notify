import Foundation
import Testing
@testable import AndroidMacNotifyMac

struct LocalOutboxHandlerTests {
    @Test
    func testListsDownloadsAndAcknowledgesOutboundFile() throws {
        let temporaryDirectory = FileManager.default.temporaryDirectory
            .appendingPathComponent("AMNOutboxTests-\(UUID().uuidString)", isDirectory: true)
        try FileManager.default.createDirectory(at: temporaryDirectory, withIntermediateDirectories: true)
        defer { try? FileManager.default.removeItem(at: temporaryDirectory) }

        let fileURL = temporaryDirectory.appendingPathComponent("note.txt")
        let body = Data("hello from mac".utf8)
        try body.write(to: fileURL)

        let handler = LocalOutboxHandler()
        var registry = outboxRegistry()
        var store = OutboundFileStore()
        let enqueued = store.enqueue(fileURLs: [fileURL], now: 1_000)
        let record = try #require(enqueued.first)

        #expect(record.path != fileURL.path)
        #expect(FileManager.default.fileExists(atPath: record.path))

        let listResult = try handler.handleList(
            headers: outboxHeaders(),
            registry: &registry,
            outbox: store,
            now: 2_000
        )
        let list = try decodeOutboxResponse(OutboundFileListResponse.self, from: listResult.response)

        #expect(list.files.map(\.id) == [record.id])
        #expect(list.files.first?.fileName == "note.txt")
        #expect(list.files.first?.size == Int64(body.count))
        #expect(list.serverTime == 2_000)

        let downloadResult = try handler.handleDownload(
            fileId: record.id,
            headers: outboxHeaders(),
            registry: &registry,
            outbox: store
        )

        #expect(downloadResult.response.statusCode == 200)
        #expect(downloadResult.response.body == body)
        #expect(downloadResult.response.headers["X-AMN-File-Id"] == record.id)
        #expect(downloadResult.response.headers["X-AMN-File-Name-B64"] == Data("note.txt".utf8).base64EncodedString())

        let streamResponse = try handler.handleDownloadStream(
            fileId: record.id,
            headers: outboxHeaders(),
            registry: &registry,
            outbox: store
        )

        #expect(streamResponse.statusCode == 200)
        #expect(streamResponse.headers["Content-Length"] == "\(body.count)")
        #expect(streamResponse.headers["X-AMN-File-Id"] == record.id)
        #expect(try Data(contentsOf: streamResponse.fileURL) == body)

        let ackResult = try handler.handleAck(
            fileId: record.id,
            headers: outboxHeaders(),
            payload: OutboundFileAckRequest(deviceId: "android-test", receivedAt: 3_000, savedPath: "Downloads/Android Mac Notify/note.txt"),
            registry: &registry,
            outbox: &store,
            now: 4_000
        )
        let ack = try decodeOutboxResponse(OutboundFileAckResponse.self, from: ackResult.response)

        #expect(ack.ok)
        #expect(ack.fileId == record.id)
        #expect(ack.serverTime == 4_000)
        #expect(store.pendingRecords.isEmpty)
        #expect(ackResult.event?.outboundFileId == record.id)
        #expect(!FileManager.default.fileExists(atPath: record.path))
    }

    @Test
    func testOriginalOutboundFileMayDisappearAfterEnqueue() throws {
        let temporaryDirectory = FileManager.default.temporaryDirectory
            .appendingPathComponent("AMNOutboxTests-\(UUID().uuidString)", isDirectory: true)
        try FileManager.default.createDirectory(at: temporaryDirectory, withIntermediateDirectories: true)
        defer { try? FileManager.default.removeItem(at: temporaryDirectory) }

        let fileURL = temporaryDirectory.appendingPathComponent("source.txt")
        let body = Data("copied at enqueue".utf8)
        try body.write(to: fileURL)

        let handler = LocalOutboxHandler()
        var registry = outboxRegistry()
        var store = OutboundFileStore()
        let record = try #require(store.enqueue(fileURLs: [fileURL], now: 1_000).first)
        try FileManager.default.removeItem(at: fileURL)

        let response = try handler.handleDownloadStream(
            fileId: record.id,
            headers: outboxHeaders(),
            registry: &registry,
            outbox: store
        )

        #expect(response.statusCode == 200)
        #expect(try Data(contentsOf: response.fileURL) == body)
    }

    @Test
    func testMissingOutboundFileDownloadReturnsGone() throws {
        let temporaryDirectory = FileManager.default.temporaryDirectory
            .appendingPathComponent("AMNOutboxTests-\(UUID().uuidString)", isDirectory: true)
        try FileManager.default.createDirectory(at: temporaryDirectory, withIntermediateDirectories: true)
        defer { try? FileManager.default.removeItem(at: temporaryDirectory) }

        let fileURL = temporaryDirectory.appendingPathComponent("deleted.txt")
        try Data("gone".utf8).write(to: fileURL)

        let handler = LocalOutboxHandler()
        var registry = outboxRegistry()
        var store = OutboundFileStore()
        let record = try #require(store.enqueue(fileURLs: [fileURL], now: 1_000).first)
        try FileManager.default.removeItem(at: URL(fileURLWithPath: record.path))

        let result = try handler.handleDownload(
            fileId: record.id,
            headers: outboxHeaders(),
            registry: &registry,
            outbox: store
        )
        let envelope = try decodeOutboxResponse(ErrorEnvelope.self, from: result.response)

        #expect(result.response.statusCode == 410)
        #expect(envelope.error.code == "OUTBOUND_FILE_UNAVAILABLE")
        #expect(envelope.error.retryable == false)
    }
}

private func outboxRegistry() -> LocalDeviceRegistry {
    var registry = LocalDeviceRegistry()
    _ = registry.register(
        DeviceIdentity(deviceId: "android-test", platform: "android", displayName: "Phone"),
        at: 100,
        tokenFactory: { "token-1" }
    )
    return registry
}

private func outboxHeaders() -> [String: String] {
    ["authorization": "Bearer token-1"]
}

private func decodeOutboxResponse<Value: Decodable>(_ type: Value.Type, from response: HTTPResponse) throws -> Value {
    try JSONDecoder().decode(Value.self, from: response.body)
}

private extension LocalServerEvent {
    var outboundFileId: String? {
        if case let .outboundFileDelivered(_, file) = self {
            return file.id
        }
        return nil
    }
}
