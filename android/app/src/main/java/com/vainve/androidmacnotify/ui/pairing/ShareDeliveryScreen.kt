package com.vainve.androidmacnotify.ui.pairing

import android.text.format.DateUtils
import android.text.format.Formatter
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vainve.androidmacnotify.data.SharedFileDeliveryRecord
import com.vainve.androidmacnotify.data.SharedFileDeliveryRecordStatus
import com.vainve.androidmacnotify.ui.PairingUiState
import com.vainve.androidmacnotify.ui.transfer.SharedFileDeliveryStage
import com.vainve.androidmacnotify.ui.transfer.SharedFileTransferUi
import com.vainve.androidmacnotify.ui.theme.RelayMono
import kotlinx.coroutines.delay

private const val SINGLE_FILE_COMPLETED_AUTO_DISMISS_MILLIS = 1_800L
private const val BATCH_COMPLETED_AUTO_DISMISS_MILLIS = 2_400L
private const val RECENT_FILE_DELIVERY_VISIBLE_LIMIT = 6

private enum class FileSurfaceMode {
    Send,
    Receive,
}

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
    onOpenDevices: () -> Unit,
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
                FileSurfaceMode.Send -> if (uiState.deviceToken.isNotBlank()) {
                    "发送到 ${uiState.fileTargetName()}"
                } else {
                    "选择 Mac 后开始发送"
                }
                FileSurfaceMode.Receive -> "待接收 ${uiState.fileTransfer.pendingMacOutboundFiles.size} 项"
            },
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
                onOpenDevices = onOpenDevices,
            )
            FileSurfaceMode.Receive -> FileReceiveSurface(
                uiState = uiState,
                onSetRelayEnabled = onSetRelayEnabled,
                onRefreshMacOutboundFiles = onRefreshMacOutboundFiles,
                onReceiveAllMacOutboundFiles = onReceiveAllMacOutboundFiles,
                onOpenDevices = onOpenDevices,
            )
        }
    }
}

@Composable
private fun FileModeSwitcher(
    selectedMode: FileSurfaceMode,
    onSelectMode: (FileSurfaceMode) -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp),
        shape = RoundedCornerShape(999.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.36f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            FileModeButton(
                label = "发送",
                selected = selectedMode == FileSurfaceMode.Send,
                onClick = { onSelectMode(FileSurfaceMode.Send) },
                modifier = Modifier.weight(1f),
            )
            FileModeButton(
                label = "接收",
                selected = selectedMode == FileSurfaceMode.Receive,
                onClick = { onSelectMode(FileSurfaceMode.Receive) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun FileModeButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .fillMaxSize()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(999.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.onSurface
        } else {
            MaterialTheme.colorScheme.surface
        },
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = RelayMono, fontSize = 10.sp),
                color = if (selected) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun FileScreenHeader(
    title: String,
    subtitle: String,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "‹",
                modifier = Modifier.offset(y = (-1).dp),
                style = MaterialTheme.typography.labelLarge.copy(fontFamily = RelayMono, fontSize = 14.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 17.sp, lineHeight = 22.sp),
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = RelayMono),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 1.dp),
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f),
        ) {}
    }
}

@Composable
private fun FileSendSurface(
    uiState: PairingUiState,
    transfer: SharedFileTransferUi?,
    onSetRelayEnabled: (Boolean) -> Unit,
    onPickFilesRequested: () -> Unit,
    onRetrySharedFileTransfer: () -> Unit,
    onRetrySharedFileDeliveryRecord: (String) -> Unit,
    onRemoveSharedFileDeliveryRecord: (String) -> Unit,
    onCancelSharedFileTransfer: () -> Unit,
    onOpenDevices: () -> Unit,
) {
    if (transfer == null) {
        FileDeliveryIdleContent(
            uiState = uiState,
            onSetRelayEnabled = onSetRelayEnabled,
            onPickFilesRequested = onPickFilesRequested,
            onRetrySharedFileDeliveryRecord = onRetrySharedFileDeliveryRecord,
            onRemoveSharedFileDeliveryRecord = onRemoveSharedFileDeliveryRecord,
            onOpenDevices = onOpenDevices,
        )
    } else {
        ShareDeliveryContent(
            uiState = uiState,
            transfer = transfer,
            onSetRelayEnabled = onSetRelayEnabled,
            onPickFilesRequested = onPickFilesRequested,
            onRetrySharedFileTransfer = onRetrySharedFileTransfer,
            onRetrySharedFileDeliveryRecord = onRetrySharedFileDeliveryRecord,
            onRemoveSharedFileDeliveryRecord = onRemoveSharedFileDeliveryRecord,
            onCancelSharedFileTransfer = onCancelSharedFileTransfer,
            onOpenDevices = onOpenDevices,
        )
    }
}

