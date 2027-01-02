import CoreGraphics
import Foundation

protocol ScreenLockChecking: Sendable {
    func isScreenLocked() -> Bool
}

struct SystemScreenLockChecker: ScreenLockChecking {
    func isScreenLocked() -> Bool {
        guard let session = CGSessionCopyCurrentDictionary() as? [String: Any] else {
            return false
        }
        return (session["CGSSessionScreenIsLocked"] as? Bool) == true
    }
}
