package com.sanjeevnode.droid_rewrite.data.remote.anthropic

import org.junit.Assert.assertEquals
import org.junit.Test

class AnthropicModelFilterTest {
    @Test
    fun passesEveryModelThroughSortedAndWithoutDuplicates() {
        val result = AnthropicModelFilter.filter(
            listOf(
                AnthropicModelInfo("model", "claude-sonnet-4-5-20250929"),
                AnthropicModelInfo("model", "claude-haiku-4-5-20251001"),
                AnthropicModelInfo("model", "claude-opus-4-1-20250805"),
                AnthropicModelInfo("model", "claude-sonnet-4-5-20250929"),
            ),
        )
        assertEquals(listOf("claude-haiku-4-5-20251001", "claude-opus-4-1-20250805", "claude-sonnet-4-5-20250929"), result)
    }

    @Test
    fun dropsEntriesThatAreNotModels() {
        val result = AnthropicModelFilter.filter(
            listOf(
                AnthropicModelInfo("model", "claude-sonnet-4-5"),
                AnthropicModelInfo("something_else", "claude-x"),
                AnthropicModelInfo(null, "claude-y"),
                AnthropicModelInfo("model", " "),
            ),
        )
        assertEquals(listOf("claude-sonnet-4-5"), result)
    }
}
