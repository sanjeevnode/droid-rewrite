package com.sanjeevnode.droid_rewrite.presentation.onboarding

import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.sanjeevnode.droid_rewrite.di.InAppReplacement
import com.sanjeevnode.droid_rewrite.domain.fakes.FakeApiKeyRepository
import com.sanjeevnode.droid_rewrite.domain.fakes.FakeModelRepository
import com.sanjeevnode.droid_rewrite.domain.fakes.FakePersonalityRepository
import com.sanjeevnode.droid_rewrite.domain.fakes.FakeSettingsRepository
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.domain.usecase.ObserveActiveSetupUseCase
import com.sanjeevnode.droid_rewrite.domain.usecase.RefreshModelsUseCase
import com.sanjeevnode.droid_rewrite.domain.usecase.TestApiKeyUseCase
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteTheme
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class OnboardingScreenTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val settings = FakeSettingsRepository()
    private val keys = FakeApiKeyRepository()
    private val models = FakeModelRepository(remote = mapOf(Provider.ANTHROPIC to listOf("claude-haiku-5-5", "claude-sonnet-5-5")))
    private var finished = 0
    private val replacements = MutableStateFlow<InAppReplacement?>(null)

    private fun pressBack() = compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }

    private fun showOnboarding(): OnboardingViewModel {
        val viewModel = OnboardingViewModel(
            settings = settings,
            testApiKey = TestApiKeyUseCase(keys, models),
            models = models,
            refreshModelsUseCase = RefreshModelsUseCase(keys, models),
            apiKeys = keys,
            observeActiveSetup = ObserveActiveSetupUseCase(settings, FakePersonalityRepository(), keys, models),
            inAppReplacement = replacements,
            sampleText = SAMPLE,
        )
        compose.setContent {
            RewriteTheme { OnboardingScreen(viewModel = viewModel, onFinished = { finished++ }) }
        }
        return viewModel
    }

    @Test
    fun skipCompletesOnboardingAndCallsOnFinished() {
        showOnboarding()
        assertFalse(settings.current.onboardingCompleted)

        compose.onNodeWithText("Skip").performClick()
        compose.waitForIdle()

        assertEquals(1, finished)
        assertTrue(settings.current.onboardingCompleted)
    }

    @Test
    fun welcomeShowsTheStepAndItsIndicator() {
        showOnboarding()

        compose.onNodeWithText("Rewrite text anywhere").assertIsDisplayed()
        compose.onNodeWithContentDescription("Step 1 of 3").assertIsDisplayed()
        compose.onNodeWithText("Next").assertIsDisplayed()
    }

    @Test
    fun nextGoesToTheProviderStepWhereACardCanBePicked() {
        showOnboarding()

        compose.onNodeWithText("Next").performClick()
        compose.waitForIdle()

        compose.onNodeWithText("Choose your AI").assertIsDisplayed()
        compose.onNodeWithContentDescription("Step 2 of 3").assertIsDisplayed()
        compose.onNodeWithText("Anthropic").performClick()
        compose.onNodeWithText("Anthropic").assertIsSelected()
        compose.onNodeWithText("Your key is encrypted on this device and sent only to Anthropic.").assertExists()
        assertEquals(0, finished)
    }

    @Test
    fun successPageStartsTheApp() {
        compose.setContent {
            RewriteTheme {
                OnboardingContent(
                    state = OnboardingUiState(selectedProvider = Provider.GEMINI, tryItText = "The office is closed on Monday.", succeeded = true),
                    actions = object : OnboardingActions {
                        override fun finish() {
                            finished++
                        }
                    },
                )
            }
        }

        compose.onNodeWithText("You're all set.").assertIsDisplayed()
        compose.onNodeWithText("The office is closed on Monday.").assertIsDisplayed()
        compose.onNodeWithText("Start").performClick()

        assertEquals(1, finished)
    }

    @Test
    fun backOnTheProviderStepReturnsToWelcome() {
        showOnboarding()
        compose.onNodeWithText("Next").performClick()
        compose.onNodeWithText("Choose your AI").assertIsDisplayed()

        pressBack()

        compose.onNodeWithText("Rewrite text anywhere").assertIsDisplayed()
        compose.onNodeWithContentDescription("Step 1 of 3").assertIsDisplayed()
        assertEquals(0, finished)
    }

    @Test
    fun workingKeyShowsItsResultAndBecomesTheActiveProvider() {
        showOnboarding()
        compose.onNodeWithText("Next").performClick()

        compose.onNodeWithText("Anthropic").performClick()
        compose.onNode(hasSetTextAction()).performTextInput("sk-ant-key")
        compose.onNodeWithText("Not saved yet. Test the key to save it.").assertExists()
        compose.onNodeWithText("Test key").performScrollTo().performClick()

        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasText("Key works. 2 models available."), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals(Provider.ANTHROPIC, settings.current.activeProvider)
        assertEquals("sk-ant-key", keys.savedKey(Provider.ANTHROPIC))
        compose.onAllNodesWithText("Not saved yet. Test the key to save it.").assertCountEquals(0)
        // The model list appears with the suggestion, but no model is chosen for the user; Next still works.
        compose.onNodeWithText("Use suggested · claude-haiku-5-5").assertExists()
        assertTrue(settings.current.selectedModels.isEmpty())
        compose.onNodeWithText("Next").performClick()
        compose.onNodeWithText("Try it now").assertIsDisplayed()
    }

    @Test
    fun aModelIsPickedOnTheProviderStepOnceTheKeyWorks() {
        showOnboarding()
        compose.onNodeWithText("Next").performClick()
        compose.onNodeWithText("Anthropic").performClick()
        compose.onAllNodesWithText("Anthropic model", useUnmergedTree = true).assertCountEquals(0)
        compose.onNode(hasSetTextAction()).performTextInput("sk-ant-key")
        compose.onNodeWithText("Test key").performScrollTo().performClick()
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasText("Use suggested · claude-haiku-5-5")).fetchSemanticsNodes().isNotEmpty()
        }

        compose.onNodeWithText("Use suggested · claude-haiku-5-5").performScrollTo().performClick()
        compose.waitForIdle()

        assertEquals(mapOf(Provider.ANTHROPIC to "claude-haiku-5-5"), settings.current.selectedModels)
        compose.onAllNodesWithText("Use suggested · claude-haiku-5-5").assertCountEquals(0)
        compose.onNodeWithText("claude-haiku-5-5", useUnmergedTree = true).assertExists()
    }

    @Test
    fun rewriteInTryItShowsSuccessAndBackFinishes() {
        val viewModel = showOnboarding()

        replacements.value = InAppReplacement(1, "the office is closed on Monday.")
        compose.runOnUiThread { viewModel.onTryItTextChange("Hi all, the office is closed on Monday.") }
        compose.onNodeWithText("You're all set.").assertIsDisplayed()
        pressBack()
        compose.waitForIdle()

        assertEquals(1, finished)
        assertTrue(settings.current.onboardingCompleted)
    }

    @Test
    fun thePracticeFieldIsReadAsItsTextNotALabel() {
        showOnboarding()
        compose.onNodeWithText("Next").performClick()
        compose.onNodeWithText("Next").performClick()
        compose.onNodeWithText("Try it now").assertIsDisplayed()

        val field = editTextsIn(compose.activity.window.decorView).single()
        // On an editable field TalkBack would read a content description instead of the sample text.
        assertNull(field.contentDescription)
        assertEquals("Type or paste some text", field.hint.toString())
        assertEquals(SAMPLE, field.text.toString())
    }

    @Test
    fun tryItTapsRewriteHereAndSaysWhereItIsInOtherApps() {
        showOnboarding()
        compose.onNodeWithText("Next").performClick()
        compose.onNodeWithText("Next").performClick()
        compose.onNodeWithText("Try it now").assertIsDisplayed()

        compose.onNodeWithText("Tap Rewrite in the menu.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Don't see Rewrite? In other apps, Rewrite is under More\u00A0options\u00A0(⋮) in the menu. Android decides the order there.")
            .performScrollTo()
            .assertIsDisplayed()
        // Rewrite comes first in the practice field's own selection menu.
        assertNotNull(editTextsIn(compose.activity.window.decorView).single().customSelectionActionModeCallback)
    }

    private fun editTextsIn(view: View): List<EditText> = when (view) {
        is EditText -> listOf(view)
        is ViewGroup -> (0 until view.childCount).flatMap { editTextsIn(view.getChildAt(it)) }
        else -> emptyList()
    }

    @Test
    fun tryItSaysAKeyIsMissingAndGoesBackToTheProviderStep() {
        showOnboarding()
        compose.onNodeWithText("Next").performClick()
        compose.onNodeWithText("Next").performClick()
        compose.onNodeWithText("Try it now").assertIsDisplayed()

        compose.onNodeWithText("Rewrite needs a Gemini key first.").assertIsDisplayed()
        compose.onNodeWithText("Add key").performClick()
        compose.waitForIdle()

        compose.onNodeWithText("Choose your AI").assertIsDisplayed()
        compose.onNodeWithText("Gemini").assertIsSelected()
    }

    @Test
    fun aSettingsRequestDuringOnboardingShowsTheProviderStepAndEnds() {
        val viewModel = OnboardingViewModel(
            settings = settings,
            testApiKey = TestApiKeyUseCase(keys, models),
            models = models,
            refreshModelsUseCase = RefreshModelsUseCase(keys, models),
            apiKeys = keys,
            observeActiveSetup = ObserveActiveSetupUseCase(settings, FakePersonalityRepository(), keys, models),
            inAppReplacement = replacements,
            sampleText = SAMPLE,
        )
        var requested by mutableStateOf(false)
        var handled = 0
        compose.setContent {
            RewriteTheme {
                OnboardingScreen(
                    viewModel = viewModel,
                    onFinished = { finished++ },
                    setupRequested = requested,
                    onSetupRequestHandled = {
                        handled++
                        requested = false
                    },
                )
            }
        }
        compose.onNodeWithText("Rewrite text anywhere").assertIsDisplayed()

        requested = true
        compose.waitForIdle()

        compose.onNodeWithText("Choose your AI").assertIsDisplayed()
        assertEquals(1, handled)
        assertEquals(0, finished)
    }

    private companion object {
        const val SAMPLE = "Hi all, I just wanted to let you know that the office will actually be closed on Monday."
    }
}
