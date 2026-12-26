import Foundation

enum SharedFileReceiveStage: String, Codable, Equatable, Sendable {
    case receiving
    case failed
}

struct SharedFileReceiveStatus: Codable, Equatable, Identifiable, Sendable {
    let transferId: String
    let batchId: String?
    let batchIndex: Int?
    let batchTotal: Int?
    let fileName: String
    let receivedBytes: Int64
    let totalBytes: Int64
    let speedBytesPerSecond: Int64?
    let remainingSeconds: Int64?
    let stage: SharedFileReceiveStage
    let message: String?
    let updatedAt: Int64

    var id: String {
        transferId
    }

    var batchPositionText: String? {
        guard let batchIndex, let batchTotal, batchTotal > 1, batchIndex >= 0, batchIndex < batchTotal else {
            return nil
        }
        return "第 \(batchIndex + 1) / \(batchTotal) 个"
    }

    var progress: Double {
        guard totalBytes > 0 else {
            return 0
        }
        return min(max(Double(receivedBytes) / Double(totalBytes), 0), 1)
    }
}
