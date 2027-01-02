package com.vainve.androidmacnotify.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.vainve.androidmacnotify.data.AppConfig
import com.vainve.androidmacnotify.data.AppConfigStore
import com.vainve.androidmacnotify.data.MacReachabilityStatus
import com.vainve.androidmacnotify.data.SharedFileDeliveryRecord
import com.vainve.androidmacnotify.network.PairRegistrationResult
import com.vainve.androidmacnotify.network.PairingApi
import com.vainve.androidmacnotify.network.RelayApi
import com.vainve.androidmacnotify.ui.discovery.DiscoveredMacDeviceUi
import com.vainve.androidmacnotify.ui.pairing.DeviceDiscoveryCoordinator
import com.vainve.androidmacnotify.ui.pairing.MacReachabilityRefreshCoordinator
import com.vainve.androidmacnotify.ui.pairing.PairingRegistrationCoordinator
import com.vainve.androidmacnotify.ui.pairing.RelayStateCoordinator
import com.vainve.androidmacnotify.ui.pairing.SystemReliabilityCoordinator
import com.vainve.androidmacnotify.ui.pairing.SystemReliabilityStatus
import com.vainve.androidmacnotify.ui.transfer.MacOutboundFileCoordinator
import com.vainve.androidmacnotify.ui.transfer.MacOutboundFileReceiver
import com.vainve.androidmacnotify.ui.transfer.RelayMacOutboundFileClient
import com.vainve.androidmacnotify.ui.transfer.SharedFileDeliveryCoordinator
import com.vainve.androidmacnotify.ui.transfer.SharedFileTransferManager
import com.vainve.androidmacnotify.ui.transfer.SharedTextDeliveryCoordinator
import com.vainve.androidmacnotify.ui.transfer.SharedTextIntentExtractor
import com.vainve.androidmacnotify.ui.transfer.updateFileTransfer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class PairingViewModel(application: Application) : AndroidViewModel(application) {
    private val configStore = AppConfigStore(application)
    private val systemReliabilityCoordinator = SystemReliabilityCoordinator(application)
    private val relayApi = RelayApi(configStore)
    private lateinit var deviceDiscoveryCoordinator: DeviceDiscoveryCoordinator

    private val _uiState = MutableStateFlow(PairingUiState())
    val uiState: StateFlow<PairingUiState> = _uiState.asStateFlow()
    private val relayStateCoordinator = RelayStateCoordinator(
        relayApi = relayApi,
        configStore = configStore,
        scope = viewModelScope,
        readState = { _uiState.value },
        updateState = ::updateUiState,
    )
    private val macReachabilityRefreshCoordinator = MacReachabilityRefreshCoordinator(
        relayApi = relayApi,
        configStore = configStore,
        scope = viewModelScope,
        readState = { _uiState.value },
    )
    private val sharedFileDeliveryCoordinator = SharedFileDeliveryCoordinator(
        transferManager = SharedFileTransferManager(application, relayApi),
        scope = viewModelScope,
        readState = { _uiState.value },
        updateState = ::updateUiState,
        targetName = ::targetName,
        onRecordDelivery = ::recordSharedFileDelivery,
        onMacReachabilityChanged = ::recordMacReachability,
    )
    private val sharedTextDeliveryCoordinator = SharedTextDeliveryCoordinator(
        relayApi = relayApi,
        scope = viewModelScope,
        readState = { _uiState.value },
        updateState = ::updateUiState,
        targetName = ::targetName,
        onMacReachabilityChanged = ::recordMacReachability,
    )
    private val latestSavedMacFileRef =
        java.util.concurrent.atomic.AtomicReference<com.vainve.androidmacnotify.ui.transfer.SavedMacOutboundFile?>(null)
    private val macOutboundFileCoordinator = MacOutboundFileCoordinator(
        client = RelayMacOutboundFileClient(relayApi),
        saveDownloadedFile = MacOutboundFileReceiver(
            context = application,
            onFileSaved = { saved ->
                latestSavedMacFileRef.set(saved)
                com.vainve.androidmacnotify.notify.MacReceivedItemNotifier.notifyFileReceived(application, saved)
            },
        )::save,
        configStore = configStore,
        cacheDir = application.cacheDir,
        scope = viewModelScope,
        latestSavedFileMetadata = latestSavedMacFileRef::get,
    )
    private val pairingRegistrationCoordinator = PairingRegistrationCoordinator(
        pairingApi = PairingApi(),
        configStore = configStore,
        scope = viewModelScope,
        readState = { _uiState.value },
        updateState = ::updateUiState,
        onRegistrationApplied = ::applyRegistration,
        onExistingPairingVerified = { macDeviceId ->
            deviceDiscoveryCoordinator.markExistingPairingVerified(macDeviceId)
        },
        onExistingPairingVerificationFailed = { macDeviceId ->
            deviceDiscoveryCoordinator.markExistingPairingVerificationFailed(macDeviceId)
        },
    )

    init {
        deviceDiscoveryCoordinator = DeviceDiscoveryCoordinator(
            context = application.applicationContext,
            configStore = configStore,
            scope = viewModelScope,
            readState = { _uiState.value },
            updateState = ::updateUiState,
            onVerifyExistingPairingOrRequestApproval = pairingRegistrationCoordinator::verifyExistingPairingOrRequestApproval,
            onRequestPairingApproval = pairingRegistrationCoordinator::requestPairingApproval,
        )
        viewModelScope.launch {
            configStore.initializeIfNeeded()
            refreshSystemReliabilityStatus()
            deviceDiscoveryCoordinator.start()
            configStore.configFlow.collect(::syncFromConfig)
        }
        viewModelScope.launch {
            configStore.sharedFileDeliveryRecordsFlow.collect { records ->
                _uiState.update {
                    it.updateFileTransfer { fileTransfer ->
                        fileTransfer.copy(recentSharedFileDeliveries = records)
                    }
                }
            }
        }
        viewModelScope.launch {
            configStore.relayActivityRecordsFlow.collect { records ->
                _uiState.update {
                    it.copy(recentRelayActivities = records)
                }
            }
        }
    }

    private fun updateUiState(transform: (PairingUiState) -> PairingUiState) {
        _uiState.update(transform)
    }

    fun updateHost(value: String) {
        _uiState.update { it.copy(host = value) }
    }

    fun updatePort(value: String) {
        _uiState.update { it.copy(port = value) }
    }

    fun updateDeviceDisplayName(value: String) {
        _uiState.update { it.copy(deviceDisplayName = value) }
    }

    fun saveDraft() {
        viewModelScope.launch {
            val snapshot = _uiState.value
            val port = snapshot.parsedPort ?: 38471
            configStore.updateConnectionFields(
                host = snapshot.host,
                port = port,
                pairingToken = snapshot.pairingToken,
                deviceDisplayName = snapshot.deviceDisplayName,
            )
            _uiState.update {
                it.copy(registration = it.registration.copy(status = "配置已保存"))
            }
        }
    }

    fun setRelayEnabled(enabled: Boolean) {
        relayStateCoordinator.setRelayEnabled(enabled)
    }

    fun forgetMacRegistration() {
        viewModelScope.launch {
            relayStateCoordinator.notifyMacBeforeForget(_uiState.value)
            configStore.forgetMacRegistration()
            deviceDiscoveryCoordinator.clearPairingVerificationState()
            _uiState.update {
                it.copy(
                    host = "",
                    port = "38471",
                    deviceToken = "",
                    macDeviceId = "",
                    macDisplayName = "",
                    relayEnabled = true,
                    macReachabilityStatus = MacReachabilityStatus.Unknown,
                    macReachabilityCheckedAt = 0L,
                    macReachabilityMessage = null,
                    registration = PairingRegistrationUiState(status = "已忘记这台 Mac"),
                )
            }
            deviceDiscoveryCoordinator.updateDiscoveredDeviceList()
        }
    }

    fun refreshDiscovery() {
        deviceDiscoveryCoordinator.refresh()
    }

    fun selectDiscoveredDevice(device: DiscoveredMacDeviceUi) {
        deviceDiscoveryCoordinator.selectDiscoveredDevice(device)
    }

    fun registerWithMac() {
        val snapshot = _uiState.value
        val port = snapshot.parsedPort
        if (snapshot.host.isBlank() || port == null) {
            _uiState.update {
                it.copy(
                    registration = it.registration.copy(
                        status = "请先选择附近的 Mac，或手动填写 Mac 地址和端口",
                    )
                )
            }
            return
        }

        val selectedDiscoveredDevice = snapshot.discovery.discoveredDevices.firstOrNull {
            it.host == snapshot.host.trim() && it.port == port
        }

        if (selectedDiscoveredDevice?.isPaired == true) {
            pairingRegistrationCoordinator.verifyExistingPairingOrRequestApproval(selectedDiscoveredDevice)
        } else {
            pairingRegistrationCoordinator.requestPairingApproval(host = snapshot.host.trim(), port = port)
        }
    }

    fun notificationAccessIntent(): Intent {
        return systemReliabilityCoordinator.notificationAccessIntent()
    }

    fun batteryOptimizationIntent(): Intent {
        return systemReliabilityCoordinator.batteryOptimizationIntent()
    }

    fun refreshSystemReliabilityStatus() {
        val status = systemReliabilityCoordinator.currentStatus()
        _uiState.update {
            it.copy(systemReliability = status.toUiState())
        }
    }

    fun refreshConnectionStatus(force: Boolean = false) {
        macReachabilityRefreshCoordinator.refresh(force)
    }

    fun handleShareIntent(intent: Intent) {
        val hasStreamFiles = intent.hasExtra(Intent.EXTRA_STREAM) ||
            (intent.clipData?.let { clip ->
                (0 until clip.itemCount).any { clip.getItemAt(it)?.uri != null }
            } == true)

        if (!hasStreamFiles) {
            val sharedText = SharedTextIntentExtractor.extract(intent)
            if (sharedText != null) {
                sharedTextDeliveryCoordinator.handleSharedText(sharedText)
                return
            }
        }

        sharedTextDeliveryCoordinator.clearLastFailedText()
        sharedFileDeliveryCoordinator.handleShareIntent(intent)
    }

    fun handleSelectedFiles(uris: List<Uri>) {
        sharedTextDeliveryCoordinator.clearLastFailedText()
        sharedFileDeliveryCoordinator.handleSelectedFiles(uris)
    }

    fun sendSharedText(text: String) {
        sharedTextDeliveryCoordinator.handleSharedText(text)
    }

    fun retrySharedFileTransfer() {
        if (sharedTextDeliveryCoordinator.retryLastFailedText()) {
            return
        }
        sharedFileDeliveryCoordinator.retrySharedFileTransfer()
    }

    fun retrySharedFileDeliveryRecord(recordId: String) {
        val record = _uiState.value.fileTransfer.recentSharedFileDeliveries
            .firstOrNull { it.recordId == recordId }
            ?: return
        sharedFileDeliveryCoordinator.retrySharedFileDeliveryRecord(record)
    }

    fun removeSharedFileDeliveryRecord(recordId: String) {
        viewModelScope.launch {
            configStore.removeSharedFileDeliveryRecord(recordId)
        }
    }

    fun cancelSharedFileTransfer() {
        sharedFileDeliveryCoordinator.cancelSharedFileTransfer()
    }

    fun refreshMacOutboundFiles() {
        macOutboundFileCoordinator.refresh()
    }

    fun receiveAllMacOutboundFiles() {
        macOutboundFileCoordinator.receiveAll()
    }

    fun dismissMacOutboundStatus() {
        macOutboundFileCoordinator.dismissStatus()
    }

    fun dismissCompletedSharedFileTransfer(transferId: String?) {
        if (transferId == null) return
        _uiState.update {
            val currentTransfer = it.fileTransfer.sharedFileTransfer ?: return@update it
            if (currentTransfer.transferId != transferId) return@update it
            it.updateFileTransfer { fileTransfer ->
                fileTransfer.copy(
                    sharedFileTransfer = null,
                    sharedFileStatus = null,
                    isSendingSharedFile = false,
                )
            }
        }
    }

    private fun recordSharedFileDelivery(record: SharedFileDeliveryRecord) {
        viewModelScope.launch {
            configStore.recordSharedFileDelivery(record)
        }
    }

    private fun recordMacReachability(status: MacReachabilityStatus, message: String?) {
        viewModelScope.launch {
            configStore.updateMacReachability(status, message)
        }
    }

    override fun onCleared() {
        pairingRegistrationCoordinator.cancel()
        deviceDiscoveryCoordinator.stop()
        super.onCleared()
    }

    private fun syncFromConfig(config: AppConfig) {
        val projection = config.toPairingConfigProjection()
        _uiState.update { it.applyConfigProjection(projection) }
        deviceDiscoveryCoordinator.updateDiscoveredDeviceList()
        sharedFileDeliveryCoordinator.markConfigLoaded()
        sharedTextDeliveryCoordinator.markConfigLoaded()
    }

    private fun applyRegistration(result: PairRegistrationResult) {
        _uiState.update {
            it.copy(
                deviceToken = result.deviceToken,
                macDeviceId = result.macDeviceId,
                macDisplayName = result.macDisplayName,
                macReachabilityStatus = MacReachabilityStatus.Reachable,
                macReachabilityCheckedAt = System.currentTimeMillis(),
                macReachabilityMessage = null,
                registration = PairingRegistrationUiState(status = "已注册到 ${result.macDisplayName}"),
            )
        }
        deviceDiscoveryCoordinator.updateDiscoveredDeviceList()
    }

    private fun targetName(state: PairingUiState): String? {
        return state.targetNameOrNull()
    }

}

private fun SystemReliabilityStatus.toUiState(): SystemReliabilityUiState {
    return SystemReliabilityUiState(
        notificationAccessEnabled = notificationAccessEnabled,
        postNotificationsGranted = postNotificationsGranted,
        batteryOptimizationIgnored = batteryOptimizationIgnored,
    )
}
