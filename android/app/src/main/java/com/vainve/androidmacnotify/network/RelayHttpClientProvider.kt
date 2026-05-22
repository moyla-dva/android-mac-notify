package com.vainve.androidmacnotify.network

import com.vainve.androidmacnotify.data.AppConfigStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

internal data class RelayHttpClients(
    val client: OkHttpClient,
    val fileTransferClient: OkHttpClient,
    val tlsSha256Fingerprint: String?,
) {
    fun url(host: String, port: Int, path: String): String {
        return localHttpUrl(host, port, path, tlsSha256Fingerprint)
    }
}

internal class RelayHttpClientProvider(
    private val configStore: AppConfigStore? = null,
    private val baseClient: OkHttpClient = OkHttpClient(),
) {
    @Volatile
    private var lastFingerprint: String? = null
    @Volatile
    private var cachedClient: OkHttpClient? = null
    @Volatile
    private var cachedFileTransferClient: OkHttpClient? = null

    fun clients(): RelayHttpClients {
        val fingerprint = currentFingerprint()

        val curClient = cachedClient
        val curFileClient = cachedFileTransferClient
        if (curClient != null && curFileClient != null && fingerprint == lastFingerprint) {
            return RelayHttpClients(curClient, curFileClient, fingerprint)
        }

        synchronized(this) {
            val doubleCheckClient = cachedClient
            val doubleCheckFileClient = cachedFileTransferClient
            if (doubleCheckClient != null && doubleCheckFileClient != null && fingerprint == lastFingerprint) {
                return RelayHttpClients(doubleCheckClient, doubleCheckFileClient, fingerprint)
            }

            val client = if (fingerprint != null) {
                LocalNetworkClientHelper.createPinnedClient(fingerprint)
            } else {
                baseClient
            }

            val fileClient = client.newBuilder()
                .callTimeout(0, TimeUnit.MILLISECONDS)
                .readTimeout(0, TimeUnit.MILLISECONDS)
                .writeTimeout(0, TimeUnit.MILLISECONDS)
                .build()

            cachedClient = client
            cachedFileTransferClient = fileClient
            lastFingerprint = fingerprint
            return RelayHttpClients(client, fileClient, fingerprint)
        }
    }

    private fun currentFingerprint(): String? {
        return configStore?.let {
            runBlocking {
                try {
                    it.configFlow.first().tlsSha256Fingerprint?.takeIf { fingerprint -> fingerprint.isNotBlank() }
                } catch (e: Exception) {
                    null
                }
            }
        }
    }
}
