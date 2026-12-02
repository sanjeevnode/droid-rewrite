package com.sanjeevnode.droid_rewrite.domain.text

import com.sanjeevnode.droid_rewrite.domain.model.Provider
import org.junit.Assert.assertEquals
import org.junit.Test

class ModelNamesTest {

    private fun assertNames(provider: Provider, table: List<Pair<String, String>>) {
        table.forEach { (id, expected) -> assertEquals("display name of $id", expected, ModelNames.display(provider, id)) }
    }

    @Test
    fun geminiNames() = assertNames(
        Provider.GEMINI,
        listOf(
            "gemini-3.5-flash" to "Gemini 3.5 Flash",
            "gemini-flash-lite-latest" to "Gemini Flash Lite Latest",
            "gemini-flash-latest" to "Gemini Flash Latest",
            "gemini-2.5-pro" to "Gemini 2.5 Pro",
            "gemini-2.0-flash-001" to "Gemini 2.0 Flash 001",
            "gemini-2.5-flash-lite" to "Gemini 2.5 Flash Lite",
            "gemini-2.5-flash-preview-05-20" to "Gemini 2.5 Flash Preview 05-20",
            "gemini-2.5-flash-preview-09-2025" to "Gemini 2.5 Flash Preview 09-2025",
            "gemini-3.10-flash" to "Gemini 3.10 Flash",
            "gemini-1.5-flash-8b" to "Gemini 1.5 Flash 8B",
            "gemini-exp-1206" to "Gemini Exp 1206",
        ),
    )

    @Test
    fun gemmaNames() = assertNames(
        Provider.GEMINI,
        listOf(
            "gemma-3-27b-it" to "Gemma 3 27B IT",
            "gemma-3n-e4b-it" to "Gemma 3n E4B IT",
        ),
    )

    @Test
    fun openAiNames() = assertNames(
        Provider.OPENAI,
        listOf(
            "gpt-6.2-astra" to "GPT-6.2 Astra",
            "gpt-5-mini" to "GPT-5 Mini",
            "gpt-5" to "GPT-5",
            "gpt-5.1" to "GPT-5.1",
            "gpt-4.1-nano" to "GPT-4.1 Nano",
            "gpt-4o" to "GPT-4o",
            "gpt-4o-mini" to "GPT-4o Mini",
            "gpt-4o-2024-08-06" to "GPT-4o",
            "gpt-5-chat-latest" to "GPT-5 Chat Latest",
            "gpt-3.5-turbo" to "GPT-3.5 Turbo",
            "gpt-4-32k" to "GPT-4 32K",
        ),
    )

    @Test
    fun openAiReasoningModelsKeepTheirIds() = assertNames(
        Provider.OPENAI,
        listOf(
            "o4-mini" to "o4-mini",
            "o3" to "o3",
            "o3-2025-04-16" to "o3",
            "o4-mini-2025-04-16" to "o4-mini",
        ),
    )

    @Test
    fun anthropicNames() = assertNames(
        Provider.ANTHROPIC,
        listOf(
            "claude-sonnet-5-5" to "Claude Sonnet 5.5",
            "claude-sonnet-4-5-20250929" to "Claude Sonnet 4.5",
            "claude-3-7-sonnet-20250219" to "Claude 3.7 Sonnet",
            "claude-sonnet-4-20250514" to "Claude Sonnet 4",
            "claude-opus-4-1-20250805" to "Claude Opus 4.1",
            "claude-opus-4-0" to "Claude Opus 4",
            "claude-haiku-4-5" to "Claude Haiku 4.5",
            "claude-3-5-haiku-20241022" to "Claude 3.5 Haiku",
            "claude-3-haiku-20240307" to "Claude 3 Haiku",
            "claude-3-5-sonnet-latest" to "Claude 3.5 Sonnet Latest",
        ),
    )

    @Test
    fun currentFlagshipNames() {
        assertNames(Provider.ANTHROPIC, listOf("claude-fable-5-2" to "Claude Fable 5.2", "claude-opus-5-5" to "Claude Opus 5.5"))
        assertNames(Provider.OPENAI, listOf("gpt-6.2-astra" to "GPT-6.2 Astra", "gpt-6.2-sol" to "GPT-6.2 Sol"))
        assertNames(Provider.GEMINI, listOf("gemini-3.8-flash" to "Gemini 3.8 Flash", "gemini-3.1-pro-preview" to "Gemini 3.1 Pro Preview"))
    }

    @Test
    fun unknownShapesFallBackToTheId() {
        assertNames(Provider.GEMINI, listOf("models/gemini-2.5-flash" to "models/gemini-2.5-flash", "learnlm-2.0" to "learnlm-2.0", "" to ""))
        assertNames(Provider.OPENAI, listOf("gpt-oss-120b" to "gpt-oss-120b", "davinci-002" to "davinci-002", "GPT-5" to "GPT-5"))
        assertNames(Provider.ANTHROPIC, listOf("claude-2.1" to "claude-2.1", "claude-instant-1.2" to "claude-instant-1.2"))
    }

    @Test
    fun idOfAnotherProviderFallsBackToTheId() {
        assertNames(Provider.GEMINI, listOf("gpt-5" to "gpt-5"))
        assertNames(Provider.OPENAI, listOf("claude-sonnet-5-5" to "claude-sonnet-5-5"))
        assertNames(Provider.ANTHROPIC, listOf("gemini-3.5-flash" to "gemini-3.5-flash"))
    }
}
