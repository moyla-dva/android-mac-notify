package com.vainve.androidmacnotify.network

import android.util.Base64
import com.vainve.androidmacnotify.data.AppConfigStore
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.RequestBody
import org.json.JSONObject
import java.io.IOException
import java.io.InputStream

data class NotificationRelayPayload(
    val eventId: String,
    val deviceId: String,
    val appPackage: String,
    val appName: String,
    val title: String,
    val text: String,
    val decisionText: String? = null,
    val postedAt: Long,
    val notificationKey: String,
)

data class SharedFileRelayPayload(
    val deviceId: String,
    val shareId: String,
    val batchId: String? = null,
    val batchIndex: Int? = null,
    val batchTotal: Int? = null,
    val fileName: String,
    val mimeType: String?,
    val size: Long,
    val sharedAt: Long,
    val fileBody: RequestBody,
    val onCallCreated: (Call) -> Unit = {},
    val cleanup: () -> Unit = {},
)

data class SharedFileRelayResponse(
    val accepted: Boolean,
    val shareId: String,
    val fileName: String,
    val savedPath: String?,
    val size: Long,
)

data class SharedTextRelayPayload(
    val deviceId: String,
    val shareId: String,
    val text: String,
    val sharedAt: Long,
)

data class SharedTextRelayResponse(
    val accepted: Boolean,
    val shareId: String,
)

data class MacOutboundFile(
    val id: String,
    val fileName: String,
    val size: Long,
    val mimeType: String?,
    val createdAt: Long,
)

data class MacOutboundFileDownload(
    val fileId: String,
    val fileName: String,
    val mimeType: String?,
    val size: Long,
    val inputStream: InputStream,
)

data class MacOutboundFileDownloadResult(
    val fileId: String,
    val fileName: String,
    val savedPath: String,
    val size: Long,
)

data class HeartbeatRelayResponse(
    val ok: Boolean,
    val serverTime: Long,
    val sessionState: String,
) {
    val acceptsSession: Boolean
        get() = ok && sessionState != "unpaired"
}

data class RelayStateUpdateResponse(
    val ok: Boolean,
    val serverTime: Long,
    val sessionState: String,
)

data class SessionForgetResponse(
    val ok: Boolean,
    val serverTime: Long,
    val sessionState: String,
)

class RelayApiException(
    val statusCode: Int,
    val code: String?,
    val serverMessage: String?,
    val retryable: Boolean?,
    operation: String,
    responseBody: String,
) : IOException(
    buildString {
        append("$operation failed ($statusCode)")
        if (!code.isNullOrBlank()) append(" [$code]")
        if (!serverMessage.isNullOrBlank()) append(": $serverMessage")
        if (serverMessage.isNullOrBlank() && responseBody.isNotBlank()) append(": $responseBody")
    }
)

class RelayApi(
    configStore: AppConfigStore? = null,
    baseClient: OkHttpClient = OkHttpClient(),
) {
    constructor(baseClient: OkHttpClient) : this(configStore = null, baseClient = baseClient)

    private val clientProvider = RelayHttpClientProvider(configStore, baseClient)
    private val sessionApi = RelaySessionApi(clientProvider)
    private val notificationApi = RelayNotificationApi(clientProvider)
    private val shareApi = RelayShareApi(clientProvider)
    private val outboxApi = MacOutboxApi(clientProvider)

    fun sendHeartbeat(
        host: String,
        port: Int,
        deviceToken: String,
        deviceId: String,
        networkType: String,
    ): Result<HeartbeatRelayResponse> {
        return sessionApi.sendHeartbeat(host, port, deviceToken, deviceId, networkType)
    }

    fun updateRelayState(
        host: String,
        port: Int,
        deviceToken: String,
        deviceId: String,
        relayState: String,
    ): Result<RelayStateUpdateResponse> {
        return sessionApi.updateRelayState(host, port, deviceToken, deviceId, relayState)
    }

    fun forgetSession(
        host: String,
        port: Int,
        deviceToken: String,
        deviceId: String,
    ): Result<SessionForgetResponse> {
        return sessionApi.forgetSession(host, port, deviceToken, deviceId)
    }

    fun sendNotificationEvent(
        host: String,
        port: Int,
        deviceToken: String,
        payload: NotificationRelayPayload,
    ): Result<Unit> {
        return notificationApi.sendNotificationEvent(host, port, deviceToken, payload)
    }

    fun sendSharedFile(
        host: String,
        port: Int,
        deviceToken: String,
        payload: SharedFileRelayPayload,
    ): Result<SharedFileRelayResponse> {
        return shareApi.sendSharedFile(host, port, deviceToken, payload)
    }

    fun sendSharedText(
        host: String,
        port: Int,
        deviceToken: String,
        payload: SharedTextRelayPayload,
    ): Result<SharedTextRelayResponse> {
        return shareApi.sendSharedText(host, port, deviceToken, payload)
    }

    fun listMacOutboundFiles(
        host: String,
        port: Int,
        deviceToken: String,
    ): Result<List<MacOutboundFile>> {
        return outboxApi.listMacOutboundFiles(host, port, deviceToken)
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
        return outboxApi.downloadMacOutboundFile(host, port, deviceToken, file, cacheDir, progressCallback, save)
    }

    fun ackMacOutboundFile(
        host: String,
        port: Int,
        deviceToken: String,
        deviceId: String,
        fileId: String,
        savedPath: String,
    ): Result<Unit> {
        return outboxApi.ackMacOutboundFile(host, port, deviceToken, deviceId, fileId, savedPath)
    }
}

fun Throwable.isPermanentRelayAuthFailure(): Boolean {
    val error = this as? RelayApiException ?: return false
    return error.statusCode == 401 ||
        error.statusCode == 403 ||
        error.code == "INVALID_DEVICE_TOKEN" ||
        error.code == "DEVICE_TOKEN_DEVICE_MISMATCH" ||
        error.code == "DEVICE_NOT_REGISTERED"
}

fun Throwable.isMacReceiverPaused(): Boolean {
    val error = this as? RelayApiException ?: return false
    return error.code == "MAC_RECEIVER_PAUSED"
}

fun Throwable.isMacFileSaveFailure(): Boolean {
    val error = this as? RelayApiException ?: return false
    return error.code == "INSUFFICIENT_STORAGE" ||
        error.code == "FILE_SAVE_FAILED"
}

fun Throwable.isRetryableRelayFailure(defaultValue: Boolean = true): Boolean {
    val error = this as? RelayApiException ?: return defaultValue
    return error.retryable ?: defaultValue
}

fun Throwable.toRelayStatusMessage(defaultMessage: String = "无法连接到 Mac"): String {
    val error = this as? RelayApiException
    return error?.serverMessage
        ?.takeIf { it.isNotBlank() }
        ?: message?.takeIf { it.isNotBlank() }
        ?: defaultMessage
}

internal fun relayApiException(
    operation: String,
    statusCode: Int,
    responseBody: String,
): RelayApiException {
    val errorObject = runCatching {
        JSONObject(responseBody).optJSONObject("error")
    }.getOrNull()

    return RelayApiException(
        statusCode = statusCode,
        code = errorObject?.optString("code")?.takeIf { it.isNotBlank() },
        serverMessage = errorObject?.optString("message")?.takeIf { it.isNotBlank() },
        retryable = errorObject?.takeIf { it.has("retryable") }?.optBoolean("retryable"),
        operation = operation,
        responseBody = responseBody,
    )
}

internal fun String.utf8Base64Header(): String {
    return Base64.encodeToString(toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
}
