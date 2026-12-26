import AppKit
import Foundation
import Testing
@testable import AndroidMacNotifyMac

struct ConduitImagePreviewSupportTests {
    @Test
    func testSupportedImageExtensionsDetection() {
        #expect(ConduitImagePreviewSupport.isSupportedImagePath("/tmp/screenshot.png"))
        #expect(ConduitImagePreviewSupport.isSupportedImagePath("/tmp/PHOTO.JPG"))
        #expect(ConduitImagePreviewSupport.isSupportedImagePath("/tmp/photo.heic"))
        #expect(ConduitImagePreviewSupport.isSupportedImagePath("/tmp/anim.webp"))
        #expect(!ConduitImagePreviewSupport.isSupportedImagePath("/tmp/app-release.apk"))
        #expect(!ConduitImagePreviewSupport.isSupportedImagePath("/tmp/report.pdf"))
        #expect(!ConduitImagePreviewSupport.isSupportedImagePath("/tmp/readme"))
    }

    @Test
    func testSharedTextWebSocketCodecPayload() throws {
        let encoded = try LocalWebSocketEventCodec.text(
            name: LocalWebSocketEventCodec.sharedTextEventName,
            data: "https://example.com"
        )
        let decoded = try JSONDecoder().decode(LocalWebSocketEventMessage.self, from: Data(encoded.utf8))
        #expect(decoded.event == "shared_text")
        #expect(decoded.data == "https://example.com")
    }

    @Test
    func testMultilineSSEEventPrefixesEveryDataLine() {
        let encoded = LocalSSEEventCodec.event(name: "shared_text", data: "line1\n\nline3")
        let text = String(decoding: encoded, as: UTF8.self)
        #expect(text == "event: shared_text\ndata: line1\ndata: \ndata: line3\n\n")
    }

    @Test
    func testVerificationExtractorRejectsEmbeddedAsciiIdentifiers() {
        #expect(
            VerificationCodeExtractor.extract(
                from: "System",
                text: "Enter code in macOS15beta for v2024app",
                appName: "Messages"
            ) == nil
        )
        #expect(
            VerificationCodeExtractor.extract(
                from: "短信",
                text: "【测试】您的验证码727520，请勿泄露",
                appName: "信息"
            )?.code == "727520"
        )
    }

    @MainActor
    @Test
    func testActionExecutorRejectsNonHttpSchemes() {
        let candidate = ActionCandidate(
            actionId: "open-1",
            sourceEventId: "evt-1",
            kind: .openLink,
            title: "打开",
            value: "file:///etc/passwd",
            priority: .high,
            payload: .link(url: "file:///etc/passwd")
        )
        let result = ActionExecutor.execute(candidate)
        #expect(result.status == .failed)
    }
}
