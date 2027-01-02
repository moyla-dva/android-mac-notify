package com.vainve.androidmacnotify

import android.app.Activity
import android.app.DownloadManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast

/**
 * Transparent trampoline activity for opening files received from Mac:
 * - For APKs on Android 8+, checks `canRequestPackageInstalls()` and guides to Settings if not yet granted.
 * - For all other files, opens with `ACTION_VIEW` and falls back to chooser/Downloads if no direct handler exists.
 */
class OpenReceivedFileActivity : Activity() {
    companion object {
        private const val EXTRA_FILE_URI = "extra_file_uri"
        private const val EXTRA_MIME_TYPE = "extra_mime_type"
        private const val EXTRA_IS_APK = "extra_is_apk"

        fun createIntent(
            context: Context,
            contentUri: Uri?,
            mimeType: String?,
            isApk: Boolean,
        ): Intent {
            return Intent(context, OpenReceivedFileActivity::class.java).apply {
                putExtra(EXTRA_FILE_URI, contentUri?.toString())
                putExtra(EXTRA_MIME_TYPE, mimeType)
                putExtra(EXTRA_IS_APK, isApk)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val uriString = intent.getStringExtra(EXTRA_FILE_URI)
        val mimeType = intent.getStringExtra(EXTRA_MIME_TYPE) ?: "*/*"
        val isApk = intent.getBooleanExtra(EXTRA_IS_APK, false)
        val contentUri = uriString?.let { runCatching { Uri.parse(it) }.getOrNull() }

        if (contentUri == null) {
            val openedDownloads = runCatching {
                startActivity(
                    Intent(DownloadManager.ACTION_VIEW_DOWNLOADS).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                )
            }.isSuccess
            if (!openedDownloads) {
                Toast.makeText(this, "文件已保存到 下载/Android Mac Notify", Toast.LENGTH_LONG).show()
            }
            finish()
            return
        }

        if (isApk && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !packageManager.canRequestPackageInstalls()) {
            Toast.makeText(this, "请允许「安装未知应用」后再次点击通知安装", Toast.LENGTH_LONG).show()
            val settingsIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:$packageName"),
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { startActivity(settingsIntent) }
            finish()
            return
        }

        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(contentUri, if (isApk) "application/vnd.android.package-archive" else mimeType)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        try {
            startActivity(viewIntent)
        } catch (_: ActivityNotFoundException) {
            try {
                startActivity(Intent.createChooser(viewIntent, "选择打开方式"))
            } catch (_: Throwable) {
                Toast.makeText(this, "暂无可打开此文件的应用，文件位于 下载/Android Mac Notify", Toast.LENGTH_LONG).show()
            }
        } catch (_: Throwable) {
            Toast.makeText(this, "无法直接打开文件，请前往 下载/Android Mac Notify 查看", Toast.LENGTH_LONG).show()
        }

        finish()
    }
}
