package com.vainve.androidmacnotify.network

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException

internal class MacOutboxApi(
    private val clientProvider: RelayHttpClientProvider,
) {
    fun listMacOutboundFiles(
        host: String,
        port: Int,
        deviceToken: String,
    ): Result<List<MacOutboundFile>> {
        return runCatching {
            val clients = clientProvider.clients()
            val request = Request.Builder()
                .url(clients.url(host, port, "/api/v1/outbox/files"))
                .header("Authorization", "Bearer $deviceToken")
                .get()
                .build()

            clients.client.newCall(request).execute().use { response ->
                val responseBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw relayApiException(
                        operation = "Outbound file list",
                        statusCode = response.code,
                        responseBody = responseBody,
                    )
                }

                val array = JSONObject(responseBody).optJSONArray("files")
                    ?: return@use emptyList()
                buildList {
                    for (index in 0 until array.length()) {
                        val item = array.optJSONObject(index) ?: continue
                        val id = item.optString("id")
                        val fileName = item.optString("fileName")
                        if (id.isBlank() || fileName.isBlank()) continue
                        add(
                            MacOutboundFile(
                                id = id,
                                fileName = fileName,
                                size = item.optLong("size"),
                                mimeType = item.optString("mimeType").takeIf { it.isNotBlank() },
                                createdAt = item.optLong("createdAt"),
                            )
                        )
                    }
                }
            }
        }
    }

    fun downloadMacOutboundFile(
        host: String,
        port: Int,
        deviceToken: String,
        file: MacOutboundFile,
        cacheDir: java.io.File,
        progressCallback: (bytesDownloaded: Long, totalBytes: Long) -> Unit,
        save: (MacOutboundFileDownload) -> String,
    ): Result<MacOutboundFileDownloadResult> {
        return runCatching {
            val clients = clientProvider.clients()
            val partFile = java.io.File(cacheDir, "${file.id}.part")
            val existingBytes = if (partFile.exists()) partFile.length() else 0L

            val requestBuilder = Request.Builder()
                .url(clients.url(host, port, "/api/v1/outbox/files/${file.id}/content"))
                .header("Authorization", "Bearer $deviceToken")

            if (existingBytes > 0 && existingBytes < file.size) {
                requestBuilder.header("Range", "bytes=$existingBytes-")
            }

            val request = requestBuilder.get().build()

            clients.fileTransferClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful && response.code != 206) {
                    val responseBody = response.body?.string().orEmpty()
                    throw relayApiException(
                        operation = "Outbound file download",
                        statusCode = response.code,
                        responseBody = responseBody,
                    )
                }

                val body = response.body ?: throw IOException("Mac did not return a file body")
                val append = response.code == 206
                val outputStream = java.io.FileOutputStream(partFile, append)

                var totalBytesWritten = if (append) existingBytes else 0L
                progressCallback(totalBytesWritten, file.size)

                var lastReportedTime = 0L
                body.byteStream().use { input ->
                    outputStream.use { output ->
                        val buffer = ByteArray(64 * 1024)
                        var bytesRead: Int
                        while (input.read(buffer).also { bytesRead = it } != -1) {
                            output.write(buffer, 0, bytesRead)
                            totalBytesWritten += bytesRead

                            val now = System.currentTimeMillis()
                            if (now - lastReportedTime > 250L || totalBytesWritten == file.size) {
                                lastReportedTime = now
                                progressCallback(totalBytesWritten, file.size)
                            }
                        }
                    }
                }

                if (partFile.length() != file.size) {
                    throw IOException("Downloaded size (${partFile.length()}) does not match expected size (${file.size})")
                }

                val inputStream = java.io.FileInputStream(partFile)
                val savedPath = try {
                    save(
                        MacOutboundFileDownload(
                            fileId = file.id,
                            fileName = file.fileName,
                            mimeType = file.mimeType ?: body.contentType()?.toString(),
                            size = file.size,
                            inputStream = inputStream,
                        )
                    )
                } finally {
                    inputStream.close()
                }

                partFile.delete()

                MacOutboundFileDownloadResult(
                    fileId = file.id,
                    fileName = file.fileName,
                    savedPath = savedPath,
                    size = file.size,
                )
            }
        }
    }

    fun ackMacOutboundFile(
        host: String,
        port: Int,
        deviceToken: String,
        deviceId: String,
        fileId: String,
        savedPath: String,
    ): Result<Unit> {
        return runCatching {
            val clients = clientProvider.clients()
            val json = JSONObject()
                .put("deviceId", deviceId)
                .put("receivedAt", System.currentTimeMillis())
                .put("savedPath", savedPath)

            val request = Request.Builder()
                .url(clients.url(host, port, "/api/v1/outbox/files/$fileId/ack"))
                .header("Authorization", "Bearer $deviceToken")
                .post(json.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            clients.client.newCall(request).execute().use { response ->
                val responseBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw relayApiException(
                        operation = "Outbound file ack",
                        statusCode = response.code,
                        responseBody = responseBody,
                    )
                }
            }
        }
    }
}
