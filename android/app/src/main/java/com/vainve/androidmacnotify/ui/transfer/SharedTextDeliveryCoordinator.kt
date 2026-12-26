package com.vainve.androidmacnotify.ui.transfer

import android.content.Intent
import com.vainve.androidmacnotify.data.MacReachabilityStatus
import com.vainve.androidmacnotify.network.RelayApi
import com.vainve.androidmacnotify.network.SharedTextRelayPayload
import com.vainve.androidmacnotify.network.isMacReceiverPaused
import com.vainve.androidmacnotify.network.isPermanentRelayAuthFailure
import com.vainve.androidmacnotify.network.toRelayStatusMessage
import com.vainve.androidmacnotify.ui.PairingUiState
import com.vainve.androidmacnotify.ui.parsedPort
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

internal object SharedTextIntentExtractor {
    private val urlPattern = Regex(
        pattern = "(https?://\\S+|www\\.\\S+)",
        option = RegexOption.IGNORE_CASE,
    )

    fun extract(intent: Intent): String? {
        if (intent.action != Intent.ACTION_SEND) return null
        val text = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim()
        if (!text.isNullOrEmpty()) {
            return text
        }
        val clipText = intent.clipData
            ?.takeIf { it.itemCount > 0 }
            ?.getItemAt(0)
            ?.text
            ?.toString()
            ?.trim()
        return clipText?.takeIf { it.isNotEmpty() }
    }

    fun containsLink(text: String): Boolean = urlPattern.containsMatchIn(text)
}

internal class SharedTextDeliveryCoordinator(
    private val relayApi: RelayApi,
    private val scope: CoroutineScope,
    private val readState: () -> PairingUiState,
    private val updateState: ((PairingUiState) -> PairingUiState) -> Unit,
    private val targetName: (PairingUiState) -> String?,
    private val onMacReachabilityChanged: (MacReachabilityStatus, String?) -> Unit = { _, _ -> },
) {
    private var pendingText: String? = null
    private var lastFailedText: String? = null
    private var hasLoadedConfig = false

    fun markConfigLoaded() {
        hasLoadedConfig = true
        sendPendingTextIfReady()
    }

    fun clearLastFailedText() {
        lastFailedText = null
    }

    fun retryLastFailedText(): Boolean {
        val retryText = lastFailedText ?: return false
        lastFailedText = null
        handleSharedText(retryText)
        return true
    }

    fun handleSharedText(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        if (readState().fileTransfer.isSendingSharedFile) return

        lastFailedText = null
        pendingText = trimmed
        val label = if (SharedTextIntentExtractor.containsLink(trimmed)) "链接" else "文本"
        updateState { state ->
            state.updateFileTransfer { fileTransfer ->
                fileTransfer.copy(
                    sharedFileTransfer = SharedFileTransferUi(
                        fileName = "分享$label",
                        sizeLabel = "${trimmed.length} 字",
                        targetName = targetName(state),
                        stage = SharedFileDeliveryStage.ReadingConfig,
                        message = "正在准备发送$label...",
                        progressPercent = null,
                        canRetry = false,
                        canCancel = false,
                    ),
                    sharedFileStatus = "正在准备发送$label...",
                    isSendingSharedFile = false,
                )
            }
        }
        sendPendingTextIfReady()
    }

    private fun sendPendingTextIfReady() {
        if (!hasLoadedConfig) return
        val text = pendingText ?: return
        pendingText = null

        val state = readState()
        val label = if (SharedTextIntentExtractor.containsLink(text)) "链接" else "文本"
        val host = state.host.trim()
        val port = state.parsedPort
        val deviceToken = state.deviceToken.trim()
        val deviceId = state.deviceId.trim()

        if (!state.relayEnabled) {
            showFailure(label, "接力已暂停，请先恢复接力")
            return
        }
        if (host.isBlank() || port == null || deviceToken.isBlank() || deviceId.isBlank()) {
            showFailure(label, "请先连接并配对 Mac")
            return
        }

        val shareId = "share_text_${UUID.randomUUID().toString().replace("-", "")}"
        val payload = SharedTextRelayPayload(
            deviceId = deviceId,
            shareId = shareId,
            text = text,
            sharedAt = System.currentTimeMillis(),
        )

        updateState { current ->
            current.updateFileTransfer { fileTransfer ->
                fileTransfer.copy(
                    isSendingSharedFile = true,
                    sharedFileTransfer = SharedFileTransferUi(
                        fileName = "分享$label",
                        sizeLabel = "${text.length} 字",
                        targetName = targetName(current),
                        transferId = shareId,
                        stage = SharedFileDeliveryStage.Sending,
                        message = "正在发送${label}到 ${targetName(current) ?: "Mac"}...",
                        progressPercent = null,
                        canRetry = false,
                        canCancel = false,
                    ),
                    sharedFileStatus = "正在发送${label}...",
                )
            }
        }

        scope.launch {
            val result = withContext(Dispatchers.IO) {
                relayApi.sendSharedText(
                    host = host,
                    port = port,
                    deviceToken = deviceToken,
                    payload = payload,
                )
            }

            result.onSuccess {
                onMacReachabilityChanged(MacReachabilityStatus.Reachable, null)
                updateState { current ->
                    val target = targetName(current) ?: "Mac"
                    current.updateFileTransfer { fileTransfer ->
                        fileTransfer.copy(
                            isSendingSharedFile = false,
                            sharedFileTransfer = SharedFileTransferUi(
                                fileName = "分享$label",
                                sizeLabel = "${text.length} 字",
                                targetName = target,
                                transferId = shareId,
                                stage = SharedFileDeliveryStage.Success,
                                message = "已发送${label}到 $target，可在 Mac 菜单栏一键处理。",
                                progressPercent = 100,
                                canRetry = false,
                                canCancel = false,
                            ),
                            sharedFileStatus = "已发送${label}到 $target",
                        )
                    }
                }
            }.onFailure { error ->
                val reachability = when {
                    error.isPermanentRelayAuthFailure() -> MacReachabilityStatus.AuthFailed
                    error.isMacReceiverPaused() -> MacReachabilityStatus.MacPaused
                    else -> MacReachabilityStatus.Unreachable
                }
                val message = when (reachability) {
                    MacReachabilityStatus.AuthFailed -> "旧配对已失效，请重新连接 Mac"
                    MacReachabilityStatus.MacPaused -> "Mac 已暂停接收"
                    else -> error.toRelayStatusMessage("发送${label}失败")
                }
                onMacReachabilityChanged(reachability, message)
                lastFailedText = text
                showFailure(label, message, canRetry = reachability != MacReachabilityStatus.AuthFailed)
            }
        }
    }

    private fun showFailure(label: String, message: String, canRetry: Boolean = false) {
        val failureId = "share_text_err_${UUID.randomUUID().toString().replace("-", "")}"
        updateState { current ->
            current.updateFileTransfer { fileTransfer ->
                fileTransfer.copy(
                    isSendingSharedFile = false,
                    sharedFileTransfer = SharedFileTransferUi(
                        fileName = "分享$label",
                        sizeLabel = null,
                        targetName = targetName(current),
                        transferId = failureId,
                        stage = SharedFileDeliveryStage.Failed,
                        message = message,
                        progressPercent = null,
                        canRetry = canRetry,
                        canCancel = false,
                    ),
                    sharedFileStatus = message,
                )
            }
        }
    }
}
