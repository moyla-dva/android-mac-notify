package com.vainve.androidmacnotify.ui.pairing

import android.text.format.DateUtils
import android.text.format.Formatter
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vainve.androidmacnotify.data.SharedFileDeliveryRecord
import com.vainve.androidmacnotify.data.SharedFileDeliveryRecordStatus
import com.vainve.androidmacnotify.ui.theme.RelayMono
import com.vainve.androidmacnotify.ui.transfer.SharedFileDeliveryStage
import com.vainve.androidmacnotify.ui.transfer.SharedFileTransferUi

private const val RECENT_FILE_DELIVERY_VISIBLE_LIMIT = 6

@Composable
internal fun FileSectionLabel(label: String) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelSmall.copy(fontFamily = RelayMono),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontWeight = FontWeight.Medium,
    )
}

@Composable
internal fun AttentionFileDeliveriesSection(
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
    color: Color,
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
internal fun RecentFileDeliveriesSection(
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

internal fun List<SharedFileDeliveryRecord>.attentionFileDeliveryRecords(): List<SharedFileDeliveryRecord> {
    return filterNot { it.status == SharedFileDeliveryRecordStatus.Success }
}

internal fun List<SharedFileDeliveryRecord>.successfulFileDeliveryRecords(): List<SharedFileDeliveryRecord> {
    return filter { it.status == SharedFileDeliveryRecordStatus.Success }
}

internal fun List<SharedFileDeliveryRecord>.visibleOutsideCurrentTransfer(
    transfer: SharedFileTransferUi,
): List<SharedFileDeliveryRecord> {
    val activeRecordId = transfer.transferId
        ?.takeIf { transfer.stage == SharedFileDeliveryStage.Success }
        ?: return this
    return filterNot { it.recordId == activeRecordId }
}
