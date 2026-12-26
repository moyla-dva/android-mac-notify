import Foundation
import Testing
@testable import AndroidMacNotifyMac

struct SharedTextEventFactoryTests {
    @Test
    func testSharedLinkProducesOpenLinkPrimaryActionAndCopyText() {
        let summary = SharedTextEventFactory.summary(
            deviceId: "android-1",
            text: "看看这个项目 https://github.com/moyla-dva/android-mac-notify",
            sharedAt: 1_700_000_000_000,
            eventId: "share_text_1"
        )

        #expect(summary != nil)
        #expect(summary?.title == "来自手机的链接")
        #expect(summary?.routesToActionInbox == true)
        #expect(summary?.visibleActionCandidates.first?.kind == .openLink)
        #expect(summary?.visibleActionCandidates.first?.linkURLString == "https://github.com/moyla-dva/android-mac-notify")
        #expect(summary?.visibleActionCandidates.contains(where: { $0.kind == .copyText }) == true)
    }

    @Test
    func testSharedPlainTextProducesCopyTextAction() {
        let summary = SharedTextEventFactory.summary(
            deviceId: "android-1",
            text: "这是一段从手机分享到 Mac 的备忘文本",
            sharedAt: 1_700_000_000_000,
            eventId: "share_text_2"
        )

        #expect(summary != nil)
        #expect(summary?.title == "来自手机的文本")
        #expect(summary?.routesToActionInbox == true)
        #expect(summary?.visibleActionCandidates.first?.kind == .copyText)
        #expect(summary?.visibleActionCandidates.first?.textValue == "这是一段从手机分享到 Mac 的备忘文本")
    }

    @Test
    func testBlankSharedTextReturnsNil() {
        let summary = SharedTextEventFactory.summary(
            deviceId: "android-1",
            text: "   \n\t  ",
            sharedAt: 1_700_000_000_000
        )

        #expect(summary == nil)
    }
}
