import Foundation

struct LocalWebSocketRouteRequest: Codable, Equatable, Sendable {
    let id: String
    let method: String
    let path: String
    let headers: [String: String]?
    let body: String?
}

struct LocalWebSocketRouteResponse: Codable, Equatable, Sendable {
    let id: String
    let statusCode: Int
    let reasonPhrase: String
    let headers: [String: String]?
    let body: String?
}

enum LocalWebSocketRouteBridge {
    static func decodeRequest(from text: String, decoder: JSONDecoder = JSONDecoder()) throws -> LocalWebSocketRouteRequest {
        try decoder.decode(LocalWebSocketRouteRequest.self, from: Data(text.utf8))
    }

    static func makeHTTPRequest(from request: LocalWebSocketRouteRequest) -> HTTPRequest {
        let parsedTarget = LocalHTTPRequestTargetParser.parse(request.path)
        return HTTPRequest(
            method: request.method.uppercased(),
            target: request.path,
            path: parsedTarget.path,
            queryItems: parsedTarget.queryItems,
            headers: normalizedHeaders(request.headers),
            body: Data((request.body ?? "").utf8)
        )
    }

    static func makeResponse(
        requestId: String,
        httpResponse: HTTPResponse
    ) -> LocalWebSocketRouteResponse {
        LocalWebSocketRouteResponse(
            id: requestId,
            statusCode: httpResponse.statusCode,
            reasonPhrase: httpResponse.reasonPhrase,
            headers: httpResponse.headers,
            body: String(data: httpResponse.body, encoding: .utf8)
        )
    }

    static func encodeResponse(
        _ response: LocalWebSocketRouteResponse,
        encoder: JSONEncoder = JSONEncoder()
    ) throws -> String {
        let data = try encoder.encode(response)
        return String(decoding: data, as: UTF8.self)
    }

    static func responseText(
        requestId: String,
        httpResponse: HTTPResponse,
        encoder: JSONEncoder = JSONEncoder()
    ) throws -> String {
        try encodeResponse(
            makeResponse(requestId: requestId, httpResponse: httpResponse),
            encoder: encoder
        )
    }

    private static func normalizedHeaders(_ headers: [String: String]?) -> [String: String] {
        var normalized: [String: String] = [:]
        for (key, value) in headers ?? [:] {
            normalized[key.lowercased()] = value
        }
        return normalized
    }
}
