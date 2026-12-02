package com.sanjeevnode.droid_rewrite.domain.text

import com.sanjeevnode.droid_rewrite.domain.model.Provider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelSuggesterTest {

    private fun assertChoice(provider: Provider, expected: String, models: List<String>) {
        assertEquals("suggestion for $models", expected, ModelSuggester.suggest(provider, models))
        // The order of the list must not matter.
        assertEquals("suggestion for reversed $models", expected, ModelSuggester.suggest(provider, models.reversed()))
    }

    @Test
    fun emptyListHasNoSuggestion() {
        Provider.entries.forEach { assertNull(ModelSuggester.suggest(it, emptyList())) }
    }

    @Test
    fun geminiPrefersNewestStableFlashLite() = assertChoice(
        Provider.GEMINI,
        "gemini-3.5-flash-lite",
        listOf(
            "gemini-2.0-flash", "gemini-2.0-flash-lite", "gemini-2.5-flash", "gemini-2.5-flash-lite", "gemini-2.5-pro",
            "gemini-3.5-flash", "gemini-3.5-flash-lite", "gemini-3.5-pro", "gemini-4-flash-lite-preview", "gemini-4-flash-preview",
            "gemini-flash-latest", "gemini-flash-lite-latest", "gemma-3-27b-it",
        ),
    )

    @Test
    fun geminiPrefersANewerGenerationOverAnOlderCheaperFamily() {
        // An old Lite model may be retired; a current Flash wins over it.
        assertChoice(Provider.GEMINI, "gemini-3.8-flash", listOf("gemini-2.0-flash-lite", "gemini-3.8-flash", "gemini-3.8-pro"))
    }

    @Test
    fun geminiUsesFlashThenProWhenThereIsNoLite() {
        assertChoice(Provider.GEMINI, "gemini-3.8-flash", listOf("gemini-3.8-pro", "gemini-3.8-flash"))
        assertChoice(Provider.GEMINI, "gemini-3.8-pro", listOf("gemini-3.8-pro", "gemini-3.1-pro-preview"))
    }

    @Test
    fun geminiNeverDefaultsToAPreviewWhenAStableModelExists() = assertChoice(
        Provider.GEMINI,
        "gemini-3.7-flash",
        listOf("gemini-4-flash-lite-preview", "gemini-3.7-flash", "gemini-4-pro-preview", "gemini-flash-lite-latest"),
    )

    @Test
    fun geminiUsesTheCheapestAliasBeforePreviews() = assertChoice(
        Provider.GEMINI,
        "gemini-flash-lite-latest",
        listOf("gemini-flash-latest", "gemini-flash-lite-latest", "gemini-pro-latest", "gemini-4-flash-lite-preview"),
    )

    @Test
    fun geminiUsesPreviewsOnlyWhenNothingElseExists() {
        assertChoice(Provider.GEMINI, "gemini-3-flash-lite-preview", listOf("gemini-3-flash-preview", "gemini-3-flash-lite-preview", "gemma-3-27b-it"))
        assertChoice(
            Provider.GEMINI,
            "gemini-2.5-flash-lite-preview-09-2025",
            listOf("gemini-2.5-flash-lite-preview-06-17", "gemini-2.5-flash-lite-preview-09-2025"),
        )
    }

    @Test
    fun geminiComparesVersionsAsNumbers() {
        assertChoice(Provider.GEMINI, "gemini-3.10-flash-lite", listOf("gemini-3.9-flash-lite", "gemini-3.10-flash-lite", "gemini-3.2-flash-lite"))
        assertChoice(Provider.GEMINI, "gemini-3.5-flash", listOf("gemini-3-flash", "gemini-3.5-flash"))
        assertChoice(Provider.GEMINI, "gemini-10-flash", listOf("gemini-9.9-flash", "gemini-10-flash"))
    }

    @Test
    fun geminiPrefersAliasOverNumberedBuild() {
        assertChoice(Provider.GEMINI, "gemini-2.0-flash-lite", listOf("gemini-2.0-flash-lite-001", "gemini-2.0-flash-lite", "gemini-2.0-flash-lite-002"))
        assertChoice(Provider.GEMINI, "gemini-2.0-flash-002", listOf("gemini-2.0-flash-001", "gemini-2.0-flash-002"))
    }

    @Test
    fun geminiIgnoresSpecialVariants() = assertChoice(
        Provider.GEMINI,
        "gemini-2.0-flash",
        listOf("gemini-2.5-flash-image", "gemini-2.5-flash-live", "gemini-2.5-flash-lite-tts", "gemini-2.0-flash"),
    )

    @Test
    fun geminiFallsBackToFirstListedModel() {
        assertEquals("gemma-3-12b-it", ModelSuggester.suggest(Provider.GEMINI, listOf("gemma-3-12b-it", "gemma-3-27b-it")))
    }

    @Test
    fun openAiPrefersTheSmallTierOfTheNewestGeneration() = assertChoice(
        Provider.OPENAI,
        "gpt-6.2-mini",
        listOf(
            "gpt-4o", "gpt-4o-mini", "gpt-4.1", "gpt-4.1-nano", "gpt-5", "gpt-5-mini", "gpt-5-nano", "gpt-5-chat-latest",
            "gpt-6.2", "gpt-6.2-2026-09-01", "gpt-6.2-mini", "gpt-6.2-astra", "gpt-6.2-sol", "o3", "o4-mini",
        ),
    )

    @Test
    fun openAiTreatsLunaAsTheSmallTier() {
        assertChoice(Provider.OPENAI, "gpt-6-luna", listOf("gpt-6.2-astra", "gpt-6.2-sol", "gpt-6-luna", "gpt-5-mini"))
        assertChoice(Provider.OPENAI, "gpt-6-luna", listOf("gpt-6-mini", "gpt-6-luna"))
    }

    @Test
    fun openAiUsesNanoThenTheCheapestFullSizeModel() {
        assertChoice(Provider.OPENAI, "gpt-5-nano", listOf("gpt-4.1-nano", "gpt-5-nano", "gpt-5", "o3"))
        assertChoice(Provider.OPENAI, "gpt-6.2-sol", listOf("gpt-6.2-astra", "gpt-6.2-sol", "gpt-6.2"))
        assertChoice(Provider.OPENAI, "gpt-6.2", listOf("gpt-6.2-astra", "gpt-6.2", "gpt-6.2-terra"))
    }

    @Test
    fun openAiPrefersANewerGenerationOverAnOlderSmallModel() {
        // A plain gpt-4.1 must never beat the current generation; neither must an old mini beat a new one.
        assertChoice(Provider.OPENAI, "gpt-6.2-mini", listOf("gpt-4o-mini", "gpt-6.2-mini", "gpt-4.1"))
        assertChoice(Provider.OPENAI, "gpt-6.2-sol", listOf("gpt-4.1", "gpt-6.2-sol", "gpt-6.2-astra"))
    }

    @Test
    fun openAiComparesVersionsAsNumbers() {
        assertChoice(Provider.OPENAI, "gpt-5.10-mini", listOf("gpt-5.9-mini", "gpt-5.10-mini", "gpt-5.2-mini"))
        assertChoice(Provider.OPENAI, "gpt-5.1", listOf("gpt-5", "gpt-5.1", "gpt-4.5"))
    }

    @Test
    fun openAiPrefersAliasOverDatedSnapshot() {
        assertChoice(Provider.OPENAI, "gpt-5-mini", listOf("gpt-5-mini-2025-08-07", "gpt-5-mini", "gpt-5-mini-2025-10-01"))
        assertChoice(Provider.OPENAI, "gpt-5-mini-2025-10-01", listOf("gpt-5-mini-2025-08-07", "gpt-5-mini-2025-10-01", "gpt-5"))
    }

    @Test
    fun openAiPrefersOmniOverPlainAtSameVersion() {
        assertChoice(Provider.OPENAI, "gpt-4o", listOf("gpt-4", "gpt-4o", "gpt-4-turbo", "gpt-3.5-turbo"))
        assertChoice(Provider.OPENAI, "gpt-4.1", listOf("gpt-4o", "gpt-4.1", "gpt-4o-2024-08-06"))
    }

    @Test
    fun openAiFallsBackToFirstListedModel() {
        assertEquals("o3", ModelSuggester.suggest(Provider.OPENAI, listOf("o3", "o4-mini")))
    }

    @Test
    fun anthropicPrefersHaikuOfTheNewestGeneration() = assertChoice(
        Provider.ANTHROPIC,
        "claude-haiku-5-5",
        listOf(
            "claude-3-5-haiku-20241022", "claude-3-7-sonnet-20250219", "claude-haiku-4-5", "claude-opus-4-1-20250805",
            "claude-sonnet-5-5", "claude-opus-5-5", "claude-fable-5-2", "claude-haiku-5-5", "claude-haiku-5-5-20260601",
        ),
    )

    @Test
    fun anthropicRanksHaikuThenSonnetThenOpusThenFable() {
        assertChoice(Provider.ANTHROPIC, "claude-sonnet-5-5", listOf("claude-opus-5-5", "claude-fable-5-2", "claude-sonnet-5-5"))
        assertChoice(Provider.ANTHROPIC, "claude-opus-5-5", listOf("claude-opus-5-5", "claude-fable-5-2"))
        assertChoice(Provider.ANTHROPIC, "claude-fable-5-2", listOf("claude-fable-5-2"))
    }

    @Test
    fun anthropicPrefersANewerGenerationOverAnOlderCheaperFamily() {
        assertChoice(Provider.ANTHROPIC, "claude-sonnet-5-5", listOf("claude-3-5-haiku-20241022", "claude-sonnet-5-5"))
    }

    @Test
    fun anthropicComparesBothNamingSchemes() {
        assertChoice(Provider.ANTHROPIC, "claude-haiku-4-5", listOf("claude-3-5-haiku-20241022", "claude-haiku-4-5"))
        assertChoice(Provider.ANTHROPIC, "claude-3-5-haiku-20241022", listOf("claude-3-haiku-20240307", "claude-3-5-haiku-20241022"))
        assertChoice(Provider.ANTHROPIC, "claude-haiku-4-10", listOf("claude-haiku-4-9", "claude-haiku-4-10"))
    }

    @Test
    fun anthropicPrefersAliasOverDatedSnapshot() {
        assertChoice(Provider.ANTHROPIC, "claude-haiku-4-5", listOf("claude-haiku-4-5-20251001", "claude-haiku-4-5"))
        assertChoice(Provider.ANTHROPIC, "claude-3-5-haiku-latest", listOf("claude-3-5-haiku-20241022", "claude-3-5-haiku-latest"))
    }

    @Test
    fun anthropicFallsBackToFirstListedModel() {
        assertEquals("claude-instant-1.2", ModelSuggester.suggest(Provider.ANTHROPIC, listOf("claude-instant-1.2", "claude-2.1")))
    }

    @Test
    fun modelsOfAnotherProviderFallBackToFirstListedModel() {
        assertEquals("gpt-5", ModelSuggester.suggest(Provider.GEMINI, listOf("gpt-5", "gemma-3-27b-it")))
    }

    @Test
    fun versionComparisonIsNumeric() {
        val compare = { a: String, b: String ->
            ModelSuggester.compareVersions(ModelSuggester.parseVersion(a), ModelSuggester.parseVersion(b))
        }
        assertTrue(compare("3.10", "3.9") > 0)
        assertTrue(compare("3.9", "3.10") < 0)
        assertTrue(compare("10", "9.9") > 0)
        assertEquals(0, compare("3", "3.0"))
        assertTrue(compare("3.0.1", "3") > 0)
    }

    @Test
    fun naturalComparisonComparesDigitRunsAsNumbers() {
        assertTrue(ModelSuggester.compareNatural("preview-09-2025", "preview-05-20") > 0)
        assertTrue(ModelSuggester.compareNatural("010", "9") > 0)
        assertTrue(ModelSuggester.compareNatural("20251001", "20250807") > 0)
        assertEquals(0, ModelSuggester.compareNatural("", ""))
    }
}
