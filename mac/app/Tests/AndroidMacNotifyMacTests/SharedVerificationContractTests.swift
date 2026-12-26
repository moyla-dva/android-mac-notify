import Foundation
import Testing
@testable import AndroidMacNotifyMac

private struct SharedVerificationFixtures: Decodable {
    struct TestCase: Decodable {
        let id: String
        let packageName: String
        let appName: String
        let title: String
        let text: String
        let isOngoing: Bool
        let shouldRelay: Bool
        let expectedCode: String?
    }

    let schemaVersion: Int
    let cases: [TestCase]
}

struct SharedVerificationContractTests {
    @Test
    func testSharedVerificationFixturesMatchMacExtractorAndClassifier() throws {
        let repoRoot = URL(fileURLWithPath: #filePath)
            .deletingLastPathComponent() // AndroidMacNotifyMacTests
            .deletingLastPathComponent() // Tests
            .deletingLastPathComponent() // app
            .deletingLastPathComponent() // mac
            .deletingLastPathComponent() // repo root
        let fixtureURL = repoRoot
            .appendingPathComponent("shared", isDirectory: true)
            .appendingPathComponent("verification-test-cases.json", isDirectory: false)

        let data = try Data(contentsOf: fixtureURL)
        let fixtures = try JSONDecoder().decode(SharedVerificationFixtures.self, from: data)
        #expect(!fixtures.cases.isEmpty)

        for testCase in fixtures.cases where !testCase.isOngoing {
            let extracted = VerificationCodeExtractor.extract(
                from: testCase.title,
                text: testCase.text,
                appName: testCase.appName
            )
            let category = NotificationNLPClassifier.shared.classify(
                title: testCase.title,
                text: testCase.text,
                appName: testCase.appName
            )

            #expect(
                extracted?.code == testCase.expectedCode,
                "Fixture \(testCase.id): expected code \(String(describing: testCase.expectedCode)), got \(String(describing: extracted?.code))"
            )
            #expect(
                category == (testCase.shouldRelay ? .verificationCode : .normal),
                "Fixture \(testCase.id): unexpected category \(category)"
            )
        }
    }
}
