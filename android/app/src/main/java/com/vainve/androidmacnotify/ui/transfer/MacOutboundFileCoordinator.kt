package com.vainve.androidmacnotify.ui.transfer

import com.vainve.androidmacnotify.data.AppConfigStore
import com.vainve.androidmacnotify.data.LastSavedMacOutboundFile
import com.vainve.androidmacnotify.data.MacOutboundFileUi
import com.vainve.androidmacnotify.data.MacReachabilityStatus
import com.vainve.androidmacnotify.network.MacOutboundFile
import com.vainve.androidmacnotify.network.MacOutboundFileDownload
import com.vainve.androidmacnotify.network.MacOutboundFileDownloadResult
import com.vainve.androidmacnotify.network.RelayApi
import com.vainve.androidmacnotify.network.isMacReceiverPaused
import com.vainve.androidmacnotify.network.isPermanentRelayAuthFailure
import com.vainve.androidmacnotify.network.toRelayStatusMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext

internal class MacOutboundFileCoordinator(
    private val client: MacOutboundFileClient,
    private val saveDownloadedFile: (MacOutboundFileDownload) -> String,
    private val configStore: AppConfigStore,
    private val cacheDir: java.io.File,
    private val scope: CoroutineScope,
    private val savedStatusAutoClearDelayMillis: Long? = DEFAULT_SAVED_STATUS_AUTO_CLEAR_MILLIS,
    private val latestSavedFileMetadata: () -> SavedMacOutboundFile? = { null },
) {
    private companion object {
        const val DEFAULT_SAVED_STATUS_AUTO_CLEAR_MILLIS = 6_000L
    }

    private val transferMutex = Mutex()
    private var autoClearStatusJob: Job? = null

    fun refresh() {
        scope.launch {
            syncOnce(
                receiveAutomatically = false,
                showChecking = true,
                quietWhenUnavailable = false,
            )
        }
    }

    fun dismissStatus() {
        autoClearStatusJob?.cancel()
        autoClearStatusJob = null
        scope.launch {
            configStore.updateMacOutboundFileTransferState(clearStatus = true)
        }
    }

    internal suspend fun syncOnce(
        receiveAutomatically: Boolean,
        showChecking: Boolean,
        quietWhenUnavailable: Boolean,
    ) {
        if (!transferMutex.tryLock()) {
            return
        }
        try {
            val currentConfig = configStore.configFlow.first()
            val target = currentTargetOrFail(quiet = quietWhenUnavailable) ?: return
            val existingStatus = currentConfig.macOutboundStatus
            val hasSavedConfirmation = existingStatus != null &&
                (existingStatus.startsWith("已保存") || existingStatus.startsWith("已自动保存"))
            if (showChecking) {
                configStore.updateMacOutboundFileTransferState(
                    isChecking = true,
                    status = if (hasSavedConfirmation) existingStatus else "检查中",
                )
            }

            val result = withContext(Dispatchers.IO) {
                client.listMacOutboundFiles(
                    host = target.host,
                    port = target.port,
                    deviceToken = target.deviceToken,
                )
            }

            result.onSuccess { files ->
                configStore.updateMacReachability(MacReachabilityStatus.Reachable, null)
                val pendingFilesUi = files.map { file -> file.toUi() }
                configStore.updateMacOutboundFileTransferState(
                    pendingFiles = pendingFilesUi,
                    isChecking = false,
                    status = when {
                        pendingFilesUi.isNotEmpty() -> "待接收 ${pendingFilesUi.size} 项"
                        hasSavedConfirmation -> existingStatus
                        else -> "暂无待接收"
                    },
                )
                if (receiveAutomatically && files.isNotEmpty()) {
                    receiveFilesLocked(target = target, files = files, automatic = true)
                }
            }.onFailure { error ->
                val message = error.toRelayStatusMessage("无法检查 Mac 文件")
                recordMacFailure(error, "无法连接到 Mac")
                if (!quietWhenUnavailable) {
                    configStore.updateMacOutboundFileTransferState(
                        isChecking = false,
                        status = message
                    )
                } else if (showChecking) {
                    configStore.updateMacOutboundFileTransferState(isChecking = false)
                }
            }
        } finally {
            if (showChecking) {
                withContext(NonCancellable) {
                    configStore.updateMacOutboundFileTransferState(isChecking = false)
                }
            }
            transferMutex.unlock()
        }
    }

    fun receiveAll() {
        scope.launch {
            if (!transferMutex.tryLock()) {
                return@launch
            }
            try {
                val target = currentTargetOrFail(quiet = false) ?: return@launch
                val currentConfig = configStore.configFlow.first()
                val files = currentConfig.pendingMacOutboundFiles.map { it.toNetwork() }
                if (files.isEmpty()) {
                    configStore.updateMacOutboundFileTransferState(
                        status = "暂无待接收"
                    )
                    return@launch
                }
                receiveFilesLocked(target = target, files = files, automatic = false)
            } finally {
                transferMutex.unlock()
            }
        }
    }

    private suspend fun receiveFilesLocked(
        target: MacOutboundRelayTarget,
        files: List<MacOutboundFile>,
        automatic: Boolean,
    ) {
        autoClearStatusJob?.cancel()
        autoClearStatusJob = null
        configStore.updateMacOutboundFileTransferState(
            isReceiving = true,
            status = if (automatic) {
                "自动接收中 ${files.size} 项"
            } else {
                "接收中 ${files.size} 项"
            }
        )

        var completedCount = 0
        var lastCompletedFileName: String? = null
        var lastError: String? = null
        val remaining = files.toMutableList()

        try {
            for (file in files) {
                var progressJob: Job? = null
                val downloadResult = withContext(Dispatchers.IO) {
                    client.downloadMacOutboundFile(
                        host = target.host,
                        port = target.port,
                        deviceToken = target.deviceToken,
                        file = file,
                        cacheDir = cacheDir,
                        progressCallback = { bytes, total ->
                            val percent = if (total > 0L) (bytes * 100 / total).toInt() else 0
                            progressJob?.cancel()
                            progressJob = scope.launch {
                                configStore.updateMacOutboundFileTransferState(
                                    status = "正在下载: ${file.fileName} ($percent%)"
                                )
                            }
                        },
                        save = saveDownloadedFile,
                    )
                }
                progressJob?.cancelAndJoin()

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

                configStore.updateMacReachability(MacReachabilityStatus.Reachable, null)
                completedCount += 1
                lastCompletedFileName = file.fileName
                remaining.removeAll { it.id == file.id }
                configStore.updateMacOutboundFileTransferState(
                    pendingFiles = remaining.map { remainingFile -> remainingFile.toUi() },
                    status = "已保存 $completedCount / ${files.size}"
                )
            }
        } finally {
            val finalStatus = lastError ?: when {
                completedCount == 1 && !lastCompletedFileName.isNullOrBlank() ->
                    "已保存 $lastCompletedFileName"
                completedCount > 0 && automatic ->
                    "已自动保存 $completedCount 项"
                completedCount > 0 ->
                    "已保存 $completedCount 项"
                else -> null
            }

            val savedSummary = if (completedCount > 0) {
                val metadata = if (completedCount == 1) latestSavedFileMetadata() else null
                LastSavedMacOutboundFile(
                    fileName = metadata?.fileName ?: lastCompletedFileName ?: "$completedCount 项文件",
                    contentUri = if (completedCount == 1) metadata?.contentUri?.toString() else null,
                    mimeType = if (completedCount == 1) metadata?.mimeType else null,
                    savedAt = System.currentTimeMillis(),
                    savedCount = completedCount,
                )
            } else {
                null
            }

            withContext(NonCancellable) {
                configStore.updateMacOutboundFileTransferState(
                    isReceiving = false,
                    status = finalStatus,
                    lastSavedFile = savedSummary,
                )
            }

            if (lastError == null && completedCount > 0 && finalStatus != null) {
                scheduleSavedStatusAutoClear(expectedStatus = finalStatus)
            }
        }
    }

    private fun scheduleSavedStatusAutoClear(expectedStatus: String) {
        val delayMillis = savedStatusAutoClearDelayMillis ?: return
        autoClearStatusJob?.cancel()
        autoClearStatusJob = scope.launch {
            delay(delayMillis)
            val latestConfig = configStore.configFlow.first()
            if (!latestConfig.isReceivingMacOutboundFile &&
                latestConfig.pendingMacOutboundFiles.isEmpty() &&
                latestConfig.macOutboundStatus == expectedStatus
            ) {
                configStore.updateMacOutboundFileTransferState(clearStatus = true)
            }
        }
    }

    private suspend fun currentTargetOrFail(quiet: Boolean): MacOutboundRelayTarget? {
        val config = configStore.configFlow.first()
        val host = config.host.takeIf { it.isNotBlank() }
        val port = config.port
        val deviceToken = config.deviceToken?.takeIf { it.isNotBlank() }
        val deviceId = config.deviceId.takeIf { it.isNotBlank() }

        if (!config.relayEnabled) {
            if (!quiet) {
                configStore.updateMacOutboundFileTransferState(
                    status = "接力已暂停"
                )
            }
            return null
        }
        if (host == null || deviceToken == null || deviceId == null) {
            if (!quiet) {
                configStore.updateMacOutboundFileTransferState(
                    status = "请先连接并配对 Mac"
                )
            }
            return null
        }
        return MacOutboundRelayTarget(host, port, deviceToken, deviceId)
    }

    private suspend fun recordMacFailure(error: Throwable?, defaultMessage: String) {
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
        configStore.updateMacReachability(status, message)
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
        cacheDir: java.io.File,
        progressCallback: (bytesDownloaded: Long, totalBytes: Long) -> Unit,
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
        cacheDir: java.io.File,
        progressCallback: (bytesDownloaded: Long, totalBytes: Long) -> Unit,
        save: (MacOutboundFileDownload) -> String,
    ): Result<MacOutboundFileDownloadResult> {
        return relayApi.downloadMacOutboundFile(host, port, deviceToken, file, cacheDir, progressCallback, save)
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
