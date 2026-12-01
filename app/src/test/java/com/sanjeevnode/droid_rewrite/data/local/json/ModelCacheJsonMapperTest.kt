package com.sanjeevnode.droid_rewrite.data.local.json

import com.sanjeevnode.droid_rewrite.data.local.model.ModelCache
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ModelCacheJsonMapperTest {
    private val cache = ModelCache(
        mapOf(
            Provider.GEMINI to listOf("gemini-model-a", "gemini-model-b", "gemma-model-c"),
            Provider.ANTHROPIC to listOf("anthropic-model-a"),
            Provider.OPENAI to emptyList(),
        ),
    )

    private fun read(json: String) = ModelCacheJsonMapper.fromJson(JSONObject(json))

    @Test
    fun roundTripKeepsOrder() {
        assertEquals(cache, read(ModelCacheJsonMapper.toJson(cache).toString()))
    }

    @Test
    fun missingFieldsReadAsEmpty() {
        assertEquals(ModelCache(), read("{}"))
    }

    @Test
    fun unknownProvidersFieldsAndNonStringIdsAreDropped() {
        val read = read("""{"models": {"MISTRAL": ["m"], "GEMINI": ["a", 1, null, "", "b"], "OPENAI": "x"}, "fetchedAt": 3}""")
        assertEquals(ModelCache(mapOf(Provider.GEMINI to listOf("a", "b"))), read)
    }
}
