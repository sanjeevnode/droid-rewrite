package com.sanjeevnode.droid_rewrite.data.remote.openai

import org.junit.Assert.assertEquals
import org.junit.Test

class OpenAiModelFilterTest {
    @Test
    fun keepsGptAndOSeriesChatModelsSorted() {
        val result = OpenAiModelFilter.filter(
            listOf("gpt-5.1", "o3", "gpt-4o-mini", "o4-mini", "gpt-4.1-nano", "gpt-5-chat-latest", "gpt-4o-2024-08-06", "o1"),
        )
        assertEquals(
            listOf("gpt-4.1-nano", "gpt-4o-2024-08-06", "gpt-4o-mini", "gpt-5-chat-latest", "gpt-5.1", "o1", "o3", "o4-mini"),
            result,
        )
    }

    @Test
    fun dropsOtherFamilies() {
        val result = OpenAiModelFilter.filter(
            listOf(
                "whisper-1", "dall-e-3", "tts-1-hd", "text-embedding-3-large", "omni-moderation-latest",
                "babbage-002", "davinci-002", "chatgpt-4o-latest", "codex-mini-latest", "sora-2", "gpt-5",
            ),
        )
        assertEquals(listOf("gpt-5"), result)
    }

    @Test
    fun dropsAudioRealtimeSpeechImageEmbeddingSearchAndModerationVariants() {
        val result = OpenAiModelFilter.filter(
            listOf(
                "gpt-4o-audio-preview", "gpt-audio-mini", "gpt-realtime", "gpt-4o-realtime-preview-2024-12-17",
                "gpt-4o-mini-tts", "gpt-4o-transcribe", "gpt-4o-mini-transcribe", "gpt-image-1", "gpt-image-1-mini",
                "gpt-embedding-x", "gpt-4o-search-preview", "gpt-5-search-api", "gpt-moderation-x", "gpt-4o",
            ),
        )
        assertEquals(listOf("gpt-4o"), result)
    }

    @Test
    fun dropsResponsesOnlyFamilies() {
        val result = OpenAiModelFilter.filter(
            listOf(
                "o1-pro", "o3-pro-2025-06-10", "gpt-5-pro", "gpt-5-codex", "gpt-5.1-codex-mini", "o3-deep-research",
                "o4-mini-deep-research-2025-06-26", "gpt-computer-use-preview", "o4-mini",
            ),
        )
        assertEquals(listOf("o4-mini"), result)
    }

    @Test
    fun dropsCompletionsOnlyInstructModels() {
        val result = OpenAiModelFilter.filter(listOf("gpt-3.5-turbo-instruct", "gpt-3.5-turbo-instruct-0914", "gpt-3.5-turbo"))
        assertEquals(listOf("gpt-3.5-turbo"), result)
    }

    @Test
    fun matchesWholeNamePartsOnly() {
        // "preview" and "proto" contain "pr…", but only a whole "pro" part marks a Responses-only model.
        val result = OpenAiModelFilter.filter(listOf("gpt-4.5-preview", "gpt-5-proto", "gpt-5-pro"))
        assertEquals(listOf("gpt-4.5-preview", "gpt-5-proto"), result)
    }

    @Test
    fun removesDuplicatesAndBlanksAround() {
        assertEquals(listOf("gpt-5"), OpenAiModelFilter.filter(listOf("gpt-5", " gpt-5 ")))
    }
}
