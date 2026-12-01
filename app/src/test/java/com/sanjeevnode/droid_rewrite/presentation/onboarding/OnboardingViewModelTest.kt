package com.sanjeevnode.droid_rewrite.presentation.onboarding

import com.sanjeevnode.droid_rewrite.domain.fakes.FakeApiKeyRepository
import com.sanjeevnode.droid_rewrite.domain.fakes.FakeModelRepository
import com.sanjeevnode.droid_rewrite.domain.fakes.FakeSettingsRepository
import com.sanjeevnode.droid_rewrite.domain.model.AppSettings
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.domain.model.RewriteError
import com.sanjeevnode.droid_rewrite.domain.usecase.TestApiKeyUseCase
import com.sanjeevnode.droid_rewrite.presentation.settings.KeyTestState
import com.sanjeevnode.droid_rewrite.presentation.settings.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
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

    private val claudeModels = listOf("claude-fable-5-2", "claude-opus-5-5", "claude-sonnet-5-5")

    private val settings = FakeSettingsRepository()
    private val keys = FakeApiKeyRepository()
    private val models = FakeModelRepository(remote = mapOf(Provider.ANTHROPIC to claudeModels))

    private fun viewModel() = OnboardingViewModel(settings, TestApiKeyUseCase(settings, keys, models), SAMPLE)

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
    fun rewriteInTheTryItFieldShowsSuccess() = runTest {
        val vm = viewModel()
        val rewritten = SAMPLE.replace(SENTENCE, "The office is closed on Monday for the holiday.")

        vm.onTryItTextChange(rewritten)

        assertTrue(vm.state.value.succeeded)
        assertEquals(rewritten, vm.state.value.tryItText)
        assertEquals(OnboardingEffect.Succeeded, vm.effects.first())
    }

    @Test
    fun startAfterSuccessFinishes() = runTest {
        val vm = viewModel()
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
