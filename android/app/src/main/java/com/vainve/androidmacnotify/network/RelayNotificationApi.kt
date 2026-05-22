package com.vainve.androidmacnotify.network

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

internal class RelayNotificationApi(
    private val clientProvider: RelayHttpClientProvider,
) {
    fun sendNotificationEvent(
        host: String,
        port: Int,
        deviceToken: String,
        payload: NotificationRelayPayload,
    ): Result<Unit> {
        return runCatching {
            val clients = clientProvider.clients()
            val json = JSONObject()
                .put("eventId", payload.eventId)
                .put("deviceId", payload.deviceId)
                .put("appPackage", payload.appPackage)
                .put("appName", payload.appName)
                .put("title", payload.title)
                .put("text", payload.text)
                .put("postedAt", payload.postedAt)
                .put("notificationKey", payload.notificationKey)
            payload.decisionText
                ?.takeIf { it.isNotBlank() && it != payload.text }
                ?.let { json.put("decisionText", it) }

            val request = Request.Builder()
                .url(clients.url(host, port, "/api/v1/events/notification"))
                .header("Authorization", "Bearer $deviceToken")
                .post(json.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            clients.client.newCall(request).execute().use { response ->
                val responseBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw relayApiException(
                        operation = "Notification relay",
                        statusCode = response.code,
                        responseBody = responseBody,
                    )
                }
            }
        }
    }
}
