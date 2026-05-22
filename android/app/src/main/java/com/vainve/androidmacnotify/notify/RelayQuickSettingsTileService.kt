package com.vainve.androidmacnotify.notify

import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.vainve.androidmacnotify.data.AppConfigStore
import com.vainve.androidmacnotify.data.MacReachabilityStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

class RelayQuickSettingsTileService : TileService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private lateinit var configStore: AppConfigStore
    private var listenJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        configStore = AppConfigStore(applicationContext)
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onStartListening() {
        super.onStartListening()
        listenJob?.cancel()
        listenJob = configStore.configFlow
            .onEach { config ->
                val tile = qsTile ?: return@onEach
                if (config.relayEnabled) {
                    tile.state = Tile.STATE_ACTIVE
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        tile.subtitle = when (config.macReachabilityStatus) {
                            MacReachabilityStatus.Reachable -> "已连接"
                            MacReachabilityStatus.Unreachable -> "连接失败"
                            MacReachabilityStatus.AuthFailed -> "验证失败"
                            MacReachabilityStatus.MacPaused -> "Mac端暂停"
                            else -> "运行中"
                        }
                    }
                } else {
                    tile.state = Tile.STATE_INACTIVE
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        tile.subtitle = "已暂停"
                    }
                }
                tile.updateTile()
            }
            .launchIn(serviceScope)
    }

    override fun onStopListening() {
        listenJob?.cancel()
        listenJob = null
        super.onStopListening()
    }

    override fun onClick() {
        super.onClick()
        serviceScope.launch {
            val config = configStore.configFlow.first()
            val nextEnabled = !config.relayEnabled
            configStore.setRelayEnabled(nextEnabled)
        }
    }
}
