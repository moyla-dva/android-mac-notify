package com.vainve.androidmacnotify.notify

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.util.Log
import com.vainve.androidmacnotify.MainActivity
import com.vainve.androidmacnotify.R
import com.vainve.androidmacnotify.data.AppConfig
import com.vainve.androidmacnotify.data.MacReachabilityStatus

object RelayForegroundStatus {
    private const val CHANNEL_ID = "relay_status"
    private const val NOTIFICATION_ID = 1001

    fun start(service: Service, config: AppConfig? = null) {
        createChannel(service)
        val notification = buildNotification(service, config)

        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                service.startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE,
                )
            } else {
                service.startForeground(NOTIFICATION_ID, notification)
            }
        }.onFailure { error ->
            Log.w("AndroidMacNotify", "Unable to start foreground relay status", error)
        }
    }

    fun update(context: Context, config: AppConfig) {
        createChannel(context)
        val manager = context.getSystemService(NotificationManager::class.java)
        runCatching {
            manager.notify(NOTIFICATION_ID, buildNotification(context, config))
        }.onFailure { error ->
            Log.w("AndroidMacNotify", "Unable to update foreground relay status", error)
        }
    }

    private fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return

        val channel = NotificationChannel(
            CHANNEL_ID,
            "接力状态",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "显示 Android 与 Mac 接力正在运行"
            setShowBadge(false)
        }

        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(channel)
    }

    private fun buildNotification(context: Context, config: AppConfig?): Notification {
        val contentIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java)
                .setAction(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LAUNCHER),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val title = when {
            config == null || config.deviceToken.isNullOrBlank() || config.host.isBlank() -> {
                "等待配对 Mac"
            }
            config.isReceivingMacOutboundFile -> {
                "正在接收 Mac 文件"
            }
            config.pendingMacOutboundFiles.isNotEmpty() -> {
                "有待接收的 Mac 文件"
            }
            !config.relayEnabled || config.macReachabilityStatus == MacReachabilityStatus.Paused -> {
                "接力已暂停"
            }
            config.macReachabilityStatus == MacReachabilityStatus.AuthFailed -> {
                "配对已失效"
            }
            config.macReachabilityStatus == MacReachabilityStatus.MacPaused -> {
                "Mac 端已暂停"
            }
            config.macReachabilityStatus == MacReachabilityStatus.Unreachable -> {
                "正在重连 ${config.macDisplayName ?: "Mac"}"
            }
            config.macReachabilityStatus == MacReachabilityStatus.Unknown -> {
                "正在连接 ${config.macDisplayName ?: "Mac"}"
            }
            else -> {
                "已连接 ${config.macDisplayName ?: "Mac"}"
            }
        }
        val text = when {
            config == null || config.deviceToken.isNullOrBlank() || config.host.isBlank() -> {
                "配对后可自动接力短信验证码与文件。"
            }
            config.isReceivingMacOutboundFile -> {
                config.macOutboundStatus ?: "正在下载文件..."
            }
            config.pendingMacOutboundFiles.isNotEmpty() -> {
                config.macOutboundStatus ?: "待接收 ${config.pendingMacOutboundFiles.size} 项"
            }
            !config.relayEnabled || config.macReachabilityStatus == MacReachabilityStatus.Paused -> {
                "暂停期间不会转发短信验证码或收发文件。"
            }
            config.macReachabilityStatus == MacReachabilityStatus.AuthFailed -> {
                "请打开应用重新配对 Mac。"
            }
            config.macReachabilityStatus == MacReachabilityStatus.MacPaused -> {
                config.macReachabilityMessage ?: "Mac 端恢复后会继续接力。"
            }
            config.macReachabilityStatus == MacReachabilityStatus.Unreachable -> {
                config.macReachabilityMessage ?: "请确认 Mac 端已打开，且连接同一 Wi-Fi 或热点。"
            }
            config.macReachabilityStatus == MacReachabilityStatus.Unknown -> {
                "正在确认局域网连接状态。"
            }
            else -> {
                "短信验证码与文件自动接力中。"
            }
        }

        return Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_relay)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(contentIntent)
            .setCategory(Notification.CATEGORY_SERVICE)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .build()
    }
}
