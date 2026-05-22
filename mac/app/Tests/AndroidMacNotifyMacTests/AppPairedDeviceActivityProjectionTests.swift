import Testing
@testable import AndroidMacNotifyMac

struct AppPairedDeviceActivityProjectionTests {
    private let networkUnavailableMessage = "当前网络不可用"

    @Test
    func testActivityFromPairedDeviceMarksConnectedAndClearsNetworkError() {
        let projection = AppPairedDeviceActivityProjector.project(
            pairedDeviceName: "OCE-AN10",
            lastError: networkUnavailableMessage,
            networkUnavailableMessage: networkUnavailableMessage
        )

        #expect(projection.connectionState == .connected(deviceName: "OCE-AN10"))
        #expect(projection.lastError == nil)
    }

    @Test
    func testActivityWithoutPairedDeviceOnlyClearsNetworkError() {
        let projection = AppPairedDeviceActivityProjector.project(
            pairedDeviceName: nil,
            lastError: networkUnavailableMessage,
            networkUnavailableMessage: networkUnavailableMessage
        )

        #expect(projection.connectionState == nil)
        #expect(projection.lastError == nil)
    }

    @Test
    func testActivityPreservesUnrelatedError() {
        let projection = AppPairedDeviceActivityProjector.project(
            pairedDeviceName: "OCE-AN10",
            lastError: "端口被占用",
            networkUnavailableMessage: networkUnavailableMessage
        )

        #expect(projection.connectionState == .connected(deviceName: "OCE-AN10"))
        #expect(projection.lastError == "端口被占用")
    }
}
