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
    private val client: OkHttpClient = LocalNetworkClientHelper.createUnsafeClient(2),
) {
    fun fetchDiscovery(
        host: String,
        port: Int,
    ): Result<MacDiscoveryResult> {
        val httpAttempt = runCatching {
            fetchDiscoveryFromUrl(
                url = localHttpUrl(host, port, "/api/v1/discovery", tlsSha256Fingerprint = null),
                host = host,
                port = port,
            )
        }
        if (httpAttempt.isSuccess) return httpAttempt

        return runCatching {
            fetchDiscoveryFromUrl(
                url = localHttpUrl(host, port, "/api/v1/discovery", tlsSha256Fingerprint = "tls"),
                host = host,
                port = port,
            )
        }.recoverCatching {
            throw httpAttempt.exceptionOrNull() ?: it
        }
    }

    private fun fetchDiscoveryFromUrl(
        url: String,
        host: String,
        port: Int,
    ): MacDiscoveryResult {
        val request = Request.Builder()
            .url(url)
            .get()
            .build()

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
                tlsSha256Fingerprint = json.optString("tlsSha256Fingerprint").ifBlank { null },
            )
        }
    }
}
