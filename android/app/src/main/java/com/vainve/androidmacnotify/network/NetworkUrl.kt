package com.vainve.androidmacnotify.network

internal fun hostForUrl(host: String): String {
    val trimmed = host.trim()
    if (!trimmed.contains(":")) return trimmed
    return "[${trimmed.replace("%", "%25")}]"
}

internal fun localHttpScheme(tlsSha256Fingerprint: String?): String {
    return if (tlsSha256Fingerprint.isNullOrBlank()) "http" else "https"
}

internal fun localWebSocketScheme(tlsSha256Fingerprint: String?): String {
    return if (tlsSha256Fingerprint.isNullOrBlank()) "ws" else "wss"
}

internal fun localHttpUrl(
    host: String,
    port: Int,
    path: String,
    tlsSha256Fingerprint: String?,
): String {
    return "${localHttpScheme(tlsSha256Fingerprint)}://${hostForUrl(host)}:$port${normalizedLocalPath(path)}"
}

internal fun localWebSocketUrl(
    host: String,
    port: Int,
    path: String,
    tlsSha256Fingerprint: String?,
): String {
    return "${localWebSocketScheme(tlsSha256Fingerprint)}://${hostForUrl(host)}:$port${normalizedLocalPath(path)}"
}

private fun normalizedLocalPath(path: String): String {
    return if (path.startsWith("/")) path else "/$path"
}
