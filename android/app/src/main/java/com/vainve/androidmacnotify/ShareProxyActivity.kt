package com.vainve.androidmacnotify

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import com.vainve.androidmacnotify.data.AppConfig
import com.vainve.androidmacnotify.data.AppConfigStore
import com.vainve.androidmacnotify.data.MacReachabilityStatus
import com.vainve.androidmacnotify.network.RelayApi
import com.vainve.androidmacnotify.network.SharedTextRelayPayload
import com.vainve.androidmacnotify.network.isMacReceiverPaused
import com.vainve.androidmacnotify.network.isPermanentRelayAuthFailure
import com.vainve.androidmacnotify.network.toRelayStatusMessage
import com.vainve.androidmacnotify.ui.transfer.SharedTextIntentExtractor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

/**
 * Transparent zero-jump share proxy:
 * - Text & link shares (e.g. Xiaohongshu, browser) read config while foreground so unpaired states can launch
 *   MainActivity without hitting Android 10-15 BAL restrictions; paired states dispatch silently and finish immediately.
 * - File shares validate URI schemes (`content://` only) and forward cleanly to MainActivity.
 */
class ShareProxyActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val incoming = intent
        if (incoming == null) {
            finish()
            return
        }

        val streamUris = extractStreamUris(incoming)
        if (streamUris.isNotEmpty()) {
            // Security: reject arbitrary file:// URIs from external apps (prevent app-private DataStore exfiltration)
            if (streamUris.any { !it.scheme.equals("content", ignoreCase = true) }) {
                Toast.makeText(this, "不支持分享本地私有路径文件", Toast.LENGTH_SHORT).show()
                finish()
                return
            }
            forwardToMainActivity(incoming)
            finish()
            return
        }

        val sharedText = SharedTextIntentExtractor.extract(incoming)
        if (sharedText == null) {
            forwardToMainActivity(incoming)
            finish()
            return
        }

        val appContext = applicationContext
        BackgroundSharedTextSender.resolveConfigAndDispatch(
            appContext = appContext,
            text = sharedText,
            onReadyToFinish = { needsPairing ->
                if (!isFinishing && !isDestroyed) {
                    if (needsPairing) {
                        forwardToMainActivity(incoming)
                    }
                    finish()
                }
            },
        )
    }

    private fun extractStreamUris(intent: Intent): List<Uri> {
        val uris = mutableListOf<Uri>()
        @Suppress("DEPRECATION")
        intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)?.let { uris.add(it) }
        @Suppress("DEPRECATION")
        intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM)?.let { uris.addAll(it) }
        val clip = intent.clipData
        if (clip != null) {
            for (index in 0 until clip.itemCount) {
                clip.getItemAt(index)?.uri?.let { uris.add(it) }
            }
        }
        return uris.distinct()
    }

    private fun forwardToMainActivity(source: Intent) {
        val forwardFlags = Intent.FLAG_ACTIVITY_NEW_TASK or
            Intent.FLAG_ACTIVITY_SINGLE_TOP or
            Intent.FLAG_GRANT_READ_URI_PERMISSION or
            (source.flags and Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)

        val forward = Intent(this, MainActivity::class.java).apply {
            action = source.action
            type = source.type
            source.extras?.let { putExtras(it) }
            clipData = source.clipData
            addFlags(forwardFlags)
        }
        startActivity(forward)
    }
}

internal object BackgroundSharedTextSender {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mainHandler = Handler(Looper.getMainLooper())
    @Volatile
    private var cachedConfigStore: AppConfigStore? = null
    @Volatile
    private var cachedRelayApi: RelayApi? = null

    private fun configStoreFor(appContext: Context): AppConfigStore {
        return cachedConfigStore ?: synchronized(this) {
            cachedConfigStore ?: AppConfigStore(appContext.applicationContext).also {
                cachedConfigStore = it
            }
        }
    }

    private fun relayApiFor(appContext: Context): RelayApi {
        return cachedRelayApi ?: synchronized(this) {
            cachedRelayApi ?: RelayApi(configStoreFor(appContext)).also {
                cachedRelayApi = it
            }
        }
    }

    fun resolveConfigAndDispatch(
        appContext: Context,
        text: String,
        onReadyToFinish: (needsPairing: Boolean) -> Unit,
    ) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) {
            mainHandler.post { onReadyToFinish(false) }
            return
        }

        scope.launch {
            val configStore = configStoreFor(appContext)
            configStore.initializeIfNeeded()
            val config = configStore.configFlow.first()

            val needsPairing = config.host.trim().isBlank() ||
                config.port <= 0 ||
                config.deviceToken.isNullOrBlank() ||
                config.deviceId.trim().isBlank()

            withContext(Dispatchers.Main) {
                onReadyToFinish(needsPairing)
            }

            if (needsPairing) return@launch
            sendWithConfig(appContext, configStore, config, trimmed)
        }
    }

    private suspend fun sendWithConfig(
        appContext: Context,
        configStore: AppConfigStore,
        config: AppConfig,
        trimmed: String,
    ) {
        val label = if (SharedTextIntentExtractor.containsLink(trimmed)) "链接" else "文本"
        val targetName = config.macDisplayName?.takeIf { it.isNotBlank() } ?: "Mac"

        if (!config.relayEnabled) {
            showToast(appContext, "接力已暂停，请先恢复接力")
            return
        }

        val payload = SharedTextRelayPayload(
            deviceId = config.deviceId.trim(),
            shareId = "share_text_${UUID.randomUUID().toString().replace("-", "")}",
            text = trimmed,
            sharedAt = System.currentTimeMillis(),
        )

        val relayApi = relayApiFor(appContext)
        val result = relayApi.sendSharedText(
            host = config.host.trim(),
            port = config.port,
            deviceToken = config.deviceToken!!.trim(),
            payload = payload,
        )

        result.onSuccess {
            configStore.updateMacReachability(MacReachabilityStatus.Reachable, null)
            showToast(appContext, "已发送${label}到 $targetName")
        }.onFailure { error ->
            val status = when {
                error.isPermanentRelayAuthFailure() -> MacReachabilityStatus.AuthFailed
                error.isMacReceiverPaused() -> MacReachabilityStatus.MacPaused
                else -> MacReachabilityStatus.Unreachable
            }
            val message = when (status) {
                MacReachabilityStatus.AuthFailed -> "旧配对已失效，请重新连接 Mac"
                MacReachabilityStatus.MacPaused -> "Mac 已暂停接收"
                else -> error.toRelayStatusMessage("发送${label}失败")
            }
            configStore.updateMacReachability(status, message)
            showToast(appContext, message)
        }
    }

    private fun showToast(context: Context, message: String) {
        mainHandler.post {
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        }
    }
}
