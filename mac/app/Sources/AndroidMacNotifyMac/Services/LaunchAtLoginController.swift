import Foundation
import ServiceManagement

enum LaunchAtLoginStatus: Equatable, Sendable {
    case enabled
    case requiresApproval
    case disabled
}

protocol LaunchAtLoginControlling: Sendable {
    var status: LaunchAtLoginStatus { get }
    var isEnabled: Bool { get }
    func setEnabled(_ enabled: Bool) throws
    func openSystemSettings()
}

extension LaunchAtLoginControlling {
    var isEnabled: Bool {
        status == .enabled
    }

    func openSystemSettings() {}
}

struct SystemLaunchAtLoginController: LaunchAtLoginControlling {
    var status: LaunchAtLoginStatus {
        switch SMAppService.mainApp.status {
        case .enabled:
            return .enabled
        case .requiresApproval:
            return .requiresApproval
        case .notRegistered, .notFound:
            return .disabled
        @unknown default:
            return .disabled
        }
    }

    func setEnabled(_ enabled: Bool) throws {
        if enabled {
            try SMAppService.mainApp.register()
        } else {
            try SMAppService.mainApp.unregister()
        }
    }

    func openSystemSettings() {
        SMAppService.openSystemSettingsLoginItems()
    }
}
