package com.vainve.androidmacnotify.network

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

internal class RelayShareApi(
    private val clientProvider: RelayHttpClientProvider,
) {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    fun sendSharedText(
        host: String,
        port: Int,
        deviceToken: String,
        payload: SharedTextRelayPayload,
    ): Result<SharedTextRelayResponse> {
        return runCatching {
            val clients = clientProvider.clients()
            val bodyJson = JSONObject()
                .put("deviceId", payload.deviceId)
                .put("shareId", payload.shareId)
                .put("text", payload.text)
                .put("sharedAt", payload.sharedAt)
                .toString()

            val request = Request.Builder()
                .url(clients.url(host, port, "/api/v1/share/text"))
                .header("Authorization", "Bearer $deviceToken")
                .post(bodyJson.toRequestBody(jsonMediaType))
                .build()

            clients.client.newCall(request).execute().use { response ->
                val responseBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw relayApiException(
                        operation = "Text delivery",
                        statusCode = response.code,
                        responseBody = responseBody,
                    )
                }

                val responseJson = JSONObject(responseBody)
                SharedTextRelayResponse(
                    accepted = responseJson.optBoolean("accepted", true),
                    shareId = responseJson.optString("shareId").takeIf { it.isNotBlank() } ?: payload.shareId,
                )
            }
        }
    }

    fun sendSharedFile(
        host: String,
        port: Int,
        deviceToken: String,
        payload: SharedFileRelayPayload,
    ): Result<SharedFileRelayResponse> {
        return runCatching {
            val clients = clientProvider.clients()
            val requestBuilder = Request.Builder()
                .url(clients.url(host, port, "/api/v1/share/file"))
                .header("Authorization", "Bearer $deviceToken")
                .header("X-AMN-Upload-Mode", "stream")
                .header("X-AMN-Device-Id", payload.deviceId)
                .header("X-AMN-Share-Id", payload.shareId)
                .header("X-AMN-File-Name-B64", payload.fileName.utf8Base64Header())
                .header("X-AMN-Mime-Type", payload.mimeType.orEmpty())
                .header("X-AMN-Shared-At", payload.sharedAt.toString())

            payload.batchId?.takeIf { it.isNotBlank() }?.let { batchId ->
                requestBuilder.header("X-AMN-Batch-Id", batchId)
            }
            payload.batchIndex?.let { batchIndex ->
                requestBuilder.header("X-AMN-Batch-Index", batchIndex.toString())
            }
            payload.batchTotal?.let { batchTotal ->
                requestBuilder.header("X-AMN-Batch-Total", batchTotal.toString())
            }

            val request = requestBuilder
                .post(payload.fileBody)
                .build()

            val call = clients.fileTransferClient.newCall(request)
            payload.onCallCreated(call)
            call.execute().use { response ->
                val responseBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw relayApiException(
                        operation = "File delivery",
                        statusCode = response.code,
                        responseBody = responseBody,
                    )
                }

                val responseJson = JSONObject(responseBody)
                SharedFileRelayResponse(
                    accepted = responseJson.optBoolean("accepted", true),
                    shareId = responseJson.optString("shareId").takeIf { it.isNotBlank() } ?: payload.shareId,
                    fileName = responseJson.optString("fileName").takeIf { it.isNotBlank() } ?: payload.fileName,
                    savedPath = responseJson.optString("savedPath").takeIf { it.isNotBlank() },
                    size = responseJson.optLong("size").takeIf { it > 0L } ?: payload.size,
                )
            }
        }
    }
}
