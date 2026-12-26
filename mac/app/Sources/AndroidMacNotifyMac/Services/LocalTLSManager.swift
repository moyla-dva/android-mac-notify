import Foundation
import Security
import CryptoKit

actor LocalTLSManager {
    static let shared = LocalTLSManager()

    struct TLSIdentity: @unchecked Sendable {
        let identity: SecIdentity
        let certificate: SecCertificate
        let sha256Fingerprint: String
    }

    private var cachedIdentity: TLSIdentity?

    func getOrCreateIdentity() throws -> TLSIdentity {
        if let cached = cachedIdentity {
            return cached
        }
        let newIdentity = try generateIdentity()
        cachedIdentity = newIdentity
        return newIdentity
    }

    private func generateIdentity() throws -> TLSIdentity {
        let fileManager = FileManager.default
        let baseURL = fileManager.urls(for: .applicationSupportDirectory, in: .userDomainMask).first
            ?? URL(fileURLWithPath: NSHomeDirectory()).appendingPathComponent("Library/Application Support", isDirectory: true)
        let appSupportDir = baseURL.appendingPathComponent("Android Mac Notify", isDirectory: true)

        let persistentP12URL = appSupportDir.appendingPathComponent("identity.p12")
        let persistentDerURL = appSupportDir.appendingPathComponent("cert.der")

        if fileManager.fileExists(atPath: persistentP12URL.path) && fileManager.fileExists(atPath: persistentDerURL.path) {
            do {
                let p12Data = try Data(contentsOf: persistentP12URL)
                let derData = try Data(contentsOf: persistentDerURL)
                let parsed = try parseIdentity(p12Data: p12Data, derData: derData)
                if isCertificateValid(parsed.certificate) {
                    return parsed
                }
            } catch {
                // Ignore and proceed to regenerate
            }
            try? fileManager.removeItem(at: persistentP12URL)
            try? fileManager.removeItem(at: persistentDerURL)
        }

        // Otherwise generate them
        let tempDir = fileManager.temporaryDirectory.appendingPathComponent(UUID().uuidString)
        try fileManager.createDirectory(at: tempDir, withIntermediateDirectories: true)
        defer {
            try? fileManager.removeItem(at: tempDir)
        }

        let keyURL = tempDir.appendingPathComponent("key.pem")
        let certURL = tempDir.appendingPathComponent("cert.pem")
        let tempP12URL = tempDir.appendingPathComponent("identity.p12")
        let tempDerURL = tempDir.appendingPathComponent("cert.der")

        // 1. Generate key and certificate with SAN and serverAuth Extended Key Usage
        let reqProcess = Process()
        reqProcess.executableURL = URL(fileURLWithPath: "/usr/bin/openssl")
        reqProcess.arguments = [
            "req", "-x509", "-newkey", "rsa:2048",
            "-keyout", keyURL.path, "-out", certURL.path,
            "-sha256", "-days", "365", "-nodes",
            "-subj", "/CN=AndroidMacNotify",
            "-addext", "subjectAltName=DNS:AndroidMacNotify,DNS:localhost,IP:127.0.0.1",
            "-addext", "extendedKeyUsage=serverAuth"
        ]
        try reqProcess.run()
        reqProcess.waitUntilExit()
        guard reqProcess.terminationStatus == 0 else {
            throw NSError(domain: "LocalTLSManager", code: 1, userInfo: [NSLocalizedDescriptionKey: "openssl req failed with code \(reqProcess.terminationStatus)"])
        }

        // 2. Export to PKCS12
        let p12Process = Process()
        p12Process.executableURL = URL(fileURLWithPath: "/usr/bin/openssl")
        p12Process.arguments = [
            "pkcs12", "-export", "-out", tempP12URL.path,
            "-inkey", keyURL.path, "-in", certURL.path,
            "-password", "pass:amnotify"
        ]
        try p12Process.run()
        p12Process.waitUntilExit()
        guard p12Process.terminationStatus == 0 else {
            throw NSError(domain: "LocalTLSManager", code: 2, userInfo: [NSLocalizedDescriptionKey: "openssl pkcs12 export failed with code \(p12Process.terminationStatus)"])
        }

        // 3. Export to DER
        let derProcess = Process()
        derProcess.executableURL = URL(fileURLWithPath: "/usr/bin/openssl")
        derProcess.arguments = [
            "x509", "-in", certURL.path, "-outform", "der", "-out", tempDerURL.path
        ]
        try derProcess.run()
        derProcess.waitUntilExit()
        guard derProcess.terminationStatus == 0 else {
            throw NSError(domain: "LocalTLSManager", code: 3, userInfo: [NSLocalizedDescriptionKey: "openssl x509 der export failed with code \(derProcess.terminationStatus)"])
        }

        // Read temp files
        let p12Data = try Data(contentsOf: tempP12URL)
        let derData = try Data(contentsOf: tempDerURL)

        // Save to persistent directory with restrictive permissions on private key material
        try fileManager.createDirectory(at: appSupportDir, withIntermediateDirectories: true)
        try p12Data.write(to: persistentP12URL, options: .atomic)
        try? fileManager.setAttributes([.posixPermissions: 0o600], ofItemAtPath: persistentP12URL.path)
        try derData.write(to: persistentDerURL, options: .atomic)

        return try parseIdentity(p12Data: p12Data, derData: derData)
    }

    private func parseIdentity(p12Data: Data, derData: Data) throws -> TLSIdentity {
        // Parse SecIdentity from PKCS12
        let options: [String: Any] = [
            kSecImportExportPassphrase as String: "amnotify"
        ]
        var rawItems: CFArray?
        let status = SecPKCS12Import(p12Data as CFData, options as CFDictionary, &rawItems)
        guard status == errSecSuccess, let items = rawItems as? [[String: Any]], let firstItem = items.first else {
            throw NSError(domain: "LocalTLSManager", code: 4, userInfo: [NSLocalizedDescriptionKey: "SecPKCS12Import failed with status \(status)"])
        }

        guard let rawIdentity = firstItem[kSecImportItemIdentity as String] else {
            throw NSError(domain: "LocalTLSManager", code: 5, userInfo: [NSLocalizedDescriptionKey: "No SecIdentity found in P12"])
        }
        let identity = rawIdentity as! SecIdentity

        // Extract certificate
        var cert: SecCertificate?
        let certStatus = SecIdentityCopyCertificate(identity, &cert)
        guard certStatus == errSecSuccess, let certificate = cert else {
            throw NSError(domain: "LocalTLSManager", code: 6, userInfo: [NSLocalizedDescriptionKey: "SecIdentityCopyCertificate failed with status \(certStatus)"])
        }

        // Calculate SHA-256 fingerprint
        let fingerprint = SHA256.hash(data: derData)
        let fingerprintHex = fingerprint.map { String(format: "%02x", $0) }.joined()

        return TLSIdentity(
            identity: identity,
            certificate: certificate,
            sha256Fingerprint: fingerprintHex
        )
    }

    private func isCertificateValid(_ certificate: SecCertificate) -> Bool {
        let keys = [kSecOIDX509V1ValidityNotAfter, kSecOIDX509V1ValidityNotBefore] as CFArray
        var error: Unmanaged<CFError>?
        guard let values = SecCertificateCopyValues(certificate, keys, &error) as? [CFString: Any] else {
            return false
        }

        func parseDate(from val: Any?) -> Date? {
            if let date = val as? Date {
                return date
            }
            if let dbl = val as? Double {
                return Date(timeIntervalSinceReferenceDate: dbl)
            }
            if let num = val as? NSNumber {
                return Date(timeIntervalSinceReferenceDate: num.doubleValue)
            }
            return nil
        }

        guard let notAfterDict = values[kSecOIDX509V1ValidityNotAfter] as? [CFString: Any],
              let notAfter = parseDate(from: notAfterDict[kSecPropertyKeyValue]),
              let notBeforeDict = values[kSecOIDX509V1ValidityNotBefore] as? [CFString: Any],
              let notBefore = parseDate(from: notBeforeDict[kSecPropertyKeyValue]) else {
            return false
        }

        let validityPeriod = notAfter.timeIntervalSince(notBefore)
        let maxValidityPeriod: TimeInterval = 825 * 24 * 60 * 60
        let now = Date()

        return (now >= notBefore && now <= notAfter && validityPeriod <= maxValidityPeriod)
    }
}
