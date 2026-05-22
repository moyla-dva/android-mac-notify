import Foundation

enum LocalHTTPRequestTargetParser {
    static func parse(_ target: String) -> (path: String, queryItems: [String: String]) {
        let components = URLComponents(string: "http://localhost\(target)")
        var queryItems: [String: String] = [:]
        for item in components?.queryItems ?? [] {
            queryItems[item.name] = item.value ?? ""
        }
        return (components?.path ?? target, queryItems)
    }
}
