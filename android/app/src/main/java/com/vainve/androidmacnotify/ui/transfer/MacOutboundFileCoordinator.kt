package com.vainve.androidmacnotify.ui.transfer

import com.vainve.androidmacnotify.data.MacOutboundFileUi
import com.vainve.androidmacnotify.data.MacReachabilityStatus
import com.vainve.androidmacnotify.network.MacOutboundFile
import com.vainve.androidmacnotify.network.MacOutboundFileDownload
import com.vainve.androidmacnotify.network.MacOutboundFileDownloadResult
import com.vainve.androidmacnotify.network.RelayApi
import com.vainve.androidmacnotify.network.isMacReceiverPaused
import com.vainve.androidmacnotify.network.isPermanentRelayAuthFailure
import com.vainve.androidmacnotify.network.toRelayStatusMessage
import com.vainve.androidmacnotify.ui.PairingUiState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal class MacOutboundFileCoordinator(
    private val client: MacOutboundFileClient,
    private val saveDownloadedFile: (MacOutboundFileDownload) -> String,
    private val scope: CoroutineScope,
    private val readState: () -> PairingUiState,
    private val updateState: ((PairingUiState) -> PairingUiState) -> Unit,
    private val onMacReachabilityChanged: (MacReachabilityStatus, String?) -> Unit,
) {
    private companion object {
        const val AUTO_RECEIVE_INITIAL_DELAY_MILLIS = 1_500L
        const val AUTO_RECEIVE_INTERVAL_MILLIS = 5_000L
    }

    private var autoReceiveJob: Job? = null

    fun startAutoReceive() {
        if (autoReceiveJob?.isActive == true) return

        autoReceiveJob = scope.launch {
            delay(AUTO_RECEIVE_INITIAL_DELAY_MILLIS)
            while (isActive) {
                syncOnce(
                    receiveAutomatically = true,
                    showChecking = false,
                    quietWhenUnavailable = true,
                )
                delay(AUTO_RECEIVE_INTERVAL_MILLIS)
            }
        }
    }

    fun stopAutoReceive() {
        autoReceiveJob?.cancel()
        autoReceiveJob = null
    }

    fun refresh() {
        scope.launch {
            syncOnce(
                receiveAutomatically = false,
                showChecking = true,
                quietWhenUnavailable = false,
            )
        }
    }

    internal suspend fun syncOnce(
        receiveAutomatically: Boolean,
        showChecking: Boolean,
        quietWhenUnavailable: Boolean,
    ) {
        val snapshot = readState()
        if (snapshot.fileTransfer.isCheckingMacOutboundFiles || snapshot.fileTransfer.isReceivingMacOutboundFile) {
            return
        }

        val target = currentTargetOrFail(quiet = quietWhenUnavailable) ?: return
        if (showChecking) {
            updateState {
                it.updateFileTransfer { fileTransfer ->
                    fileTransfer.copy(
                        isCheckingMacOutboundFiles = true,
                        macOutboundStatus = "检查中",
                    )
                }
            }
        }

        val result = withContext(Dispatchers.IO) {
            client.listMacOutboundFiles(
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
            if (receiveAutomatically && files.isNotEmpty()) {
                receiveFiles(target = target, files = files, automatic = true)
            }
        }.onFailure { error ->
            val message = error.toRelayStatusMessage("无法检查 Mac 文件")
            recordMacFailure(error, "无法连接到 Mac")
            if (!quietWhenUnavailable) {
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
            val target = currentTargetOrFail(quiet = false) ?: return@launch
            val files = readState().fileTransfer.pendingMacOutboundFiles.map { it.toNetwork() }
            if (files.isEmpty()) {
                updateState {
                    it.updateFileTransfer { fileTransfer ->
                        fileTransfer.copy(macOutboundStatus = "暂无待接收")
                    }
                }
                return@launch
            }
            receiveFiles(target = target, files = files, automatic = false)
        }
    }

    private suspend fun receiveFiles(
        target: MacOutboundRelayTarget,
        files: List<MacOutboundFile>,
        automatic: Boolean,
    ) {
        updateState {
            it.updateFileTransfer { fileTransfer ->
                fileTransfer.copy(
                    isReceivingMacOutboundFile = true,
                    macOutboundStatus = if (automatic) {
                        "自动接收中 ${files.size} 项"
                    } else {
                        "接收中 ${files.size} 项"
                    },
                )
            }
        }

        var completedCount = 0
        var lastError: String? = null
        val remaining = files.toMutableList()

        for (file in files) {
            val downloadResult = withContext(Dispatchers.IO) {
                client.downloadMacOutboundFile(
                    host = target.host,
                    port = target.port,
                    deviceToken = target.deviceToken,
                    file = file,
                    save = saveDownloadedFile,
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
                client.ackMacOutboundFile(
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
                    macOutboundStatus = lastError ?: if (automatic) {
                        "已自动保存 $completedCount 项"
                    } else {
                        "已保存 $completedCount 项"
                    },
                )
            }
        }
    }

    private fun currentTargetOrFail(quiet: Boolean): MacOutboundRelayTarget? {
        val snapshot = readState()
        val host = snapshot.host.takeIf { it.isNotBlank() }
        val port = snapshot.port.toIntOrNull()
        val deviceToken = snapshot.deviceToken.takeIf { it.isNotBlank() }
        val deviceId = snapshot.deviceId.takeIf { it.isNotBlank() }
        if (!snapshot.relayEnabled) {
            if (!quiet) {
                updateState {
                    it.updateFileTransfer { fileTransfer ->
                        fileTransfer.copy(macOutboundStatus = "接力已暂停")
                    }
                }
            }
            return null
        }
        if (host == null || port == null || deviceToken == null || deviceId == null) {
            if (!quiet) {
                updateState {
                    it.updateFileTransfer { fileTransfer ->
                        fileTransfer.copy(macOutboundStatus = "请先连接并配对 Mac")
                    }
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

internal interface MacOutboundFileClient {
    fun listMacOutboundFiles(
        host: String,
        port: Int,
        deviceToken: String,
    ): Result<List<MacOutboundFile>>

    fun downloadMacOutboundFile(
        host: String,
        port: Int,
        deviceToken: String,
        file: MacOutboundFile,
        save: (MacOutboundFileDownload) -> String,
    ): Result<MacOutboundFileDownloadResult>

    fun ackMacOutboundFile(
        host: String,
        port: Int,
        deviceToken: String,
        deviceId: String,
        fileId: String,
        savedPath: String,
    ): Result<Unit>
}

internal class RelayMacOutboundFileClient(private val relayApi: RelayApi) : MacOutboundFileClient {
    override fun listMacOutboundFiles(
        host: String,
        port: Int,
        deviceToken: String,
    ): Result<List<MacOutboundFile>> {
        return relayApi.listMacOutboundFiles(host, port, deviceToken)
    }

    override fun downloadMacOutboundFile(
        host: String,
        port: Int,
        deviceToken: String,
        file: MacOutboundFile,
        save: (MacOutboundFileDownload) -> String,
    ): Result<MacOutboundFileDownloadResult> {
        return relayApi.downloadMacOutboundFile(host, port, deviceToken, file, save)
    }

    override fun ackMacOutboundFile(
        host: String,
        port: Int,
        deviceToken: String,
        deviceId: String,
        fileId: String,
        savedPath: String,
    ): Result<Unit> {
        return relayApi.ackMacOutboundFile(host, port, deviceToken, deviceId, fileId, savedPath)
    }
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
