package com.vainve.androidmacnotify.ui.pairing

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vainve.androidmacnotify.ui.DiscoveryUiState
import com.vainve.androidmacnotify.ui.PairingUiState
import com.vainve.androidmacnotify.ui.discovery.DiscoveredMacDeviceUi
import com.vainve.androidmacnotify.ui.hasDraftAddress
import com.vainve.androidmacnotify.ui.isWaitingForMac
import com.vainve.androidmacnotify.ui.theme.AndroidMacNotifyTheme
import com.vainve.androidmacnotify.ui.theme.RelayGreen
import com.vainve.androidmacnotify.ui.theme.RelayPrimaryInk
import com.vainve.androidmacnotify.ui.theme.RelayTextPrimary

@Composable
fun PairingSetupScreen(
    uiState: PairingUiState,
    onRegister: () -> Unit,
    onRefreshDiscovery: () -> Unit,
    onSelectDiscoveredDevice: (DiscoveredMacDeviceUi) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ScreenColumn(modifier = modifier) {
        val isWaitingForMac = uiState.isWaitingForMac

        AppHeader(
            title = "连接 Mac",
            subtitle = "在同一 Wi-Fi 或个人热点中自动发现",
        )
        PairingHeroCard()
        DiscoverySection(
            uiState = uiState,
            onRefreshDiscovery = onRefreshDiscovery,
            onSelectDiscoveredDevice = onSelectDiscoveredDevice,
        )
        if (uiState.registration.status.isNotBlank()) {
            Text(
                text = uiState.registration.status,
                style = MaterialTheme.typography.bodySmall,
                color = RelayGreen,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
        PairingActionRow(
            uiState = uiState,
            isWaitingForMac = isWaitingForMac,
            onRegister = onRegister,
            onOpenSettings = onOpenSettings,
        )
    }
}

@Composable
private fun PairingHeroCard() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = Color.White.copy(alpha = 0.045f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.11f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 26.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            OpticalArcMark(modifier = Modifier.size(width = 112.dp, height = 44.dp))

            Text(
                text = "建立局域网光桥",
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = RelayTextPrimary,
            )
            Text(
                text = "选择附近的 Mac 发起连接请求，在 Mac 弹窗点「允许」即可自动接力验证码、文件与链接。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun OpticalArcMark(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val left = Offset(size.width * 0.16f, size.height * 0.66f)
        val right = Offset(size.width * 0.84f, size.height * 0.66f)
        val control = Offset(size.width * 0.50f, size.height * 0.06f)

        val arcPath = Path().apply {
            moveTo(left.x, left.y)
            quadraticTo(control.x, control.y, right.x, right.y)
        }
        drawPath(
            path = arcPath,
            brush = Brush.horizontalGradient(
                colors = listOf(
                    RelayTextPrimary.copy(alpha = 0.72f),
                    RelayGreen.copy(alpha = 0.95f),
                ),
                startX = left.x,
                endX = right.x,
            ),
            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
        )
        drawCircle(
            color = RelayTextPrimary,
            radius = 5.dp.toPx(),
            center = left,
        )
        drawCircle(
            color = RelayGreen.copy(alpha = 0.22f),
            radius = 10.dp.toPx(),
            center = right,
        )
        drawCircle(
            color = RelayGreen,
            radius = 5.dp.toPx(),
            center = right,
        )
    }
}

@Composable
private fun PairingActionRow(
    uiState: PairingUiState,
    isWaitingForMac: Boolean,
    onRegister: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val discoveredDevices = uiState.discovery.discoveredDevices
    val preferredDevice = discoveredDevices.firstOrNull {
        it.host == uiState.host && it.port.toString() == uiState.port
    } ?: discoveredDevices.firstOrNull { it.isCurrentTarget }
        ?: discoveredDevices.firstOrNull()
    val hasDraftAddress = uiState.hasDraftAddress
    val primaryLabel = when {
        isWaitingForMac -> "等待 Mac 确认..."
        preferredDevice != null && preferredDevice.isPaired -> "连接到 ${preferredDevice.macDisplayName}"
        preferredDevice != null -> "连接到 ${preferredDevice.macDisplayName}"
        hasDraftAddress -> "发起配对请求"
        else -> "请先选择一台 Mac"
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Button(
            onClick = onRegister,
            enabled = !isWaitingForMac && (preferredDevice != null || hasDraftAddress),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = RelayTextPrimary,
                contentColor = RelayPrimaryInk,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp),
        ) {
            Text(
                text = primaryLabel,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            )
        }
        OutlinedButton(
            onClick = onOpenSettings,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.Keyboard,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("手动输入地址")
        }
    }
}

@Preview(showBackground = true)
@Composable
fun PairingScreenPreview() {
    AndroidMacNotifyTheme(darkTheme = true) {
        PairingSetupScreen(
            uiState = PairingUiState(
                deviceId = "android-123456",
                deviceDisplayName = "Mate40",
                host = "192.168.43.158",
                port = "38471",
                pairingToken = "pair_abcdef",
                discovery = DiscoveryUiState(
                    discoveredDevices = listOf(
                        DiscoveredMacDeviceUi(
                            serviceName = "MacBook Air",
                            macDeviceId = "mac-1",
                            macDisplayName = "MacBook Air",
                            host = "192.168.43.158",
                            port = 38471,
                            isPaired = false,
                            isCurrentTarget = true,
                            status = "未配对，需要确认",
                        ),
                    ),
                ),
            ),
            onRegister = {},
            onRefreshDiscovery = {},
            onSelectDiscoveredDevice = {},
            onOpenSettings = {},
        )
    }
}
