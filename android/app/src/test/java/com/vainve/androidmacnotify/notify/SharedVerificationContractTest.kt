package com.vainve.androidmacnotify.notify

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

@RunWith(RobolectricTestRunner::class)
class SharedVerificationContractTest {
    @Test
    fun sharedVerificationFixturesMatchAndroidRelayGate() {
        val fixtureFile = locateSharedFixtureFile()
        assertTrue("Expected shared fixture at ${fixtureFile.absolutePath}", fixtureFile.exists())

        val root = JSONObject(fixtureFile.readText(Charsets.UTF_8))
        val cases = root.getJSONArray("cases")
        assertTrue(cases.length() > 0)

        for (index in 0 until cases.length()) {
            val item = cases.getJSONObject(index)
            val id = item.getString("id")
            val shouldRelay = item.getBoolean("shouldRelay")
            val input = AndroidNotificationRelayInput(
                packageName = item.getString("packageName"),
                title = item.getString("title"),
                text = item.getString("text"),
                category = null,
                isOngoing = item.getBoolean("isOngoing"),
            )

            val decision = AndroidNotificationRelayGate.decide(input)
            assertEquals("Fixture $id relay mismatch", shouldRelay, decision.shouldRelay)
        }
    }

    private fun locateSharedFixtureFile(): File {
        var dir: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        repeat(6) {
            val candidate = File(dir, "shared/verification-test-cases.json")
            if (candidate.exists()) {
                return candidate
            }
            dir = dir?.parentFile
        }
        return File("../../shared/verification-test-cases.json").absoluteFile
    }
}