@Composable
private fun FileReceiveSurface(
    uiState: PairingUiState,
    onSetRelayEnabled: (Boolean) -> Unit,
    onRefreshMacOutboundFiles: () -> Unit,
    onReceiveAllMacOutboundFiles: () -> Unit,
    onOpenDevices: () -> Unit,
) {
    if (uiState.deviceToken.isBlank()) {
        DevicePagePromptCard(
            title = "还没有连接 Mac",
            message = "先在设备页连接一台 Mac，之后再回到这里接收文件。",
            actionText = "去设备页连接",
            onAction = onOpenDevices,
        )
        return
    }

    if (!uiState.relayEnabled) {
        Button(
            onClick = { onSetRelayEnabled(true) },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
        ) {
            Text("恢复接力")
        }
    }

    MacOutboundFilesSection(
        uiState = uiState,
        onRefresh = onRefreshMacOutboundFiles,
        onReceiveAll = onReceiveAllMacOutboundFiles,
        showHeader = false,
    )
}

@Composable
private fun ShareDeliveryContent(
    uiState: PairingUiState,
    transfer: SharedFileTransferUi,
    onSetRelayEnabled: (Boolean) -> Unit,
    onPickFilesRequested: () -> Unit,
    onRetrySharedFileTransfer: () -> Unit,
    onRetrySharedFileDeliveryRecord: (String) -> Unit,
    onRemoveSharedFileDeliveryRecord: (String) -> Unit,
    onCancelSharedFileTransfer: () -> Unit,
    onOpenDevices: () -> Unit,
) {
    val isReady = uiState.deviceToken.isNotBlank() && uiState.relayEnabled

    FileDropPanel(
        title = if (isReady) "点击选择文件" else "接力已暂停",
        subtitle = if (isReady) "系统分享也可发送" else "恢复后继续发送到 ${uiState.fileTargetName()}",
        enabled = isReady,
        onClick = onPickFilesRequested,
    )

    if (uiState.deviceToken.isBlank()) {
        DevicePagePromptCard(
            title = "还没有连接 Mac",
            message = "先到设备页选择或手动连接一台 Mac，之后再回到这里投递文件。",
            actionText = "去设备页连接",
            onAction = onOpenDevices,
        )
    } else if (!uiState.relayEnabled) {
        Button(
            onClick = { onSetRelayEnabled(true) },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
        ) {
            Text("恢复接力")
        }
    }

    FileSectionLabel("传输中")

    FileTransferStrip(
        transfer = transfer,
        onRetry = onRetrySharedFileTransfer,
        onCancel = onCancelSharedFileTransfer,
    )

    val visibleRecords = uiState.fileTransfer.recentSharedFileDeliveries
        .visibleOutsideCurrentTransfer(transfer)
    AttentionFileDeliveriesSection(
        records = visibleRecords.attentionFileDeliveryRecords(),
        onRetry = onRetrySharedFileDeliveryRecord,
        onRemove = onRemoveSharedFileDeliveryRecord,
    )
    RecentFileDeliveriesSection(records = visibleRecords.successfulFileDeliveryRecords())
}

