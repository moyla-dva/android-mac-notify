package com.vainve.androidmacnotify.ui.pairing

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vainve.androidmacnotify.ui.PairingUiState
import com.vainve.androidmacnotify.ui.discovery.DiscoveredMacDeviceUi
import com.vainve.androidmacnotify.ui.theme.RelayMono

@Composable
fun DeviceManagementScreen(
    uiState: PairingUiState,
    onHostChange: (String) -> Unit,
    onPortChange: (String) -> Unit,
    onDeviceDisplayNameChange: (String) -> Unit,
    onSaveDraft: () -> Unit,
    onRegister: () -> Unit,
    onForgetMacRegistration: () -> Unit,
    onRefreshDiscovery: () -> Unit,
    onSelectDiscoveredDevice: (DiscoveredMacDeviceUi) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isPaired = uiState.deviceToken.isNotBlank()
    val addressTextStyle = MaterialTheme.typography.titleMedium.copy(
        fontFamily = RelayMono,
        fontWeight = FontWeight.Medium,
    )

    ScreenColumn(modifier = modifier) {
        AppHeader(
            title = "设备",
            subtitle = "当前信任目标",
        )
        TrustSummaryCard(
            uiState = uiState,
            addressTextStyle = addressTextStyle,
        )

        DiscoverySection(
            uiState = uiState,
            onRefreshDiscovery = onRefreshDiscovery,
            onSelectDiscoveredDevice = onSelectDiscoveredDevice,
            hostTextStyle = addressTextStyle,
        )

        ManualAddressCard(
            uiState = uiState,
            onHostChange = onHostChange,
            onPortChange = onPortChange,
            onSaveDraft = onSaveDraft,
            onRegister = onRegister,
            onForgetMacRegistration = onForgetMacRegistration,
            isPaired = isPaired,
            addressTextStyle = addressTextStyle,
        )
    }
}

@Composable
private fun TrustSummaryCard(
    uiState: PairingUiState,
    addressTextStyle: TextStyle,
) {
    val isPaired = uiState.deviceToken.isNotBlank()
    val targetName = uiState.macDisplayName.ifBlank { uiState.host }.ifBlank { "待选择 Mac" }
    val subtitle = if (isPaired) {
        "当前目标"
    } else {
        "选择或填写地址"
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
            ) {
                Text(
                    text = "M",
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = targetName,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (isPaired && uiState.host.isNotBlank()) {
                        "${uiState.host}:${uiState.port}"
                    } else {
                        "等待选择"
                    },
                    style = addressTextStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            StatusBadge(
                label = if (isPaired) "已信任" else "未连接",
                isPositive = isPaired,
                isWarning = !isPaired,
            )
        }
    }
}

@Composable
private fun ManualAddressCard(
    uiState: PairingUiState,
    onHostChange: (String) -> Unit,
    onPortChange: (String) -> Unit,
    onSaveDraft: () -> Unit,
    onRegister: () -> Unit,
    onForgetMacRegistration: () -> Unit,
    isPaired: Boolean,
    addressTextStyle: TextStyle,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Filled.Keyboard,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "手动地址",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "找不到时填写",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = uiState.host,
                    onValueChange = onHostChange,
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    label = null,
                    textStyle = addressTextStyle,
                    placeholder = {
                        Text(
                            text = "192.168.43.158",
                            style = addressTextStyle,
                        )
                    },
                )
                OutlinedTextField(
                    value = uiState.port,
                    onValueChange = onPortChange,
                    modifier = Modifier.weight(0.42f),
                    singleLine = true,
                    label = null,
                    textStyle = addressTextStyle,
                    placeholder = {
                        Text(
                            text = "38471",
                            style = addressTextStyle,
                        )
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = {
                        onSaveDraft()
                        onRegister()
                    },
                    modifier = Modifier.heightIn(min = 46.dp),
                ) {
                    Text("保存地址")
                }
                if (isPaired) {
                    OutlinedButton(
                        onClick = onForgetMacRegistration,
                        modifier = Modifier.heightIn(min = 46.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.LinkOff,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Text("断开当前 Mac")
                    }
                }
            }
        }
    }
}
