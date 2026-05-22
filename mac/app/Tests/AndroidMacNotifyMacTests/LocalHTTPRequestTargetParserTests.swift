import Foundation
import Testing
@testable import AndroidMacNotifyMac

struct LocalHTTPRequestTargetParserTests {
    @Test
    func testParseSeparatesPathAndQueryItems() {
        let parsed = LocalHTTPRequestTargetParser.parse("/api/v1/session/status?mode=full&empty=")

        #expect(parsed.path == "/api/v1/session/status")
        #expect(parsed.queryItems == ["mode": "full", "empty": ""])
    }

    @Test
    func testParseUsesLastDuplicateQueryValue() {
        let parsed = LocalHTTPRequestTargetParser.parse("/api/v1/session/status?mode=old&mode=new")

        #expect(parsed.path == "/api/v1/session/status")
        #expect(parsed.queryItems == ["mode": "new"])
    }
}
