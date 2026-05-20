import Foundation
import Network

struct LocalServerConnectionRouter: Sendable {
    private let responder: LocalHTTPConnectionResponder

    init(responder: LocalHTTPConnectionResponder = LocalHTTPConnectionResponder()) {
        self.responder = responder
    }

    func handle(
        connection: NWConnection,
        server: isolated LocalServer
    ) async {
        responder.start(connection)

        do {
            switch try await responder.receiveRequest(on: connection) {
            case let .buffered(request):
                switch responder.route(for: request) {
                case let .outboxDownload(fileId):
                    let response = try await server.prepareOutboundFileDownload(
                        fileId: fileId,
                        request: request
                    )
                    try await responder.sendFile(response, on: connection)
                default:
                    let response = try await server.route(request: request)
                    await responder.send(response, on: connection)
                }
            case let .streamedShareFile(head):
                let response = try await server.handleStreamedShareFile(head, on: connection)
                await responder.send(response, on: connection)
            }
        } catch {
            await responder.sendErrorResponse(for: error, on: connection)
        }

        responder.cancel(connection)
    }
}
