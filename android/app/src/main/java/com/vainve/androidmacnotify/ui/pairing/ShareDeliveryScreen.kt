package com.vainve.androidmacnotify.ui.pairing

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.vainve.androidmacnotify.ui.PairingUiState
import com.vainve.androidmacnotify.ui.isPaired
import com.vainve.androidmacnotify.ui.transfer.SharedFileDeliveryStage
import kotlinx.coroutines.delay

private const val SINGLE_FILE_COMPLETED_AUTO_DISMISS_MILLIS = 1_800L
private const val BATCH_COMPLETED_AUTO_DISMISS_MILLIS = 2_400L

@Composable
fun ShareDeliveryScreen(
    uiState: PairingUiState,
    onSetRelayEnabled: (Boolean) -> Unit,
    onPickFilesRequested: () -> Unit,
    onRetrySharedFileTransfer: () -> Unit,
    onRetrySharedFileDeliveryRecord: (String) -> Unit,
    onRemoveSharedFileDeliveryRecord: (String) -> Unit,
    onCancelSharedFileTransfer: () -> Unit,
    onDismissCompletedSharedFileTransfer: (String?) -> Unit,
    onRefreshMacOutboundFiles: () -> Unit,
    onReceiveAllMacOutboundFiles: () -> Unit,
    onOpenSettings: () -> Unit,
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val fileTransfer = uiState.fileTransfer
    val shareTransfer = fileTransfer.sharedFileTransfer
    val transferId = shareTransfer?.transferId
    val batchTotalCount = shareTransfer?.batchTotalCount ?: 1
    var selectedMode by rememberSaveable {
        mutableStateOf(
            if (fileTransfer.pendingMacOutboundFiles.isNotEmpty() && shareTransfer == null) {
                FileSurfaceMode.Receive
            } else {
                FileSurfaceMode.Send
            }
        )
    }

    LaunchedEffect(shareTransfer?.stage, transferId, batchTotalCount) {
        if (shareTransfer?.stage == SharedFileDeliveryStage.Success) {
            val autoDismissDelay = if (batchTotalCount > 1) {
                BATCH_COMPLETED_AUTO_DISMISS_MILLIS
            } else {
                SINGLE_FILE_COMPLETED_AUTO_DISMISS_MILLIS
            }
            delay(autoDismissDelay)
            onDismissCompletedSharedFileTransfer(transferId)
        }
    }

    LaunchedEffect(shareTransfer?.transferId) {
        if (shareTransfer != null) {
            selectedMode = FileSurfaceMode.Send
        }
    }

    ScreenColumn(modifier = modifier) {
        FileScreenHeader(
            title = "文件",
            subtitle = when (selectedMode) {
                FileSurfaceMode.Send -> if (uiState.isPaired) {
                    "发送到 ${uiState.fileTargetName()}"
                } else {
                    "选择 Mac 后开始发送"
                }
                FileSurfaceMode.Receive -> "待接收 ${uiState.fileTransfer.pendingMacOutboundFiles.size} 项"
            },
            onBack = onBack,
        )

        FileModeSwitcher(
            selectedMode = selectedMode,
            onSelectMode = { selectedMode = it },
        )

        when (selectedMode) {
            FileSurfaceMode.Send -> FileSendSurface(
                uiState = uiState,
                transfer = shareTransfer,
                onSetRelayEnabled = onSetRelayEnabled,
                onPickFilesRequested = onPickFilesRequested,
                onRetrySharedFileTransfer = onRetrySharedFileTransfer,
                onRetrySharedFileDeliveryRecord = onRetrySharedFileDeliveryRecord,
                onRemoveSharedFileDeliveryRecord = onRemoveSharedFileDeliveryRecord,
                onCancelSharedFileTransfer = onCancelSharedFileTransfer,
                onOpenSettings = onOpenSettings,
            )
            FileSurfaceMode.Receive -> FileReceiveSurface(
                uiState = uiState,
                onSetRelayEnabled = onSetRelayEnabled,
                onRefreshMacOutboundFiles = onRefreshMacOutboundFiles,
                onReceiveAllMacOutboundFiles = onReceiveAllMacOutboundFiles,
                onOpenSettings = onOpenSettings,
            )
        }
    }
}
