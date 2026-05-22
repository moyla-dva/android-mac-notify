import Foundation
import Testing
@testable import AndroidMacNotifyMac

struct LocalWebSocketRouteBridgeTests {
    @Test
    func testDecodeRequestBuildsHTTPRequestWithParsedTarget() throws {
        let text = """
        {"id":"req-1","method":"post","path":"/api/v1/session/heartbeat?source=ws","headers":{"Authorization":"Bearer token"},"body":"{\\"deviceId\\":\\"android\\"}"}
        """

        let routeRequest = try LocalWebSocketRouteBridge.decodeRequest(from: text)
        let httpRequest = LocalWebSocketRouteBridge.makeHTTPRequest(from: routeRequest)

        #expect(httpRequest.method == "POST")
        #expect(httpRequest.target == "/api/v1/session/heartbeat?source=ws")
        #expect(httpRequest.path == "/api/v1/session/heartbeat")
        #expect(httpRequest.queryItems == ["source": "ws"])
        #expect(httpRequest.headers == ["authorization": "Bearer token"])
        #expect(String(data: httpRequest.body, encoding: .utf8) == "{\"deviceId\":\"android\"}")
    }

    @Test
    func testEncodeResponseCarriesHTTPStatusHeadersAndBody() throws {
        let httpResponse = HTTPResponse(
            statusCode: 202,
            reasonPhrase: "Accepted",
            headers: ["Content-Type": "application/json"],
            body: Data("{\"ok\":true}".utf8)
        )

        let responseText = try LocalWebSocketRouteBridge.responseText(
            requestId: "req-2",
            httpResponse: httpResponse
        )
        let response = try JSONDecoder().decode(LocalWebSocketRouteResponse.self, from: Data(responseText.utf8))

        #expect(response.id == "req-2")
        #expect(response.statusCode == 202)
        #expect(response.reasonPhrase == "Accepted")
        #expect(response.headers == ["Content-Type": "application/json"])
        #expect(response.body == "{\"ok\":true}")
    }

    @Test
    func testResponseBodyIsNilWhenHTTPBodyIsNotUTF8() throws {
        let httpResponse = HTTPResponse(
            statusCode: 200,
            reasonPhrase: "OK",
            headers: ["Content-Type": "application/octet-stream"],
            body: Data([0xff, 0xfe])
        )

        let routeResponse = LocalWebSocketRouteBridge.makeResponse(
            requestId: "req-3",
            httpResponse: httpResponse
        )

        #expect(routeResponse.body == nil)
    }
}
