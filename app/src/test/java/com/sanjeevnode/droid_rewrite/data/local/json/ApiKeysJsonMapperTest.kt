package com.sanjeevnode.droid_rewrite.data.local.json

import com.sanjeevnode.droid_rewrite.data.local.model.ApiKeys
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ApiKeysJsonMapperTest {
    private val keys = ApiKeys(Provider.entries.associateWith { "key-for-${it.name}" })

    private fun read(json: String) = ApiKeysJsonMapper.fromJson(JSONObject(json))

    @Test
    fun roundTrip() {
        assertEquals(keys, read(ApiKeysJsonMapper.toJson(keys).toString()))
    }

    @Test
    fun missingFieldsReadAsNoKeys() {
        assertEquals(ApiKeys(), read("{}"))
        assertEquals(ApiKeys(), read("""{"keys": "not an object"}"""))
    }

    @Test
    fun unknownProvidersFieldsAndBlankKeysAreDropped() {
        val read = read("""{"keys": {"MISTRAL": "m", "GEMINI": " g ", "OPENAI": "  ", "ANTHROPIC": 5}, "extra": 1}""")
        assertEquals(ApiKeys(mapOf(Provider.GEMINI to "g")), read)
    }

    @Test
    fun toStringNeverShowsAKey() {
        assertFalse(keys.toString().contains("key-for"))
    }
}
