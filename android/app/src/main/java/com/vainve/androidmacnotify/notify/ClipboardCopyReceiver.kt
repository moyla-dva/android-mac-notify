package com.vainve.androidmacnotify.notify

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.Toast

class ClipboardCopyReceiver : BroadcastReceiver() {
    companion object {
        private const val ACTION_COPY_TEXT = "com.vainve.androidmacnotify.action.COPY_SHARED_TEXT"
        private const val EXTRA_TEXT = "extra_shared_text"
        private const val EXTRA_NOTIFICATION_ID = "extra_notification_id"

        fun createIntent(context: Context, text: String, notificationId: Int): Intent {
            return Intent(context, ClipboardCopyReceiver::class.java).apply {
                action = ACTION_COPY_TEXT
                putExtra(EXTRA_TEXT, text)
                putExtra(EXTRA_NOTIFICATION_ID, notificationId)
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_COPY_TEXT) return
        val text = intent.getStringExtra(EXTRA_TEXT)?.trim().orEmpty()
        if (text.isEmpty()) return

        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText("Mac 剪贴板", text))

        val notificationId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, -1)
        if (notificationId >= 0) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            manager?.cancel(notificationId)
        }

        // Android 13+ already shows a native system clipboard confirmation overlay
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            Toast.makeText(context, "已复制到剪贴板", Toast.LENGTH_SHORT).show()
        }
    }
}