@Composable
private fun FileDeliveryIdleContent(
    uiState: PairingUiState,
    onSetRelayEnabled: (Boolean) -> Unit,
    onPickFilesRequested: () -> Unit,
    onRetrySharedFileDeliveryRecord: (String) -> Unit,
    onRemoveSharedFileDeliveryRecord: (String) -> Unit,
    onOpenDevices: () -> Unit,
) {
    val isPaired = uiState.deviceToken.isNotBlank()
    val isReady = isPaired && uiState.relayEnabled

    FileDropPanel(
        title = when {
            isReady -> "点击选择文件"
            isPaired -> "接力已暂停"
            else -> "先连接一台 Mac"
        },
        subtitle = when {
            isReady -> "系统分享也可发送"
            isPaired -> "恢复后继续发送到 ${uiState.fileTargetName()}"
            else -> "连接并配对后开始发送。"
        },
        enabled = isReady,
        onClick = onPickFilesRequested,
    )

    if (!isPaired) {
        DevicePagePromptCard(
            title = "还没有连接 Mac",
            message = "先在设备页连接一台 Mac，再回到这里发送文件。",
            actionText = "去设备页连接",
            onAction = onOpenDevices,
        )
    }

    val records = uiState.fileTransfer.recentSharedFileDeliveries
    AttentionFileDeliveriesSection(
        records = records.attentionFileDeliveryRecords(),
        onRetry = onRetrySharedFileDeliveryRecord,
        onRemove = onRemoveSharedFileDeliveryRecord,
    )
    RecentFileDeliveriesSection(records = records.successfulFileDeliveryRecords())
}

@Composable
private fun MacOutboundFilesSection(
    uiState: PairingUiState,
    onRefresh: () -> Unit,
    onReceiveAll: () -> Unit,
    showHeader: Boolean = true,
) {
    val fileTransfer = uiState.fileTransfer
    val files = fileTransfer.pendingMacOutboundFiles
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.38f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (showHeader) {
                        FileSectionLabel("等待接收")
                    }
                    Text(
                        text = "等待接收",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "当前 Mac",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = RelayMono),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (files.isNotEmpty()) {
                    TextButton(
                        onClick = onReceiveAll,
                        enabled = !fileTransfer.isReceivingMacOutboundFile,
                    ) {
                        Text("全部保存", style = MaterialTheme.typography.labelMedium.copy(fontFamily = RelayMono))
                    }
                }
            }

            TextButton(
                onClick = onRefresh,
                enabled = !fileTransfer.isCheckingMacOutboundFiles && !fileTransfer.isReceivingMacOutboundFile,
            ) {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                )
                Text("刷新待接收", style = MaterialTheme.typography.labelSmall.copy(fontFamily = RelayMono))
            }

            fileTransfer.macOutboundStatus?.takeIf { it.isNotBlank() }?.let { status ->
                Text(
                    text = status,
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = RelayMono),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (files.isEmpty()) {
                Text(
                    text = "暂无待接收",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                    files.forEachIndexed { index, file ->
                        val sizeLabel = Formatter.formatFileSize(LocalContext.current, file.size)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Text(
                                text = "•",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary,
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = file.fileName,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = sizeLabel,
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = RelayMono),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        if (index != files.lastIndex) {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 1.dp),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                            ) {}
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FileSectionLabel(label: String) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelSmall.copy(fontFamily = RelayMono),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontWeight = FontWeight.Medium,
    )
}

@Composable
private fun FileSectionNote(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall.copy(fontFamily = RelayMono),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun DevicePagePromptCard(
    title: String,
    message: String,
    actionText: String,
    onAction: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Filled.Computer,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            FilledTonalButton(onClick = onAction) {
                Text(actionText)
            }
        }
    }
}

@Composable
private fun AttentionFileDeliveriesSection(
    records: List<SharedFileDeliveryRecord>,
    onRetry: (String) -> Unit,
    onRemove: (String) -> Unit,
) {
    if (records.isEmpty()) return
    val visibleRecords = records.take(RECENT_FILE_DELIVERY_VISIBLE_LIMIT)

    FileSectionLabel("需处理")

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        visibleRecords.forEach { record ->
            AttentionFileDeliveryRow(
                record = record,
                onRetry = { onRetry(record.recordId) },
                onRemove = { onRemove(record.recordId) },
            )
        }
    }
}

