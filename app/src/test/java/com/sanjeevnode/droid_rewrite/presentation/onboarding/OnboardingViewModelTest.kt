package com.sanjeevnode.droid_rewrite.presentation.onboarding

import com.sanjeevnode.droid_rewrite.di.InAppReplacement
import com.sanjeevnode.droid_rewrite.domain.fakes.FakeApiKeyRepository
import com.sanjeevnode.droid_rewrite.domain.fakes.FakeModelRepository
import com.sanjeevnode.droid_rewrite.domain.fakes.FakePersonalityRepository
import com.sanjeevnode.droid_rewrite.domain.fakes.FakeSettingsRepository
import com.sanjeevnode.droid_rewrite.domain.model.AppSettings
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.domain.model.RewriteError
import com.sanjeevnode.droid_rewrite.domain.repository.ModelRepository
import com.sanjeevnode.droid_rewrite.domain.repository.SettingsRepository
import com.sanjeevnode.droid_rewrite.domain.usecase.ObserveActiveSetupUseCase
import com.sanjeevnode.droid_rewrite.domain.usecase.RefreshModelsUseCase
import com.sanjeevnode.droid_rewrite.domain.usecase.TestApiKeyUseCase
import com.sanjeevnode.droid_rewrite.presentation.settings.FailingSettingsRepository
import com.sanjeevnode.droid_rewrite.presentation.settings.Failure
import com.sanjeevnode.droid_rewrite.presentation.settings.KeyTestState
import com.sanjeevnode.droid_rewrite.presentation.settings.MainDispatcherRule
import com.sanjeevnode.droid_rewrite.presentation.settings.PerCallGatedModelRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.flow.update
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

@OptIn(ExperimentalCoroutinesApi::class)
class OnboardingViewModelTest {
    @get:Rule val main = MainDispatcherRule()

    private val claudeModels = listOf("claude-haiku-5-5", "claude-opus-5-5", "claude-sonnet-5-5")

    private val settings = FakeSettingsRepository()
    private val keys = FakeApiKeyRepository()
    private val models = FakeModelRepository(remote = mapOf(Provider.ANTHROPIC to claudeModels))
    private val replacements = MutableStateFlow<InAppReplacement?>(null)

    /** The rewrite sheet sent [text] back into the app, as RewriteActivity records it. */
    private fun sheetReplaced(text: String) = replacements.update { InAppReplacement((it?.number ?: 0) + 1, text) }

    private fun viewModel(
        settings: SettingsRepository = this.settings,
        modelRepository: ModelRepository = models,
    ) = OnboardingViewModel(
        settings = settings,
        testApiKey = TestApiKeyUseCase(keys, modelRepository),
        models = modelRepository,
        refreshModelsUseCase = RefreshModelsUseCase(keys, modelRepository),
        apiKeys = keys,
        observeActiveSetup = ObserveActiveSetupUseCase(settings, FakePersonalityRepository(), keys, modelRepository),
        inAppReplacement = replacements,
        sampleText = SAMPLE,
    )

