import SwiftUI

struct SettingsPrivacyHistorySection: View {
    let onClearHistory: () -> Void

    var body: some View {
        Section("历史与隐私") {
            LabeledContent("历史保留", value: "100 条 / 24 小时")
            LabeledContent("临时动作", value: "10 分钟")
            Button("清空通知历史", role: .destructive) {
                onClearHistory()
            }
        }
    }
}

struct SettingsFileDeliverySection: View {
    @ObservedObject var appState: AppState

    var body: some View {
        Section("文件与存储") {
            LabeledContent("保存位置") {
                Text(appState.sharedFileSaveDirectoryDisplayText)
                    .lineLimit(2)
                    .truncationMode(.middle)
                    .textSelection(.enabled)
            }

            HStack {
                Button("选择目录") {
                    appState.chooseSharedFileSaveDirectory()
                }
                Button("打开目录") {
                    appState.revealSharedFileSaveDirectory()
                }
                if appState.sharedFileSaveDirectoryPath != nil {
                    Button("恢复默认") {
                        appState.resetSharedFileSaveDirectory()
                    }
                }
            }
        }
    }
}

struct SettingsAdvancedSection: View {
    @ObservedObject var appState: AppState
    let onResetPairing: () -> Void

    private static let portFormatter: NumberFormatter = {
        let formatter = NumberFormatter()
        formatter.allowsFloats = false
        formatter.minimum = 1024
        formatter.maximum = 65535
        return formatter
    }()

    var body: some View {
        Section("高级") {
            LabeledContent("接力服务", value: receiverSummary)
            LabeledContent("Mac", value: appState.macDisplayName)
            if let pairedDeviceName = appState.pairedDeviceName {
                LabeledContent("Android", value: pairedDeviceName)
            }

            LabeledContent("Host") {
                TextField("Host", text: $appState.currentHost)
                    .textFieldStyle(.roundedBorder)
                    .frame(maxWidth: 220)
            }

            LabeledContent("Port") {
                TextField("Port", value: $appState.currentPort, formatter: Self.portFormatter)
                    .textFieldStyle(.roundedBorder)
                    .frame(width: 128)
                    .onSubmit {
                        appState.currentPort = min(max(appState.currentPort, 1024), 65535)
                    }
            }

            HStack {
                Button(appState.isReceiverPaused ? "恢复接力" : "暂停接力") {
                    appState.toggleReceiverPause()
                }
                .disabled({
                    if case .running = appState.serverStatus {
                        return false
                    }
                    return true
                }())
            }

            if let macDeviceId = appState.macDeviceId {
                LabeledContent("Mac ID", value: macDeviceId)
            }

            if let pairingToken = appState.pairingToken {
                LabeledContent("Pairing Token") {
                    Text(pairingToken)
                        .textSelection(.enabled)
                        .font(.system(.caption, design: .monospaced))
                }
                if let expiresDate = appState.pairingTokenExpiresDate {
                    LabeledContent("Token 过期时间") {
                        Text(expiresDate, style: .time)
                    }
                }
            }

            LabeledContent("二维码载荷") {
                Text(appState.qrPayloadPreview)
                    .textSelection(.enabled)
                    .font(.system(.caption, design: .monospaced))
                    .lineLimit(4)
            }

            if let lastError = appState.lastError {
                Label(lastError, systemImage: "exclamationmark.triangle")
                    .foregroundStyle(.red)
            }

            Button("重置配对状态", role: .destructive) {
                onResetPairing()
            }
        }
    }

    private var receiverSummary: String {
        switch appState.serverStatus {
        case let .running(host, port):
            return "\(host):\(port)"
        case .stopped:
            return "未启动"
        case .failed:
            return "异常"
        }
    }
}
