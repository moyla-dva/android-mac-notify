import Foundation
import Testing
@testable import AndroidMacNotifyMac

struct StatusBarFileDropValidatorTests {
    @Test
    func testExtractsRegularUniqueFilesAndIgnoresDirectoriesAndMissingFiles() throws {
        let tempDir = FileManager.default.temporaryDirectory
            .appendingPathComponent("amn-drop-test-\(UUID().uuidString)", isDirectory: true)
        try FileManager.default.createDirectory(at: tempDir, withIntermediateDirectories: true)
        defer { try? FileManager.default.removeItem(at: tempDir) }

        let fileA = tempDir.appendingPathComponent("report.pdf")
        let fileB = tempDir.appendingPathComponent("photo.png")
        let nestedDir = tempDir.appendingPathComponent("folder", isDirectory: true)
        let missingFile = tempDir.appendingPathComponent("missing.txt")

        try Data("pdf".utf8).write(to: fileA)
        try Data("png".utf8).write(to: fileB)
        try FileManager.default.createDirectory(at: nestedDir, withIntermediateDirectories: true)

        let extracted = StatusBarFileDropValidator.extractRegularFileURLs(
            from: [
                fileA,
                fileA,
                nestedDir,
                missingFile,
                URL(string: "https://example.com")!,
                fileB,
            ]
        )

        #expect(extracted == [fileA.standardizedFileURL, fileB.standardizedFileURL])
    }
}
