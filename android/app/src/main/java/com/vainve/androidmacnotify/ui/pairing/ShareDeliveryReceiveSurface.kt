package com.vainve.androidmacnotify.ui.pairing

import android.text.format.Formatter
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vainve.androidmacnotify.ui.PairingUiState
import com.vainve.androidmacnotify.ui.isPaired
import com.vainve.androidmacnotify.ui.theme.RelayMono

@Composable
internal fun FileReceiveSurface(
    uiState: PairingUiState,
    onSetRelayEnabled: (Boolean) -> Unit,
    onRefreshMacOutboundFiles: () -> Unit,
    onReceiveAllMacOutboundFiles: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    if (!uiState.isPaired) {
        DevicePagePromptCard(
            title = "还没有连接 Mac",
            message = "先在设置页连接一台 Mac，之后再回到这里接收文件。",
            actionText = "去设置页连接",
            onAction = onOpenSettings,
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
