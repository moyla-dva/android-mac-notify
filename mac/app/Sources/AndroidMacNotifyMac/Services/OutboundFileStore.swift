import Foundation

struct OutboundFileRecord: Codable, Equatable, Identifiable, Sendable {
    let id: String
    let fileName: String
    let path: String
    let size: Int64
    let mimeType: String?
    let createdAt: Int64

    var summary: OutboundFileSummary {
        OutboundFileSummary(
            id: id,
            fileName: fileName,
            size: size,
            mimeType: mimeType,
            createdAt: createdAt
        )
    }
}

struct OutboundFileStore: Sendable {
    private let stagingDirectoryURL: URL
    private var recordsById: [String: OutboundFileRecord] = [:]

    init(stagingDirectoryURL: URL = Self.defaultStagingDirectoryURL()) {
        self.stagingDirectoryURL = stagingDirectoryURL
    }

    var pendingRecords: [OutboundFileRecord] {
        recordsById.values.sorted { lhs, rhs in
            if lhs.createdAt == rhs.createdAt {
                return lhs.fileName < rhs.fileName
            }
            return lhs.createdAt < rhs.createdAt
        }
    }

    var stagingDirectory: URL {
        stagingDirectoryURL
    }

    mutating func register(records: [OutboundFileRecord]) {
        for record in records {
            recordsById[record.id] = record
        }
    }

    mutating func enqueue(fileURLs: [URL], now: Int64) -> [OutboundFileRecord] {
        let records = Self.stageFiles(fileURLs: fileURLs, stagingDirectoryURL: stagingDirectoryURL, now: now)
        register(records: records)
        return records
    }

    static func stageFiles(
        fileURLs: [URL],
        stagingDirectoryURL: URL,
        now: Int64
    ) -> [OutboundFileRecord] {
        let fileManager = FileManager.default
        guard (try? fileManager.createDirectory(at: stagingDirectoryURL, withIntermediateDirectories: true)) != nil else {
            return []
        }

        return fileURLs.compactMap { url -> OutboundFileRecord? in
            let standardizedURL = url.standardizedFileURL
            var isDirectory: ObjCBool = false
            guard fileManager.fileExists(atPath: standardizedURL.path, isDirectory: &isDirectory),
                  !isDirectory.boolValue,
                  fileManager.isReadableFile(atPath: standardizedURL.path) else {
                return nil
            }

            let id = "out_\(UUID().uuidString.replacingOccurrences(of: "-", with: "").lowercased())"
            let fileName = standardizedURL.lastPathComponent
            let stagedFileName = "\(id)-\(fileName.ifBlank("file"))"
            let stagedURL = stagingDirectoryURL.appendingPathComponent(stagedFileName, isDirectory: false)

            do {
                try fileManager.copyItem(at: standardizedURL, to: stagedURL)
            } catch {
                try? fileManager.removeItem(at: stagedURL)
                return nil
            }

            let attributes = try? fileManager.attributesOfItem(atPath: stagedURL.path)
            let size = (attributes?[.size] as? NSNumber)?.int64Value ?? 0
            return OutboundFileRecord(
                id: id,
                fileName: fileName,
                path: stagedURL.path,
                size: size,
                mimeType: nil,
                createdAt: now
            )
        }
    }

    func record(withId id: String) -> OutboundFileRecord? {
        recordsById[id]
    }

    @discardableResult
    mutating func markDelivered(fileId: String) -> OutboundFileRecord? {
        guard let record = recordsById.removeValue(forKey: fileId) else {
            return nil
        }
        removeStagedFile(for: record)
        return record
    }

    mutating func removeAll() {
        let records = Array(recordsById.values)
        recordsById.removeAll()
        records.forEach(removeStagedFile)
        try? FileManager.default.removeItem(at: stagingDirectoryURL)
    }

    private func stagingURL(recordId: String, fileName: String) -> URL {
        let stagedFileName = "\(recordId)-\(fileName.ifBlank("file"))"
        return stagingDirectoryURL.appendingPathComponent(stagedFileName, isDirectory: false)
    }

    private func removeStagedFile(for record: OutboundFileRecord) {
        let url = URL(fileURLWithPath: record.path).standardizedFileURL
        let stagingPath = stagingDirectoryURL.standardizedFileURL.path
        guard url.path == stagingPath || url.path.hasPrefix("\(stagingPath)/") else {
            return
        }
        try? FileManager.default.removeItem(at: url)
    }

    private static func defaultStagingDirectoryURL() -> URL {
        FileManager.default.temporaryDirectory
            .appendingPathComponent("Android Mac Notify", isDirectory: true)
            .appendingPathComponent("Outbound-\(UUID().uuidString)", isDirectory: true)
    }
}

private extension String {
    func ifBlank(_ fallback: String) -> String {
        isEmpty ? fallback : self
    }
}
