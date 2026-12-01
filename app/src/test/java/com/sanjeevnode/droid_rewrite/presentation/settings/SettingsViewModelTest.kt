package com.sanjeevnode.droid_rewrite.presentation.settings

import com.sanjeevnode.droid_rewrite.domain.fakes.FakeApiKeyRepository
import com.sanjeevnode.droid_rewrite.domain.fakes.FakeHistoryRepository
import com.sanjeevnode.droid_rewrite.domain.fakes.FakeModelRepository
import com.sanjeevnode.droid_rewrite.domain.fakes.FakeSettingsRepository
import com.sanjeevnode.droid_rewrite.domain.model.AppSettings
import com.sanjeevnode.droid_rewrite.domain.model.HistoryEntry
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.domain.model.RewriteError
import com.sanjeevnode.droid_rewrite.domain.model.ThemeMode
import com.sanjeevnode.droid_rewrite.domain.repository.ApiKeyRepository
import com.sanjeevnode.droid_rewrite.domain.repository.HistoryRepository
import com.sanjeevnode.droid_rewrite.domain.repository.ModelRepository
import com.sanjeevnode.droid_rewrite.domain.repository.SettingsRepository
import com.sanjeevnode.droid_rewrite.domain.text.ModelSuggester
import com.sanjeevnode.droid_rewrite.domain.usecase.RefreshModelsUseCase
import com.sanjeevnode.droid_rewrite.domain.usecase.TestApiKeyUseCase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {
    @get:Rule val main = MainDispatcherRule()

    private val geminiModels = listOf("gemini-3.8-flash", "gemini-3.8-pro", "gemma-4-27b-it")

    private val settings = FakeSettingsRepository()
    private val keys = FakeApiKeyRepository()
    private val models = FakeModelRepository(remote = mapOf(Provider.GEMINI to geminiModels))
    private val history = FakeHistoryRepository()

    private fun viewModel(modelRepository: ModelRepository = models, settings: SettingsRepository = this.settings) = SettingsViewModel(
        settings = settings,
        apiKeys = keys,
        models = modelRepository,
        history = history,
        testApiKey = TestApiKeyUseCase(keys, modelRepository),
        loadModels = RefreshModelsUseCase(keys, modelRepository),
    )

    /** Keeps the WhileSubscribed state running for the test. */
    private fun TestScope.observe(vm: SettingsViewModel) {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
    }

    private fun SettingsViewModel.card(provider: Provider) = state.value.providers.first { it.provider == provider }

    @Test
    fun stateReflectsSettingsAndExpandsTheActiveProvider() = runTest {
        settings.update { it.copy(activeProvider = Provider.OPENAI, timeoutSeconds = 60, themeMode = ThemeMode.LIGHT) }
        keys.setKey(Provider.ANTHROPIC, "sk-ant-saved")
        val vm = viewModel()
        observe(vm)

        val state = vm.state.value
        assertTrue(state.loaded)
        assertEquals(60, state.timeoutSeconds)
        assertEquals(ThemeMode.LIGHT, state.themeMode)
        assertEquals(listOf(Provider.OPENAI), state.providers.filter { it.expanded }.map { it.provider })
        // OpenAI is active without a key: the card says both, since the missing key stops the next rewrite.
        assertEquals(listOf(ProviderTag.Active, ProviderTag.NoKey), vm.card(Provider.OPENAI).tags)
        assertEquals(listOf(ProviderTag.KeySaved), vm.card(Provider.ANTHROPIC).tags)
        assertEquals(listOf(ProviderTag.NoKey), vm.card(Provider.GEMINI).tags)
    }

    @Test
    fun savedKeyFillsTheFieldWithoutBeingUnsaved() = runTest {
        keys.setKey(Provider.GEMINI, "AIza-saved")
        val vm = viewModel()
        observe(vm)

        val gemini = vm.card(Provider.GEMINI)
        assertEquals("AIza-saved", gemini.keyDraft)
        assertTrue(gemini.hasKey)
        assertFalse(gemini.keyUnsaved)
    }

    @Test
    fun cardStateNeverPrintsTheKey() = runTest {
        keys.setKey(Provider.GEMINI, "AIza-secret-key")
        val vm = viewModel()
        observe(vm)

        assertFalse(vm.state.value.toString().contains("AIza-secret-key"))
    }

    @Test
    fun togglesPersist() = runTest {
        val vm = viewModel()
        observe(vm)

        vm.setAskEachTime(true)
        vm.setAutoReplace(true)
        vm.setHistoryEnabled(false)
        vm.setMatchWallpaperColors(true)

        val saved = settings.current
        assertTrue(saved.askEachTime)
        assertTrue(saved.autoReplace)
        assertFalse(saved.historyEnabled)
        assertTrue(saved.matchWallpaperColors)
        assertTrue(vm.state.value.askEachTime)
        assertFalse(vm.state.value.historyEnabled)
    }

    @Test
    fun timeoutAcceptsOnlyTheOfferedChoices() = runTest {
        val vm = viewModel()
        observe(vm)

        vm.setTimeout(90)
        assertEquals(90, settings.current.timeoutSeconds)

        vm.setTimeout(45)
        assertEquals(90, settings.current.timeoutSeconds)
        assertEquals(AppSettings.TIMEOUT_CHOICES, vm.state.value.timeoutChoices)
    }

    @Test
    fun themeModeIsSaved() = runTest {
        val vm = viewModel()
        observe(vm)

        vm.setThemeMode(ThemeMode.DARK)

        assertEquals(ThemeMode.DARK, settings.current.themeMode)
        assertEquals(ThemeMode.DARK, vm.state.value.themeMode)
    }

    @Test
    fun toggleExpandedOpensAndClosesCards() = runTest {
        val vm = viewModel()
        observe(vm)

        vm.toggleExpanded(Provider.ANTHROPIC)
        vm.toggleExpanded(Provider.GEMINI)

        assertTrue(vm.card(Provider.ANTHROPIC).expanded)
        assertFalse(vm.card(Provider.GEMINI).expanded)
    }

    @Test
    fun validKeyIsTestedSavedAndConfirmed() = runTest {
        val gated = GatedModelRepository(models)
        val vm = viewModel(gated)
        observe(vm)

        vm.onKeyChange(Provider.GEMINI, "  AIza-new  ")
        assertTrue(vm.card(Provider.GEMINI).keyUnsaved)
        vm.testKey(Provider.GEMINI)
        assertEquals(KeyTestState.Testing, vm.card(Provider.GEMINI).keyTest)
        assertFalse(vm.card(Provider.GEMINI).canTestKey)

        gated.open()
        advanceUntilIdle()

        val gemini = vm.card(Provider.GEMINI)
        assertEquals(KeyTestState.Valid(geminiModels.size), gemini.keyTest)
        assertEquals("AIza-new", gemini.keyDraft)
        assertFalse(gemini.keyUnsaved)
        assertTrue(gemini.hasKey)
        assertEquals("AIza-new", keys.savedKey(Provider.GEMINI))
        assertEquals(geminiModels, gemini.models)
        assertEquals(SettingsFeedback.Accepted, vm.feedback.first())
    }

    @Test
    fun invalidKeyIsRejectedAndNotSaved() = runTest {
        val rejection = RewriteError.InvalidKey(Provider.GEMINI, "API key not valid", 400)
        models.failure = rejection
        val vm = viewModel()
        observe(vm)

        vm.onKeyChange(Provider.GEMINI, "AIza-wrong")
        vm.testKey(Provider.GEMINI)

        val gemini = vm.card(Provider.GEMINI)
        assertEquals(KeyTestState.Invalid(rejection), gemini.keyTest)
        assertFalse(gemini.hasKey)
        assertNull(keys.savedKey(Provider.GEMINI))
        assertEquals(SettingsFeedback.Rejected, vm.feedback.first())
    }

    @Test
    fun unexpectedFailureIsInvalidWithoutCause() = runTest {
        models.failure = IllegalStateException("boom")
        val vm = viewModel()
        observe(vm)

        vm.onKeyChange(Provider.GEMINI, "AIza-key")
        vm.testKey(Provider.GEMINI)

        assertEquals(KeyTestState.Invalid(null), vm.card(Provider.GEMINI).keyTest)
    }

    @Test
    fun editingAfterATestClearsTheResult() = runTest {
        val vm = viewModel()
        observe(vm)
        vm.onKeyChange(Provider.GEMINI, "AIza-new")
        vm.testKey(Provider.GEMINI)

        vm.onKeyChange(Provider.GEMINI, "AIza-newer")

        val gemini = vm.card(Provider.GEMINI)
        assertEquals(KeyTestState.Idle, gemini.keyTest)
        assertTrue(gemini.keyUnsaved)
        assertEquals("AIza-new", keys.savedKey(Provider.GEMINI))
    }

    @Test
    fun pasteFillsTheFieldTrimmedAndIgnoresAnEmptyClipboard() = runTest {
        val vm = viewModel()
        observe(vm)

        vm.pasteKey(Provider.OPENAI, null)
        vm.pasteKey(Provider.OPENAI, "   ")
        assertEquals("", vm.card(Provider.OPENAI).keyDraft)

        vm.pasteKey(Provider.OPENAI, "  sk-pasted\n")
        assertEquals("sk-pasted", vm.card(Provider.OPENAI).keyDraft)
    }

    @Test
    fun removeKeyDeletesItAndEmptiesTheField() = runTest {
        keys.setKey(Provider.ANTHROPIC, "sk-ant-saved")
        val vm = viewModel()
        observe(vm)

        vm.removeKey(Provider.ANTHROPIC)

        val anthropic = vm.card(Provider.ANTHROPIC)
        assertNull(keys.savedKey(Provider.ANTHROPIC))
        assertFalse(anthropic.hasKey)
        assertEquals("", anthropic.keyDraft)
        assertEquals(listOf(ProviderTag.NoKey), anthropic.tags)
    }

    @Test
    fun removingAKeyStopsATestStillRunningSoItIsNotSavedAgain() = runTest {
        keys.setKey(Provider.GEMINI, "AIza-saved")
        val gated = GatedModelRepository(models)
        val vm = viewModel(gated)
        observe(vm)
        vm.onKeyChange(Provider.GEMINI, "AIza-new")
        vm.testKey(Provider.GEMINI)
        assertEquals(KeyTestState.Testing, vm.card(Provider.GEMINI).keyTest)

        vm.removeKey(Provider.GEMINI)
        gated.open()
        advanceUntilIdle()

        val gemini = vm.card(Provider.GEMINI)
        assertNull(keys.savedKey(Provider.GEMINI))
        assertFalse(gemini.hasKey)
        assertEquals("", gemini.keyDraft)
        assertEquals(KeyTestState.Idle, gemini.keyTest)
        assertFalse(gemini.canTestKey)
    }

    @Test
    fun anOlderTestThatFinishesLastNeverOverwritesTheNewerKey() = runTest {
        val gated = PerCallGatedModelRepository(models)
        val vm = viewModel(gated)
        observe(vm)
        vm.onKeyChange(Provider.GEMINI, "AIza-first")
        vm.testKey(Provider.GEMINI)
        vm.onKeyChange(Provider.GEMINI, "AIza-second")
        vm.testKey(Provider.GEMINI)

        gated.open(1)
        gated.open(0)
        advanceUntilIdle()

        assertEquals("AIza-second", keys.savedKey(Provider.GEMINI))
        assertEquals(listOf(Provider.GEMINI to "AIza-second"), keys.saves)
        assertEquals(KeyTestState.Valid(geminiModels.size), vm.card(Provider.GEMINI).keyTest)
    }

    @Test
    fun aTestOfTextTheUserChangedIsNotSavedAfterTheKeyIsRemoved() = runTest {
        keys.setKey(Provider.GEMINI, "AIza-saved")
        val gated = PerCallGatedModelRepository(models)
        val vm = viewModel(gated)
        observe(vm)
        vm.onKeyChange(Provider.GEMINI, "AIza-first")
        vm.testKey(Provider.GEMINI)
        vm.onKeyChange(Provider.GEMINI, "AIza-second")
        vm.testKey(Provider.GEMINI)

        vm.removeKey(Provider.GEMINI)
        gated.open(0)
        gated.open(1)
        advanceUntilIdle()

        assertNull(keys.savedKey(Provider.GEMINI))
    }

    @Test
    fun aFailedSaveIsReportedInsteadOfCrashing() = runTest {
        val failing = FailingSettingsRepository()
        val vm = viewModel(settings = failing)
        observe(vm)

        vm.setAutoReplace(true)

        assertEquals(SettingsFeedback.SaveFailed, vm.feedback.first())
        assertFalse(vm.state.value.autoReplace)
    }

    @Test
    fun aFailedHistoryClearOrKeyRemovalIsReportedAndKeepsTheKey() = runTest {
        keys.setKey(Provider.GEMINI, "AIza-saved")
        val vm = SettingsViewModel(
            settings = settings,
            apiKeys = object : ApiKeyRepository by keys {
                override suspend fun setKey(provider: Provider, key: String?) = throw IOException("Keystore operation failed")
            },
            models = models,
            history = object : HistoryRepository by history {
                override suspend fun clear() = throw IOException("No space left on device")
            },
            testApiKey = TestApiKeyUseCase(keys, models),
            loadModels = RefreshModelsUseCase(keys, models),
        )
        observe(vm)
        advanceUntilIdle()

        vm.clearHistory()
        assertEquals(SettingsFeedback.SaveFailed, vm.feedback.first())
        vm.removeKey(Provider.GEMINI)
        assertEquals(SettingsFeedback.SaveFailed, vm.feedback.first())

        assertEquals("AIza-saved", vm.card(Provider.GEMINI).keyDraft)
        assertTrue(vm.card(Provider.GEMINI).hasKey)
    }

    @Test
    fun aSecondTapWhileTestingDoesNotStartAnotherTest() = runTest {
        val gated = GatedModelRepository(models)
        val vm = viewModel(gated)
        observe(vm)
        vm.onKeyChange(Provider.GEMINI, "AIza-new")

        vm.testKey(Provider.GEMINI)
        vm.testKey(Provider.GEMINI)
        gated.open()
        advanceUntilIdle()

        assertEquals(1, models.refreshes.size)
        assertEquals(listOf(Provider.GEMINI to "AIza-new"), keys.saves)
    }

    @Test
    fun refreshModelsLoadsTheListAndSuggestsWithoutChoosing() = runTest {
        keys.setKey(Provider.GEMINI, "AIza-saved")
        val vm = viewModel()
        observe(vm)

        vm.refreshModels(Provider.GEMINI)

        val gemini = vm.card(Provider.GEMINI)
        assertEquals(geminiModels, gemini.models)
        assertFalse(gemini.modelsLoading)
        assertNull(gemini.modelsError)
        // The app suggests a model but leaves the choice to the user.
        assertEquals(ModelSuggester.suggest(Provider.GEMINI, geminiModels), gemini.suggestedModel)
        assertNull(gemini.selectedModel)
        assertNull(settings.current.selectedModels[Provider.GEMINI])
    }

    @Test
    fun refreshModelsErrorIsShownInline() = runTest {
        keys.setKey(Provider.GEMINI, "AIza-saved")
        models.setCached(Provider.GEMINI, geminiModels)
        val failure = RewriteError.Network(Provider.GEMINI, "timeout")
        models.failure = failure
        val vm = viewModel()
        observe(vm)

        vm.refreshModels(Provider.GEMINI)

        val gemini = vm.card(Provider.GEMINI)
        assertEquals(Failure(failure), gemini.modelsError)
        assertFalse(gemini.modelsLoading)
        assertEquals(geminiModels, gemini.models)
    }

    @Test
    fun aPassingKeyTestClearsTheModelErrorButNotARunningRefresh() = runTest {
        keys.setKey(Provider.GEMINI, "AIza-saved")
        models.failure = RewriteError.Network(Provider.GEMINI, "reset")
        val firstCallWaits = FirstCallGatedModelRepository(models)
        val vm = viewModel(firstCallWaits)
        observe(vm)
        vm.refreshModels(Provider.GEMINI)
        assertTrue(vm.card(Provider.GEMINI).modelsLoading)

        models.failure = null
        vm.onKeyChange(Provider.GEMINI, "AIza-new")
        vm.testKey(Provider.GEMINI)
        assertEquals(KeyTestState.Valid(geminiModels.size), vm.card(Provider.GEMINI).keyTest)
        assertTrue(vm.card(Provider.GEMINI).modelsLoading)
        vm.refreshModels(Provider.GEMINI)
        assertEquals("the waiting refresh and the key test; the second refresh tap is ignored", 2, firstCallWaits.calls)

        firstCallWaits.open()
        advanceUntilIdle()
        assertFalse(vm.card(Provider.GEMINI).modelsLoading)
        assertNull(vm.card(Provider.GEMINI).modelsError)
    }

    @Test
    fun refreshModelsWithoutAKeyAsksForOne() = runTest {
        val vm = viewModel()
        observe(vm)

        vm.refreshModels(Provider.OPENAI)

        assertEquals(Failure(RewriteError.MissingKey(Provider.OPENAI)), vm.card(Provider.OPENAI).modelsError)
    }

    @Test
    fun selectModelIsSavedForThatProvider() = runTest {
        val vm = viewModel()
        observe(vm)

        vm.selectModel(Provider.GEMINI, "gemini-3.8-flash")

        assertEquals(mapOf(Provider.GEMINI to "gemini-3.8-flash"), settings.current.selectedModels)
        assertEquals("gemini-3.8-flash", vm.card(Provider.GEMINI).selectedModel)
    }

    @Test
    fun anActiveProviderWithAKeyIsTaggedActiveOnly() = runTest {
        keys.setKey(Provider.GEMINI, "AIza-saved")
        val vm = viewModel()
        observe(vm)

        assertEquals(listOf(ProviderTag.Active), vm.card(Provider.GEMINI).tags)
    }

    @Test
    fun aPassingKeyIsUsedWhenTheActiveProviderHasNoKey() = runTest {
        val vm = viewModel(FakeModelRepository(remote = mapOf(Provider.OPENAI to listOf("gpt-6.2"))))
        observe(vm)

        vm.onKeyChange(Provider.OPENAI, "sk-openai")
        vm.testKey(Provider.OPENAI)
        advanceUntilIdle()

        assertEquals(Provider.OPENAI, settings.current.activeProvider)
        assertEquals(listOf(ProviderTag.Active), vm.card(Provider.OPENAI).tags)
    }

    @Test
    fun aPassingKeyLeavesAnActiveProviderThatHasAKeyAlone() = runTest {
        keys.setKey(Provider.GEMINI, "AIza-saved")
        val vm = viewModel(FakeModelRepository(remote = mapOf(Provider.OPENAI to listOf("gpt-6.2"))))
        observe(vm)

        vm.onKeyChange(Provider.OPENAI, "sk-openai")
        vm.testKey(Provider.OPENAI)
        advanceUntilIdle()

        assertEquals(Provider.GEMINI, settings.current.activeProvider)
    }

    @Test
    fun useProviderMakesItActive() = runTest {
        val vm = viewModel()
        observe(vm)

        vm.useProvider(Provider.ANTHROPIC)

        assertEquals(Provider.ANTHROPIC, settings.current.activeProvider)
        assertTrue(vm.card(Provider.ANTHROPIC).active)
        assertFalse(vm.card(Provider.GEMINI).active)
    }

    @Test
    fun clearHistoryEmptiesIt() = runTest {
        history.add(
            HistoryEntry("1", "Original text", "Result text", "Plain English (STE)", "article", Provider.GEMINI, "gemini-3.8-pro", 1L),
        )
        val vm = viewModel()
        observe(vm)
        assertFalse(vm.state.value.historyEmpty)

        vm.clearHistory()

        assertTrue(history.entries.value.isEmpty())
        assertTrue(vm.state.value.historyEmpty)
    }
}
