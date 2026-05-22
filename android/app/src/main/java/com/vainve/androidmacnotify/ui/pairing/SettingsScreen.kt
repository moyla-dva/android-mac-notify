package com.vainve.androidmacnotify.ui.pairing

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import com.vainve.androidmacnotify.ui.PairingUiState
import com.vainve.androidmacnotify.ui.discovery.DiscoveredMacDeviceUi
import com.vainve.androidmacnotify.ui.displayTargetName
import com.vainve.androidmacnotify.ui.isPaired
import com.vainve.androidmacnotify.ui.theme.RelayMono

@Composable
fun SettingsScreen(
    uiState: PairingUiState,
    onHostChange: (String) -> Unit,
    onPortChange: (String) -> Unit,
    onDeviceDisplayNameChange: (String) -> Unit,
    onSaveDraft: () -> Unit,
    onRegister: () -> Unit,
    onForgetMacRegistration: () -> Unit,
    onRefreshDiscovery: () -> Unit,
    onSelectDiscoveredDevice: (DiscoveredMacDeviceUi) -> Unit,
    onRefreshConnectionStatus: (() -> Unit)? = null,
    onOpenNotificationAccess: () -> Unit,
    onRequestPostNotificationsPermission: () -> Unit,
    onOpenBatteryOptimizationSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val addressTextStyle = MaterialTheme.typography.bodyMedium.copy(
        fontFamily = RelayMono,
        fontWeight = FontWeight.Medium,
    )

    ScreenColumn(modifier = modifier) {
        AppHeader(
            title = "设置与管理",
            subtitle = "管理受信任的 Mac、网段扫描及后台系统配置",
        )

        TrustStatusCard(
            uiState = uiState,
            addressTextStyle = addressTextStyle,
            onRefreshConnectionStatus = onRefreshConnectionStatus,
        )

        ReliabilitySettingsSection(
            uiState = uiState,
            onOpenNotificationAccess = onOpenNotificationAccess,
            onRequestPostNotificationsPermission = onRequestPostNotificationsPermission,
            onOpenBatteryOptimizationSettings = onOpenBatteryOptimizationSettings,
        )

        LocalDeviceNameCard(
            uiState = uiState,
            onDeviceDisplayNameChange = onDeviceDisplayNameChange,
            onSaveDraft = onSaveDraft,
        )

        PairingTargetSelectionSection(
            uiState = uiState,
            onHostChange = onHostChange,
            onPortChange = onPortChange,
            onSaveDraft = onSaveDraft,
            onRegister = onRegister,
            onRefreshDiscovery = onRefreshDiscovery,
            onSelectDiscoveredDevice = onSelectDiscoveredDevice,
            addressTextStyle = addressTextStyle,
        )

        if (uiState.isPaired) {
            DangerZoneCard(
                macDisplayName = uiState.displayTargetName("受信任 Mac"),
                onForgetMacRegistration = onForgetMacRegistration,
            )
        }
    }
}
