package com.vainve.androidmacnotify.notify

import org.json.JSONObject

internal data class RelayWebSocketEvent(
    val event: String,
    val data: String?,
)

internal object RelayWebSocketEventCodec {
    const val OUTBOX_CHANGED = "outbox_changed"
    const val SHARED_TEXT = "shared_text"

    fun decode(text: String): RelayWebSocketEvent? {
        return runCatching {
            val json = JSONObject(text)
            val event = json.optString("event").takeIf { it.isNotBlank() }
            if (event == null) {
                null
            } else {
                RelayWebSocketEvent(
                    event = event,
                    data = if (json.has("data") && !json.isNull("data")) json.optString("data") else null,
                )
            }
        }.getOrNull()
    }

    fun shouldSyncOutbox(text: String): Boolean {
        return decode(text)?.event == OUTBOX_CHANGED
    }

    fun extractSharedText(text: String): String? {
        val event = decode(text) ?: return null
        if (event.event != SHARED_TEXT) return null
        return event.data?.trim()?.takeIf { it.isNotEmpty() }
    }
}
