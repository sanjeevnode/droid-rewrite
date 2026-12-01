package com.sanjeevnode.droid_rewrite.domain.usecase

import com.sanjeevnode.droid_rewrite.domain.fakes.FakeApiKeyRepository
import com.sanjeevnode.droid_rewrite.domain.fakes.FakeModelRepository
import com.sanjeevnode.droid_rewrite.domain.fakes.FakePersonalityRepository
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
    fun defaultModelComesFromCachedList() = runTest {
        models.setCached(Provider.GEMINI, listOf("gemini-2.5-flash", "gemini-3.5-flash", "gemini-3.5-pro"))

        val setup = observe().first()

        assertEquals("gemini-3.5-flash", setup.model)
        assertEquals("Gemini 3.5 Flash", setup.modelDisplayName)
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
    fun providerOverrideUsesThatProvidersCachedDefault() = runTest {
        models.setCached(Provider.OPENAI, listOf("gpt-4.1", "gpt-5", "gpt-5-mini"))
        models.setCached(Provider.GEMINI, listOf("gemini-3.5-flash"))
        settings.update { it.copy(activePersonalityId = openAiPersonality.id) }

        assertEquals("gpt-5", observe().first().model)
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
        assertEquals("gemini-3.5-flash", latest.model)
        assertTrue(latest.hasKey)
        assertEquals("starter-shorter", latest.personality.id)
        assertNull(emissions.first().model)
    }
}
