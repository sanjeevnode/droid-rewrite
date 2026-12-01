package com.sanjeevnode.droid_rewrite.data.local.json

import com.sanjeevnode.droid_rewrite.domain.model.AppSettings
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.domain.model.ThemeMode
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AppSettingsJsonMapperTest {
    private val custom = AppSettings(
        activeProvider = Provider.OPENAI,
        selectedModels = mapOf(Provider.GEMINI to "gemini-model-a", Provider.OPENAI to "openai-model-a"),
        activePersonalityId = "starter-shorter",
        askEachTime = true,
        autoReplace = true,
        autoReplaceApps = setOf("com.example.notes", "com.example.mail"),
        historyEnabled = false,
        timeoutSeconds = 90,
        themeMode = ThemeMode.DARK,
        matchWallpaperColors = true,
        onboardingCompleted = true,
    )

    private fun read(json: String) = AppSettingsJsonMapper.fromJson(JSONObject(json))

    @Test
    fun roundTrip() {
        val text = AppSettingsJsonMapper.toJson(custom).toString()
        assertEquals(custom, read(text))
    }

    @Test
    fun defaultsRoundTrip() {
        assertEquals(AppSettings(), read(AppSettingsJsonMapper.toJson(AppSettings()).toString()))
    }

    @Test
    fun missingFieldsReadAsDefaults() {
        assertEquals(AppSettings(), read("{}"))
        assertEquals(AppSettings(autoReplace = true), read("""{"autoReplace": true}"""))
    }

    @Test
    fun autoReplaceAppsKeepTheirOrderAndDropBlankOrMistypedEntries() {
        val settings = read("""{"autoReplaceApps": ["com.example.mail", "", 7, "com.example.notes"]}""")
        assertEquals(listOf("com.example.mail", "com.example.notes"), settings.autoReplaceApps.toList())
    }

    @Test
    fun unknownFieldsAreIgnored() {
        val json = AppSettingsJsonMapper.toJson(custom)
            .put("fontScale", 1.5)
            .put("newSection", JSONObject().put("x", 1))
        assertEquals(custom, read(json.toString()))
    }

    @Test
    fun unknownEnumNamesReadAsDefaults() {
        val settings = read(
            """{"activeProvider": "MISTRAL", "themeMode": "SEPIA",
               "selectedModels": {"MISTRAL": "large", "GEMINI": "gemini-model-x", "OPENAI": ""}}""",
        )
        assertEquals(Provider.GEMINI, settings.activeProvider)
        assertEquals(ThemeMode.SYSTEM, settings.themeMode)
        assertEquals(mapOf(Provider.GEMINI to "gemini-model-x"), settings.selectedModels)
    }

    @Test
    fun mistypedOrInvalidValuesReadAsDefaults() {
        val settings = read(
            """{"askEachTime": "yes", "timeoutSeconds": -5, "selectedModels": [1, 2],
               "activePersonalityId": "  ", "historyEnabled": null, "activeProvider": 3}""",
        )
        assertEquals(AppSettings(), settings)
    }
}
