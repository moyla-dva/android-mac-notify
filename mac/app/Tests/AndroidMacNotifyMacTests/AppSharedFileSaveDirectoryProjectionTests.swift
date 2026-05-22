import Foundation
import Testing
@testable import AndroidMacNotifyMac

struct AppSharedFileSaveDirectoryProjectionTests {
    @Test
    func testUpdatedDirectoryProjectsPathServerURLAndFeedback() {
        let projection = AppSharedFileSaveDirectoryProjector.updated(
            storedPath: "/Users/example/Downloads/Relay"
        )

        #expect(projection.sharedFileSaveDirectoryPath == "/Users/example/Downloads/Relay")
        #expect(projection.serverDirectoryURL?.path == "/Users/example/Downloads/Relay")
        #expect(projection.actionFeedbackMessage == "已更新文件保存位置")
    }

    @Test
    func testResetDirectoryProjectsNilServerURLAndFeedback() {
        let projection = AppSharedFileSaveDirectoryProjector.updated(storedPath: nil)

        #expect(projection.sharedFileSaveDirectoryPath == nil)
        #expect(projection.serverDirectoryURL == nil)
        #expect(projection.actionFeedbackMessage == "已恢复默认保存位置")
    }
}
