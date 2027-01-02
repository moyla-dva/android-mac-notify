package com.vainve.androidmacnotify.ui.transfer

import com.vainve.androidmacnotify.data.LastSavedMacOutboundFile
import com.vainve.androidmacnotify.data.MacOutboundFileUi
import com.vainve.androidmacnotify.data.SharedFileDeliveryRecord
import com.vainve.androidmacnotify.ui.PairingUiState

data class FileTransferUiState(
    val sharedFileTransfer: SharedFileTransferUi? = null,
    val sharedFileStatus: String? = null,
    val isSendingSharedFile: Boolean = false,
    val pendingMacOutboundFiles: List<MacOutboundFileUi> = emptyList(),
    val isCheckingMacOutboundFiles: Boolean = false,
    val isReceivingMacOutboundFile: Boolean = false,
    val macOutboundStatus: String? = null,
    val lastSavedMacOutboundFile: LastSavedMacOutboundFile? = null,
    val recentSharedFileDeliveries: List<SharedFileDeliveryRecord> = emptyList(),
)

internal fun PairingUiState.updateFileTransfer(
    transform: (FileTransferUiState) -> FileTransferUiState,
): PairingUiState {
    return copy(fileTransfer = transform(fileTransfer))
}
