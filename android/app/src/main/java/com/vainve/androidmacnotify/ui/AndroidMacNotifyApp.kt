package com.vainve.androidmacnotify.ui

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.vainve.androidmacnotify.ui.discovery.DiscoveredMacDeviceUi
import com.vainve.androidmacnotify.ui.pairing.ConduitHomeScreen
import com.vainve.androidmacnotify.ui.pairing.PairingSetupScreen
import com.vainve.androidmacnotify.ui.pairing.SettingsScreen

@Composable
fun AndroidMacNotifyApp(
    uiState: PairingUiState,
    pendingShareIntent: Intent?,
    onPendingShareIntentConsumed: () -> Unit,
    onHandleShareIntent: (Intent) -> Unit,
    onPickFilesRequested: () -> Unit,
    onSendClipboardText: (String) -> Unit = {},
    onRetrySharedFileTransfer: () -> Unit,
    onCancelSharedFileTransfer: () -> Unit,
    onDismissCompletedSharedFileTransfer: (String?) -> Unit,
    onRefreshMacOutboundFiles: () -> Unit,
    onReceiveAllMacOutboundFiles: () -> Unit,
    onDismissMacOutboundStatus: () -> Unit = {},
    onHostChange: (String) -> Unit,
    onPortChange: (String) -> Unit,
    onDeviceDisplayNameChange: (String) -> Unit,
    onSaveDraft: () -> Unit,
    onRegister: () -> Unit,
    onSetRelayEnabled: (Boolean) -> Unit,
    onRefreshConnectionStatus: () -> Unit,
    onForgetMacRegistration: () -> Unit,
    onRefreshDiscovery: () -> Unit,
    onSelectDiscoveredDevice: (DiscoveredMacDeviceUi) -> Unit,
    onOpenNotificationAccess: () -> Unit,
    onRequestPostNotificationsPermission: () -> Unit,
    onOpenBatteryOptimizationSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showUnpairedManualSettings by remember { mutableStateOf(false) }

    LaunchedEffect(pendingShareIntent) {
        val intent = pendingShareIntent ?: return@LaunchedEffect
        onHandleShareIntent(intent)
        onPendingShareIntentConsumed()
    }

    LaunchedEffect(uiState.isPaired) {
        if (uiState.isPaired) {
            showUnpairedManualSettings = false
        }
    }

    BackHandler(enabled = !uiState.isPaired && showUnpairedManualSettings) {
        showUnpairedManualSettings = false
    }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = Color(0xFF0B0C0E),
    ) {
        when {
            uiState.isPaired -> {
                ConduitHomeScreen(
                    uiState = uiState,
                    onSetRelayEnabled = onSetRelayEnabled,
                    onRefreshConnectionStatus = onRefreshConnectionStatus,
                    onPickFilesRequested = onPickFilesRequested,
                    onSendClipboardText = onSendClipboardText,
                    onRetrySharedFileTransfer = onRetrySharedFileTransfer,
                    onCancelSharedFileTransfer = onCancelSharedFileTransfer,
                    onDismissCompletedSharedFileTransfer = onDismissCompletedSharedFileTransfer,
                    onRefreshMacOutboundFiles = onRefreshMacOutboundFiles,
                    onReceiveAllMacOutboundFiles = onReceiveAllMacOutboundFiles,
                    onDismissMacOutboundStatus = onDismissMacOutboundStatus,
                    onHostChange = onHostChange,
                    onPortChange = onPortChange,
                    onDeviceDisplayNameChange = onDeviceDisplayNameChange,
                    onSaveDraft = onSaveDraft,
                    onRegister = onRegister,
                    onForgetMacRegistration = onForgetMacRegistration,
                    onRefreshDiscovery = onRefreshDiscovery,
                    onSelectDiscoveredDevice = onSelectDiscoveredDevice,
                    onOpenNotificationAccess = onOpenNotificationAccess,
                    onRequestPostNotificationsPermission = onRequestPostNotificationsPermission,
                    onOpenBatteryOptimizationSettings = onOpenBatteryOptimizationSettings,
                )
            }

            showUnpairedManualSettings -> {
                SettingsScreen(
                    uiState = uiState,
                    onHostChange = onHostChange,
                    onPortChange = onPortChange,
                    onDeviceDisplayNameChange = onDeviceDisplayNameChange,
                    onSaveDraft = onSaveDraft,
                    onRegister = onRegister,
                    onForgetMacRegistration = onForgetMacRegistration,
                    onRefreshDiscovery = onRefreshDiscovery,
                    onSelectDiscoveredDevice = onSelectDiscoveredDevice,
                    onRefreshConnectionStatus = onRefreshConnectionStatus,
                    onOpenNotificationAccess = onOpenNotificationAccess,
                    onRequestPostNotificationsPermission = onRequestPostNotificationsPermission,
                    onOpenBatteryOptimizationSettings = onOpenBatteryOptimizationSettings,
                )
            }

            else -> {
                PairingSetupScreen(
                    uiState = uiState,
                    onRegister = onRegister,
                    onSetRelayEnabled = onSetRelayEnabled,
                    onRefreshConnectionStatus = onRefreshConnectionStatus,
                    onRefreshDiscovery = onRefreshDiscovery,
                    onSelectDiscoveredDevice = onSelectDiscoveredDevice,
                    onOpenSettings = { showUnpairedManualSettings = true },
                )
            }
        }
    }
}
