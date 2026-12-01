package com.sanjeevnode.droid_rewrite.presentation.home

import com.sanjeevnode.droid_rewrite.domain.fakes.FakeApiKeyRepository
import com.sanjeevnode.droid_rewrite.domain.fakes.FakeHistoryRepository
import com.sanjeevnode.droid_rewrite.domain.fakes.FakeModelRepository
import com.sanjeevnode.droid_rewrite.domain.fakes.FakePersonalityRepository
import com.sanjeevnode.droid_rewrite.domain.fakes.FakeSettingsRepository
import com.sanjeevnode.droid_rewrite.domain.model.AppSettings
import com.sanjeevnode.droid_rewrite.domain.model.DefaultPersonalities
import com.sanjeevnode.droid_rewrite.domain.model.HistoryEntry
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.domain.model.RewriteError
import com.sanjeevnode.droid_rewrite.domain.repository.SettingsRepository
import com.sanjeevnode.droid_rewrite.domain.usecase.ObserveActiveSetupUseCase
import com.sanjeevnode.droid_rewrite.domain.usecase.RefreshModelsUseCase
import com.sanjeevnode.droid_rewrite.presentation.main.MainDispatcherRule
import com.sanjeevnode.droid_rewrite.presentation.settings.PerCallGatedModelRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {
    @get:Rule val mainDispatcher = MainDispatcherRule()

    private val settings = FakeSettingsRepository()
    private val personalities = FakePersonalityRepository()
    private val history = FakeHistoryRepository()
    private val keys = FakeApiKeyRepository()
    private val models = FakeModelRepository()

    /** Settings whose writes throw while [failWrites] is true, like a full disk would. */
    private val failingSettings = object : SettingsRepository by settings {
        var failWrites = false

        override suspend fun update(transform: (AppSettings) -> AppSettings) {
            if (failWrites) throw IOException("No space left on device")
            this@HomeViewModelTest.settings.update(transform)
        }
    }

    private val viewModel by lazy {
        HomeViewModel(
            settings = failingSettings,
            personalities = personalities,
            history = history,
            apiKeys = keys,
            models = models,
            observeActiveSetup = ObserveActiveSetupUseCase(settings, personalities, keys, models),
            refreshModelsUseCase = RefreshModelsUseCase(keys, models),
        )
    }

    private fun TestScope.subscribe() {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
    }

    private val state: HomeUiState get() = viewModel.uiState.value

    private fun entry(id: String) = HistoryEntry(
        id = id,
        original = "original $id",
        result = "result $id",
        personalityName = "Professional",
        personalityIcon = "work",
        provider = Provider.GEMINI,
        model = "gemini-3.8-flash",
        timestampMillis = 1_000L,
    )

    @Test
    fun showsTheActiveSetupOnceLoaded() = runTest {
        keys.setKey(Provider.GEMINI, "key")
        models.setCached(Provider.GEMINI, listOf("gemini-3.8-flash"))
        settings.update { it.copy(selectedModels = mapOf(Provider.GEMINI to "gemini-3.8-flash")) }
        subscribe()

        assertFalse(state.loading)
        assertFalse(state.needsModel)
        val setup = requireNotNull(state.setup)
        assertEquals(Provider.GEMINI, setup.provider)
        assertEquals("gemini-3.8-flash", setup.model)
        assertEquals(DefaultPersonalities.PLAIN_ENGLISH_ID, setup.personality.id)
        assertTrue(setup.hasKey)
        assertTrue(state.hasAnyKey)
        assertEquals(DefaultPersonalities.initial, state.personalities)
    }

    @Test
    fun withoutAnyKeyHomeAsksForOne() = runTest {
        subscribe()
        assertFalse(state.hasAnyKey)
        assertFalse(requireNotNull(state.setup).hasKey)
    }

    @Test
    fun choosingAProviderWritesSettings() = runTest {
        keys.setKey(Provider.ANTHROPIC, "key")
        subscribe()
        viewModel.selectProvider(Provider.ANTHROPIC)
        assertEquals(Provider.ANTHROPIC, settings.current.activeProvider)
        assertEquals(Provider.ANTHROPIC, state.activeProvider)
        assertEquals(Provider.ANTHROPIC, requireNotNull(state.setup).provider)
    }

    @Test
    fun choosingAModelWritesItForThatProvider() = runTest {
        settings.update { it.copy(selectedModels = mapOf(Provider.OPENAI to "gpt-6.2-astra")) }
        subscribe()
        viewModel.selectModel(Provider.GEMINI, "gemini-3.5-pro")
        assertEquals(mapOf(Provider.OPENAI to "gpt-6.2-astra", Provider.GEMINI to "gemini-3.5-pro"), settings.current.selectedModels)
        assertEquals("gemini-3.5-pro", state.chosenModelFor(Provider.GEMINI))
    }

    @Test
    fun nothingIsChosenForTheUserButASuggestionIsOffered() = runTest {
        keys.setKey(Provider.ANTHROPIC, "key")
        models.setCached(Provider.ANTHROPIC, listOf("claude-opus-5-5", "claude-haiku-5-5"))
        settings.update { it.copy(activeProvider = Provider.ANTHROPIC) }
        subscribe()

        assertNull(state.chosenModelFor(Provider.ANTHROPIC))
        assertNull(requireNotNull(state.setup).model)
        assertTrue(state.needsModel)
        assertEquals("claude-haiku-5-5", state.suggestedModelFor(Provider.ANTHROPIC))
        assertEquals("claude-haiku-5-5", requireNotNull(state.setup).suggestedModel)
        assertNull(state.suggestedModelFor(Provider.OPENAI))
        assertTrue(settings.current.selectedModels.isEmpty())

        viewModel.selectModel(Provider.ANTHROPIC, "claude-haiku-5-5")

        assertEquals("claude-haiku-5-5", requireNotNull(state.setup).model)
        assertFalse(state.needsModel)
    }

    @Test
    fun withoutAKeyNoModelIsAskedFor() = runTest {
        models.setCached(Provider.GEMINI, listOf("gemini-3.8-flash"))
        subscribe()
        assertFalse(state.needsModel)
    }

    @Test
    fun refreshingModelsCachesTheList() = runTest {
        keys.setKey(Provider.GEMINI, "key")
        models.remote = mapOf(Provider.GEMINI to listOf("gemini-3.8-flash"))
        subscribe()

        viewModel.refreshModels(Provider.GEMINI)

        assertEquals(listOf("gemini-3.8-flash"), state.modelsFor(Provider.GEMINI))
        assertTrue(state.refreshingProviders.isEmpty())
        assertTrue(state.modelLoadErrors.isEmpty())
        // Loading the list never picks a model for the user.
        assertNull(settings.current.selectedModels[Provider.GEMINI])
        assertEquals("gemini-3.8-flash", state.suggestedModelFor(Provider.GEMINI))
    }

    @Test
    fun aFailedRefreshIsExplained() = runTest {
        subscribe()
        viewModel.refreshModels(Provider.OPENAI)
        assertEquals(ModelLoadError(Provider.OPENAI, RewriteError.MissingKey(Provider.OPENAI)), state.modelErrorFor(Provider.OPENAI))
        assertNull(state.modelErrorFor(Provider.GEMINI))

        keys.setKey(Provider.OPENAI, "key")
        models.failure = RewriteError.Network(Provider.OPENAI, "reset")
        viewModel.refreshModels(Provider.OPENAI)
        assertEquals(RewriteError.Network(Provider.OPENAI, "reset"), state.modelErrorFor(Provider.OPENAI)?.error)
        assertTrue(state.refreshingProviders.isEmpty())
    }

    @Test
    fun aReloadOfOneProviderDoesNotHoldBackAnothers() = runTest {
        keys.setKey(Provider.GEMINI, "key")
        keys.setKey(Provider.OPENAI, "sk-key")
        models.remote = mapOf(Provider.GEMINI to listOf("gemini-3.8-flash"), Provider.OPENAI to listOf("gpt-6.2"))
        val gated = PerCallGatedModelRepository(models)
        val home = HomeViewModel(
            settings = settings,
            personalities = personalities,
            history = history,
            apiKeys = keys,
            models = gated,
            observeActiveSetup = ObserveActiveSetupUseCase(settings, personalities, keys, gated),
            refreshModelsUseCase = RefreshModelsUseCase(keys, gated),
        )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { home.uiState.collect {} }

        home.refreshModels(Provider.GEMINI)
        home.refreshModels(Provider.OPENAI)
        assertTrue(home.uiState.value.isRefreshing(Provider.GEMINI))
        assertTrue(home.uiState.value.isRefreshing(Provider.OPENAI))

        gated.open(1)
        gated.fail(0, RewriteError.Network(Provider.GEMINI, "reset"))

        val now = home.uiState.value
        assertEquals(listOf("gpt-6.2"), now.modelsFor(Provider.OPENAI))
        assertNull(now.modelErrorFor(Provider.OPENAI))
        assertEquals(RewriteError.Network(Provider.GEMINI, "reset"), now.modelErrorFor(Provider.GEMINI)?.error)
        assertTrue(now.refreshingProviders.isEmpty())
    }

    @Test
    fun choosingAPersonalityMakesItActive() = runTest {
        subscribe()
        viewModel.selectPersonality("starter-shorter")
        assertEquals("starter-shorter", settings.current.activePersonalityId)
        assertEquals("starter-shorter", state.activePersonalityId)
        assertEquals("Shorter", requireNotNull(state.setup).personality.name)
    }

    @Test
    fun historyExpandsOneEntryAtATime() = runTest {
        history.add(entry("a"))
        history.add(entry("b"))
        subscribe()
        assertEquals(listOf("b", "a"), state.history.map { it.id })

        viewModel.toggleHistoryEntry("a")
        assertEquals("a", state.expandedHistoryId)
        viewModel.toggleHistoryEntry("b")
        assertEquals("b", state.expandedHistoryId)
        viewModel.toggleHistoryEntry("b")
        assertNull(state.expandedHistoryId)
    }

    @Test
    fun copyingSendsTheRightText() = runTest {
        history.add(entry("a"))
        subscribe()

        viewModel.copyOriginal("a")
        assertEquals(HomeEffect.Copy("original a", isResult = false), viewModel.effects.first())
        viewModel.copyResult("a")
        assertEquals(HomeEffect.Copy("result a", isResult = true), viewModel.effects.first())
    }

    @Test
    fun clearingEmptiesHistory() = runTest {
        history.add(entry("a"))
        subscribe()
        viewModel.toggleHistoryEntry("a")

        viewModel.clearHistory()

        assertTrue(state.history.isEmpty())
        assertNull(state.expandedHistoryId)
    }

    @Test
    fun reportsWhenHistoryIsOff() = runTest {
        settings.update { it.copy(historyEnabled = false) }
        subscribe()
        assertFalse(state.historyEnabled)
        assertTrue(state.history.isEmpty())

        settings.update { AppSettings() }
        assertTrue(state.historyEnabled)
    }

    @Test
    fun aChoiceThatCannotBeSavedIsReportedInsteadOfCrashing() = runTest {
        keys.setKey(Provider.ANTHROPIC, "key")
        subscribe()
        failingSettings.failWrites = true

        viewModel.selectProvider(Provider.ANTHROPIC)

        assertEquals(HomeEffect.WriteFailed, viewModel.effects.first())
        assertEquals(Provider.GEMINI, state.activeProvider)

        failingSettings.failWrites = false
        viewModel.selectProvider(Provider.ANTHROPIC)
        assertEquals(Provider.ANTHROPIC, state.activeProvider)
    }

    @Test
    fun keepsThePlaygroundText() = runTest {
        subscribe()
        viewModel.updatePlayground("hello there")
        assertEquals("hello there", state.playgroundText)
    }
}
