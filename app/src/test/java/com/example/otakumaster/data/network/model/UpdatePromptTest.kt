package com.example.otakumaster.data.network.model

import org.junit.Assert.assertEquals
import org.junit.Test

class UpdatePromptTest {
    private val response = VersionCheckResponse(
        latestVersionCode = 30200, latestVersionName = "3.2.0",
        minSupportedVersionCode = 30100, minSupportedVersionName = "3.1.0",
        downloadUrl = "", releaseNotes = "", forceUpdate = false, forceUpdateMessage = "",
        checksumSha256 = null, apkSizeBytes = 0
    )

    @Test fun optionalOnlyWhenRequested() {
        assertEquals(UpdatePrompt.None, response.promptFor(30100, manual = false))
        assertEquals(UpdatePrompt.Optional, response.promptFor(30100, manual = true))
    }

    @Test fun unsupportedAndForcedVersionsPromptOnStartupAndManualCheck() {
        for (manual in listOf(false, true)) {
            assertEquals(UpdatePrompt.Required, response.promptFor(30099, manual))
            assertEquals(UpdatePrompt.Required, response.copy(forceUpdate = true).promptFor(30100, manual))
        }
    }

    @Test fun neverPromptForSameOrOlderVersion() {
        for (manual in listOf(false, true)) {
            assertEquals(UpdatePrompt.None, response.copy(forceUpdate = true).promptFor(30200, manual))
            assertEquals(UpdatePrompt.None, response.promptFor(30201, manual))
        }
    }
}
