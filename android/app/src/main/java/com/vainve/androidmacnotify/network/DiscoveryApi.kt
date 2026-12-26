package com.vainve.androidmacnotify.network

import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

data class MacDiscoveryResult(
    val serviceName: String = "",
    val protocolVersion: Int,
    val serviceType: String,
    val macDeviceId: String,
    val macDisplayName: String,
    val host: String,
    val port: Int,
    val tlsSha256Fingerprint: String? = null,
)

class DiscoveryApi(
    private val client: OkHttpClient = defaultClient,
) {
    companion object {
        val defaultClient: OkHttpClient by lazy { LocalNetworkClientHelper.createUnsafeClient(2) }
        val fastClient: OkHttpClient by lazy { LocalNetworkClientHelper.createUnsafeClient(1) }
    }

    fun fetchDiscovery(
        host: String,
        port: Int,
        requestTag: Any? = null,
    ): Result<MacDiscoveryResult> {
        val httpAttempt = runCatching {
            fetchDiscoveryFromUrl(
                url = localHttpUrl(host, port, "/api/v1/discovery", tlsSha256Fingerprint = null),
                host = host,
                port = port,
                requestTag = requestTag,
            )
        }
        if (httpAttempt.isSuccess) return httpAttempt

        return runCatching {
            fetchDiscoveryFromUrl(
                url = localHttpUrl(host, port, "/api/v1/discovery", tlsSha256Fingerprint = "tls"),
                host = host,
                port = port,
                requestTag = requestTag,
            )
        }.recoverCatching {
            throw httpAttempt.exceptionOrNull() ?: it
        }
    }

    fun cancelTaggedCalls(requestTag: Any) {
        for (call in client.dispatcher.queuedCalls()) {
            if (call.request().tag() == requestTag) call.cancel()
        }
        for (call in client.dispatcher.runningCalls()) {
            if (call.request().tag() == requestTag) call.cancel()
        }
    }

    private fun fetchDiscoveryFromUrl(
        url: String,
        host: String,
        port: Int,
        requestTag: Any? = null,
    ): MacDiscoveryResult {
        val requestBuilder = Request.Builder()
            .url(url)
            .get()
        if (requestTag != null) {
            requestBuilder.tag(requestTag)
        }
        val request = requestBuilder.build()

        return client.newCall(request).execute().use { response ->
            val responseBody = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                error("Discovery failed (${response.code}): $responseBody")
            }

            val json = JSONObject(responseBody)
            MacDiscoveryResult(
                protocolVersion = json.optInt("protocolVersion", 1),
                serviceType = json.optString("serviceType"),
                macDeviceId = json.getString("macDeviceId"),
                macDisplayName = json.getString("macDisplayName"),
                host = host,
                port = json.optInt("port", port),
                tlsSha256Fingerprint = if (json.has("tlsSha256Fingerprint") && !json.isNull("tlsSha256Fingerprint")) {
                    json.optString("tlsSha256Fingerprint").ifBlank { null }
                } else {
                    null
                },
            )
        }
    }
}
