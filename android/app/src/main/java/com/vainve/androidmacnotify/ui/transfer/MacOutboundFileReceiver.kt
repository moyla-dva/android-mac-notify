package com.vainve.androidmacnotify.ui.transfer

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.vainve.androidmacnotify.network.MacOutboundFileDownload
import java.io.File

class MacOutboundFileReceiver(private val context: Context) {
    fun save(download: MacOutboundFileDownload): String {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            saveToMediaStore(download)
        } else {
            saveToAppExternalDownloads(download)
        }
    }

    private fun saveToMediaStore(download: MacOutboundFileDownload): String {
        val resolver = context.contentResolver
        val displayName = uniqueDisplayName(download.fileName)
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, displayName)
            put(MediaStore.Downloads.MIME_TYPE, download.mimeType ?: "application/octet-stream")
            put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/Android Mac Notify")
            put(MediaStore.Downloads.IS_PENDING, 1)
            if (download.size > 0L) {
                put(MediaStore.Downloads.SIZE, download.size)
            }
        }

        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: error("无法创建下载文件")
        try {
            resolver.openOutputStream(uri)?.use { output ->
                download.inputStream.copyTo(output)
            } ?: error("无法打开下载文件")

            resolver.update(
                uri,
                ContentValues().apply {
                    put(MediaStore.Downloads.IS_PENDING, 0)
                },
                null,
                null,
            )
            return "Downloads/Android Mac Notify/$displayName"
        } catch (error: Throwable) {
            resolver.delete(uri, null, null)
            throw error
        }
    }

    private fun saveToAppExternalDownloads(download: MacOutboundFileDownload): String {
        val directory = File(
            context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS),
            "Android Mac Notify",
        )
        directory.mkdirs()
        val targetFile = uniqueFile(directory, download.fileName)
        targetFile.outputStream().use { output ->
            download.inputStream.copyTo(output)
        }
        return targetFile.absolutePath
    }

    private fun uniqueDisplayName(fileName: String): String {
        val directory = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
            "Android Mac Notify",
        )
        return uniqueFile(directory, fileName).name
    }

    private fun uniqueFile(directory: File, fileName: String): File {
        val safeName = fileName.ifBlank { "Mac 文件" }
        val dotIndex = safeName.lastIndexOf('.').takeIf { it > 0 }
        val baseName = dotIndex?.let { safeName.substring(0, it) } ?: safeName
        val extension = dotIndex?.let { safeName.substring(it) }.orEmpty()

        var candidate = File(directory, safeName)
        var index = 1
        while (candidate.exists()) {
            candidate = File(directory, "$baseName $index$extension")
            index += 1
        }
        return candidate
    }
}
