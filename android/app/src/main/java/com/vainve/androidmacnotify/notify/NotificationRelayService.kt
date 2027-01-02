package com.vainve.androidmacnotify.notify

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.content.ContextCompat
import com.vainve.androidmacnotify.data.AppConfig
import com.vainve.androidmacnotify.data.AppConfigStore
import com.vainve.androidmacnotify.data.MacReachabilityStatus
import com.vainve.androidmacnotify.data.NotificationRelaySkipDiagnostic
import com.vainve.androidmacnotify.data.PendingNotificationEvent
import com.vainve.androidmacnotify.data.RelayActivityRecord
import com.vainve.androidmacnotify.network.NotificationRelayPayload
import com.vainve.androidmacnotify.network.RelayApi
import com.vainve.androidmacnotify.network.isRetryableRelayFailure
import com.vainve.androidmacnotify.relay.MacReachabilityPolicy
import com.vainve.androidmacnotify.relay.MacReachabilityUpdate
import com.vainve.androidmacnotify.ui.transfer.MacOutboundFileCoordinator
import com.vainve.androidmacnotify.ui.transfer.RelayMacOutboundFileClient
import com.vainve.androidmacnotify.ui.transfer.MacOutboundFileReceiver
import kotlinx.coroutines.Job
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class NotificationRelayService : NotificationListenerService() {
    private companion object {
        const val RETRY_INITIAL_DELAY_MILLIS = 5_000L
        const val RETRY_INTERVAL_MILLIS = 15_000L
        const val RETRY_MAX_ATTEMPTS = 24
        const val PENDING_FLUSH_MIN_INTERVAL_MILLIS = 30_000L
        const val SERVICE_ACTIVE_RECORD_MIN_INTERVAL_MILLIS = 30_000L
        const val SCREEN_WAKE_SYNC_COOLDOWN_MILLIS = 5_000L
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var appConfigStore: AppConfigStore
    private lateinit var networkCallback: RelayNetworkCallback
    private lateinit var endpointResolver: RelayMacEndpointResolver
    private lateinit var heartbeatCoordinator: RelayHeartbeatCoordinator
    private lateinit var payloadBuilder: NotificationRelayPayloadBuilder
    private lateinit var macOutboundFileCoordinator: MacOutboundFileCoordinator
    private lateinit var outboundSyncCoordinator: RelayWebSocketService
    private lateinit var relayApi: RelayApi
    private val pendingFlushMutex = Mutex()
    private val retryLock = Any()
    private var screenWakeReceiverRegistered = false
    @Volatile
    private var retryJob: Job? = null
    @Volatile
    private var cachedConfig: AppConfig? = null
    @Volatile
    private var lastPendingFlushAt: Long = 0L
    @Volatile
    private var lastServiceActiveRecordedAt: Long = 0L
    @Volatile
    private var lastScreenWakeSyncAt: Long = 0L

    private val screenWakeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != Intent.ACTION_SCREEN_ON) return
            handleScreenWake()
        }
    }

    override fun onCreate() {
        super.onCreate()
        appConfigStore = AppConfigStore(applicationContext)
        networkCallback = RelayNetworkCallback(applicationContext)
        networkCallback.register()
        relayApi = RelayApi(appConfigStore)
        payloadBuilder = NotificationRelayPayloadBuilder(applicationContext)
        endpointResolver = RelayMacEndpointResolver(
            discoveryRunner = NsdBackgroundMacDiscoveryRunner(
                context = applicationContext,
                scope = serviceScope,
            ),
            scope = serviceScope,
            currentConfig = ::currentConfig,
            updateDiscoveredEndpoint = { host, port, macDisplayName, tlsSha256Fingerprint ->
                appConfigStore.updateDiscoveredMacEndpoint(
                    host = host,
                    port = port,
                    macDisplayName = macDisplayName,
                    tlsSha256Fingerprint = tlsSha256Fingerprint,
                )
            },
            onEndpointResolved = { updatedConfig ->
                cachedConfig = updatedConfig
                val outcome = heartbeatCoordinator.sendAndUpdateStatus(updatedConfig, forceFlushPending = true)
                if (outcome == HeartbeatOutcome.TemporaryFailure) {
                    schedulePendingRetry()
                }
            },
            verifyCandidateEndpoint = { config, candidate ->
                val token = config.deviceToken?.takeIf { it.isNotBlank() } ?: return@RelayMacEndpointResolver false
                relayApi.sendHeartbeat(
                    host = candidate.host,
                    port = candidate.port,
                    deviceToken = token,
                    deviceId = config.deviceId,
                    networkType = if (networkCallback.networkStateFlow.value.isWifi) "wifi" else "hotspot",
                ).isSuccess
            },
            onSameSubnetNetworkChanged = {
                val outcome = heartbeatCoordinator.sendAndUpdateStatus(currentConfig(), forceFlushPending = true)
                if (outcome == HeartbeatOutcome.TemporaryFailure) {
                    endpointResolver.onHeartbeatTemporarilyFailed()
                    schedulePendingRetry()
                }
            },
            hasLiveLocalRoute = networkCallback::hasLiveLocalNetworkRoute,
        )
        heartbeatCoordinator = RelayHeartbeatCoordinator(
            context = applicationContext,
            relayApi = relayApi,
            appConfigStore = appConfigStore,
            scope = serviceScope,
            currentConfig = ::currentConfig,
            flushPendingNotificationsIfDue = ::flushPendingNotificationsIfDue,
            onTemporaryFailure = endpointResolver::onHeartbeatTemporarilyFailed,
        )
        val latestSavedMacFileRef = java.util.concurrent.atomic.AtomicReference<com.vainve.androidmacnotify.ui.transfer.SavedMacOutboundFile?>(null)
        macOutboundFileCoordinator = MacOutboundFileCoordinator(
            client = RelayMacOutboundFileClient(relayApi),
            saveDownloadedFile = MacOutboundFileReceiver(
                context = applicationContext,
                onFileSaved = { saved ->
                    latestSavedMacFileRef.set(saved)
                    MacReceivedItemNotifier.notifyFileReceived(applicationContext, saved)
                },
            )::save,
            configStore = appConfigStore,
            cacheDir = applicationContext.cacheDir,
            scope = serviceScope,
            latestSavedFileMetadata = latestSavedMacFileRef::get,
        )
        outboundSyncCoordinator = RelayWebSocketService(
            context = applicationContext,
            configStore = appConfigStore,
            macOutboundFileCoordinator = macOutboundFileCoordinator,
            scope = serviceScope,
            sharedNetworkCallback = networkCallback,
        )
        RelayForegroundStatus.start(this)
        serviceScope.launch {
            appConfigStore.initializeIfNeeded()
            appConfigStore.pruneExpiredPendingNotifications(
                cutoffPostedAt = System.currentTimeMillis() - NotificationRelayDeliveryPolicy.MAX_RELAY_AGE_MILLIS,
            )
            recordNotificationServiceActive(force = true)
            appConfigStore.configFlow.collect { config ->
                cachedConfig = config
                RelayForegroundStatus.update(this@NotificationRelayService, config)
            }
        }
        serviceScope.launch {
            networkCallback.networkStateFlow
                .distinctUntilChangedBy { "${it.hasLocalNetworkRoute}|${it.routeKey}" }
                .collect { networkState ->
                    endpointResolver.onNetworkStateChanged(networkState)
                }
        }
        heartbeatCoordinator.start()
        outboundSyncCoordinator.start()
        registerScreenWakeReceiver()
    }

    override fun onDestroy() {
        unregisterScreenWakeReceiver()
        endpointResolver.stop()
        outboundSyncCoordinator.stop()
        networkCallback.unregister()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun registerScreenWakeReceiver() {
        if (screenWakeReceiverRegistered) return
        runCatching {
            ContextCompat.registerReceiver(
                applicationContext,
                screenWakeReceiver,
                IntentFilter(Intent.ACTION_SCREEN_ON),
                ContextCompat.RECEIVER_EXPORTED,
            )
            screenWakeReceiverRegistered = true
        }
    }

    private fun unregisterScreenWakeReceiver() {
        if (!screenWakeReceiverRegistered) return
        runCatching {
            applicationContext.unregisterReceiver(screenWakeReceiver)
        }
        screenWakeReceiverRegistered = false
    }

    private fun handleScreenWake() {
        val now = System.currentTimeMillis()
        if (now - lastScreenWakeSyncAt < SCREEN_WAKE_SYNC_COOLDOWN_MILLIS) return
        lastScreenWakeSyncAt = now

        serviceScope.launch {
            val config = currentConfig()
            if (!config.relayEnabled || config.deviceToken.isNullOrBlank()) return@launch
            val outcome = heartbeatCoordinator.sendAndUpdateStatus(config, forceFlushPending = true)
            if (outcome == HeartbeatOutcome.TemporaryFailure) {
                endpointResolver.onHeartbeatTemporarilyFailed()
                schedulePendingRetry()
            } else if (outcome == HeartbeatOutcome.Ready) {
                macOutboundFileCoordinator.syncOnce(
                    receiveAutomatically = true,
                    showChecking = false,
                    quietWhenUnavailable = true,
                )
            }
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        serviceScope.launch {
            recordNotificationServiceActive(force = true)
            val outcome = heartbeatCoordinator.sendAndUpdateStatus(currentConfig(), forceFlushPending = true)
            if (outcome == HeartbeatOutcome.TemporaryFailure) {
                schedulePendingRetry()
            }
        }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        runCatching {
            requestRebind(ComponentName(this, NotificationRelayService::class.java))
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        val source = sbn ?: return
        if (source.packageName == packageName) return
        recordNotificationServiceActive(force = false)

        val title = payloadBuilder.title(source.notification)
        val text = payloadBuilder.text(source.notification)
        val decisionText = payloadBuilder.decisionText(source.notification, title, text)
        val relayInput = AndroidNotificationRelayInput(
            packageName = source.packageName,
            title = title,
            text = decisionText,
            category = source.notification.category,
            isOngoing = source.isOngoing,
        )
        val relayDecision = AndroidNotificationRelayGate.decide(relayInput)
        if (!relayDecision.shouldRelay) {
            recordNotificationSkipDiagnostic(
                source = source,
                relayInput = relayInput,
                decision = relayDecision,
                title = title,
                text = text,
                decisionText = decisionText,
            )
            return
        }

        serviceScope.launch {
            val config = currentConfig()
            val now = System.currentTimeMillis()
            val deliveryDecision = NotificationRelayDeliveryPolicy.evaluateLiveDelivery(
                config = config,
                hasLocalNetworkRoute = networkCallback.hasLiveLocalNetworkRoute(),
                postedAt = source.postTime,
                now = now,
            )
            if (deliveryDecision != NotificationLiveDeliveryDecision.DeliverNow) {
                return@launch
            }
            val deviceToken = config.deviceToken ?: return@launch

            if (!flushPendingNotificationsIfDue(config, deviceToken, force = false)) {
                schedulePendingRetry()
            }

            val payload = payloadBuilder.build(
                source = source,
                deviceId = config.deviceId,
                title = title,
                text = text,
                decisionText = decisionText,
            )

            sendOrQueue(config, deviceToken, payload)
        }
    }

    private suspend fun currentConfig(): AppConfig {
        cachedConfig?.let { return it }
        appConfigStore.initializeIfNeeded()
        val config = appConfigStore.configFlow.first()
        cachedConfig = config
        RelayForegroundStatus.update(this, config)
        return config
    }

    private fun recordNotificationServiceActive(force: Boolean) {
        val now = System.currentTimeMillis()
        if (!force && now - lastServiceActiveRecordedAt < SERVICE_ACTIVE_RECORD_MIN_INTERVAL_MILLIS) {
            return
        }
        lastServiceActiveRecordedAt = now
        serviceScope.launch {
            appConfigStore.recordNotificationServiceActive(now)
        }
    }

    private fun recordNotificationSkipDiagnostic(
        source: StatusBarNotification,
        relayInput: AndroidNotificationRelayInput,
        decision: AndroidNotificationRelayDecision,
        title: String,
        text: String,
        decisionText: String,
    ) {
        val signals = AndroidNotificationRelayGate.signals(relayInput)
        val diagnostic = NotificationRelaySkipDiagnostic(
            packageName = source.packageName,
            reason = decision.reason.name,
            titleLength = title.length,
            textLength = text.length,
            decisionTextLength = decisionText.length,
            hasVerificationKeyword = signals.hasVerificationKeyword,
            hasCodeToken = signals.hasCodeToken,
            isOngoing = source.isOngoing,
            category = source.notification.category,
            recordedAt = System.currentTimeMillis(),
        )
        serviceScope.launch {
            appConfigStore.recordNotificationRelaySkipDiagnostic(diagnostic)
        }
    }

    private suspend fun sendOrQueue(
        config: AppConfig,
        deviceToken: String,
        payload: NotificationRelayPayload,
    ) {
        relayApi.sendNotificationEvent(
            host = config.host,
            port = config.port,
            deviceToken = deviceToken,
            payload = payload,
        ).onSuccess {
            appConfigStore.updateMacReachability(MacReachabilityStatus.Reachable)
            appConfigStore.removePendingNotification(payload.eventId)
            appConfigStore.recordRelayActivity(payload.toRelayActivityRecord())
        }.onFailure { error ->
            val update = MacReachabilityPolicy.forRelayFailure(error, config.targetName)
            appConfigStore.applyReachabilityUpdate(update)
            if (update.status == MacReachabilityStatus.AuthFailed) {
                return
            }

            if (error.isRetryableRelayFailure() &&
                NotificationRelayDeliveryPolicy.shouldEnqueueAfterRetryableFailure(
                    postedAt = payload.postedAt,
                    now = System.currentTimeMillis(),
                )
            ) {
                runCatching {
                    appConfigStore.enqueuePendingNotification(payload.toPendingNotificationEvent())
                }
                endpointResolver.onHeartbeatTemporarilyFailed()
                schedulePendingRetry()
            }
        }
    }

    private suspend fun flushPendingNotifications(
        config: AppConfig,
        deviceToken: String,
    ): Boolean = pendingFlushMutex.withLock {
        val now = System.currentTimeMillis()
        appConfigStore.pruneExpiredPendingNotifications(
            cutoffPostedAt = now - NotificationRelayDeliveryPolicy.MAX_RELAY_AGE_MILLIS,
        )
        val pendingEvents = appConfigStore.pendingNotificationEvents()
        if (pendingEvents.isEmpty()) return@withLock true
        if (!config.relayEnabled) return@withLock true
        if (config.host.isBlank()) return@withLock false

        for (event in pendingEvents) {
            if (!NotificationRelayDeliveryPolicy.isFresh(postedAt = event.postedAt, now = System.currentTimeMillis())) {
                appConfigStore.removePendingNotification(event.eventId)
                continue
            }
            val result = relayApi.sendNotificationEvent(
                host = config.host,
                port = config.port,
                deviceToken = deviceToken,
                payload = event.toRelayPayload(),
            )
            if (result.isSuccess) {
                appConfigStore.updateMacReachability(MacReachabilityStatus.Reachable)
                appConfigStore.removePendingNotification(event.eventId)
                appConfigStore.recordRelayActivity(event.toRelayActivityRecord())
            } else {
                val error = result.exceptionOrNull()
                if (error != null) {
                    val update = MacReachabilityPolicy.forRelayFailure(error, config.targetName)
                    appConfigStore.applyReachabilityUpdate(update)
                }
                return@withLock false
            }
        }
        true
    }

    private suspend fun flushPendingNotificationsIfDue(
        config: AppConfig,
        deviceToken: String,
        force: Boolean,
    ): Boolean {
        val now = System.currentTimeMillis()
        if (!force && now - lastPendingFlushAt < PENDING_FLUSH_MIN_INTERVAL_MILLIS) {
            return true
        }
        lastPendingFlushAt = now
        return flushPendingNotifications(config, deviceToken)
    }

    private fun schedulePendingRetry() {
        synchronized(retryLock) {
            if (retryJob?.isActive == true) return

            retryJob = serviceScope.launch retryLoop@{
                delay(RETRY_INITIAL_DELAY_MILLIS)

                repeat(RETRY_MAX_ATTEMPTS) {
                    val config = currentConfig()
                    when (heartbeatCoordinator.sendAndUpdateStatus(config, forceFlushPending = true)) {
                        HeartbeatOutcome.Ready,
                        HeartbeatOutcome.PermanentFailure,
                        HeartbeatOutcome.Skipped -> return@retryLoop
                        HeartbeatOutcome.MacPaused,
                        HeartbeatOutcome.TemporaryFailure -> delay(RETRY_INTERVAL_MILLIS)
                    }
                }

                appConfigStore.updateMacReachability(
                    MacReachabilityStatus.Unreachable,
                    "Mac 暂时不可达，后台会继续定期确认",
                )
            }
        }
    }

    private fun NotificationRelayPayload.toRelayActivityRecord(): RelayActivityRecord {
        return RelayActivityRecord(
            eventId = eventId,
            appPackage = appPackage,
            appName = appName,
            title = title.activityPreview(),
            text = text.activityPreview(),
            postedAt = postedAt,
            relayedAt = System.currentTimeMillis(),
        )
    }

    private fun PendingNotificationEvent.toRelayActivityRecord(): RelayActivityRecord {
        return RelayActivityRecord(
            eventId = eventId,
            appPackage = appPackage,
            appName = appName,
            title = title.activityPreview(),
            text = text.activityPreview(),
            postedAt = postedAt,
            relayedAt = System.currentTimeMillis(),
        )
    }

    private val AppConfig.targetName: String
        get() = macDisplayName ?: "Mac"

    private suspend fun AppConfigStore.applyReachabilityUpdate(update: MacReachabilityUpdate) {
        updateMacReachability(update.status, update.message)
    }

}

private fun NotificationRelayPayload.toPendingNotificationEvent(): PendingNotificationEvent {
    return PendingNotificationEvent(
        eventId = eventId,
        deviceId = deviceId,
        appPackage = appPackage,
        appName = appName,
        title = title,
        text = text,
        decisionText = decisionText,
        postedAt = postedAt,
        notificationKey = notificationKey,
    )
}

private fun PendingNotificationEvent.toRelayPayload(): NotificationRelayPayload {
    return NotificationRelayPayload(
        eventId = eventId,
        deviceId = deviceId,
        appPackage = appPackage,
        appName = appName,
        title = title,
        text = text,
        decisionText = decisionText,
        postedAt = postedAt,
        notificationKey = notificationKey,
    )
}

private fun String.activityPreview(maxLength: Int = 160): String {
    val normalized = trim()
        .replace(Regex("\\s+"), " ")
    return if (normalized.length <= maxLength) {
        normalized
    } else {
        "${normalized.take(maxLength - 1)}…"
    }
}