@Composable
private fun AttentionFileDeliveryRow(
    record: SharedFileDeliveryRecord,
    onRetry: () -> Unit,
    onRemove: () -> Unit,
) {
    val isFailed = record.status == SharedFileDeliveryRecordStatus.Failed
    val accentColor = if (isFailed) {
        MaterialTheme.colorScheme.error
    } else {
        MaterialTheme.colorScheme.tertiary
    }
    val backgroundColor = if (isFailed) {
        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.08f)
    } else {
        MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.08f)
    }
    val canRetryRecord = record.canRetry && record.sourceUris.isNotEmpty()

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = backgroundColor,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.34f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Text(
                    text = "•",
                    style = MaterialTheme.typography.bodySmall,
                    color = accentColor,
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = record.fileName,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = attentionFileMessage(record),
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = RelayMono),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = deliveryTimeLabel(record.finishedAt),
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = RelayMono),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    StatusPill(
                        text = if (isFailed) "失败" else "已取消",
                        color = accentColor,
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedButton(
                    onClick = onRetry,
                    enabled = canRetryRecord,
                    modifier = Modifier.heightIn(min = 40.dp),
                ) {
                    Text(
                        text = "重试",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = RelayMono),
                    )
                }
                TextButton(
                    onClick = onRemove,
                    modifier = Modifier.heightIn(min = 40.dp),
                ) {
                    Text(
                        text = "移除",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = RelayMono),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusPill(
    text: String,
    color: androidx.compose.ui.graphics.Color,
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = color.copy(alpha = 0.16f),
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = RelayMono),
            color = color,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

@Composable
private fun RecentFileDeliveriesSection(
    records: List<SharedFileDeliveryRecord>,
) {
    if (records.isEmpty()) return
    val visibleRecords = records.take(RECENT_FILE_DELIVERY_VISIBLE_LIMIT)

    FileSectionLabel("最近发送")

    Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
        visibleRecords.forEachIndexed { index, record ->
            RecentFileDeliveryRow(record = record)
            if (index != visibleRecords.lastIndex) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 1.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.32f),
                ) {}
            }
        }
    }
}

