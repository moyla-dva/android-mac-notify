package com.vainve.androidmacnotify.notify

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.vainve.androidmacnotify.OpenReceivedFileActivity
import com.vainve.androidmacnotify.R
import com.vainve.androidmacnotify.ui.transfer.SavedMacOutboundFile
import java.util.concurrent.atomic.AtomicInteger

internal object MacReceivedItemNotifier {
    private const val FILE_CHANNEL_ID = "mac_received_files"
    private const val TEXT_CHANNEL_ID = "mac_shared_text"
    private const val MAX_INTENT_TEXT_CHARS = 16_000
    private val sequence = AtomicInteger(1)
    private val urlPattern = Regex(
        pattern = "(https?://[A-Za-z0-9\\-._~:/?#\\[\\]@!$&'()*+,;=%]+|www\\.[A-Za-z0-9\\-._~:/?#\\[\\]@!$&'()*+,;=%]+)",
        option = RegexOption.IGNORE_CASE,
    )

    private fun nextNotificationId(): Int {
        val timeBucket = ((System.currentTimeMillis() / 100L) and 0x00FFFFFFL).toInt()
        val seq = sequence.incrementAndGet() and 0xFF
        return ((timeBucket shl 6) xor seq).let { if (it <= 100) it + 3200 else it }
    }

    fun extractFirstUrl(text: String): String? {
        val raw = urlPattern.find(text)?.value?.trimEnd('.', ',', ';', ')', ']', '>', '。', '，', '！', '？')
            ?: return null
        return if (raw.startsWith("www.", ignoreCase = true)) {
            "https://$raw"
        } else {
            raw
        }
    }

    fun notifyFileReceived(context: Context, saved: SavedMacOutboundFile) {
        if (!canPostNotifications(context)) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        ensureChannel(
            manager = manager,
            id = FILE_CHANNEL_ID,
            name = "来自 Mac 的文件",
            description = "Mac 发送文件保存到手机后的快捷打开通知",
        )

        val notificationId = nextNotificationId()
        val isApk = saved.fileName.endsWith(".apk", ignoreCase = true)
        val tapIntent = OpenReceivedFileActivity.createIntent(
            context = context,
            contentUri = saved.contentUri,
            mimeType = saved.mimeType,
            isApk = isApk,
        )
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val subtitle = if (isApk) {
            "${saved.fileName} · 点击安装"
        } else {
            "${saved.fileName} · 已保存到下载目录"
        }

        val notification = NotificationCompat.Builder(context, FILE_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_relay)
            .setContentTitle("已收到来自 Mac 的文件")
            .setContentText(subtitle)
            .setStyle(NotificationCompat.BigTextStyle().bigText(subtitle))
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()

        runCatching { manager.notify(notificationId, notification) }
    }

    fun notifySharedTextReceived(context: Context, text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return

        // Best-effort direct clipboard write (succeeds when foreground or permitted by OEM)
        runCatching {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            clipboard?.setPrimaryClip(ClipData.newPlainText("Mac 剪贴板", trimmed))
        }

        if (!canPostNotifications(context)) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        ensureChannel(
            manager = manager,
            id = TEXT_CHANNEL_ID,
            name = "来自 Mac 的文本与链接",
            description = "Mac 推送到手机的剪贴板文本与网页链接",
        )

        val notificationId = nextNotificationId()
        val extractedUrl = extractFirstUrl(trimmed)
        val intentSafeText = if (trimmed.length > MAX_INTENT_TEXT_CHARS) {
            trimmed.take(MAX_INTENT_TEXT_CHARS)
        } else {
            trimmed
        }

        val copyPendingIntent = PendingIntent.getBroadcast(
            context,
            notificationId xor 0x101,
            ClipboardCopyReceiver.createIntent(context, intentSafeText, notificationId),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val primaryPendingIntent = if (extractedUrl != null) {
            val viewIntent = Intent(Intent.ACTION_VIEW, Uri.parse(extractedUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            PendingIntent.getActivity(
                context,
                notificationId,
                viewIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        } else {
            copyPendingIntent
        }

        val title = if (extractedUrl != null) "来自 Mac 的链接" else "来自 Mac 的文本"
        val preview = if (trimmed.length > 120) "${trimmed.take(119)}…" else trimmed
        val bigText = if (trimmed.length > 500) "${trimmed.take(499)}…" else trimmed

        val builder = NotificationCompat.Builder(context, TEXT_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_relay)
            .setContentTitle(title)
            .setContentText(preview)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
            .setContentIntent(primaryPendingIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .addAction(0, "复制", copyPendingIntent)

        if (extractedUrl != null) {
            builder.addAction(0, "打开链接", primaryPendingIntent)
        }

        runCatching { manager.notify(notificationId, builder.build()) }
    }

    private fun ensureChannel(
        manager: NotificationManager,
        id: String,
        name: String,
        description: String,
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        if (manager.getNotificationChannel(id) != null) return
        val channel = NotificationChannel(id, name, NotificationManager.IMPORTANCE_HIGH).apply {
            this.description = description
        }
        manager.createNotificationChannel(channel)
    }

    private fun canPostNotifications(context: Context): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
    }
}
