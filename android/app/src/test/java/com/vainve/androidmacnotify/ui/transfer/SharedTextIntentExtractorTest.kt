package com.vainve.androidmacnotify.ui.transfer

import android.content.Intent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SharedTextIntentExtractorTest {
    @Test
    fun extract_returnsTrimmedExtraTextForActionSend() {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, "  https://github.com/moyla-dva/android-mac-notify  ")
        }

        val extracted = SharedTextIntentExtractor.extract(intent)

        assertEquals("https://github.com/moyla-dva/android-mac-notify", extracted)
        assertTrue(SharedTextIntentExtractor.containsLink(extracted!!))
    }

    @Test
    fun extract_ignoresBlankTextAndNonSendActions() {
        val blankIntent = Intent(Intent.ACTION_SEND).apply {
            putExtra(Intent.EXTRA_TEXT, "   \n  ")
        }
        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            putExtra(Intent.EXTRA_TEXT, "https://example.com")
        }

        assertNull(SharedTextIntentExtractor.extract(blankIntent))
        assertNull(SharedTextIntentExtractor.extract(viewIntent))
    }

    @Test
    fun containsLink_returnsFalseForPlainText() {
        assertFalse(SharedTextIntentExtractor.containsLink("明天上午十点开会讨论架构方案"))
    }
}
