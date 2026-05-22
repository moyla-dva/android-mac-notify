package com.vainve.androidmacnotify.notify

import org.json.JSONObject

internal data class RelayWebSocketEvent(
    val event: String,
    val data: String?,
)

internal object RelayWebSocketEventCodec {
    const val OUTBOX_CHANGED = "outbox_changed"

    fun decode(text: String): RelayWebSocketEvent? {
        return runCatching {
            val json = JSONObject(text)
            val event = json.optString("event").takeIf { it.isNotBlank() }
            if (event == null) {
                null
            } else {
                RelayWebSocketEvent(
                    event = event,
                    data = json.optString("data").takeIf { json.has("data") },
                )
            }
        }.getOrNull()
    }

    fun shouldSyncOutbox(text: String): Boolean {
        return decode(text)?.event == OUTBOX_CHANGED
    }
}
