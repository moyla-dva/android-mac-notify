package com.vainve.androidmacnotify.network

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

internal class RelaySessionApi(
    private val clientProvider: RelayHttpClientProvider,
) {
    fun sendHeartbeat(
        host: String,
        port: Int,
        deviceToken: String,
        deviceId: String,
        networkType: String,
    ): Result<HeartbeatRelayResponse> {
        return runCatching {
            val clients = clientProvider.clients()
            val json = JSONObject()
                .put("deviceId", deviceId)
                .put("sentAt", System.currentTimeMillis())
                .put("networkType", networkType)

            val request = Request.Builder()
                .url(clients.url(host, port, "/api/v1/session/heartbeat"))
                .header("Authorization", "Bearer $deviceToken")
                .post(json.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            clients.client.newCall(request).execute().use { response ->
                val responseBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw relayApiException(
                        operation = "Heartbeat",
                        statusCode = response.code,
                        responseBody = responseBody,
                    )
                }
                val responseJson = JSONObject(responseBody)
                HeartbeatRelayResponse(
                    ok = responseJson.optBoolean("ok", false),
                    serverTime = responseJson.optLong("serverTime"),
                    sessionState = responseJson.optString("sessionState", "unknown"),
                )
            }
        }
    }

    fun updateRelayState(
        host: String,
        port: Int,
        deviceToken: String,
        deviceId: String,
        relayState: String,
    ): Result<RelayStateUpdateResponse> {
        return runCatching {
            val clients = clientProvider.clients()
            val json = JSONObject()
                .put("deviceId", deviceId)
                .put("relayState", relayState)
                .put("sentAt", System.currentTimeMillis())

            val request = Request.Builder()
                .url(clients.url(host, port, "/api/v1/session/relay-state"))
                .header("Authorization", "Bearer $deviceToken")
                .post(json.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            clients.client.newCall(request).execute().use { response ->
                val responseBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw relayApiException(
                        operation = "Relay state update",
                        statusCode = response.code,
                        responseBody = responseBody,
                    )
                }
                val responseJson = JSONObject(responseBody)
                RelayStateUpdateResponse(
                    ok = responseJson.optBoolean("ok", false),
                    serverTime = responseJson.optLong("serverTime"),
                    sessionState = responseJson.optString("sessionState", "unknown"),
                )
            }
        }
    }

    fun forgetSession(
        host: String,
        port: Int,
        deviceToken: String,
        deviceId: String,
    ): Result<SessionForgetResponse> {
        return runCatching {
            val clients = clientProvider.clients()
            val json = JSONObject()
                .put("deviceId", deviceId)
                .put("sentAt", System.currentTimeMillis())

            val request = Request.Builder()
                .url(clients.url(host, port, "/api/v1/session/forget"))
                .header("Authorization", "Bearer $deviceToken")
                .post(json.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            clients.client.newCall(request).execute().use { response ->
                val responseBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw relayApiException(
                        operation = "Session forget",
                        statusCode = response.code,
                        responseBody = responseBody,
                    )
                }
                val responseJson = JSONObject(responseBody)
                SessionForgetResponse(
                    ok = responseJson.optBoolean("ok", false),
                    serverTime = responseJson.optLong("serverTime"),
                    sessionState = responseJson.optString("sessionState", "unknown"),
                )
            }
        }
    }
}
