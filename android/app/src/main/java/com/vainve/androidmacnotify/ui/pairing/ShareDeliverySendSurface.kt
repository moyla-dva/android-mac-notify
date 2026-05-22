package com.vainve.androidmacnotify.ui.pairing

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vainve.androidmacnotify.ui.PairingUiState
import com.vainve.androidmacnotify.ui.displayTargetName
import com.vainve.androidmacnotify.ui.isPaired
import com.vainve.androidmacnotify.ui.theme.RelayMono
import com.vainve.androidmacnotify.ui.transfer.SharedFileDeliveryStage
import com.vainve.androidmacnotify.ui.transfer.SharedFileTransferUi

@Composable
internal fun FileSendSurface(
    uiState: PairingUiState,
    transfer: SharedFileTransferUi?,
    onSetRelayEnabled: (Boolean) -> Unit,
    onPickFilesRequested: () -> Unit,
    onRetrySharedFileTransfer: () -> Unit,
    onRetrySharedFileDeliveryRecord: (String) -> Unit,
    onRemoveSharedFileDeliveryRecord: (String) -> Unit,
    onCancelSharedFileTransfer: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    if (transfer == null) {
        FileDeliveryIdleContent(
            uiState = uiState,
            onPickFilesRequested = onPickFilesRequested,
            onRetrySharedFileDeliveryRecord = onRetrySharedFileDeliveryRecord,
            onRemoveSharedFileDeliveryRecord = onRemoveSharedFileDeliveryRecord,
            onOpenSettings = onOpenSettings,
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
            onOpenSettings = onOpenSettings,
        )
    }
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
    onOpenSettings: () -> Unit,
) {
    val isReady = uiState.isPaired && uiState.relayEnabled

    FileDropPanel(
        title = if (isReady) "点击选择文件" else "接力已暂停",
        subtitle = if (isReady) "系统分享也可发送" else "恢复后继续发送到 ${uiState.fileTargetName()}",
        enabled = isReady,
        onClick = onPickFilesRequested,
    )

    if (!uiState.isPaired) {
        DevicePagePromptCard(
            title = "还没有连接 Mac",
            message = "先到设置页选择或手动连接一台 Mac，之后再回到这里投递文件。",
            actionText = "去设置页连接",
            onAction = onOpenSettings,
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
    onPickFilesRequested: () -> Unit,
    onRetrySharedFileDeliveryRecord: (String) -> Unit,
    onRemoveSharedFileDeliveryRecord: (String) -> Unit,
    onOpenSettings: () -> Unit,
) {
    val isPaired = uiState.isPaired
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
            message = "先在设置页连接一台 Mac，再回到这里发送文件。",
            actionText = "去设置页连接",
            onAction = onOpenSettings,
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
                        style = Stroke(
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
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = RelayMono,
                    fontSize = 20.sp,
                    lineHeight = 21.sp,
                ),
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
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = RelayMono,
                    fontSize = 10.sp,
                    lineHeight = 14.sp,
                ),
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

internal fun PairingUiState.fileTargetName(): String {
    return displayTargetName("已配对 Mac")
}
