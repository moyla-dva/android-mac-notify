package com.vainve.androidmacnotify.ui.transfer

import com.vainve.androidmacnotify.data.MacOutboundFileUi
import com.vainve.androidmacnotify.data.MacReachabilityStatus
import com.vainve.androidmacnotify.network.MacOutboundFile
import com.vainve.androidmacnotify.network.RelayApi
import com.vainve.androidmacnotify.network.isMacReceiverPaused
import com.vainve.androidmacnotify.network.isPermanentRelayAuthFailure
import com.vainve.androidmacnotify.network.toRelayStatusMessage
import com.vainve.androidmacnotify.ui.PairingUiState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal class MacOutboundFileCoordinator(
    private val relayApi: RelayApi,
    private val receiver: MacOutboundFileReceiver,
    private val scope: CoroutineScope,
    private val readState: () -> PairingUiState,
    private val updateState: ((PairingUiState) -> PairingUiState) -> Unit,
    private val onMacReachabilityChanged: (MacReachabilityStatus, String?) -> Unit,
) {
    fun refresh() {
        scope.launch {
            val target = currentTargetOrFail() ?: return@launch
            updateState {
                it.updateFileTransfer { fileTransfer ->
                    fileTransfer.copy(
                        isCheckingMacOutboundFiles = true,
                        macOutboundStatus = "检查中",
                    )
                }
            }

            val result = withContext(Dispatchers.IO) {
                relayApi.listMacOutboundFiles(
                    host = target.host,
                    port = target.port,
                    deviceToken = target.deviceToken,
                )
            }

            result.onSuccess { files ->
                onMacReachabilityChanged(MacReachabilityStatus.Reachable, null)
                updateState {
                    it.updateFileTransfer { fileTransfer ->
                        fileTransfer.copy(
                            pendingMacOutboundFiles = files.map { file -> file.toUi() },
                            isCheckingMacOutboundFiles = false,
                            macOutboundStatus = if (files.isEmpty()) {
                                "暂无待接收"
                            } else {
                                "待接收 ${files.size} 项"
                            },
                        )
                    }
                }
            }.onFailure { error ->
                val message = error.toRelayStatusMessage("无法检查 Mac 文件")
                recordMacFailure(error, "无法连接到 Mac")
                updateState {
                    it.updateFileTransfer { fileTransfer ->
                        fileTransfer.copy(
                            isCheckingMacOutboundFiles = false,
                            macOutboundStatus = message,
                        )
                    }
                }
            }
        }
    }

    fun receiveAll() {
        scope.launch {
            val target = currentTargetOrFail() ?: return@launch
            val files = readState().fileTransfer.pendingMacOutboundFiles.map { it.toNetwork() }
            if (files.isEmpty()) {
                updateState {
                    it.updateFileTransfer { fileTransfer ->
                        fileTransfer.copy(macOutboundStatus = "暂无待接收")
                    }
                }
                return@launch
            }

            updateState {
                it.updateFileTransfer { fileTransfer ->
                    fileTransfer.copy(
                        isReceivingMacOutboundFile = true,
                        macOutboundStatus = "接收中 ${files.size} 项",
                    )
                }
            }

            var completedCount = 0
            var lastError: String? = null
            val remaining = files.toMutableList()

            for (file in files) {
                val downloadResult = withContext(Dispatchers.IO) {
                    relayApi.downloadMacOutboundFile(
                        host = target.host,
                        port = target.port,
                        deviceToken = target.deviceToken,
                        file = file,
                        save = receiver::save,
                    )
                }

                if (downloadResult.isFailure) {
                    val error = downloadResult.exceptionOrNull()
                    lastError = error?.toRelayStatusMessage("接收 ${file.fileName} 失败")
                        ?: "接收 ${file.fileName} 失败"
                    recordMacFailure(error, "无法连接到 Mac")
                    break
                }

                val saved = downloadResult.getOrThrow()
                val ackResult = withContext(Dispatchers.IO) {
                    relayApi.ackMacOutboundFile(
                        host = target.host,
                        port = target.port,
                        deviceToken = target.deviceToken,
                        deviceId = target.deviceId,
                        fileId = saved.fileId,
                        savedPath = saved.savedPath,
                    )
                }

                if (ackResult.isFailure) {
                    val error = ackResult.exceptionOrNull()
                    lastError = error?.toRelayStatusMessage("确认 ${file.fileName} 失败")
                        ?: "确认 ${file.fileName} 失败"
                    recordMacFailure(error, "无法连接到 Mac")
                    break
                }

                onMacReachabilityChanged(MacReachabilityStatus.Reachable, null)
                completedCount += 1
                remaining.removeAll { it.id == file.id }
                updateState {
                    it.updateFileTransfer { fileTransfer ->
                        fileTransfer.copy(
                            pendingMacOutboundFiles = remaining.map { remainingFile -> remainingFile.toUi() },
                            macOutboundStatus = "已保存 $completedCount / ${files.size}",
                        )
                    }
                }
            }

            updateState {
                it.updateFileTransfer { fileTransfer ->
                    fileTransfer.copy(
                        isReceivingMacOutboundFile = false,
                        macOutboundStatus = lastError ?: "已保存 $completedCount 项",
                    )
                }
            }
        }
    }

    private fun currentTargetOrFail(): MacOutboundRelayTarget? {
        val snapshot = readState()
        val host = snapshot.host.takeIf { it.isNotBlank() }
        val port = snapshot.port.toIntOrNull()
        val deviceToken = snapshot.deviceToken.takeIf { it.isNotBlank() }
        val deviceId = snapshot.deviceId.takeIf { it.isNotBlank() }
        if (!snapshot.relayEnabled) {
            updateState {
                it.updateFileTransfer { fileTransfer ->
                    fileTransfer.copy(macOutboundStatus = "接力已暂停")
                }
            }
            return null
        }
        if (host == null || port == null || deviceToken == null || deviceId == null) {
            updateState {
                it.updateFileTransfer { fileTransfer ->
                    fileTransfer.copy(macOutboundStatus = "请先连接并配对 Mac")
                }
            }
            return null
        }
        return MacOutboundRelayTarget(host, port, deviceToken, deviceId)
    }

    private fun recordMacFailure(error: Throwable?, defaultMessage: String) {
        val status = when {
            error?.isPermanentRelayAuthFailure() == true -> MacReachabilityStatus.AuthFailed
            error?.isMacReceiverPaused() == true -> MacReachabilityStatus.MacPaused
            else -> MacReachabilityStatus.Unreachable
        }
        val message = when (status) {
            MacReachabilityStatus.AuthFailed -> "旧配对已失效，请重新连接 Mac"
            MacReachabilityStatus.MacPaused -> "Mac 已暂停接收，重新开始后会继续接力"
            else -> error?.toRelayStatusMessage(defaultMessage) ?: defaultMessage
        }
        onMacReachabilityChanged(status, message)
    }

    private data class MacOutboundRelayTarget(
        val host: String,
        val port: Int,
        val deviceToken: String,
        val deviceId: String,
    )
}

private fun MacOutboundFile.toUi(): MacOutboundFileUi {
    return MacOutboundFileUi(
        id = id,
        fileName = fileName,
        size = size,
        mimeType = mimeType,
        createdAt = createdAt,
    )
}

private fun MacOutboundFileUi.toNetwork(): MacOutboundFile {
    return MacOutboundFile(
        id = id,
        fileName = fileName,
        size = size,
        mimeType = mimeType,
        createdAt = createdAt,
    )
}
