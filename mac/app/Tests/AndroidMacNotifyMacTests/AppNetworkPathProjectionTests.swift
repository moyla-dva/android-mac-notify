import Testing
@testable import AndroidMacNotifyMac

struct AppNetworkPathProjectionTests {
    private let networkUnavailableMessage = "当前网络不可用"

    @Test
    func testUnsatisfiedPathProjectsNetworkUnavailable() {
        let projection = AppNetworkPathProjector.project(
            isSatisfied: false,
            resolvedHost: "192.168.1.10",
            currentHost: "127.0.0.1",
            serverStatus: .running(host: "127.0.0.1", port: 38471),
            connectionState: .connected(deviceName: "OCE-AN10"),
            lastError: nil,
            networkUnavailableMessage: networkUnavailableMessage
        )

        #expect(projection.currentHost == "127.0.0.1")
        #expect(projection.lastError == networkUnavailableMessage)
        #expect(projection.connectionState == .networkUnavailable)
        #expect(projection.restartHost == nil)
        #expect(projection.shouldRefreshConnectionFreshness == false)
        #expect(projection.shouldWriteDiagnosticState == true)
    }

    @Test
    func testSatisfiedPathClearsOnlyNetworkUnavailableError() {
        let projection = AppNetworkPathProjector.project(
            isSatisfied: true,
            resolvedHost: "192.168.1.10",
            currentHost: "192.168.1.10",
            serverStatus: .running(host: "192.168.1.10", port: 38471),
            connectionState: .connected(deviceName: "OCE-AN10"),
            lastError: networkUnavailableMessage,
            networkUnavailableMessage: networkUnavailableMessage
        )

        #expect(projection.lastError == nil)
        #expect(projection.restartHost == nil)
        #expect(projection.shouldRefreshConnectionFreshness == false)
        #expect(projection.shouldWriteDiagnosticState == true)
    }

    @Test
    func testSatisfiedPathPreservesUnrelatedError() {
        let projection = AppNetworkPathProjector.project(
            isSatisfied: true,
            resolvedHost: "192.168.1.10",
            currentHost: "192.168.1.10",
            serverStatus: .running(host: "192.168.1.10", port: 38471),
            connectionState: .connected(deviceName: "OCE-AN10"),
            lastError: "端口被占用",
            networkUnavailableMessage: networkUnavailableMessage
        )

        #expect(projection.lastError == "端口被占用")
        #expect(projection.shouldWriteDiagnosticState == false)
    }

    @Test
    func testSatisfiedPathRestartsRunningServerWhenHostChanges() {
        let projection = AppNetworkPathProjector.project(
            isSatisfied: true,
            resolvedHost: "192.168.1.20",
            currentHost: "192.168.1.10",
            serverStatus: .running(host: "192.168.1.10", port: 38471),
            connectionState: .connected(deviceName: "OCE-AN10"),
            lastError: networkUnavailableMessage,
            networkUnavailableMessage: networkUnavailableMessage
        )

        #expect(projection.currentHost == "192.168.1.20")
        #expect(projection.lastError == nil)
        #expect(projection.restartHost == "192.168.1.20")
        #expect(projection.shouldRefreshConnectionFreshness == false)
        #expect(projection.shouldWriteDiagnosticState == false)
    }

    @Test
    func testSatisfiedPathDoesNotRestartStoppedServerWhenHostChanges() {
        let projection = AppNetworkPathProjector.project(
            isSatisfied: true,
            resolvedHost: "192.168.1.20",
            currentHost: "192.168.1.10",
            serverStatus: .stopped,
            connectionState: .waitingForPair,
            lastError: nil,
            networkUnavailableMessage: networkUnavailableMessage
        )

        #expect(projection.currentHost == "192.168.1.20")
        #expect(projection.restartHost == nil)
        #expect(projection.shouldWriteDiagnosticState == false)
    }

    @Test
    func testSatisfiedPathRefreshesFreshnessAfterNetworkUnavailableState() {
        let projection = AppNetworkPathProjector.project(
            isSatisfied: true,
            resolvedHost: nil,
            currentHost: "192.168.1.10",
            serverStatus: .running(host: "192.168.1.10", port: 38471),
            connectionState: .networkUnavailable,
            lastError: networkUnavailableMessage,
            networkUnavailableMessage: networkUnavailableMessage
        )

        #expect(projection.currentHost == "192.168.1.10")
        #expect(projection.lastError == nil)
        #expect(projection.restartHost == nil)
        #expect(projection.shouldRefreshConnectionFreshness == true)
        #expect(projection.shouldWriteDiagnosticState == false)
    }

    @Test
    func testClearNetworkUnavailableErrorRequiresExactMessage() {
        let cleared = AppNetworkPathProjector.clearNetworkUnavailableError(
            lastError: networkUnavailableMessage,
            networkUnavailableMessage: networkUnavailableMessage
        )
        let preserved = AppNetworkPathProjector.clearNetworkUnavailableError(
            lastError: "端口被占用",
            networkUnavailableMessage: networkUnavailableMessage
        )

        #expect(cleared.lastError == nil)
        #expect(cleared.didClear == true)
        #expect(preserved.lastError == "端口被占用")
        #expect(preserved.didClear == false)
    }
}
