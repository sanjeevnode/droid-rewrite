package com.sanjeevnode.droid_rewrite.data.local.json

import com.sanjeevnode.droid_rewrite.domain.model.DefaultPersonalities
import com.sanjeevnode.droid_rewrite.domain.model.Personality
import com.sanjeevnode.droid_rewrite.domain.model.PersonalityIcons
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PersonalitiesJsonMapperTest {
    private val withOverrides = Personality(
        id = "p1",
        name = "Legal",
        icon = "gavel",
        prompt = "Rewrite formally.\nKeep \"quotes\" and unicode: 真朱",
        providerOverride = Provider.ANTHROPIC,
        modelOverride = "anthropic-model-a",
    )

    private fun read(json: String) = PersonalitiesJsonMapper.fromJson(JSONObject(json))

    @Test
    fun roundTripKeepsOrderAndAllFields() {
        val list = DefaultPersonalities.initial + withOverrides
        assertEquals(list, read(PersonalitiesJsonMapper.toJson(list).toString()))
    }

    @Test
    fun emptyListRoundTrips() {
        assertEquals(emptyList<Personality>(), read(PersonalitiesJsonMapper.toJson(emptyList()).toString()))
    }

    @Test
    fun documentWithoutItemsReadsAsTheInitialSet() {
        assertEquals(DefaultPersonalities.initial, read("{}"))
    }

    @Test
    fun missingFieldsReadAsDefaultsAndItemsWithoutIdAreDropped() {
        val list = read("""{"items": [{"id": "a"}, {"name": "no id"}, {"id": ""}, 42, "text"]}""")
        assertEquals(listOf(Personality(id = "a", name = "", icon = PersonalityIcons.DEFAULT, prompt = "")), list)
    }

    @Test
    fun unknownFieldsAreIgnored() {
        val json = PersonalitiesJsonMapper.toJson(listOf(withOverrides))
        json.getJSONArray("items").getJSONObject(0).put("temperature", 0.2).put("tags", "x")
        json.put("schema", 7)
        assertEquals(listOf(withOverrides), read(json.toString()))
    }

    @Test
    fun unknownProviderAndIconReadAsDefaults() {
        val item = read("""{"items": [{"id": "a", "name": "N", "icon": "emoji_party", "prompt": "P", "providerOverride": "MISTRAL", "modelOverride": " "}]}""").single()
        assertEquals(PersonalityIcons.DEFAULT, item.icon)
        assertNull(item.providerOverride)
        assertNull(item.modelOverride)
    }

    @Test
    fun modelOverrideForAnUnknownProviderIsDroppedWithIt() {
        val item = read("""{"items": [{"id": "a", "providerOverride": "MISTRAL", "modelOverride": "mistral-model-a"}]}""").single()
        assertNull(item.providerOverride)
        assertNull(item.modelOverride)
    }

    @Test
    fun modelOverrideWithoutAProviderOverrideIsKept() {
        val withoutProvider = withOverrides.copy(providerOverride = null)
        assertEquals(listOf(withoutProvider), read(PersonalitiesJsonMapper.toJson(listOf(withoutProvider)).toString()))
        val explicitNull = read("""{"items": [{"id": "a", "providerOverride": null, "modelOverride": "gemini-model-a"}]}""").single()
        assertEquals("gemini-model-a", explicitNull.modelOverride)
    }
}
