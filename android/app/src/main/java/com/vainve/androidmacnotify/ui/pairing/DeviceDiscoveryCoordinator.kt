package com.vainve.androidmacnotify.ui.pairing

import android.content.Context
import com.vainve.androidmacnotify.data.AppConfigStore
import com.vainve.androidmacnotify.network.MacDiscoveryResult
import com.vainve.androidmacnotify.ui.PairingUiState
import com.vainve.androidmacnotify.ui.discovery.DiscoveredMacDeviceUi
import com.vainve.androidmacnotify.ui.discovery.MacDiscoveryCoordinator
import com.vainve.androidmacnotify.ui.isPaired
import com.vainve.androidmacnotify.ui.parsedPort
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

internal class DeviceDiscoveryCoordinator(
    context: Context,
    private val configStore: AppConfigStore,
    private val scope: CoroutineScope,
    private val readState: () -> PairingUiState,
    private val updateState: ((PairingUiState) -> PairingUiState) -> Unit,
    private val onVerifyExistingPairingOrRequestApproval: (DiscoveredMacDeviceUi) -> Unit,
    private val onRequestPairingApproval: (host: String, port: Int) -> Unit,
) {
    private val macDiscoveryCoordinator = MacDiscoveryCoordinator(context, scope)
    private var verifiedPairedMacDeviceId: String? = null
    private var verifyingPairedMacDeviceId: String? = null

    fun start(clearExisting: Boolean = false) {
        if (clearExisting) {
            macDiscoveryCoordinator.clear()
        }
        updateState {
            it.copy(
                discovery = it.discovery.copy(
                    isDiscovering = true,
                    status = "正在查找附近的 Mac...",
                    discoveredDevices = if (clearExisting) emptyList() else it.discovery.discoveredDevices,
                ),
            )
        }

        macDiscoveryCoordinator.start(
            onStatus = { status ->
                updateState {
                    it.copy(
                        discovery = it.discovery.copy(
                            status = status,
                            isDiscovering = status.contains("正在"),
                        )
                    )
                }
            },
            onDeviceListChanged = {
                updateDiscoveredDeviceList()
            },
            onDeviceResolved = { device ->
                autoConnectPairedDeviceIfNeeded(device)
            },
        )
    }

    fun refresh() {
        start(clearExisting = true)
    }

    fun stop() {
        macDiscoveryCoordinator.stop()
    }

    fun clearPairingVerificationState() {
        verifiedPairedMacDeviceId = null
        verifyingPairedMacDeviceId = null
    }

    fun markExistingPairingVerified(macDeviceId: String) {
        if (verifyingPairedMacDeviceId == macDeviceId) {
            verifyingPairedMacDeviceId = null
        }
        verifiedPairedMacDeviceId = macDeviceId
    }

    fun markExistingPairingVerificationFailed(macDeviceId: String) {
        if (verifyingPairedMacDeviceId == macDeviceId) {
            verifyingPairedMacDeviceId = null
        }
        if (verifiedPairedMacDeviceId == macDeviceId) {
            verifiedPairedMacDeviceId = null
        }
    }

    fun selectDiscoveredDevice(device: DiscoveredMacDeviceUi) {
        updateState {
            it.copy(
                host = device.host,
                port = device.port.toString(),
                registration = it.registration.copy(status = "已选择 ${device.macDisplayName}"),
            )
        }
    }

    fun updateDiscoveredDeviceList() {
        val snapshot = readState()
        val devices = macDiscoveryCoordinator.buildDeviceList(
            currentMacDeviceId = snapshot.macDeviceId,
            currentHost = snapshot.host,
            currentPort = snapshot.parsedPort,
            hasDeviceToken = snapshot.isPaired,
        )

        updateState {
            it.copy(
                discovery = it.discovery.copy(
                    discoveredDevices = devices,
                    status = if (devices.isEmpty()) {
                        it.discovery.status
                    } else {
                        "找到 ${devices.size} 台 Mac"
                    },
                    isDiscovering = false,
                ),
            )
        }
    }

    private fun autoConnectPairedDeviceIfNeeded(device: MacDiscoveryResult) {
        val snapshot = readState()
        val currentPort = snapshot.parsedPort
        val isPairedDevice = snapshot.isPaired &&
            snapshot.macDeviceId.isNotBlank() &&
            device.macDeviceId == snapshot.macDeviceId

        if (!isPairedDevice) return

        scope.launch {
            val storedConfig = configStore.configFlow.first()
            val existingFingerprint = storedConfig.tlsSha256Fingerprint?.trim()?.takeIf { it.isNotBlank() }
            if (existingFingerprint != null) {
                val candidateFingerprint = device.tlsSha256Fingerprint?.trim()?.takeIf { it.isNotBlank() }
                if (candidateFingerprint == null || !existingFingerprint.equals(candidateFingerprint, ignoreCase = true)) {
                    return@launch
                }
            }

            if (snapshot.host != device.host || currentPort != device.port) {
                updateState {
                    it.copy(
                        host = device.host,
                        port = device.port.toString(),
                        registration = it.registration.copy(status = "已自动连接到 ${device.macDisplayName}"),
                    )
                }
                updateDiscoveredDeviceList()

                configStore.updateConnectionFields(
                    host = device.host,
                    port = device.port,
                    pairingToken = snapshot.pairingToken,
                    deviceDisplayName = snapshot.deviceDisplayName,
                    tlsSha256Fingerprint = existingFingerprint,
                    clearTlsSha256Fingerprint = false,
                )
            }

            if (
                verifiedPairedMacDeviceId != device.macDeviceId &&
                verifyingPairedMacDeviceId != device.macDeviceId &&
                !snapshot.registration.isRegistering &&
                snapshot.registration.requestId.isBlank()
            ) {
                verifyingPairedMacDeviceId = device.macDeviceId
                onVerifyExistingPairingOrRequestApproval(
                    DiscoveredMacDeviceUi(
                        serviceName = device.serviceName,
                        macDeviceId = device.macDeviceId,
                        macDisplayName = device.macDisplayName,
                        host = device.host,
                        port = device.port,
                        isPaired = true,
                        isCurrentTarget = true,
                        status = "正在确认配对状态",
                        tlsSha256Fingerprint = existingFingerprint ?: device.tlsSha256Fingerprint,
                    )
                )
            }
        }
    }
}
