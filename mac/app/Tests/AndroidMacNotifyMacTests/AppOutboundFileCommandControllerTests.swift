import Foundation
import Testing
@testable import AndroidMacNotifyMac

struct AppOutboundFileCommandControllerTests {
    @Test
    @MainActor
    func testChooseFilesUsesInjectedChooser() {
        let fileURL = URL(fileURLWithPath: "/tmp/example.txt")
        let controller = AppOutboundFileCommandController(fileChooser: { [fileURL] })

        #expect(controller.chooseFiles() == [fileURL])
    }

    @Test
    @MainActor
    func testEnqueueReturnsPendingFilesAndFeedback() async throws {
        let rootURL = FileManager.default.temporaryDirectory
            .appendingPathComponent("AMNOutboundControllerTests-\(UUID().uuidString)", isDirectory: true)
        try FileManager.default.createDirectory(at: rootURL, withIntermediateDirectories: true)
        defer { try? FileManager.default.removeItem(at: rootURL) }

        let fileURL = rootURL.appendingPathComponent("note.txt", isDirectory: false)
        let body = Data("queued from app state".utf8)
        try body.write(to: fileURL)

        let server = LocalServer(
            macDeviceId: "mac-outbound-controller-test",
            macDisplayName: "Test Mac",
            stateStore: MacStateStore(fileURL: rootURL.appendingPathComponent("state.json", isDirectory: false))
        )
        let controller = AppOutboundFileCommandController(fileChooser: { [fileURL] })

        let update = try #require(await controller.enqueue(controller.chooseFiles() ?? [], using: server))
        let record = try #require(update.pendingOutboundFiles.first)

        #expect(update.pendingOutboundFiles.count == 1)
        #expect(update.feedbackMessage == "已加入 1 个文件，等待手机接收")
        #expect(record.fileName == "note.txt")
        #expect(record.path != fileURL.path)
        #expect(try Data(contentsOf: URL(fileURLWithPath: record.path)) == body)

        _ = await server.resetPairing()
    }
}