    private fun TestScope.effectsOf(vm: OnboardingViewModel): List<OnboardingEffect> {
        val effects = mutableListOf<OnboardingEffect>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.effects.toList(effects) }
        return effects
    }

    @Test
    fun aFinishThatCannotBeSavedSaysSoAndCanBeTriedAgain() = runTest {
        val failing = FailingSettingsRepository(settings)
        val vm = viewModel(settings = failing)
        val effects = effectsOf(vm)

        vm.finish()
        assertEquals(listOf(OnboardingEffect.SaveFailed), effects)
        assertFalse(settings.current.onboardingCompleted)

        failing.failWrites = false
        vm.finish()
        assertEquals(listOf(OnboardingEffect.SaveFailed, OnboardingEffect.Finished), effects)
        assertTrue(settings.current.onboardingCompleted)
    }

    @Test
    fun aModelChoiceOrAProviderSwitchThatCannotBeSavedSaysSo() = runTest {
        val failing = FailingSettingsRepository(settings)
        val vm = viewModel(settings = failing)
        val effects = effectsOf(vm)
        vm.selectProvider(Provider.ANTHROPIC)
        vm.onKeyChange("sk-ant-key")

        vm.testKey()
        vm.selectModel("claude-sonnet-5-5")

        assertEquals(
            listOf(OnboardingEffect.KeyAccepted, OnboardingEffect.SaveFailed, OnboardingEffect.SaveFailed),
            effects,
        )
        assertEquals("sk-ant-key", keys.savedKey(Provider.ANTHROPIC))
        assertTrue(settings.current.selectedModels.isEmpty())
    }

    @Test
    fun anOlderKeyTestThatFinishesLastNeverOverwritesTheNewerKey() = runTest {
        val gated = PerCallGatedModelRepository(models)
        val vm = viewModel(modelRepository = gated)
        vm.selectProvider(Provider.ANTHROPIC)
        vm.onKeyChange("sk-ant-first")
        vm.testKey()
        vm.onKeyChange("sk-ant-second")
        vm.testKey()

        gated.open(1)
        gated.open(0)

        assertEquals("sk-ant-second", keys.savedKey(Provider.ANTHROPIC))
        assertEquals(listOf(Provider.ANTHROPIC to "sk-ant-second"), keys.saves)
    }

    @Test
    fun startsWithTheSampleAndTheActiveProvider() = runTest {
        settings.update { it.copy(activeProvider = Provider.OPENAI) }

        val state = viewModel().state.value

        assertEquals(Provider.OPENAI, state.selectedProvider)
        assertEquals(SAMPLE, state.tryItText)
        assertFalse(state.succeeded)
    }

    @Test
    fun skipMarksOnboardingCompletedAndFinishesOnce() = runTest {
        val vm = viewModel()
        val effects = mutableListOf<OnboardingEffect>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.effects.toList(effects) }

        vm.finish()
        vm.finish()

        assertTrue(settings.current.onboardingCompleted)
        assertEquals(listOf(OnboardingEffect.Finished), effects)
    }

    @Test
    fun selectingAProviderKeepsEachProvidersKey() = runTest {
        val vm = viewModel()

        vm.onKeyChange("AIza-gemini")
        vm.selectProvider(Provider.OPENAI)
        assertEquals("", vm.state.value.keyDraft)
        vm.onKeyChange("sk-openai")
        vm.selectProvider(Provider.GEMINI)

        assertEquals(Provider.GEMINI, vm.state.value.selectedProvider)
        assertEquals("AIza-gemini", vm.state.value.keyDraft)
        assertEquals(Provider.GEMINI, settings.current.activeProvider)
    }

    @Test
    fun workingKeyIsSavedAndItsProviderBecomesActive() = runTest {
        val vm = viewModel()
        vm.selectProvider(Provider.ANTHROPIC)
        vm.pasteKey("  sk-ant-key \n")

        vm.testKey()

        assertEquals(KeyTestState.Valid(claudeModels.size), vm.state.value.keyTest)
        assertEquals(Provider.ANTHROPIC, settings.current.activeProvider)
        assertEquals("sk-ant-key", keys.savedKey(Provider.ANTHROPIC))
        assertEquals(OnboardingEffect.KeyAccepted, vm.effects.first())
    }

    @Test
    fun failingKeyIsNotSavedAndKeepsTheActiveProvider() = runTest {
        val rejection = RewriteError.InvalidKey(Provider.ANTHROPIC, "invalid x-api-key", 401)
        models.failure = rejection
        val vm = viewModel()
        vm.selectProvider(Provider.ANTHROPIC)
        vm.onKeyChange("sk-ant-wrong")

        vm.testKey()

        assertEquals(KeyTestState.Invalid(rejection), vm.state.value.keyTest)
        assertEquals(AppSettings().activeProvider, settings.current.activeProvider)
        assertNull(keys.savedKey(Provider.ANTHROPIC))
        assertEquals(OnboardingEffect.KeyRejected, vm.effects.first())
    }

    @Test
    fun workingKeyShowsTheModelListWithASuggestionButChoosesNothing() = runTest {
        val vm = viewModel()
        vm.selectProvider(Provider.ANTHROPIC)
        assertFalse(vm.state.value.showModelPicker)
        vm.onKeyChange("sk-ant-key")

        vm.testKey()

        val state = vm.state.value
        assertTrue(state.showModelPicker)
        assertEquals(claudeModels, state.models)
        assertEquals("claude-haiku-5-5", state.suggestedModel)
        assertNull(state.selectedModel)
        assertTrue(settings.current.selectedModels.isEmpty())
    }

    @Test
    fun editingTheKeyAgainKeepsTheModelListOfTheSavedKey() = runTest {
        val vm = viewModel()
        vm.selectProvider(Provider.ANTHROPIC)
        vm.onKeyChange("sk-ant-key")
        vm.testKey()

        vm.onKeyChange("sk-ant-other")

        // The tested key stays saved until another one passes, so its models can still be picked.
        assertTrue(vm.state.value.showModelPicker)
        assertFalse(vm.state.value.showsSavedKey)
    }

    @Test
    fun anUntestedKeyShowsNoModelList() = runTest {
        val vm = viewModel()
        vm.selectProvider(Provider.ANTHROPIC)

        vm.onKeyChange("sk-ant-key")

        assertFalse(vm.state.value.showModelPicker)
    }

    @Test
    fun aKeySavedEarlierShowsTheModelListWithoutANewTest() = runTest {
        keys.setKey(Provider.ANTHROPIC, "sk-ant-saved")
        models.setCached(Provider.ANTHROPIC, claudeModels)
        val vm = viewModel()

        vm.selectProvider(Provider.ANTHROPIC)

        assertEquals(KeyTestState.Idle, vm.state.value.keyTest)
        assertTrue(vm.state.value.showModelPicker)
        assertTrue(vm.state.value.showsSavedKey)
        assertEquals(claudeModels, vm.state.value.models)
    }

    @Test
    fun tryItSaysWhatTheRewriteStillNeeds() = runTest {
        val vm = viewModel()
        assertEquals(TryItBlocker.NoKey(Provider.GEMINI), vm.state.value.tryItBlocker)

        vm.selectProvider(Provider.ANTHROPIC)
        vm.onKeyChange("sk-ant-key")
        vm.testKey()
        assertEquals(TryItBlocker.NoModel(Provider.ANTHROPIC), vm.state.value.tryItBlocker)

        vm.selectModel("claude-sonnet-5-5")
        assertNull(vm.state.value.tryItBlocker)
    }

    @Test
    fun fixingTheSetupSelectsTheProviderTheRewriteUses() = runTest {
        settings.update { it.copy(activeProvider = Provider.OPENAI) }
        val vm = viewModel()
        vm.selectProvider(Provider.ANTHROPIC)

        vm.fixSetup()

        assertEquals(Provider.OPENAI, vm.state.value.selectedProvider)
    }

    @Test
    fun pickingAModelSavesItForTheSelectedProvider() = runTest {
        val vm = viewModel()
        vm.selectProvider(Provider.ANTHROPIC)
        vm.onKeyChange("sk-ant-key")
        vm.testKey()

        vm.selectModel("claude-sonnet-5-5")

        assertEquals(mapOf(Provider.ANTHROPIC to "claude-sonnet-5-5"), settings.current.selectedModels)
        assertEquals("claude-sonnet-5-5", vm.state.value.selectedModel)
        assertEquals("claude-haiku-5-5", vm.state.value.suggestedModel)
    }

    @Test
    fun refreshReloadsTheListWithTheSavedKey() = runTest {
        keys.setKey(Provider.ANTHROPIC, "sk-ant-saved")
        val vm = viewModel()
        vm.selectProvider(Provider.ANTHROPIC)

        vm.refreshModels()

        assertEquals(listOf(Provider.ANTHROPIC to "sk-ant-saved"), models.refreshes)
        assertEquals(claudeModels, vm.state.value.models)
        assertTrue(vm.state.value.modelsLoading.isEmpty())
        assertTrue(vm.state.value.modelErrors.isEmpty())
    }

    @Test
    fun failedRefreshKeepsTheListAndSaysWhy() = runTest {
        keys.setKey(Provider.ANTHROPIC, "sk-ant-saved")
        models.setCached(Provider.ANTHROPIC, claudeModels)
        val failure = RewriteError.Network(Provider.ANTHROPIC, "No route to host")
        models.failure = failure
        val vm = viewModel()
        vm.selectProvider(Provider.ANTHROPIC)

        vm.refreshModels()

        assertEquals(claudeModels, vm.state.value.models)
        assertEquals(Failure(failure), vm.state.value.modelErrors[Provider.ANTHROPIC])
        assertTrue(vm.state.value.modelsLoading.isEmpty())
    }

    @Test
    fun keyIsOptional() = runTest {
        val vm = viewModel()

        assertFalse(vm.state.value.canTestKey)
        vm.finish()

        assertTrue(settings.current.onboardingCompleted)
        assertTrue(keys.saves.isEmpty())
    }

    @Test
    fun typingInTheTryItFieldIsNotSuccess() = runTest {
        val vm = viewModel()

        vm.onTryItTextChange("$SAMPLE!")
        vm.onTryItTextChange(SAMPLE)

        assertFalse(vm.state.value.succeeded)
        assertEquals(SAMPLE, vm.state.value.tryItText)
    }

    @Test
    fun typingOrPastingOverASelectionIsNotSuccess() = runTest {
        val vm = viewModel()

        // One key typed over "due to": an edit that looks like a short rewrite.
        vm.onTryItTextChange(SAMPLE.replace("due to", "f"))
        // A pasted phrase over the whole sentence.
        vm.onTryItTextChange(SAMPLE.replace(SENTENCE, "The office is closed on Monday."))

        assertFalse(vm.state.value.succeeded)
    }

    @Test
    fun aReplacementFromBeforeOnboardingOpenedIsNotSuccess() = runTest {
        sheetReplaced("The office is closed on Monday.")
        val vm = viewModel()

        vm.onTryItTextChange(SAMPLE.replace(SENTENCE, "The office is closed on Monday."))

        assertFalse(vm.state.value.succeeded)
    }

    @Test
    fun rewriteInTheTryItFieldShowsSuccess() = runTest {
        val vm = viewModel()
        val rewritten = SAMPLE.replace(SENTENCE, "The office is closed on Monday for the holiday.")

        sheetReplaced("The office is closed on Monday for the holiday.")
        vm.onTryItTextChange(rewritten)

        assertTrue(vm.state.value.succeeded)
        assertEquals(rewritten, vm.state.value.tryItText)
        assertEquals(OnboardingEffect.Succeeded, vm.effects.first())
    }

    @Test
    fun startAfterSuccessFinishes() = runTest {
        val vm = viewModel()
        sheetReplaced("The office is closed on Monday.")
        vm.onTryItTextChange(SAMPLE.replace(SENTENCE, "The office is closed on Monday."))

        vm.finish()

        assertTrue(settings.current.onboardingCompleted)
        val effects = mutableListOf<OnboardingEffect>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.effects.toList(effects) }
        assertEquals(listOf(OnboardingEffect.Succeeded, OnboardingEffect.Finished), effects)
    }

    @Test
    fun stateNeverPrintsKeys() = runTest {
        val vm = viewModel()
        vm.onKeyChange("AIza-secret-key")

        assertFalse(vm.state.value.toString().contains("AIza-secret-key"))
    }

    private companion object {
        const val SENTENCE = "I just wanted to let everyone know that the office will be closed on Monday due to the holiday."
        const val SAMPLE = "Hi all,\n$SENTENCE\nHave a nice weekend."
    }
}