@Composable
private fun FileDropPanel(
    title: String,
    subtitle: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val outlineColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(118.dp)
                .drawBehind {
                    val stroke = 1.dp.toPx()
                    drawRoundRect(
                        color = outlineColor,
                        topLeft = Offset(stroke / 2, stroke / 2),
                        size = Size(size.width - stroke, size.height - stroke),
                        cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx()),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(
                            width = stroke,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f)),
                        ),
                    )
                }
                .padding(horizontal = 18.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterVertically),
        ) {
            Text(
                text = "⇡",
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = RelayMono, fontSize = 20.sp, lineHeight = 21.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = title,
                modifier = Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 18.sp, lineHeight = 22.sp),
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Text(
                text = subtitle,
                modifier = Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = RelayMono, fontSize = 10.sp, lineHeight = 14.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun FileTransferStrip(
    transfer: SharedFileTransferUi,
    onRetry: () -> Unit,
    onCancel: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.34f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.InsertDriveFile,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = transfer.fileName,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                transfer.sizeLabel?.let { sizeLabel ->
                    Text(
                    text = sizeLabel,
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = RelayMono),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            LinearProgressIndicator(
                progress = { ((transfer.progressPercent ?: 0).coerceIn(0, 100)) / 100f },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 2.dp),
                color = MaterialTheme.colorScheme.secondary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = transferStatusLabel(transfer),
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = RelayMono),
                    color = when (transfer.stage) {
                        SharedFileDeliveryStage.Success -> MaterialTheme.colorScheme.secondary
                        SharedFileDeliveryStage.Failed -> MaterialTheme.colorScheme.error
                        SharedFileDeliveryStage.Cancelled -> MaterialTheme.colorScheme.tertiary
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
                Text(
                    text = buildTransferMetaLabel(transfer),
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = RelayMono),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private fun buildTransferMetaLabel(transfer: SharedFileTransferUi): String {
    val percent = transfer.progressPercent?.let { "$it%" }
    val remaining = transfer.remainingSeconds?.takeIf { it > 0 }?.let { "约 ${it}s" }
    return listOfNotNull(percent, remaining).joinToString(" · ")
}

private fun transferStatusLabel(transfer: SharedFileTransferUi): String {
    return when (transfer.stage) {
        SharedFileDeliveryStage.Success -> "已发送到 ${transfer.targetName ?: "Mac"}"
        SharedFileDeliveryStage.Failed -> "发送失败"
        SharedFileDeliveryStage.Cancelled -> "已取消"
        SharedFileDeliveryStage.Cancelling -> "正在取消…"
        SharedFileDeliveryStage.Sending -> "传输中…"
        SharedFileDeliveryStage.Preparing -> "准备发送…"
        SharedFileDeliveryStage.ReadingConfig -> "读取配置…"
    }
}

@Composable
private fun RecentFileDeliveryRow(record: SharedFileDeliveryRecord) {
    val context = LocalContext.current
    val sizeLabel = record.totalBytes?.let { Formatter.formatFileSize(context, it) }
    val metaParts = listOfNotNull(
        if (record.fileCount > 1) {
            "${record.completedCount} / ${record.fileCount} 个"
        } else {
            sizeLabel ?: "1 个文件"
        },
        sizeLabel?.takeIf { record.fileCount > 1 },
        record.targetName,
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = "•",
            style = MaterialTheme.typography.bodySmall,
            color = deliveryStatusBulletColor(record.status),
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Text(
                    text = record.fileName,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = deliveryTimeLabel(record.finishedAt),
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = RelayMono),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            val subLine = when (record.status) {
                SharedFileDeliveryRecordStatus.Success -> metaParts.plus("已完成").joinToString(" · ")
                SharedFileDeliveryRecordStatus.Cancelled -> "已取消"
                SharedFileDeliveryRecordStatus.Failed -> record.message.ifBlank { "发送失败" }
            }
            Text(
                text = subLine,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = RelayMono),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun deliveryStatusBulletColor(status: SharedFileDeliveryRecordStatus) = when (status) {
    SharedFileDeliveryRecordStatus.Success -> MaterialTheme.colorScheme.secondary
    SharedFileDeliveryRecordStatus.Cancelled -> MaterialTheme.colorScheme.tertiary
    SharedFileDeliveryRecordStatus.Failed -> MaterialTheme.colorScheme.error
}

private fun deliveryTimeLabel(finishedAt: Long): String {
    if (finishedAt <= 0L) return "刚刚"
    return DateUtils.getRelativeTimeSpanString(
        finishedAt,
        System.currentTimeMillis(),
        DateUtils.MINUTE_IN_MILLIS,
    ).toString()
}

private fun attentionFileMessage(record: SharedFileDeliveryRecord): String {
    val fallback = when (record.status) {
        SharedFileDeliveryRecordStatus.Cancelled -> "已取消发送"
        SharedFileDeliveryRecordStatus.Failed -> "未完成发送"
        SharedFileDeliveryRecordStatus.Success -> "已完成"
    }
    return record.message.ifBlank { fallback }
}

private fun PairingUiState.fileTargetName(): String {
    return macDisplayName.ifBlank { "已配对 Mac" }
}

private fun List<SharedFileDeliveryRecord>.attentionFileDeliveryRecords(): List<SharedFileDeliveryRecord> {
    return filterNot { it.status == SharedFileDeliveryRecordStatus.Success }
}

private fun List<SharedFileDeliveryRecord>.successfulFileDeliveryRecords(): List<SharedFileDeliveryRecord> {
    return filter { it.status == SharedFileDeliveryRecordStatus.Success }
}

private fun List<SharedFileDeliveryRecord>.visibleOutsideCurrentTransfer(
    transfer: SharedFileTransferUi,
): List<SharedFileDeliveryRecord> {
    val activeRecordId = transfer.transferId
        ?.takeIf { transfer.stage == SharedFileDeliveryStage.Success }
        ?: return this
    return filterNot { it.recordId == activeRecordId }
}
