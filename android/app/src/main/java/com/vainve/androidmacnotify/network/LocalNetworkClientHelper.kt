package com.vainve.androidmacnotify.network

import okhttp3.OkHttpClient
import java.security.MessageDigest
import java.security.cert.X509Certificate
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

class FingerprintTrustManager(private val expectedFingerprint: String?) : X509TrustManager {
    override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) {}

    override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {
        if (chain.isNullOrEmpty()) {
            throw java.security.cert.CertificateException("Empty certificate chain")
        }
        val fingerprint = expectedFingerprint ?: return // Trust all if null (e.g., during discovery)

        val serverCert = chain[0]
        val sha256 = MessageDigest.getInstance("SHA-256")
        val der = serverCert.encoded
        val digest = sha256.digest(der)
        val hex = digest.joinToString("") { "%02x".format(it) }

        val expectedClean = fingerprint.lowercase().replace(":", "")
        if (hex != expectedClean) {
            throw java.security.cert.CertificateException(
                "Certificate fingerprint mismatch. Expected: $expectedClean, Found: $hex"
            )
        }
    }

    override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
}

object LocalNetworkClientHelper {
    fun createUnsafeClient(timeoutSeconds: Long = 10): OkHttpClient {
        val trustManager = FingerprintTrustManager(null)
        val sslContext = SSLContext.getInstance("TLS").apply {
            init(null, arrayOf<TrustManager>(trustManager), java.security.SecureRandom())
        }
        return OkHttpClient.Builder()
            .sslSocketFactory(sslContext.socketFactory, trustManager)
            .hostnameVerifier { _, _ -> true }
            .callTimeout(timeoutSeconds, TimeUnit.SECONDS)
            .connectTimeout(timeoutSeconds, TimeUnit.SECONDS)
            .readTimeout(timeoutSeconds, TimeUnit.SECONDS)
            .writeTimeout(timeoutSeconds, TimeUnit.SECONDS)
            .build()
    }

    fun createPinnedClient(fingerprint: String?, timeoutSeconds: Long = 10): OkHttpClient {
        if (fingerprint.isNullOrBlank()) {
            return OkHttpClient.Builder()
                .callTimeout(timeoutSeconds, TimeUnit.SECONDS)
                .connectTimeout(timeoutSeconds, TimeUnit.SECONDS)
                .readTimeout(timeoutSeconds, TimeUnit.SECONDS)
                .writeTimeout(timeoutSeconds, TimeUnit.SECONDS)
                .build()
        }

        val trustManager = FingerprintTrustManager(fingerprint)
        val sslContext = SSLContext.getInstance("TLS").apply {
            init(null, arrayOf<TrustManager>(trustManager), java.security.SecureRandom())
        }
        return OkHttpClient.Builder()
            .sslSocketFactory(sslContext.socketFactory, trustManager)
            .hostnameVerifier { _, _ -> true }
            .callTimeout(timeoutSeconds, TimeUnit.SECONDS)
            .connectTimeout(timeoutSeconds, TimeUnit.SECONDS)
            .readTimeout(timeoutSeconds, TimeUnit.SECONDS)
            .writeTimeout(timeoutSeconds, TimeUnit.SECONDS)
            .build()
    }

    fun createPinnedWebSocketClient(fingerprint: String?): OkHttpClient {
        if (fingerprint.isNullOrBlank()) {
            return OkHttpClient.Builder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(0, TimeUnit.MILLISECONDS)
                .writeTimeout(10, TimeUnit.SECONDS)
                .pingInterval(45, TimeUnit.SECONDS)
                .build()
        }

        val trustManager = FingerprintTrustManager(fingerprint)
        val sslContext = SSLContext.getInstance("TLS").apply {
            init(null, arrayOf<TrustManager>(trustManager), java.security.SecureRandom())
        }
        return OkHttpClient.Builder()
            .sslSocketFactory(sslContext.socketFactory, trustManager)
            .hostnameVerifier { _, _ -> true }
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(0, TimeUnit.MILLISECONDS) // Infinite read timeout for WS connections
            .writeTimeout(10, TimeUnit.SECONDS)
            .pingInterval(45, TimeUnit.SECONDS)
            .build()
    }
}
