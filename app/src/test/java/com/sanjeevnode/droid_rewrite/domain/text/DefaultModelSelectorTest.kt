package com.sanjeevnode.droid_rewrite.domain.text

import com.sanjeevnode.droid_rewrite.domain.model.Provider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DefaultModelSelectorTest {

    private fun assertChoice(provider: Provider, expected: String, models: List<String>) {
        assertEquals("default of $models", expected, DefaultModelSelector.choose(provider, models))
        // The order of the list must not matter.
        assertEquals("default of reversed $models", expected, DefaultModelSelector.choose(provider, models.reversed()))
    }

    @Test
    fun emptyListHasNoDefault() {
        Provider.entries.forEach { assertNull(DefaultModelSelector.choose(it, emptyList())) }
    }

    @Test
    fun geminiPrefersStableProOfTheNewestGeneration() = assertChoice(
        Provider.GEMINI,
        "gemini-3.5-pro",
        listOf(
            "gemini-2.0-flash", "gemini-2.0-flash-001", "gemini-2.5-flash", "gemini-2.5-flash-lite", "gemini-2.5-pro",
            "gemini-3.5-flash", "gemini-3.5-flash-lite", "gemini-3.5-pro", "gemini-4-flash-preview", "gemini-4-flash-lite-preview",
            "gemini-flash-latest", "gemini-flash-lite-latest", "gemma-3-27b-it",
        ),
    )

    @Test
    fun geminiPrefersNewerGenerationFlashOverOlderPro() {
        // gemini-2.5-pro is listed but no longer available to new users; a current Flash must win.
        assertChoice(Provider.GEMINI, "gemini-3.7-flash", listOf("gemini-2.5-pro", "gemini-2.5-flash", "gemini-3.7-flash"))
    }

    @Test
    fun geminiNeverDefaultsToAPreviewWhenAStableModelExists() {
        assertChoice(
            Provider.GEMINI,
            "gemini-3.8-flash",
            listOf("gemini-3.1-pro-preview", "gemini-3.8-flash", "gemini-4-pro-preview", "gemini-pro-latest", "gemini-flash-latest"),
        )
    }

    @Test
    fun geminiPrefersProOverFlashOfTheSameGeneration() {
        assertChoice(Provider.GEMINI, "gemini-4-pro", listOf("gemini-4.2-flash", "gemini-4-pro", "gemini-4.2-flash-lite"))
        assertChoice(Provider.GEMINI, "gemini-4-pro-002", listOf("gemini-4-pro-001", "gemini-4-pro-002", "gemini-4.1-flash"))
    }

    @Test
    fun geminiUsesTheProAliasBeforePreviews() {
        assertChoice(Provider.GEMINI, "gemini-pro-latest", listOf("gemini-pro-latest", "gemini-flash-latest", "gemini-4-pro-preview"))
    }

    @Test
    fun geminiComparesVersionsAsNumbers() {
        assertChoice(Provider.GEMINI, "gemini-3.10-flash", listOf("gemini-3.9-flash", "gemini-3.10-flash", "gemini-3.2-flash"))
        assertChoice(Provider.GEMINI, "gemini-3.5-flash", listOf("gemini-3-flash", "gemini-3.5-flash"))
        assertChoice(Provider.GEMINI, "gemini-10-flash", listOf("gemini-9.9-flash", "gemini-10-flash"))
    }

    @Test
    fun geminiPrefersAliasOverNumberedBuild() {
        assertChoice(Provider.GEMINI, "gemini-2.0-flash", listOf("gemini-2.0-flash-001", "gemini-2.0-flash", "gemini-2.0-flash-002"))
        assertChoice(Provider.GEMINI, "gemini-2.0-flash-002", listOf("gemini-2.0-flash-001", "gemini-2.0-flash-002"))
    }

    @Test
    fun geminiUsesPreviewOnlyWithoutStableFlash() {
        assertChoice(
            Provider.GEMINI,
            "gemini-3-flash-preview",
            listOf("gemini-3-flash-preview", "gemini-2.5-flash-lite", "gemini-2.0-flash-exp"),
        )
        assertChoice(
            Provider.GEMINI,
            "gemini-2.5-flash-preview-09-2025",
            listOf("gemini-2.5-flash-preview-05-20", "gemini-2.5-flash-preview-09-2025"),
        )
    }

    @Test
    fun geminiUsesLatestAliasBeforeLite() = assertChoice(
        Provider.GEMINI,
        "gemini-flash-latest",
        listOf("gemini-2.5-flash-lite", "gemini-flash-latest", "gemini-flash-lite-latest", "gemini-3-flash-preview"),
    )

    @Test
    fun geminiUsesLiteOnlyWithoutFullFlash() {
        assertChoice(Provider.GEMINI, "gemini-2.5-flash-lite", listOf("gemini-2.5-flash-lite", "gemini-flash-lite-latest", "gemma-3-27b-it"))
        assertChoice(Provider.GEMINI, "gemini-flash-lite-latest", listOf("gemini-3-flash-lite-preview", "gemini-flash-lite-latest"))
        assertChoice(Provider.GEMINI, "gemini-3-flash-lite-preview", listOf("gemini-3-flash-lite-preview", "gemma-3-27b-it"))
    }

    @Test
    fun geminiIgnoresSpecialFlashVariants() = assertChoice(
        Provider.GEMINI,
        "gemini-2.0-flash",
        listOf("gemini-2.5-flash-image", "gemini-2.5-flash-live", "gemini-2.0-flash"),
    )

    @Test
    fun geminiFallsBackToFirstListedModel() {
        assertEquals("gemma-3-12b-it", DefaultModelSelector.choose(Provider.GEMINI, listOf("gemma-3-12b-it", "gemma-3-27b-it")))
    }

    @Test
    fun openAiPrefersTheFlagshipOfTheNewestGeneration() = assertChoice(
        Provider.OPENAI,
        "gpt-6.2-astra",
        listOf(
            "gpt-4o", "gpt-4o-mini", "gpt-4.1", "gpt-4.1-nano", "gpt-5", "gpt-5-mini", "gpt-5-nano", "gpt-5-chat-latest",
            "gpt-6.2", "gpt-6.2-2026-09-01", "gpt-6.2-mini", "gpt-6.2-astra", "gpt-7-mini", "o3", "o4-mini",
        ),
    )

    @Test
    fun openAiRanksAstraThenPlainThenSolTerraLuna() {
        assertChoice(Provider.OPENAI, "gpt-6.2-astra", listOf("gpt-6.2-sol", "gpt-6.2-astra", "gpt-6-luna", "gpt-6.2-mini"))
        assertChoice(Provider.OPENAI, "gpt-6.2", listOf("gpt-6.2-sol", "gpt-6.2", "gpt-6.2-terra"))
        assertChoice(Provider.OPENAI, "gpt-6.2-sol", listOf("gpt-6.2-sol", "gpt-6.2-terra", "gpt-6-luna"))
        // A newer generation's cheaper model beats an older generation's flagship.
        assertChoice(Provider.OPENAI, "gpt-7-sol", listOf("gpt-6.2-astra", "gpt-7-sol"))
        // Within a generation the flagship of an older minor version still beats a cheaper newer one.
        assertChoice(Provider.OPENAI, "gpt-6-astra", listOf("gpt-6-astra", "gpt-6.2-sol"))
    }

    @Test
    fun openAiComparesVersionsAsNumbers() {
        assertChoice(Provider.OPENAI, "gpt-5.10", listOf("gpt-5.9", "gpt-5.10", "gpt-5.2"))
        assertChoice(Provider.OPENAI, "gpt-5.1", listOf("gpt-5", "gpt-5.1", "gpt-4.5"))
    }

    @Test
    fun openAiPrefersAliasOverDatedSnapshot() {
        assertChoice(Provider.OPENAI, "gpt-5", listOf("gpt-5-2025-08-07", "gpt-5", "gpt-5-2025-10-01"))
        assertChoice(Provider.OPENAI, "gpt-5-2025-10-01", listOf("gpt-5-2025-08-07", "gpt-5-2025-10-01", "gpt-5-mini"))
    }

    @Test
    fun openAiPrefersOmniOverPlainAtSameVersion() {
        assertChoice(Provider.OPENAI, "gpt-4o", listOf("gpt-4", "gpt-4o", "gpt-4-turbo", "gpt-3.5-turbo", "gpt-4o-mini"))
        assertChoice(Provider.OPENAI, "gpt-4.1", listOf("gpt-4o", "gpt-4.1", "gpt-4o-2024-08-06"))
    }

    @Test
    fun openAiUsesVariantsBeforeMiniAndNano() {
        assertChoice(Provider.OPENAI, "gpt-6.2-astra", listOf("gpt-6.2-astra", "gpt-6.2-mini", "gpt-7-nano"))
        assertChoice(Provider.OPENAI, "gpt-4-turbo", listOf("gpt-4-turbo", "gpt-4-turbo-2024-04-09", "gpt-4o-mini"))
    }

    @Test
    fun openAiUsesMiniThenNanoWhenNothingElse() {
        assertChoice(Provider.OPENAI, "gpt-5-mini", listOf("gpt-4.1-mini", "gpt-5-mini", "gpt-5-nano", "o4-mini"))
        assertChoice(Provider.OPENAI, "gpt-5-nano", listOf("gpt-4.1-nano", "gpt-5-nano", "o3"))
    }

    @Test
    fun openAiFallsBackToFirstListedModel() {
        assertEquals("o3", DefaultModelSelector.choose(Provider.OPENAI, listOf("o3", "o4-mini")))
    }

    @Test
    fun anthropicPrefersTheStrongestFamilyOfTheNewestGeneration() = assertChoice(
        Provider.ANTHROPIC,
        "claude-opus-5",
        listOf(
            "claude-3-5-haiku-20241022", "claude-3-7-sonnet-20250219", "claude-haiku-4-5", "claude-opus-4-1-20250805",
            "claude-opus-5", "claude-sonnet-4-20250514", "claude-sonnet-4-5", "claude-sonnet-4-5-20250929", "claude-sonnet-5-5",
            "claude-sonnet-5-5-20260601",
        ),
    )

    @Test
    fun anthropicRanksFableThenOpusThenSonnetThenHaiku() {
        assertChoice(Provider.ANTHROPIC, "claude-fable-5-2", listOf("claude-opus-5-5", "claude-fable-5-2", "claude-sonnet-5-5", "claude-haiku-5-5"))
        assertChoice(Provider.ANTHROPIC, "claude-opus-5-5", listOf("claude-opus-5-5", "claude-sonnet-5-5", "claude-haiku-5-5"))
        assertChoice(Provider.ANTHROPIC, "claude-sonnet-5-5", listOf("claude-sonnet-5-5", "claude-haiku-5-5"))
    }

    @Test
    fun anthropicPrefersANewerGenerationOverAnOlderStrongerFamily() {
        assertChoice(Provider.ANTHROPIC, "claude-sonnet-5-5", listOf("claude-opus-4-1-20250805", "claude-sonnet-5-5"))
        assertChoice(Provider.ANTHROPIC, "claude-opus-4-1", listOf("claude-3-opus-20240229", "claude-opus-4-1", "claude-3-7-sonnet-20250219"))
    }

    @Test
    fun anthropicComparesBothNamingSchemes() {
        assertChoice(Provider.ANTHROPIC, "claude-sonnet-4-20250514", listOf("claude-3-7-sonnet-20250219", "claude-sonnet-4-20250514"))
        assertChoice(Provider.ANTHROPIC, "claude-3-7-sonnet-20250219", listOf("claude-3-5-sonnet-20241022", "claude-3-7-sonnet-20250219"))
        assertChoice(Provider.ANTHROPIC, "claude-sonnet-4-10", listOf("claude-sonnet-4-9", "claude-sonnet-4-10"))
    }

    @Test
    fun anthropicPrefersAliasOverDatedSnapshot() {
        assertChoice(Provider.ANTHROPIC, "claude-sonnet-4-5", listOf("claude-sonnet-4-5-20250929", "claude-sonnet-4-5"))
        assertChoice(Provider.ANTHROPIC, "claude-3-5-sonnet-latest", listOf("claude-3-5-sonnet-20240620", "claude-3-5-sonnet-latest"))
        assertChoice(
            Provider.ANTHROPIC,
            "claude-3-5-sonnet-20241022",
            listOf("claude-3-5-sonnet-20240620", "claude-3-5-sonnet-20241022", "claude-3-haiku-20240307"),
        )
    }

    @Test
    fun anthropicFallsBackToFirstListedModel() {
        assertEquals(
            "claude-instant-1.2",
            DefaultModelSelector.choose(Provider.ANTHROPIC, listOf("claude-instant-1.2", "claude-2.1")),
        )
    }

    @Test
    fun modelsOfAnotherProviderFallBackToFirstListedModel() {
        assertEquals("gpt-5", DefaultModelSelector.choose(Provider.GEMINI, listOf("gpt-5", "gemma-3-27b-it")))
    }

    @Test
    fun versionComparisonIsNumeric() {
        val compare = { a: String, b: String ->
            DefaultModelSelector.compareVersions(DefaultModelSelector.parseVersion(a), DefaultModelSelector.parseVersion(b))
        }
        assertTrue(compare("3.10", "3.9") > 0)
        assertTrue(compare("3.9", "3.10") < 0)
        assertTrue(compare("10", "9.9") > 0)
        assertEquals(0, compare("3", "3.0"))
        assertTrue(compare("3.0.1", "3") > 0)
    }

    @Test
    fun naturalComparisonComparesDigitRunsAsNumbers() {
        assertTrue(DefaultModelSelector.compareNatural("preview-09-2025", "preview-05-20") > 0)
        assertTrue(DefaultModelSelector.compareNatural("010", "9") > 0)
        assertTrue(DefaultModelSelector.compareNatural("20251001", "20250807") > 0)
        assertEquals(0, DefaultModelSelector.compareNatural("", ""))
    }
}
