package com.sanjeevnode.droid_rewrite.domain.usecase

import com.sanjeevnode.droid_rewrite.domain.fakes.FakeApiKeyRepository
import com.sanjeevnode.droid_rewrite.domain.fakes.FakeHistoryRepository
import com.sanjeevnode.droid_rewrite.domain.fakes.FakeModelRepository
import com.sanjeevnode.droid_rewrite.domain.fakes.FakePersonalityRepository
import com.sanjeevnode.droid_rewrite.domain.fakes.FakeRewriteRepository
import com.sanjeevnode.droid_rewrite.domain.fakes.FakeSettingsRepository
import com.sanjeevnode.droid_rewrite.domain.model.DefaultPersonalities
import com.sanjeevnode.droid_rewrite.domain.model.Personality
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.domain.model.ThemeMode
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ObserveActiveSetupUseCaseTest {

    private val openAiPersonality = Personality(
        id = "custom-openai",
        name = "Release notes",
        icon = "rocket_launch",
        prompt = "Rewrite as release notes.",
        providerOverride = Provider.OPENAI,
    )

    private val settings = FakeSettingsRepository()
    private val personalities = FakePersonalityRepository(DefaultPersonalities.initial + openAiPersonality)
    private val keys = FakeApiKeyRepository()
    private val models = FakeModelRepository()
    private val observe = ObserveActiveSetupUseCase(settings, personalities, keys, models)

    @Test
    fun freshInstallHasBuiltInPersonalityAndNoModelOrKey() = runTest {
        assertEquals(
            ActiveSetup(
                provider = Provider.GEMINI,
                model = null,
                modelDisplayName = null,
                personality = DefaultPersonalities.plainEnglish,
                hasKey = false,
            ),
            observe().first(),
        )
    }

    @Test
    fun cachedListGivesASuggestionButNoChosenModel() = runTest {
        models.setCached(Provider.GEMINI, listOf("gemini-2.5-flash", "gemini-3.5-flash", "gemini-3.5-flash-lite", "gemini-3.5-pro"))

        val setup = observe().first()

        assertEquals("gemini-3.5-flash-lite", setup.suggestedModel)
        assertNull(setup.model)
        assertNull(setup.modelDisplayName)
    }

    @Test
    fun selectedModelWinsOverCachedDefault() = runTest {
        models.setCached(Provider.GEMINI, listOf("gemini-3.5-flash"))
        settings.update { it.copy(selectedModels = mapOf(Provider.GEMINI to "gemini-flash-lite-latest")) }

        val setup = observe().first()

        assertEquals("gemini-flash-lite-latest", setup.model)
        assertEquals("Gemini Flash Lite Latest", setup.modelDisplayName)
    }

    @Test
    fun hasKeyFollowsTheResolvedProvider() = runTest {
        keys.setKey(Provider.OPENAI, "openai-key")

        assertFalse(observe().first().hasKey)

        settings.update { it.copy(activeProvider = Provider.OPENAI) }

        assertTrue(observe().first().hasKey)
    }

    @Test
    fun personalityOverridesProviderAndModel() = runTest {
        personalities.upsert(openAiPersonality.copy(modelOverride = "gpt-5-mini"))
        keys.setKey(Provider.OPENAI, "openai-key")
        settings.update { it.copy(activePersonalityId = openAiPersonality.id, selectedModels = mapOf(Provider.OPENAI to "gpt-5")) }

        val setup = observe().first()

        assertEquals(Provider.OPENAI, setup.provider)
        assertEquals("gpt-5-mini", setup.model)
        assertEquals("GPT-5 Mini", setup.modelDisplayName)
        assertEquals(openAiPersonality.id, setup.personality.id)
        assertTrue(setup.hasKey)
    }

    @Test
    fun overrideProviderWithoutKeyHasNoKey() = runTest {
        keys.setKey(Provider.GEMINI, "gemini-key")
        settings.update { it.copy(activePersonalityId = openAiPersonality.id) }

        val setup = observe().first()

        assertEquals(Provider.OPENAI, setup.provider)
        assertFalse(setup.hasKey)
    }

    @Test
    fun providerOverrideSuggestsFromThatProvidersList() = runTest {
        models.setCached(Provider.OPENAI, listOf("gpt-4.1", "gpt-5", "gpt-5-mini"))
        models.setCached(Provider.GEMINI, listOf("gemini-3.5-flash"))
        settings.update { it.copy(activePersonalityId = openAiPersonality.id) }

        val setup = observe().first()
        assertEquals("gpt-5-mini", setup.suggestedModel)
        assertNull(setup.model)
    }

    @Test
    fun missingActivePersonalityFallsBackToBuiltIn() = runTest {
        settings.update { it.copy(activePersonalityId = "deleted") }

        assertEquals(DefaultPersonalities.PLAIN_ENGLISH_ID, observe().first().personality.id)
    }

    @Test
    fun emptyPersonalityListFallsBackToBuiltIn() = runTest {
        personalities.replaceAll(emptyList())

        assertEquals(DefaultPersonalities.plainEnglish, observe().first().personality)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun emitsAgainOnlyWhenTheSetupChanges() = runTest(UnconfinedTestDispatcher()) {
        val emissions = mutableListOf<ActiveSetup>()
        backgroundScope.launch { observe().collect { emissions += it } }

        settings.update { it.copy(themeMode = ThemeMode.DARK) }
        models.setCached(Provider.ANTHROPIC, listOf("claude-sonnet-4-5"))
        assertEquals(1, emissions.size)

        models.setCached(Provider.GEMINI, listOf("gemini-3.5-flash"))
        keys.setKey(Provider.GEMINI, "gemini-key")
        settings.update { it.copy(activePersonalityId = "starter-shorter") }

        assertEquals(4, emissions.size)
        val latest = emissions.last()
        assertEquals("gemini-3.5-flash", latest.suggestedModel)
        assertTrue(latest.hasKey)
        assertEquals("starter-shorter", latest.personality.id)
        assertNull(emissions.first().model)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun followsEditsToTheActivePersonality() = runTest(UnconfinedTestDispatcher()) {
        settings.update { it.copy(activePersonalityId = openAiPersonality.id) }
        val emissions = mutableListOf<ActiveSetup>()
        backgroundScope.launch { observe().collect { emissions += it } }

        personalities.upsert(openAiPersonality.copy(providerOverride = Provider.ANTHROPIC, modelOverride = "claude-opus-4-1"))

        assertEquals(listOf(Provider.OPENAI, Provider.ANTHROPIC), emissions.map { it.provider })
        assertEquals("Claude Opus 4.1", emissions.last().modelDisplayName)
    }

    @Test
    fun resolvesTheSameSetupAsRewriteTextUseCase() = runTest {
        Provider.entries.forEach { keys.setKey(it, "${it.name.lowercase()}-key") }
        models.setCached(Provider.GEMINI, listOf("gemini-2.5-flash", "gemini-3.5-flash"))
        models.setCached(Provider.OPENAI, listOf("gpt-5", "gpt-5-mini"))
        models.setCached(Provider.ANTHROPIC, listOf("claude-3-7-sonnet-20250219", "claude-sonnet-4-5"))
        settings.update {
            it.copy(
                selectedModels = mapOf(
                    Provider.GEMINI to "gemini-3.5-flash",
                    Provider.OPENAI to "gpt-5-mini",
                    Provider.ANTHROPIC to "claude-sonnet-4-5",
                ),
            )
        }
        val rewrite = RewriteTextUseCase(settings, personalities, keys, FakeRewriteRepository(), FakeHistoryRepository())
        val changes: List<suspend () -> Unit> = listOf(
            {},
            { settings.update { it.copy(activeProvider = Provider.ANTHROPIC) } },
            { settings.update { it.copy(selectedModels = it.selectedModels + (Provider.ANTHROPIC to "claude-opus-4-1")) } },
            { settings.update { it.copy(activePersonalityId = openAiPersonality.id) } },
            { personalities.upsert(openAiPersonality.copy(modelOverride = "gpt-5-mini")) },
            { settings.update { it.copy(activePersonalityId = "deleted") } },
        )

        changes.forEach { change ->
            change()
            val started = rewrite("text").first() as RewriteProgress.Started
            val expected = ActiveSetup(started.provider, started.model, started.modelDisplayName, started.personality, hasKey = true)
            assertEquals(expected, observe().first().copy(suggestedModel = null))
        }
    }
}
