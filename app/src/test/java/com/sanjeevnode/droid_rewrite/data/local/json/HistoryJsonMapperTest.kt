package com.sanjeevnode.droid_rewrite.data.local.json

import com.sanjeevnode.droid_rewrite.domain.model.HistoryEntry
import com.sanjeevnode.droid_rewrite.domain.model.PersonalityIcons
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class HistoryJsonMapperTest {
    private val entries = listOf(
        HistoryEntry("2", "new original", "new result", "Shorter", "content_cut", Provider.OPENAI, "openai-model-a", 1_800_000_000_000L),
        HistoryEntry("1", "old\noriginal", "old \"result\"", "Plain English (STE)", "article", Provider.GEMINI, "gemini-model-x", 5L),
    )

    private fun read(json: String) = HistoryJsonMapper.fromJson(JSONObject(json))

    @Test
    fun roundTripKeepsOrderAndAllFields() {
        assertEquals(entries, read(HistoryJsonMapper.toJson(entries).toString()))
    }

    @Test
    fun missingItemsReadAsEmpty() {
        assertEquals(emptyList<HistoryEntry>(), read("{}"))
    }

    @Test
    fun missingFieldsReadAsDefaultsAndItemsWithoutIdAreDropped() {
        val list = read("""{"items": [{"id": "a"}, {"original": "no id"}, null]}""")
        assertEquals(listOf(HistoryEntry("a", "", "", "", PersonalityIcons.DEFAULT, Provider.GEMINI, "", 0L)), list)
    }

    @Test
    fun unknownFieldsAndEnumsAreTolerated() {
        val json = HistoryJsonMapper.toJson(entries)
        json.getJSONArray("items").getJSONObject(0).put("tokens", 120).put("provider", "MISTRAL")
        json.put("pinned", true)
        val read = read(json.toString())
        assertEquals(entries[0].copy(provider = Provider.GEMINI), read[0])
        assertEquals(entries[1], read[1])
    }
}
