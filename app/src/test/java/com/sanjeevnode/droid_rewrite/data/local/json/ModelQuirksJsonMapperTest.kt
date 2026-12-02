package com.sanjeevnode.droid_rewrite.data.local.json

import com.sanjeevnode.droid_rewrite.data.local.model.ModelQuirks
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ModelQuirksJsonMapperTest {
    private fun read(json: String) = ModelQuirksJsonMapper.fromJson(JSONObject(json))

    @Test
    fun roundTrip() {
        val quirks = ModelQuirks(setOf("gemini-model-lite", "gemma-model-b"))
        assertEquals(quirks, read(ModelQuirksJsonMapper.toJson(quirks).toString()))
    }

    @Test
    fun missingFieldsReadAsEmpty() {
        assertEquals(ModelQuirks(), read("{}"))
        assertEquals(ModelQuirks(), read("""{"rejectsThinkingBudget": "gemma"}"""))
    }

    @Test
    fun unknownFieldsAndNonStringEntriesAreIgnored() {
        val read = read("""{"rejectsThinkingBudget": ["gemma-model-a", 4, "", "gemma-model-a"], "rejectsTopK": ["x"]}""")
        assertEquals(ModelQuirks(setOf("gemma-model-a")), read)
    }
}
