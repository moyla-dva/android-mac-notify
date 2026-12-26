package com.vainve.androidmacnotify.ui.transfer

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import com.vainve.androidmacnotify.network.MacOutboundFileDownload
import java.io.File

data class SavedMacOutboundFile(
    val displayPath: String,
    val fileName: String,
    val mimeType: String?,
    val contentUri: Uri? = null,
)

class MacOutboundFileReceiver(
    private val context: Context,
    private val onFileSaved: (SavedMacOutboundFile) -> Unit = {},
) {
    fun save(download: MacOutboundFileDownload): String {
        val saved = saveWithMetadata(download)
        onFileSaved(saved)
        return saved.displayPath
    }

    fun saveWithMetadata(download: MacOutboundFileDownload): SavedMacOutboundFile {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            saveToMediaStore(download)
        } else {
            saveToAppExternalDownloads(download)
        }
    }

    private fun saveToMediaStore(download: MacOutboundFileDownload): SavedMacOutboundFile {
        val resolver = context.contentResolver
        val requestedName = sanitizeFileName(download.fileName)
        val resolvedMimeType = resolveMimeType(requestedName, download.mimeType)
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, requestedName)
            put(MediaStore.Downloads.MIME_TYPE, resolvedMimeType)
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
            val actualName = queryDisplayName(resolver, uri) ?: requestedName
            return SavedMacOutboundFile(
                displayPath = "Downloads/Android Mac Notify/$actualName",
                fileName = actualName,
                mimeType = resolvedMimeType,
                contentUri = uri,
            )
        } catch (error: Throwable) {
            resolver.delete(uri, null, null)
            throw error
        }
    }

    private fun queryDisplayName(resolver: android.content.ContentResolver, uri: Uri): String? {
        return runCatching {
            resolver.query(uri, arrayOf(MediaStore.Downloads.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    cursor.getString(0)?.takeIf { it.isNotBlank() }
                } else {
                    null
                }
            }
        }.getOrNull()
    }

    private fun saveToAppExternalDownloads(download: MacOutboundFileDownload): SavedMacOutboundFile {
        val directory = File(
            context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS),
            "Android Mac Notify",
        )
        directory.mkdirs()
        val targetFile = uniqueFile(directory, sanitizeFileName(download.fileName))
        targetFile.outputStream().use { output ->
            download.inputStream.copyTo(output)
        }
        return SavedMacOutboundFile(
            displayPath = targetFile.absolutePath,
            fileName = targetFile.name,
            mimeType = resolveMimeType(targetFile.name, download.mimeType),
            contentUri = null,
        )
    }

    private fun sanitizeFileName(rawName: String): String {
        val base = rawName
            .substringAfterLast('/')
            .substringAfterLast('\\')
            .replace("\u0000", "")
            .replace(Regex("[\\r\\n\\t]"), " ")
            .trim()
        if (base.isBlank() || base == "." || base == "..") {
            return "Mac 文件"
        }
        return base
    }

    private fun resolveMimeType(fileName: String, declaredMimeType: String?): String {
        val normalized = declaredMimeType?.trim()?.takeIf { it.isNotBlank() && it != "application/octet-stream" }
        if (normalized != null) return normalized
        if (fileName.endsWith(".apk", ignoreCase = true)) {
            return "application/vnd.android.package-archive"
        }
        val extension = fileName.substringAfterLast('.', "").lowercase()
        if (extension.isNotEmpty()) {
            MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension)?.let { return it }
        }
        return "application/octet-stream"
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
